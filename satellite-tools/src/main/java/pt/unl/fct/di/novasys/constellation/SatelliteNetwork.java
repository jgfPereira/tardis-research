package pt.unl.fct.di.novasys.constellation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import pt.unl.fct.di.novasys.constellation.state.SatelliteState;
import pt.unl.fct.di.novasys.constellation.state.SatellitePropagationData;
import pt.unl.fct.di.novasys.orbit_propagation.RungeKuttaOrbitPropagation;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Entry point for constructing a fully initialised satellite network composed of
 * {@link SatellitePropagationData} instances, each pairing a {@link SatelliteState}
 * with a pre-configured {@link RungeKuttaOrbitPropagation} propagator.
 *
 * <p>The static factory method {@link #createSatelliteNetwork} selects the appropriate
 * {@link ConstellationType} geometry, generates the initial orbital conditions via
 * {@link ConstellationGenerator}, and wires up a propagator per satellite using the
 * configuration properties supplied by the caller.
 *
 * <p>The initial epoch is read from the standard Runge-Kutta date properties
 * ({@code rk_initial_year}, {@code rk_initial_month}, …; see
 * {@link RungeKuttaOrbitPropagation} for the full list).  Geophysical data must be
 * initialised separately before constructing the network.
 *
 * <p>This class is non-instantiable (utility class).
 */
public final class SatelliteNetwork {
    private static final int MIN_CLUSTERS = 2;
    private static final int SATELLITES_PER_CLUSTER_FACTOR = 6;
    private static final double CLUSTERED_CONSTELLATION_BASE_ALTITUDE = 400.0;
    private static final double CLUSTER_SPREAD = 100.0;
    private static final double WALKER_DELTA_CONSTELLATION_BASE_ALTITUDE = 600.0;
    private static final double WALKER_DELTA_CONSTELLATION_INCLINATION = 53.0;
    private static final int POLAR_ORBITS_CONSTELLATION_MIN_PLANES = 2;
    private static final int POLAR_ORBITS_CONSTELLATION_PLANES_FACTOR = 4;
    private static final double POLAR_ORBITS_CONSTELLATION_BASE_ALTITUDE = 800;
    private static final double POLAR_ORBITS_CONSTELLATION_INCLINATION = 98.0;
    private static final int GEOSTATIONARY_CONSTELLATION_NUM_PLANES = 1;
    private static final double GEOSTATIONARY_CONSTELLATION_ALTITUDE = 35786.0;
    private static final double GEOSTATIONARY_CONSTELLATION_INCLINATION = 0.0;
    private static final double LEO_CONSTELLATION_ALTITUDE = 550.0;
    private static final int KM_TO_METERS = 1000;

    private SatelliteNetwork() {
    }

    /**
     * Generates a satellite constellation and returns one {@link SatellitePropagationData}
     * per satellite, each ready to propagate its orbit.
     *
     * <p>The method performs the following steps:
     * <ol>
     *   <li>Parses the initial epoch from the standard Runge-Kutta date properties.</li>
     *   <li>Generates initial orbital states for the requested number of satellites and
     *       constellation type via {@link ConstellationGenerator}.</li>
     *   <li>For each satellite, creates a satellite-specific property set (overwriting the
     *       position and velocity) and constructs a
     *       {@link RungeKuttaOrbitPropagation} propagator.</li>
     *   <li>Bundles each state and propagator into a {@link SatellitePropagationData}.</li>
     * </ol>
     *
     * @param numSatellites      total number of satellites in the constellation; must be
     *                           positive
     * @param constellationType  orbital topology to use; see {@link ConstellationType}
     * @param props              configuration properties shared by all satellites;
     *                           individual position/velocity entries are overwritten per
     *                           satellite
     * @return ordered list of {@link SatellitePropagationData}, one per satellite
     */
    public static List<SatellitePropagationData> createSatelliteNetwork(int numSatellites, ConstellationType constellationType, Properties props) {
        final AbsoluteDate initialDate = getAbsoluteDate(props);
        final List<SatelliteState> satellites = generateConstellation(numSatellites, constellationType, initialDate);
        final List<SatellitePropagationData> satellitesPropagationData = new ArrayList<>();
        for (final SatelliteState satelliteState : satellites) {
            final Properties satelliteProps = ConstellationGenerator.createSatelliteProperties(satelliteState, props);
            final RungeKuttaOrbitPropagation propagator = new RungeKuttaOrbitPropagation(satelliteProps);
            satellitesPropagationData.add(new SatellitePropagationData(satelliteState, propagator));
        }
        return satellitesPropagationData;
    }

    private static AbsoluteDate getAbsoluteDate(Properties props) {
        return new AbsoluteDate(
                Integer.parseInt(props.getProperty(RungeKuttaOrbitPropagation.INITIAL_YEAR_PROP, RungeKuttaOrbitPropagation.INITIAL_YEAR_DEFAULT)),
                Integer.parseInt(props.getProperty(RungeKuttaOrbitPropagation.INITIAL_MONTH_PROP, RungeKuttaOrbitPropagation.INITIAL_MONTH_DEFAULT)),
                Integer.parseInt(props.getProperty(RungeKuttaOrbitPropagation.INITIAL_DAY_PROP, RungeKuttaOrbitPropagation.INITIAL_DAY_DEFAULT)),
                Integer.parseInt(props.getProperty(RungeKuttaOrbitPropagation.INITIAL_HOUR_PROP, RungeKuttaOrbitPropagation.INITIAL_HOUR_DEFAULT)),
                Integer.parseInt(props.getProperty(RungeKuttaOrbitPropagation.INITIAL_MINUTE_PROP, RungeKuttaOrbitPropagation.INITIAL_MINUTE_DEFAULT)),
                Double.parseDouble(props.getProperty(RungeKuttaOrbitPropagation.INITIAL_SECOND_PROP, RungeKuttaOrbitPropagation.INITIAL_SECOND_DEFAULT)),
                TimeScalesFactory.getUTC());
    }

    private static List<SatelliteState> generateConstellation(int numSatellites, ConstellationType type, AbsoluteDate initialDate) {
        switch (type) {
            case CLUSTERED:
                final int numClusters = Math.max(MIN_CLUSTERS, numSatellites / SATELLITES_PER_CLUSTER_FACTOR);
                final int satellitesPerCluster = numSatellites / numClusters;
                return ConstellationGenerator.generateClusteredConstellation(numClusters, satellitesPerCluster, CLUSTERED_CONSTELLATION_BASE_ALTITUDE, CLUSTER_SPREAD);
            case WALKER_DELTA:
                final int numPlanes = (int) Math.ceil(Math.sqrt(numSatellites));
                return ConstellationGenerator.generateWalkerDeltaConstellation(numSatellites, numPlanes, WALKER_DELTA_CONSTELLATION_BASE_ALTITUDE, WALKER_DELTA_CONSTELLATION_INCLINATION, initialDate);
            case POLAR_ORBITS:
                return ConstellationGenerator.generateWalkerDeltaConstellation(
                        numSatellites, Math.max(POLAR_ORBITS_CONSTELLATION_MIN_PLANES, numSatellites / POLAR_ORBITS_CONSTELLATION_PLANES_FACTOR), POLAR_ORBITS_CONSTELLATION_BASE_ALTITUDE, POLAR_ORBITS_CONSTELLATION_INCLINATION, initialDate);
            case GEOSTATIONARY:
                return ConstellationGenerator.generateWalkerDeltaConstellation(
                        numSatellites, GEOSTATIONARY_CONSTELLATION_NUM_PLANES, GEOSTATIONARY_CONSTELLATION_ALTITUDE, GEOSTATIONARY_CONSTELLATION_INCLINATION, initialDate);
            default:
                return ConstellationGenerator.generateLEOConstellation(numSatellites, LEO_CONSTELLATION_ALTITUDE, initialDate);
        }
    }

    public static void main(String[] args) {
        final Properties props = PropertiesLoader.load("./config.properties");
        RungeKuttaOrbitPropagation.initializeGeophysicalData(props);
        final List<SatellitePropagationData> satelliteNetwork = createSatelliteNetwork(18, ConstellationType.LEO_GLOBAL, props);

        System.out.println("Created satellite network with " + satelliteNetwork.size() + " satellites:");
        for (final SatellitePropagationData data : satelliteNetwork) {
            System.out.println("- " + data.getState().getId());
        }

        final List<List<Vector3D>> propagatedPositions = new ArrayList<>();
        System.out.println("\nPropagating orbits...");
        for (final SatellitePropagationData data : satelliteNetwork) {
            System.out.println("Propagating " + data.getState().getId() + "...");
            propagatedPositions.add(data.getPropagator().propagateOrbit());
        }

        System.out.println("\nFinal positions after propagation:");
        for (int i = 0; i < satelliteNetwork.size(); i++) {
            final SatelliteState state = satelliteNetwork.get(i).getState();
            final List<Vector3D> positions = propagatedPositions.get(i);
            final Vector3D finalPos = positions.get(positions.size() - 1);
            System.out.printf("%s: Final Position(%.0f, %.0f, %.0f) km%n",
                    state.getId(),
                    finalPos.getX() / KM_TO_METERS,
                    finalPos.getY() / KM_TO_METERS,
                    finalPos.getZ() / KM_TO_METERS);
        }
        System.out.println("All orbits propagated successfully!");
    }
}