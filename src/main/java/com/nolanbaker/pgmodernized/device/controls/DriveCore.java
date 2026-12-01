package com.nolanbaker.pgmodernized.device.controls;

/**
 * The power stage of a drive module on a controls cabinet's rail: on the powergrid-ac fork a
 * three-phase inverter putting out a frequency, on stock Power Grid a DC converter putting out a
 * voltage. The cabinet ramps the setting and runs the control; the core only makes the output.
 */
public interface DriveCore {
    /** Whether the setting is hertz on a three-phase output rather than volts on a DC one. */
    boolean alternating();

    /** The most the setting may be. */
    float ceiling();

    /**
     * One electrical tick.
     * @param setting     hertz or volts, already ramped
     * @param ratedVolts  the volts per hertz ceiling of a three-phase core; unused by a DC one
     * @param ratedHz     the hertz at which the rated volts are reached
     * @param enabled     whether the output is on at all
     * @param reverse     the phase sequence, or the polarity, swapped
     */
    void tick(float setting, float ratedVolts, float ratedHz, boolean enabled, boolean reverse);

    float inputVolts();

    float outputVolts();

    float outputAmps();

    /** The output frequency; 0 on a DC core. */
    float outputHz();

    /** Real power delivered, watts. */
    float power();
}
