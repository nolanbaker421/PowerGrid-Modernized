package com.nolanbaker.pgmodernized.device.controls;

/**
 * The relay-panel devices of a controls cabinet, as plain state machines with no world in them:
 * a contactor's coil, a timer relay, an overload relay and a voltage monitor. The cabinet owns
 * one per rail slot and drives them once a tick; the tests drive them by hand.
 */
public final class ControlLogic {
    private ControlLogic() {}

    public static final int TICKS = 20;

    /** What a contactor's or relay's coil is wound for. */
    public enum Coil {
        /** From the cabinet's 24 V control bus: needs the power supply module. */
        V24("24v", 24, true),
        /** Straight from Line and Neutral at 120 V. */
        V120("120v", 120, false),
        /** Straight from Line and Neutral at 208 or 240 V. */
        V240("240v", 240, false);

        public final String key;
        public final float nominal;
        public final boolean bus;

        Coil(String key, float nominal, boolean bus) {
            this.key = key;
            this.nominal = nominal;
            this.bus = bus;
        }

        public static Coil of(int ordinal) {
            var values = values();
            return values[Math.floorMod(ordinal, values.length)];
        }

        /**
         * Whether the coil pulls in and holds on the volts across its A1 and A2: within 70 % to
         * 110 % of its rating, which is where a 208 V coil on 240 V still holds and a 120 V coil
         * on 240 V does not (nor a 240 V coil on 120 V, nor a 24 V coil on nothing).
         */
        public boolean supplied(double volts) {
            return volts >= nominal * 0.7 && volts <= nominal * 1.1;
        }

        /** The coil as a load: its rated volts squared over its watts. */
        public float ohms(boolean contactor) {
            return nominal * nominal / watts(contactor);
        }

        /** Watts an energised coil draws from Line and Neutral. */
        public float watts(boolean contactor) {
            return contactor ? 12 : 2;
        }
    }

    public enum TimerMode {
        /** Out comes on once In has held for the time. */
        ON_DELAY("on_delay"),
        /** Out follows In on, and stays on for the time after In drops. */
        OFF_DELAY("off_delay"),
        /** Out comes on with In's rise and goes off after the time, whatever In does. */
        INTERVAL("interval"),
        /** Out toggles every time period while In holds. */
        FLASHER("flasher");

        public final String key;

        TimerMode(String key) {
            this.key = key;
        }

        public static TimerMode of(int ordinal) {
            var values = values();
            return values[Math.floorMod(ordinal, values.length)];
        }
    }

    /** A timer relay: one input, one output, a mode and a time. */
    public static final class Timer {
        public TimerMode mode = TimerMode.ON_DELAY;
        /** Tenths of a second, 1 to 9999. */
        public int tenths = 50;
        public int elapsed;
        public boolean out;
        private boolean was;

        public int presetTicks() {
            return Math.max(1, tenths * TICKS / 10);
        }

        public void reset() {
            elapsed = 0;
            out = false;
            was = false;
        }

        /** One tick with the input as it stands; returns the output. */
        public boolean tick(boolean in) {
            int preset = presetTicks();
            boolean rose = in && !was;
            was = in;
            switch(mode) {
                case ON_DELAY -> {
                    elapsed = in ? Math.min(preset, elapsed + 1) : 0;
                    out = in && elapsed >= preset;
                }
                case OFF_DELAY -> {
                    if(in) {
                        elapsed = 0;
                        out = true;
                    } else if(out) {
                        if(++elapsed >= preset)
                            out = false;
                    }
                }
                case INTERVAL -> {
                    if(rose && !out) {
                        out = true;
                        elapsed = 0;
                    }
                    if(out && ++elapsed >= preset)
                        out = false;
                }
                case FLASHER -> {
                    if(!in) {
                        elapsed = 0;
                        out = false;
                    } else if(++elapsed >= preset) {
                        elapsed = 0;
                        out = !out;
                    }
                }
            }
            return out;
        }
    }

    /**
     * A thermal overload relay under a contactor. Heat gathers as the square of the current over
     * the full-load setting and trips at a class 10 curve: ten seconds at six times, about a
     * minute at twice, a quarter of an hour at 1.2 times, never at or under 1.05. A tripped relay
     * resets by hand once it has cooled below half its trip heat.
     */
    public static final class Overload {
        public static final double PICKUP = 1.05;
        /** Heat units at which it trips: 35 per tick at six times full load for ten seconds. */
        public static final double TRIP = 35.0 * 10 * TICKS;
        /** Heat lost per tick at or under full load: cold again about two minutes after a trip. */
        public static final double COOL = 3.0;
        /** Tenths of an amp, 1 to 99990. */
        public int flaTenths = 100;
        public double heat;
        public boolean tripped;
        public double amps;

        public float fla() {
            return flaTenths / 10f;
        }

        /** One tick with that current in the hottest pole; returns whether it is tripped. */
        public boolean tick(double amps) {
            this.amps = amps;
            double ratio = flaTenths <= 0 ? 0 : amps / fla();
            if(ratio > PICKUP)
                heat = Math.min(TRIP, heat + ratio * ratio - 1);
            else
                heat = Math.max(0, heat - COOL);
            if(heat >= TRIP)
                tripped = true;
            return tripped;
        }

        /** The reset button: takes only once the relay has cooled. */
        public boolean reset() {
            if(!tripped)
                return true;
            if(heat > TRIP / 2)
                return false;
            tripped = false;
            return true;
        }

        public void clear() {
            heat = 0;
            tripped = false;
            amps = 0;
        }
    }

    /**
     * A voltage and phase monitor: its contact is closed while every phase it watches sits in the
     * window around the nominal voltage and, where it can tell, the phases come in order; it
     * takes a set delay to close and opens at once.
     */
    public static final class Monitor {
        public static final int[] NOMINALS = {120, 208, 240, 277, 480};
        public int nominal = 120;
        /** Percent of nominal, below which a phase is lost. */
        public int underPercent = 85;
        /** Percent of nominal, above which the supply is over voltage. */
        public int overPercent = 110;
        /** Tenths of a second before the contact closes. */
        public int delayTenths = 20;
        public int timer;
        public boolean ok;
        /** Why it is open: 0 fine, 1 under, 2 over, 3 phase sequence, 4 a phase lost. */
        public int fault;
        /** What it trips on, as bits: under voltage, over voltage, a lost phase. The sequence is its own setting. */
        public static final int UNDER = 1, OVER = 2, LOSS = 4, ALL = UNDER | OVER | LOSS;

        public static int nominalIndex(int nominal) {
            for(int i = 0; i < NOMINALS.length; ++i)
                if(NOMINALS[i] == nominal)
                    return i;
            return 0;
        }

        /** One tick with the phases' RMS volts (one entry for single phase), whether the sequence reads right, and which criteria count. */
        public boolean tick(double[] volts, boolean sequenceOk, int criteria) {
            int now = 0;
            double low = Double.MAX_VALUE, high = 0;
            for(double v : volts) {
                low = Math.min(low, v);
                high = Math.max(high, v);
                if((criteria & UNDER) != 0 && v < nominal * underPercent / 100.0)
                    now = 1;
                else if((criteria & OVER) != 0 && v > nominal * overPercent / 100.0 && now == 0)
                    now = 2;
            }
            if((criteria & LOSS) != 0 && volts.length > 1 && high > nominal * 0.3 && low < high * 0.5)
                now = 4;
            if(now == 0 && !sequenceOk)
                now = 3;
            fault = now;
            if(now != 0) {
                timer = 0;
                ok = false;
            } else {
                int delay = Math.max(1, delayTenths * TICKS / 10);
                timer = Math.min(delay, timer + 1);
                ok = timer >= delay;
            }
            return ok;
        }

        public void reset() {
            timer = 0;
            ok = false;
            fault = 0;
        }
    }

    /**
     * A protective relay watching one switchgear breaker over the network: ANSI 50/51 overcurrent
     * (inverse time, instantaneous at eight times pickup), 27 undervoltage, or 32 reverse power.
     * Picks up while its quantity is past the setpoint, trips once it has been for the delay, and
     * stays tripped until reset.
     */
    public static final class Protection {
        public static final int OVERCURRENT = 0, UNDERVOLTAGE = 1, REVERSE_POWER = 2, FUNCTIONS = 3;
        public static final String[] KEYS = {"50_51", "27", "32"};
        public int function = OVERCURRENT;
        /** The Q number of the section it protects; 0 for none. */
        public int unit;
        /** Amperes, volts or kilowatts, by function. */
        public int pickup = 100;
        /** Tenths of a second at pickup; overcurrent trips faster the further past pickup. */
        public int delayTenths = 10;
        public int timer;
        public boolean picked, tripped;
        /** The last quantity seen, for the screen. */
        public double reading;

        public static int defaultPickup(int function) {
            return switch(function) {
                case UNDERVOLTAGE -> 100;
                case REVERSE_POWER -> 10;
                default -> 100;
            };
        }

        /** One tick with the quantity it watches (NaN with no breaker to watch). True on the tick it trips. */
        public boolean tick(double value) {
            reading = Double.isNaN(value) ? 0 : value;
            if(Double.isNaN(value) || pickup <= 0) {
                picked = false;
                timer = 0;
                return false;
            }
            double ratio;
            if(function == UNDERVOLTAGE) {
                // Dead bus is not undervoltage: a breaker open on a dead bus must not trip its relay.
                picked = value < pickup && value > pickup * 0.05;
                ratio = 1;
            } else {
                picked = value > pickup;
                ratio = value / pickup;
            }
            if(!picked) {
                timer = 0;
                return false;
            }
            if(tripped)
                return false;
            int delay = Math.max(1, delayTenths * TICKS / 10);
            if(function == OVERCURRENT)
                delay = ratio >= 8 ? 1 : (int) Math.max(1, delay / (ratio * ratio));
            timer = Math.min(delay, timer + 1);
            if(timer >= delay) {
                tripped = true;
                return true;
            }
            return false;
        }

        public void reset() {
            timer = 0;
            picked = false;
            tripped = false;
        }

        public void clear() {
            reset();
            function = OVERCURRENT;
            unit = 0;
            pickup = 100;
            delayTenths = 10;
            reading = 0;
        }
    }
}
