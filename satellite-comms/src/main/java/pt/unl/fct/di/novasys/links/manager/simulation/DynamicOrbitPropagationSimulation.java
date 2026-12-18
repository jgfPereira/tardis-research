package pt.unl.fct.di.novasys.links.manager.simulation;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.impl.StdSchedulerFactory;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinkInfo;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.scheduler.UpdateRestrictionsScheduler;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Real-time orbit propagation simulation that drives satellite position updates on a
 * wall-clock schedule using the Quartz job scheduler.
 *
 * <p>On {@link #start()}, one {@link UpdateRestrictionsJob} is scheduled per satellite.
 * Each job fires at the simulation start date and then repeats every
 * {@code simulation_time_step} seconds. On each execution the job propagates the
 * satellite's orbit by one step, notifies the {@link SatelliteLinksManager} of the new
 * position, and increments the timeslot counter for that host.
 *
 * <p>When the pre-computed orbit data is exhausted the propagator is re-invoked from the
 * last known position to extend the trajectory, producing a continuous simulation.
 *
 * <h3>Key configuration properties</h3>
 * <ul>
 *   <li>{@code orbit_config_path} (default {@code ./config-orbit.properties}) – orbit
 *       propagation configuration.</li>
 *   <li>{@code simulation_start_date} (default {@code 2025-03-26T22:58:00Z}) – ISO-8601
 *       UTC instant at which the first scheduled step fires.</li>
 *   <li>{@code simulation_time_step} (default 10 s) – interval between successive
 *       propagation steps in seconds.</li>
 * </ul>
 */
public class DynamicOrbitPropagationSimulation implements OrbitPropagationSimulation {
    private static final Logger LOGGER = LogManager.getLogger(DynamicOrbitPropagationSimulation.class);
    private static final String ORBIT_CONFIG_PATH_PROP = "orbit_config_path";
    private static final String ORBIT_CONFIG_PATH_DEFAULT = "./config-orbit.properties";
    private static final String SIMULATION_START_DATE_PROP = "simulation_start_date";
    private static final String SIMULATION_START_DATE_DEFAULT = "2025-03-26T22:58:00Z";
    private static final String SIMULATION_TIME_STEP_PROP = "simulation_time_step";
    private static final String SIMULATION_TIME_STEP_DEFAULT = "10";
    private final ExecutorService executorService;
    private final String orbitConfigPath;
    private final String simulationStartDate;
    private final int simulationTimeStep;
    private final SatelliteLinksManager satelliteLinksManager;
    private final Scheduler scheduler;

    /**
     * Constructs the dynamic simulation and starts the Quartz scheduler.
     *
     * @param props                  channel/application configuration; reads
     *                               {@code orbit_config_path}, {@code simulation_start_date},
     *                               and {@code simulation_time_step}.
     * @param satelliteLinksManager  the link manager whose position and timeslot state
     *                               will be driven by the scheduled jobs.
     * @throws RuntimeException if the Quartz scheduler cannot be initialised.
     */
    public DynamicOrbitPropagationSimulation(Properties props, SatelliteLinksManager satelliteLinksManager) {
        try {
            this.scheduler = StdSchedulerFactory.getDefaultScheduler();
            scheduler.start();
        } catch (SchedulerException e) {
            throw new RuntimeException("Failed to initialize Quartz Scheduler", e);
        }
        executorService = Executors.newVirtualThreadPerTaskExecutor();

        orbitConfigPath = props.getProperty(ORBIT_CONFIG_PATH_PROP, ORBIT_CONFIG_PATH_DEFAULT);
        simulationStartDate = props.getProperty(SIMULATION_START_DATE_PROP, SIMULATION_START_DATE_DEFAULT);
        simulationTimeStep = Integer
                .parseInt(props.getProperty(SIMULATION_TIME_STEP_PROP, SIMULATION_TIME_STEP_DEFAULT));
        this.satelliteLinksManager = satelliteLinksManager;
    }

    public static void main(String[] args) {
        final Host myself = new Host(InetAddress.getLoopbackAddress(), 12345);
        new DynamicOrbitPropagationSimulation(PropertiesLoader.load("./config.properties"),
                new SatelliteLinksManager("./config-links.json", SatelliteLinksManager.ORBIT_CONFIG_PATH_DEFAULT, myself, false, false))
                .start();
    }

    @Override
    public void start() {
        final Map<Host, SatelliteLinkInfo> satellites = satelliteLinksManager.getSatellites();
        for (final Map.Entry<Host, SatelliteLinkInfo> entry : satellites.entrySet()) {
            final Host host = entry.getKey();
            final SatelliteLinkInfo satelliteLinkInfo = entry.getValue();
            executorService.submit(() -> {
                try {
                    final List<Vector3D> orbitData = satelliteLinkInfo.getPropagationData().getPropagator().propagateOrbit();
                    final UpdateRestrictionsScheduler updateRestrictionsScheduler = new UpdateRestrictionsScheduler(
                            scheduler, simulationStartDate, simulationTimeStep, orbitData, satelliteLinksManager, host,
                            PropertiesLoader.load(orbitConfigPath));
                    updateRestrictionsScheduler.schedule();
                    LOGGER.debug("Scheduled update restrictions job for host {}", host);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    @Override
    public void shutdown() {
        executorService.close();
    }
}