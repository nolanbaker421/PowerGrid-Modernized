package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.util.AcReadings;
import net.minecraft.util.Mth;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling;

/**
 * A drive module's power stage on stock Power Grid: the Digital Voltage Regulator's converter
 * without its braking resistor. A transformer coupling steps the input to the setting, held
 * within a current limit by a ceiling on the ratio that drops on an overshoot and recovers
 * slowly, and raised gradually so a load is not hit with the full voltage at once.
 */
public final class DcDriveCore implements DriveCore {
    public static final float MAX_VOLTS = 2000, MAX_AMPS = 20;
    private static final float MAX_RATIO = 500, MIN_RATIO = 0.001f, MIN_INPUT = 0.5f, SLEW = 0.35f, CAP_MARGIN = 0.98f, CAP_RECOVERY = 1.02f;
    private static final float SENSE = 1_000_000f, SHUNT = 0.001f, OUTPUT_R = 0.5f;

    private final TransformerCoupling coupling;
    private final ElectricWire inputSense, outputSense, outputShunt;
    private final AcReadings.Filter in = new AcReadings.Filter(), out = new AcReadings.Filter();
    private float ratio = MIN_RATIO, ratioCap = MAX_RATIO;
    private float inputVolts, outputVolts, outputAmps;

    public DcDriveCore(IElectricEntity.CircuitBuilder builder, IElectricNode inPos, IElectricNode inNeg, IElectricNode outPos, IElectricNode outNeg) {
        inputSense = builder.connect(SENSE, inPos, inNeg);
        outputSense = builder.connect(SENSE, outPos, outNeg);
        var mid = builder.addInternalNode();
        coupling = builder.couple(MIN_RATIO, OUTPUT_R, inPos, inNeg, mid, outNeg);
        outputShunt = builder.connect(SHUNT, mid, outPos);
    }

    @Override
    public boolean alternating() {
        return false;
    }

    @Override
    public float ceiling() {
        return MAX_VOLTS;
    }

    private static float finite(double v) {
        return Double.isFinite(v) ? (float) v : 0;
    }

    @Override
    public void tick(float setting, float ratedVolts, float ratedHz, boolean enabled, boolean reverse) {
        in.sample(inputSense);
        inputVolts = finite(in.signedRmsVoltage());
        out.sample(outputSense, outputShunt, Double.NaN);
        outputVolts = finite(out.signedRmsVoltage());
        outputAmps = finite(out.rmsCurrent());
        float signedOut = finite(out.signedRmsCurrent());

        float setpoint = enabled ? Mth.clamp(setting, 0, MAX_VOLTS) * (reverse ? -1 : 1) : 0;
        boolean overCurrent = signedOut > MAX_AMPS;
        if(overCurrent && Math.abs(ratio) > MIN_RATIO)
            ratioCap = Math.max(MIN_RATIO, Math.min(ratioCap, Math.abs(ratio)) * (MAX_AMPS / outputAmps) * CAP_MARGIN);
        else
            ratioCap = Math.min(MAX_RATIO, ratioCap * CAP_RECOVERY + MIN_RATIO);

        float absIn = Math.abs(inputVolts);
        float target;
        if(setpoint == 0 || absIn < MIN_INPUT) {
            target = Math.copySign(MIN_RATIO, ratio);
        } else {
            float magnitude = Math.min(Mth.clamp(Math.abs(setpoint / inputVolts), MIN_RATIO, MAX_RATIO), ratioCap);
            target = Math.copySign(magnitude, setpoint * inputVolts);
        }
        float next;
        if(Math.signum(target) != Math.signum(ratio))
            next = Math.copySign(MIN_RATIO, target);
        else if(Math.abs(target) < Math.abs(ratio))
            next = target;
        else
            next = ratio + (target - ratio) * SLEW;
        if(Math.abs(next - ratio) > 1e-5f) {
            ratio = next;
            coupling.setRatio(ratio);
        }
    }

    @Override
    public float inputVolts() {
        return Math.abs(inputVolts);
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
        return 0;
    }

    @Override
    public float power() {
        return Math.abs(outputVolts * outputAmps);
    }
}
