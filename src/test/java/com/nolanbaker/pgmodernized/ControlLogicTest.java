package com.nolanbaker.pgmodernized;

import com.nolanbaker.pgmodernized.device.controls.ControlLogic;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic.Coil;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic.Monitor;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic.Overload;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic.Timer;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic.TimerMode;
import com.nolanbaker.pgmodernized.device.controls.plc.PlcProgram;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The relay-panel devices: coil supply windows, timer modes, the overload curve, the monitor window, and a seal-in rung. */
class ControlLogicTest {
    @Test
    void coilWindows() {
        assertTrue(Coil.V24.supplied(24));
        assertFalse(Coil.V24.supplied(0), "a 24 V coil with nothing across it");
        assertFalse(Coil.V24.supplied(120), "a 24 V coil on 120 V is not held, it is cooked");
        assertTrue(Coil.V120.supplied(120));
        assertTrue(Coil.V120.supplied(100));
        assertFalse(Coil.V120.supplied(240), "a 120 V coil on 240 V does not hold");
        assertFalse(Coil.V120.supplied(60));
        assertTrue(Coil.V240.supplied(208), "a 208/240 coil holds on 208");
        assertTrue(Coil.V240.supplied(240));
        assertFalse(Coil.V240.supplied(120));
        assertEquals(1200, Coil.V120.ohms(true), 0.01, "a 12 W contactor coil at 120 V");
    }

    private static int ticksUntil(Timer t, boolean in, boolean want, int limit) {
        for(int i = 1; i <= limit; ++i)
            if(t.tick(in) == want)
                return i;
        return -1;
    }

    @Test
    void onDelay() {
        var t = new Timer();
        t.mode = TimerMode.ON_DELAY;
        t.tenths = 10;   // one second
        assertEquals(20, ticksUntil(t, true, true, 100));
        assertFalse(t.tick(false));
        assertEquals(-1, ticksUntil(t, false, true, 50));
    }

    @Test
    void offDelay() {
        var t = new Timer();
        t.mode = TimerMode.OFF_DELAY;
        t.tenths = 5;
        assertTrue(t.tick(true));
        assertEquals(10, ticksUntil(t, false, false, 100), "stays on half a second after the input drops");
    }

    @Test
    void interval() {
        var t = new Timer();
        t.mode = TimerMode.INTERVAL;
        t.tenths = 5;
        assertTrue(t.tick(true));
        for(int i = 0; i < 8; ++i)
            assertTrue(t.tick(false), "runs on whatever the input does");
        assertFalse(t.tick(false));
        assertFalse(t.tick(false));
        assertTrue(t.tick(true), "a new rise starts it again");
    }

    @Test
    void flasher() {
        var t = new Timer();
        t.mode = TimerMode.FLASHER;
        t.tenths = 2;   // four ticks
        int changes = 0;
        boolean last = false;
        for(int i = 0; i < 40; ++i) {
            boolean now = t.tick(true);
            if(now != last)
                ++changes;
            last = now;
        }
        assertEquals(10, changes);
        assertFalse(t.tick(false));
    }

    private static int secondsToTrip(double ratio) {
        var ol = new Overload();
        ol.flaTenths = 100;
        for(int tick = 1; tick <= 20 * 3600; ++tick)
            if(ol.tick(10 * ratio))
                return tick / 20;
        return -1;
    }

    @Test
    void overloadCurve() {
        assertEquals(-1, secondsToTrip(1.0), "never at full load");
        assertEquals(-1, secondsToTrip(1.05));
        int six = secondsToTrip(6), two = secondsToTrip(2), small = secondsToTrip(1.2);
        assertTrue(six >= 9 && six <= 11, "six times trips in about ten seconds: " + six);
        assertTrue(two >= 60 && two <= 180, "twice trips within three minutes: " + two);
        assertTrue(small >= 300 && small <= 1200, "1.2 times trips within twenty minutes: " + small);
    }

    @Test
    void overloadResetNeedsCooling() {
        var ol = new Overload();
        ol.flaTenths = 100;
        while(!ol.tick(60)) {}
        assertTrue(ol.tripped);
        assertFalse(ol.reset(), "too hot to reset");
        for(int i = 0; i < 20 * 60 * 10 && ol.heat > Overload.TRIP / 2; ++i)
            ol.tick(0);
        assertTrue(ol.reset());
        assertFalse(ol.tripped);
    }

    @Test
    void monitorWindow() {
        var m = new Monitor();
        m.nominal = 120;
        m.delayTenths = 10;
        for(int i = 0; i < 19; ++i)
            assertFalse(m.tick(new double[] {120}, true, Monitor.ALL), "waits its delay");
        assertTrue(m.tick(new double[] {120}, true, Monitor.ALL));
        assertFalse(m.tick(new double[] {120, 118, 90}, true, Monitor.ALL), "one low phase opens it at once");
        assertEquals(1, m.fault);
        for(int i = 0; i < 25; ++i)
            m.tick(new double[] {140}, true, Monitor.ALL);
        assertEquals(2, m.fault);
        for(int i = 0; i < 25; ++i)
            m.tick(new double[] {140}, true, Monitor.UNDER | Monitor.LOSS);
        assertTrue(m.ok, "over voltage not watched: closes");
        for(int i = 0; i < 25; ++i)
            m.tick(new double[] {120, 120, 120}, false, Monitor.ALL);
        assertEquals(3, m.fault);
        assertFalse(m.ok);
        m.tick(new double[] {120, 120, 20}, true, Monitor.LOSS);
        assertEquals(4, m.fault, "a phase at a sixth of the others is lost");
    }

    /** A cabinet with a start button D1, a stop button D2 and a contactor K1 whose aux follows the coil. */
    static final class Panel implements PlcProgram.Io {
        final Map<String, Double> values = new HashMap<>();
        boolean k1;

        @Override
        public double read(String name) {
            if(name.equals("K1") || name.equals("K1.13"))
                return k1 ? 1 : 0;
            if(name.equals("K1.21"))
                return k1 ? 0 : 1;
            return values.getOrDefault(name, Double.NaN);
        }

        @Override
        public boolean write(String name, double value) {
            return false;
        }

        @Override
        public boolean exists(String name) {
            return !Double.isNaN(read(name));
        }

        @Override
        public Object call(String alias, String method, List<Object> args) {
            return null;
        }

        @Override
        public boolean hasDevice(String alias) {
            return false;
        }
    }

    @Test
    void sealInRung() throws Exception {
        var panel = new Panel();
        panel.values.put("D1", 0.0);
        panel.values.put("D2", 0.0);
        var rung = PlcProgram.compile("C1 = (D1 | K1.13) & !D2", panel);
        rung.scan(panel);
        assertEquals(0, rung.bit("C1"));
        panel.values.put("D1", 1.0);
        rung.scan(panel);
        assertEquals(1, rung.bit("C1"));
        panel.k1 = true;                 // the cabinet closes the contactor from the rung
        panel.values.put("D1", 0.0);
        rung.scan(panel);
        assertEquals(1, rung.bit("C1"), "held by its own auxiliary contact");
        panel.values.put("D2", 1.0);
        rung.scan(panel);
        assertEquals(0, rung.bit("C1"), "stop breaks the seal");
        assertThrows(PlcProgram.CompileError.class, () -> PlcProgram.compile("C1 = K9.13", panel), "a contactor that is not there");
    }
}
