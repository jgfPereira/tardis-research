package pt.unl.fct.di.novasys.links.manager.simulation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinkInfo;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.orbit_propagation.RungeKuttaOrbitPropagation;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Externally-driven orbit propagation simulation where time advances are triggered
 * explicitly rather than on a wall-clock schedule.
 *
 * <p>On {@link #start()}, the full orbit trajectory is pre-computed for each satellite
 * and stored in an {@link OrbitState} reference. The simulation does not advance
 * autonomously; instead, callers invoke {@link #advanceTimeStep()} or
 * {@link #advanceTimeslot(int, Map)} to push the simulation forward. This mode is
 * intended for controlled experiments where an external controller dictates the pace of
 * the simulation, e.g., a Nimbus-based orchestrator.
 *
 * <p>When the orbit data buffer is exhausted the propagator is re-run from the last
 * known position using a Runge-Kutta integrator to produce a seamless continuation.
 *
 * <h3>Key configuration properties</h3>
 * <ul>
 *   <li>{@code orbit_config_path} (default {@code ./config-orbit.properties}) – orbit
 *       propagation configuration forwarded to the Runge-Kutta propagator.</li>
 * </ul>
 */
public class ManualOrbitPropagationSimulation implements OrbitPropagationSimulation {
    private static final String ORBIT_CONFIG_PATH_PROP = "orbit_config_path";
    private static final String ORBIT_CONFIG_PATH_DEFAULT = "./config-orbit.properties";
    private static final int NUM_ORBITAL_ELEMENTS = 6;
    private static final int INITIAL_EPOCH = 0;
    private final ExecutorService executorService;
    private final String orbitConfigPath;
    private final SatelliteLinksManager satelliteLinksManager;
    private final Map<Host, AtomicReference<OrbitState>> orbitData;
    private final AtomicInteger epoch;

    /**
     * Constructs the manual simulation.
     *
     * @param props                  configuration properties; reads {@code orbit_config_path}.
     * @param satelliteLinksManager  the link manager whose position and timeslot state
     *                               will be updated by explicit {@link #advanceTimeStep()} calls.
     */
    public ManualOrbitPropagationSimulation(Properties props, SatelliteLinksManager satelliteLinksManager) {
        executorService = Executors.newVirtualThreadPerTaskExecutor();
        orbitConfigPath = props.getProperty(ORBIT_CONFIG_PATH_PROP, ORBIT_CONFIG_PATH_DEFAULT);
        this.satelliteLinksManager = satelliteLinksManager;
        orbitData = new ConcurrentHashMap<>();
        epoch = new AtomicInteger(INITIAL_EPOCH);
    }

    public static void main(String[] args) {
        new DirectoryDataLoader(SatelliteLinksManager.GEOPHYSICAL_DATA_PATH_DEFAULT).loadData();
        final Host myself = new Host(InetAddress.getLoopbackAddress(), 12345);
        final ManualOrbitPropagationSimulation simulation = new ManualOrbitPropagationSimulation(PropertiesLoader.load("./config.properties"),
                new SatelliteLinksManager("./hosts.json", SatelliteLinksManager.ORBIT_CONFIG_PATH_DEFAULT, myself, false, false));
        simulation.start();
        final ScheduledExecutorService epochAdvancer = Executors.newSingleThreadScheduledExecutor();
        epochAdvancer.scheduleAtFixedRate(simulation::advanceTimeStep, 5, 5, TimeUnit.SECONDS);
    }

    @Override
    public void start() {
        final Map<Host, SatelliteLinkInfo> satellites = satelliteLinksManager.getSatellites();
        for (final Map.Entry<Host, SatelliteLinkInfo> entry : satellites.entrySet()) {
            final Host host = entry.getKey();
            final SatelliteLinkInfo satelliteLinkInfo = entry.getValue();
            executorService.submit(() -> {
                try {
                    final Properties props = PropertiesLoader.load(orbitConfigPath);
                    RungeKuttaOrbitPropagation.initializeGeophysicalData(props);
                    final List<Vector3D> orbit = satelliteLinkInfo.getPropagationData().getPropagator().propagateOrbit();
                    orbitData.put(host, new AtomicReference<>(new OrbitState(orbit)));
                    System.out.println("Initial orbit data for host " + host);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    /**
     * Advances the simulation by one time step for all satellites.
     *
     * <p>For each satellite, the current orbit buffer index is incremented; if the
     * buffer is exhausted the orbit is re-propagated from the last position. The updated
     * position is pushed to {@link SatelliteLinksManager#updatePosition} and the timeslot
     * is incremented via {@link SatelliteLinksManager#newTimeslot}. All per-satellite
     * updates run concurrently on the virtual thread executor.
     */
    public void advanceTimeStep() {
        final int currentEpoch = epoch.getAndIncrement();
        orbitData.forEach((host, stateRef) -> executorService.submit(() -> {
            try {
                OrbitState state = stateRef.get();
                int index = state.getIndex().getAndIncrement();
                satelliteLinksManager.newTimeslot(host);
                if (index >= state.getOrbit().size()) {
                    final Vector3D lastOrbitData = state.getOrbit().get(state.getOrbit().size() - 1);
                    final List<Vector3D> newOrbit = repropagateOrbit(PropertiesLoader.load(orbitConfigPath), lastOrbitData);
                    final OrbitState newState = new OrbitState(newOrbit, OrbitState.INITIAL_INDEX);
                    if (stateRef.compareAndSet(state, newState)) {
                        state = newState;
                    } else {
                        state = stateRef.get();
                    }
                    index = state.getIndex().getAndIncrement();
                }
                final Vector3D currentOrbitData = state.getOrbit().get(index);
                satelliteLinksManager.updatePosition(host, currentOrbitData);
                System.out.printf("Updated position for host %s at time step %d%n", host, currentEpoch);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }));
    }

    private List<Vector3D> repropagateOrbit(Properties orbitProperties, Vector3D lastOrbitData) {
        final Properties props = PropertiesLoader.overwritePosition(orbitProperties,
                lastOrbitData.getX(), lastOrbitData.getY(), lastOrbitData.getZ());
        return new RungeKuttaOrbitPropagation(props).propagateOrbit();
    }

    /**
     * Advances the simulation to a specific timeslot and applies externally supplied
     * ephemerides to all listed satellites.
     *
     * <p>Past timeslots (strictly less than the current epoch) are silently ignored.
     * For each satellite entry in {@code ephemerides} that contains at least six elements,
     * the first three are treated as position (x, y, z) in km and the next three as
     * velocity (vx, vy, vz) in km/s. Both position and velocity are pushed to the
     * {@link SatelliteLinksManager}.
     *
     * @param timeslot    the target timeslot to jump to.
     * @param ephemerides map from {@link Host} to a list of six {@code Float} orbital
     *                    elements {@code [x, y, z, vx, vy, vz]}.
     */
    public void advanceTimeslot(int timeslot, Map<Host, List<Float>> ephemerides) {
        if (timeslot < epoch.get()) {
            System.out.println("Ignoring past timeslot " + timeslot);
            return;
        }
        epoch.set(timeslot);
        ephemerides.forEach((host, orbitalElements) -> {
            satelliteLinksManager.advanceTimeslot(host, timeslot);
            if (orbitalElements.size() < NUM_ORBITAL_ELEMENTS) {
                System.out.println("Invalid orbital elements for host " + host + " at timeslot " + timeslot);
                return;
            }
            final Vector3D position = new Vector3D(orbitalElements.get(0), orbitalElements.get(1), orbitalElements.get(2));
            final Vector3D velocity = new Vector3D(orbitalElements.get(3), orbitalElements.get(4), orbitalElements.get(5));
            satelliteLinksManager.updatePosition(host, position);
            satelliteLinksManager.updateVelocity(host, velocity);
            System.out.println("Updated position and velocity for host " + host + " at timeslot " + timeslot);
        });
    }

    @Override
    public void shutdown() {
        executorService.close();
    }
}