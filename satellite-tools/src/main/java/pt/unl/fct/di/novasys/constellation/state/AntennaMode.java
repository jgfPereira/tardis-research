package pt.unl.fct.di.novasys.constellation.state;

/**
 * Describes how a satellite's antenna boresight direction is determined at any given
 * moment.
 *
 * <p>The chosen mode affects whether two satellites are within each other's beam, as
 * evaluated by
 * {@link pt.unl.fct.di.novasys.visibility.VisibilityCalculator#areSatellitesVisible}.
 * The boresight vector itself is computed by
 * {@link SatelliteState#computeBoresight()}.
 */
public enum AntennaMode {
    /** Boresight is aligned with the satellite's instantaneous velocity vector. */
    VELOCITY,

    /** Boresight points towards the Earth's centre (nadir-pointing). */
    NADIR,

    /** Boresight is fixed in the body frame; the direction is supplied at construction time. */
    FIXED,

    /**
     * Omni-directional antenna — no beam-width constraint is applied and the boresight
     * check always passes.
     */
    OMNI
}