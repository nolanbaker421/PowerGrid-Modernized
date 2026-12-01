package com.nolanbaker.pgmodernized.ac.drive;

import com.nolanbaker.pgmodernized.device.controls.DriveCore;
import com.nolanbaker.pgmodernized.util.AcReadings;
import net.minecraft.util.Mth;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.special.ACVoltageSourceCoupling;
import org.patryk3211.powergrid.electricity.sim.special.WattmeterWire;

/**
 * A drive module's power stage on the powergrid-ac fork: the Three-Phase Drive's inverter, three
 * sources in star behind wattmeters at U, V and W, holding the rated volts per hertz up to the
 * rated voltage and no more than the input can give, the delivered power drawn from the three
 * line pairs on L1, L2 and L3.
 */
public final class AcDriveCore implements DriveCore {
    private static final float OUTPUT_R = ThreePhaseDriveBlockEntity.OUTPUT_R, SERIES_R = ThreePhaseDriveBlockEntity.SERIES_R, SENSE = ThreePhaseDriveBlockEntity.SENSE;
    private static final float EFFICIENCY = ThreePhaseDriveBlockEntity.EFFICIENCY, IDLE_WATTS = ThreePhaseDriveBlockEntity.IDLE_WATTS, INPUT_OPEN = 1_000_000f;
    private static final double SQRT3 = Math.sqrt(3), THIRD_TURN = 2 * Math.PI / 3;

    private final ACVoltageSourceCoupling[] sources = new ACVoltageSourceCoupling[3];
    private final WattmeterWire[] meters = new WattmeterWire[3];
    private final ElectricWire[] senses = new ElectricWire[3];
    private final ElectricWire[] inputWires = new ElectricWire[3];
    private final AcReadings.Filter[] outputReadings = new AcReadings.Filter[3];
    private final AcReadings.Filter[] inputReadings = new AcReadings.Filter[3];
    private boolean appliedReverse;
    private float outputHz, outputVolts, outputAmps, inputVolts, power;

    public AcDriveCore(IElectricEntity.CircuitBuilder builder, IElectricNode[] in, IElectricNode[] out) {
        var star = builder.addInternalNode();
        for(int k = 0; k < 3; ++k) {
            var inner = builder.addInternalNode();
            sources[k] = new ACVoltageSourceCoupling(inner, star, (double) OUTPUT_R, 0, 0);
            sources[k].setPhaseOffset(phaseOffset(k, false));
            builder.add(sources[k]);
            senses[k] = builder.connect(SENSE, out[k], star);
            meters[k] = new WattmeterWire(SERIES_R, senses[k], inner, out[k]);
            builder.add(meters[k]);
            inputWires[k] = builder.connect(INPUT_OPEN, in[k], in[(k + 1) % 3]);
            outputReadings[k] = new AcReadings.Filter();
            inputReadings[k] = new AcReadings.Filter();
        }
    }

    private static double phaseOffset(int k, boolean reversed) {
        int order = reversed ? (3 - k) % 3 : k;
        return -THIRD_TURN * order;
    }

    @Override
    public boolean alternating() {
        return true;
    }

    @Override
    public float ceiling() {
        return ThreePhaseDriveBlockEntity.MAX_HZ;
    }

    @Override
    public void tick(float setting, float ratedVolts, float ratedHz, boolean enabled, boolean reverse) {
        outputHz = enabled ? Mth.clamp(setting, 0, ThreePhaseDriveBlockEntity.MAX_HZ) : 0;
        double sumSquares = 0, lineMax = 0;
        for(int k = 0; k < 3; ++k) {
            inputReadings[k].sample(inputWires[k]);
            double v = inputReadings[k].rmsVoltage();
            sumSquares += v * v;
            lineMax = Math.max(lineMax, v);
        }
        inputVolts = (float) Math.sqrt(sumSquares / 3);
        float volts = ratedHz > 0 ? Math.min(ratedVolts, ratedVolts * outputHz / ratedHz) : ratedVolts;
        volts = (float) Math.min(volts, lineMax / SQRT3);
        if(outputHz <= 0)
            volts = 0;
        outputVolts = volts;
        if(appliedReverse != reverse) {
            for(int k = 0; k < 3; ++k)
                sources[k].setPhaseOffset(phaseOffset(k, reverse));
            appliedReverse = reverse;
        }
        double watts = 0, amps = 0;
        for(int k = 0; k < 3; ++k) {
            sources[k].setFrequency(outputHz);
            sources[k].setRmsVoltage(volts);
            outputReadings[k].sample(senses[k], meters[k], meters[k].drainRealPower());
            watts += outputReadings[k].realPower();
            amps += outputReadings[k].rmsCurrent();
        }
        power = (float) Math.max(0, watts);
        outputAmps = (float) (amps / 3);
        double draw = enabled ? power / EFFICIENCY + IDLE_WATTS : 0;
        float resistance = draw > 0 && sumSquares > 1 ? (float) Mth.clamp(sumSquares / draw, 0.01, INPUT_OPEN) : INPUT_OPEN;
        for(var wire : inputWires)
            wire.setResistance(resistance);
    }

    @Override
    public float inputVolts() {
        return inputVolts;
    }

    @Override
    public float outputVolts() {
        return outputVolts;
    }

    @Override
    public float outputAmps() {
        return outputAmps;
    }

    @Override
    public float outputHz() {
        return outputHz;
    }

    @Override
    public float power() {
        return power;
    }
}
