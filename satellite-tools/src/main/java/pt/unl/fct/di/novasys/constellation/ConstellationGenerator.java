package pt.unl.fct.di.novasys.constellation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.orbits.PositionAngleType;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.PVCoordinates;
import pt.unl.fct.di.novasys.constellation.state.SatelliteState;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Factory class for generating satellite constellation initial conditions as lists of
 * {@link SatelliteState} objects ready to be handed to an orbit propagator.
 *
 * <p>Three constellation geometries are supported:
 * <ul>
 *   <li><strong>Walker Delta</strong> — evenly distributed satellites across multiple
 *       orbital planes, covering the standard Walker T/P/F notation for global
 *       coverage at arbitrary altitude and inclination.</li>
 *   <li><strong>Clustered</strong> — groups of satellites placed near a small set of
 *       fixed geographic reference points (latitude/longitude combinations), useful for
 *       modelling regional constellations.</li>
 *   <li><strong>LEO</strong> — convenience wrapper that creates a Walker Delta
 *       constellation at the standard 53° LEO inclination.</li>
 * </ul>
 *
 * <p>All generated positions and velocities are expressed in the EME2000 inertial frame
 * (metres and m/s respectively) at the given initial epoch.  Orekit geophysical data
 * must be loaded before invoking any method in this class.
 *
 * @see SatelliteNetwork
 * @see SatelliteState
 */
public class ConstellationGenerator {
    private static final double FULL_ANGLE = 360.0;
    private static final int KM_TO_METERS = 1000;
    private static final double ECCENTRICITY = 0.0;
    private static final double ARGUMENT_OF_PERIGEE = 0.0;
    private static final double[] CLUSTER_CENTER_LATITUDES = {45.0, -30.0, 60.0, 0.0, -45.0};
    private static final double[] CLUSTER_CENTER_LONGITUDES = {0.0, 120.0, -60.0, 180.0, 60.0};
    private static final double VELOCITY_COORD_Z = 0.0;
    private static final double LEO_INCLINATION = 53.0;

    /**
     * Generates a Walker Delta constellation with the specified parameters.
     *
     * <p>Satellites are distributed as evenly as possible across {@code numPlanes} orbital
     * planes.  The right ascension of the ascending node (RAAN) of consecutive planes is
     * separated by {@code 360 / numPlanes} degrees.  The mean anomaly of each satellite
     * within a plane is uniformly spaced, with an inter-plane phase shift of
     * {@code 360 / totalSatellites} degrees.
     *
     * @param totalSatellites total number of satellites in the constellation; must be
     *                        positive
     * @param numPlanes       number of orbital planes; must satisfy
     *                        {@code 1 <= numPlanes <= totalSatellites}
     * @param altitude        orbital altitude above the WGS84 Earth equatorial radius
     *                        (kilometres)
     * @param inclination     orbital inclination (degrees)
     * @param initialDate     epoch at which the initial orbital elements are defined
     * @return ordered list of {@link SatelliteState} instances, one per satellite,
     *         with positions and velocities in EME2000 (metres / m/s)
     */
    public static List<SatelliteState> generateWalkerDeltaConstellation(
            int totalSatellites, int numPlanes, double altitude,
            double inclination, AbsoluteDate initialDate) {
        final List<SatelliteState> satellites = new ArrayList<>();
        final Frame inertialFrame = FramesFactory.getEME2000();
        final double mu = CelestialBodyFactory.getEarth().getGM();
        final int baseSatellitesPerPlane = totalSatellites / numPlanes;
        final int remainderSatellitesPerPlane = totalSatellites % numPlanes;
        final double phaseShift = FULL_ANGLE / totalSatellites;

        int satelliteIndex = 0;
        for (int plane = 0; plane < numPlanes; plane++) {
            final double raan = plane * (FULL_ANGLE / numPlanes);
            final int satellitesInThisPlane = baseSatellitesPerPlane + (plane < remainderSatellitesPerPlane ? 1 : 0);
            for (int sat = 0; sat < satellitesInThisPlane; sat++) {
                final double meanAnomaly = sat * (FULL_ANGLE / satellitesInThisPlane) + plane * phaseShift;
                final double semiMajorAxis = Constants.WGS84_EARTH_EQUATORIAL_RADIUS + altitude * KM_TO_METERS;
                final KeplerianOrbit orbit = new KeplerianOrbit(
                        semiMajorAxis, ECCENTRICITY, Math.toRadians(inclination),
                        Math.toRadians(ARGUMENT_OF_PERIGEE), Math.toRadians(raan),
                        Math.toRadians(meanAnomaly), PositionAngleType.MEAN,
                        inertialFrame, initialDate, mu);
                final PVCoordinates pv = orbit.getPVCoordinates();
                final String satelliteId = String.format(SatelliteState.SAT_ID_FMT, satelliteIndex);
                satellites.add(new SatelliteState(satelliteId, pv.getPosition(), pv.getVelocity()));
                satelliteIndex++;
            }
        }
        return satellites;
    }

    /**
     * Generates a geographically clustered constellation by placing groups of satellites
     * near predefined geographic reference points.
     *
     * <p>Up to five cluster centres are supported (defined by the private
     * {@code CLUSTER_CENTER_LATITUDES} and {@code CLUSTER_CENTER_LONGITUDES} constants).
     * Each satellite is offset from its cluster centre by a random perturbation of up to
     * ±10° in latitude and longitude, and ±{@code clusterSpread/2} km in altitude.
     * Velocities are approximated as the circular-orbit velocity at the perturbed radius,
     * directed purely in the equatorial plane.
     *
     * @param numClusters         number of geographic clusters; capped at 5 by the
     *                            available reference positions
     * @param satellitesPerCluster number of satellites to place near each cluster centre
     * @param baseAltitude        nominal orbital altitude for all satellites (kilometres)
     * @param clusterSpread       total altitude spread within a cluster (kilometres); each
     *                            satellite is offset by a random value in
     *                            {@code [-clusterSpread/2, +clusterSpread/2]}
     * @return list of {@link SatelliteState} instances covering all clusters; ordering
     *         is cluster-major (all satellites of cluster 0, then cluster 1, …)
     */
    public static List<SatelliteState> generateClusteredConstellation(
            int numClusters, int satellitesPerCluster, double baseAltitude, double clusterSpread) {
        final List<SatelliteState> satellites = new ArrayList<>();
        final double mu = CelestialBodyFactory.getEarth().getGM();

        for (int cluster = 0; cluster < numClusters && cluster < CLUSTER_CENTER_LATITUDES.length; cluster++) {
            final double centerLat = Math.toRadians(CLUSTER_CENTER_LATITUDES[cluster]);
            final double centerLon = Math.toRadians(CLUSTER_CENTER_LONGITUDES[cluster]);
            for (int sat = 0; sat < satellitesPerCluster; sat++) {
                final double latVariation = Math.toRadians((Math.random() - 0.5) * 20); // +/- 10 degrees
                final double lonVariation = Math.toRadians((Math.random() - 0.5) * 20); // +/- 10 degrees
                final double altVariation = (Math.random() - 0.5) * clusterSpread; // +/- clusterSpread/2 km

                final double lat = centerLat + latVariation;
                final double lon = centerLon + lonVariation;
                final double altitude = baseAltitude + altVariation;

                final double r = Constants.WGS84_EARTH_EQUATORIAL_RADIUS + altitude * KM_TO_METERS;
                final Vector3D position = new Vector3D(
                        r * Math.cos(lat) * Math.cos(lon),
                        r * Math.cos(lat) * Math.sin(lon),
                        r * Math.sin(lat));

                final double velocity = Math.sqrt(mu / r);
                final Vector3D velocityVector = new Vector3D(
                        -velocity * Math.sin(lon),
                        velocity * Math.cos(lon),
                        VELOCITY_COORD_Z);
                final String satelliteId = String.format(SatelliteState.SAT_ID_FMT, satellites.size());
                satellites.add(new SatelliteState(satelliteId, position, velocityVector));
            }
        }
        return satellites;
    }

    /**
     * Convenience method that creates a Walker Delta constellation optimised for
     * low-Earth-orbit coverage at 53° inclination.
     *
     * <p>The number of orbital planes is chosen as {@code ceil(sqrt(numSatellites))} to
     * balance per-plane population and ground coverage.
     *
     * @param numSatellites total number of satellites; must be positive
     * @param altitude      orbital altitude above the WGS84 equatorial radius (kilometres)
     * @param initialDate   epoch at which the initial orbital elements are defined
     * @return ordered list of {@link SatelliteState} instances in EME2000 frame
     */
    public static List<SatelliteState> generateLEOConstellation(int numSatellites, double altitude, AbsoluteDate initialDate) {
        final int numPlanes = (int) Math.ceil(Math.sqrt(numSatellites));
        return generateWalkerDeltaConstellation(numSatellites, numPlanes, altitude, LEO_INCLINATION, initialDate);
    }

    /**
     * Produces a satellite-specific {@link Properties} object by copying the base
     * configuration and overwriting the initial position and velocity properties with the
     * values from the given {@link SatelliteState}.
     *
     * <p>The position and velocity are written to the properties recognised by
     * {@link pt.unl.fct.di.novasys.utils.PropertiesLoader} ({@code rk_initial_position_*}
     * and {@code rk_initial_velocity_*}), making the resulting object directly usable by
     * {@link pt.unl.fct.di.novasys.orbit_propagation.RungeKuttaOrbitPropagation}.
     *
     * @param satelliteState the satellite whose position/velocity should be injected;
     *                       must not be {@code null}
     * @param props          base properties to copy and augment; must not be {@code null}
     * @return a new {@link Properties} instance containing all entries from {@code props}
     *         with the position and velocity properties overwritten
     */
    public static Properties createSatelliteProperties(SatelliteState satelliteState, Properties props) {
        final Properties satelliteProps = new Properties();
        satelliteProps.putAll(props);
        PropertiesLoader.overwritePosition(satelliteProps, satelliteState.getPosition().getX(), satelliteState.getPosition().getY(), satelliteState.getPosition().getZ());
        PropertiesLoader.overwriteVelocity(satelliteProps, satelliteState.getVelocity().getX(), satelliteState.getVelocity().getY(), satelliteState.getVelocity().getZ());
        return satelliteProps;
    }

    public static void main(String[] args) {
        new DirectoryDataLoader("./geophysical-data").loadData();
        final AbsoluteDate initialDate = new AbsoluteDate(2025, 1, 1,
                0, 0, 0.0, TimeScalesFactory.getUTC());
        final List<SatelliteState> walkerConstellation = generateWalkerDeltaConstellation(12, 3, 550.0, 53.0, initialDate);

        System.out.println("Walker Delta Constellation (" + walkerConstellation.size() + " satellites):");
        for (final SatelliteState sat : walkerConstellation) {
            System.out.printf("%s: Position(%.0f, %.0f, %.0f) km%n",
                    sat.getId(),
                    sat.getPosition().getX() / KM_TO_METERS,
                    sat.getPosition().getY() / KM_TO_METERS,
                    sat.getPosition().getZ() / KM_TO_METERS);
        }

        final List<SatelliteState> clusteredConstellation = generateClusteredConstellation(3, 4, 400.0, 50.0);

        System.out.println("\nClustered Constellation (" + clusteredConstellation.size() + " satellites):");
        for (final SatelliteState sat : clusteredConstellation) {
            System.out.printf("%s: Position(%.0f, %.0f, %.0f) km%n",
                    sat.getId(),
                    sat.getPosition().getX() / KM_TO_METERS,
                    sat.getPosition().getY() / KM_TO_METERS,
                    sat.getPosition().getZ() / KM_TO_METERS);
        }
    }
}