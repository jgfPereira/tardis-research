package pt.unl.fct.di.novasys.constellation.state;

import pt.unl.fct.di.novasys.orbit_propagation.RungeKuttaOrbitPropagation;

/**
 * Associates a {@link SatelliteState} (identity and initial kinematic state) with a
 * pre-configured {@link RungeKuttaOrbitPropagation} instance that can advance that
 * satellite's orbit.
 *
 * <p>Instances are created by
 * {@link pt.unl.fct.di.novasys.constellation.SatelliteNetwork#createSatelliteNetwork}
 * for every satellite in a constellation.  Callers can retrieve the underlying
 * propagator and invoke {@link RungeKuttaOrbitPropagation#propagateOrbit()} to obtain
 * the sequence of position vectors, then update the state with the results.
 */
public class SatellitePropagationData {
    private final SatelliteState state;
    private final RungeKuttaOrbitPropagation propagator;

    /**
     * Pairs a satellite's static/kinematic state with its orbit propagator.
     *
     * @param state      satellite identity and initial position/velocity; must not be
     *                   {@code null}
     * @param propagator fully initialised propagator configured for the satellite's
     *                   initial conditions; must not be {@code null}
     */
    public SatellitePropagationData(SatelliteState state, RungeKuttaOrbitPropagation propagator) {
        this.state = state;
        this.propagator = propagator;
    }

    /**
     * Returns the satellite's kinematic state (position, velocity, antenna mode, and
     * unique identifier).
     *
     * @return satellite state; never {@code null}
     */
    public SatelliteState getState() {
        return state;
    }

    /**
     * Returns the Runge-Kutta numerical propagator pre-configured for this satellite's
     * initial conditions and force models.
     *
     * @return orbit propagator; never {@code null}
     */
    public RungeKuttaOrbitPropagation getPropagator() {
        return propagator;
    }

    @Override
    public String toString() {
        return "SatellitePropagationData{" +
               "state=" + state +
               ", propagator=" + propagator +
               '}';
    }
}