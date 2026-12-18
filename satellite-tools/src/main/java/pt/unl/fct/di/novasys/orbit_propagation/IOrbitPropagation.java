package pt.unl.fct.di.novasys.orbit_propagation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;

import java.util.List;

/**
 * Common contract for all orbit propagation strategies in the satellite-tools library.
 *
 * <p>Implementations cover a wide range of numerical and analytical propagation methods
 * (Runge-Kutta, Adams, Cowell, DSST, Keplerian, SGP4/SDP4, Encke, Hermite, and
 * Gragg-Bulirsch-Stoer).  Each implementation is configured via a {@link java.util.Properties}
 * object and consumes geophysical data loaded through
 * {@link pt.unl.fct.di.novasys.data.IDataLoader}.
 */
public interface IOrbitPropagation {

    /**
     * Propagates the satellite orbit over the configured duration and writes the resulting
     * position time-series to the CSV file specified by the {@code orbit_results_path}
     * property.
     *
     * <p>The output file uses the header {@code Time,X,Y,Z} where time is in seconds from
     * the initial epoch and coordinates are in metres (EME2000 inertial frame).
     */
    void propagateOrbitToFile();

    /**
     * Propagates the satellite orbit over the configured duration and returns the sampled
     * position vectors.
     *
     * <p>Positions are sampled every {@code propagation_time_step} seconds starting from
     * the initial epoch up to {@code propagation_duration} seconds.
     *
     * @return ordered list of Cartesian position vectors (in metres, EME2000 frame),
     *         one entry per time step
     */
    List<Vector3D> propagateOrbit();
}