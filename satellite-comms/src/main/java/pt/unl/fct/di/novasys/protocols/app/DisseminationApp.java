package pt.unl.fct.di.novasys.protocols.app;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.babel.core.GenericProtocol;
import pt.unl.fct.di.novasys.babel.exceptions.HandlerRegistrationException;
import pt.unl.fct.di.novasys.clocks.NTPClock;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.protocols.app.serialization.SerializationUtils;
import pt.unl.fct.di.novasys.protocols.app.state.SatelliteState;
import pt.unl.fct.di.novasys.protocols.app.state.SwarmData;
import pt.unl.fct.di.novasys.protocols.app.timers.DisseminationTimer;
import pt.unl.fct.di.novasys.protocols.app.timers.ExitTimer;
import pt.unl.fct.di.novasys.protocols.app.timers.StartTimer;
import pt.unl.fct.di.novasys.protocols.app.timers.StopTimer;
import pt.unl.fct.di.novasys.protocols.dissemination.notifications.DeliverNotification;
import pt.unl.fct.di.novasys.protocols.dissemination.requests.DisseminationRequest;
import pt.unl.fct.di.novasys.protocols.membership.notifications.NewTimeslot;
import pt.unl.fct.di.novasys.protocols.membership.replies.AdvanceTimeslotReply;
import pt.unl.fct.di.novasys.protocols.membership.replies.GetMembershipReply;
import pt.unl.fct.di.novasys.protocols.metrics.MetricsCollector;

import java.io.IOException;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;
import java.util.UUID;

/**
 * Application-layer Babel protocol that drives periodic satellite-state dissemination
 * and collects end-to-end metrics for the swarm use-case.
 *
 * <p>This protocol acts as the top-level orchestrator of an experiment run. It reads the
 * current satellite's orbital state, serialises it to a byte array, and injects it into
 * the dissemination layer ({@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination})
 * at a configurable interval. Received states from remote satellites are deserialised,
 * stored in a per-timeslot {@link SwarmData} map, and compared to a locally-predicted
 * position to derive a propagation-error metric.
 *
 * <h3>Timers used</h3>
 * <ul>
 *   <li>{@link StartTimer} – one-shot timer that fires after the configured prepare
 *       delay (or at an absolute NTP-synchronised start time) to begin the experiment.</li>
 *   <li>{@link DisseminationTimer} – periodic timer that serialises the local
 *       {@link SatelliteState} and sends a {@link DisseminationRequest} to the
 *       dissemination protocol.</li>
 *   <li>{@link StopTimer} – one-shot timer that fires after the configured run time
 *       to stop dissemination and begin the cooldown period.</li>
 *   <li>{@link ExitTimer} – one-shot timer that fires after the cooldown, exports all
 *       accumulated metrics to CSV files, and terminates the process.</li>
 * </ul>
 *
 * <h3>Notifications consumed</h3>
 * <ul>
 *   <li>{@link DeliverNotification} – delivers a disseminated satellite-state payload
 *       from a remote node; triggers error and reception metric logging.</li>
 *   <li>{@link NewTimeslot} – advances the current timeslot in {@link SwarmData} so
 *       that received states are attributed to the correct orbital epoch.</li>
 * </ul>
 *
 * <h3>Replies handled</h3>
 * <ul>
 *   <li>{@link GetMembershipReply} – informational; logs the membership snapshot
 *       returned by the membership protocol.</li>
 *   <li>{@link AdvanceTimeslotReply} – informational; confirms that the membership
 *       protocol has successfully advanced the orbit timeslot.</li>
 * </ul>
 *
 * <h3>Key configuration properties</h3>
 * <ul>
 *   <li>{@code prepare_time} (default 5 s) – seconds to wait before starting the
 *       experiment when no absolute start time is configured.</li>
 *   <li>{@code run_time} (default 30 s) – experiment run duration in seconds.</li>
 *   <li>{@code cooldown_time} (default 300 s) – seconds to wait after stopping before
 *       exporting metrics, giving in-flight messages time to arrive.</li>
 *   <li>{@code dissemination_interval} (default 3000 ms) – period between successive
 *       state dissemination messages.</li>
 *   <li>{@code start_time} – ISO-8601 offset date-time string for NTP-synchronised
 *       experiment start; when present overrides {@code prepare_time}.</li>
 *   <li>{@code metrics_path} (default {@code /tmp/sat-metrics}) – directory where
 *       CSV metric files are written.</li>
 *   <li>{@code hosts_config_path} (default {@code ./hosts.json}) – hosts topology file
 *       passed to {@link SatelliteLinksManager} to resolve initial orbital position.</li>
 *   <li>{@code orbit_config_path} (default {@code ./config-orbit.properties}) – orbit
 *       propagation configuration file.</li>
 * </ul>
 */
public class DisseminationApp extends GenericProtocol {
    /** Babel protocol identifier for this application protocol. */
    public static final short PROTOCOL_ID = 300;
    /** Human-readable name used when registering with the Babel runtime. */
    public static final String PROTOCOL_NAME = "DisseminationApp";
    private static final Logger LOGGER = LogManager.getLogger(DisseminationApp.class.getName());
    private static final String PREPARE_TIME_PROP = "prepare_time";
    private static final String PREPARE_TIME_DEFAULT = "5";
    private static final String COOLDOWN_TIME_PROP = "cooldown_time";
    private static final String COOLDOWN_TIME_DEFAULT = "300";
    private static final String RUN_TIME_PROP = "run_time";
    private static final String RUN_TIME_DEFAULT = "30";
    private static final String DISSEMINATION_INTERVAL_PROP = "dissemination_interval";
    private static final String DISSEMINATION_INTERVAL_DEFAULT = "3000";
    private static final String METRICS_PATH_PROP = "metrics_path";
    private static final String METRICS_PATH_DEFAULT = "/tmp/sat-metrics";
    private static final String HOSTS_CONFIG_PATH_PROP = "hosts_config_path";
    private static final String HOSTS_CONFIG_PATH_DEFAULT = "./hosts.json";
    private static final String ORBIT_CONFIG_PATH_PROP = "orbit_config_path";
    private static final String ORBIT_CONFIG_PATH_DEFAULT = "./config-orbit.properties";
    private static final long SECOND_IN_MILLIS = 1000L;
    private static final String START_TIME_PROP = "start_time";
    private final Host myself;
    private final short disseminationProtoId;
    private final int prepareTime;
    private final int runTime;
    private final int cooldownTime;
    private final int disseminationInterval;
    private final SatelliteState satelliteState;
    private final SwarmData swarmData;
    private final MetricsCollector metricsCollector;
    private final Instant startTime;
    private long disseminationTimerId;

    /**
     * Constructs the application protocol and registers all handlers.
     *
     * <p>Reads the initial orbital position of {@code myself} from the hosts and orbit
     * configuration files, creates a {@link SatelliteState} model, a {@link SwarmData}
     * store, and a {@link MetricsCollector}. All timers, notification subscriptions, and
     * reply handlers are registered at construction time.
     *
     * @param properties          application-level configuration properties.
     * @param myself              the local host identifier of this satellite node.
     * @param disseminationProtoId Babel protocol ID to which {@link DisseminationRequest}
     *                            messages are sent via {@code sendRequest}.
     * @throws HandlerRegistrationException if a handler conflicts with an already
     *                                      registered one.
     */
    public DisseminationApp(Properties properties, Host myself, short disseminationProtoId) throws HandlerRegistrationException {
        super(PROTOCOL_NAME, PROTOCOL_ID);
        this.disseminationProtoId = disseminationProtoId;
        this.myself = myself;
        final String hostsConfigPath = properties.getProperty(HOSTS_CONFIG_PATH_PROP, HOSTS_CONFIG_PATH_DEFAULT);
        final String orbitConfigPath = properties.getProperty(ORBIT_CONFIG_PATH_PROP, ORBIT_CONFIG_PATH_DEFAULT);
        final Vector3D initialPosition = SatelliteLinksManager.getInitialPosition(hostsConfigPath, orbitConfigPath, myself);
        this.satelliteState = new SatelliteState(initialPosition, System.currentTimeMillis());
        this.swarmData = new SwarmData();
        this.metricsCollector = new MetricsCollector(myself.toString(), properties.getProperty(METRICS_PATH_PROP, METRICS_PATH_DEFAULT));

        this.prepareTime = Integer.parseInt(properties.getProperty(PREPARE_TIME_PROP, PREPARE_TIME_DEFAULT));
        this.cooldownTime = Integer.parseInt(properties.getProperty(COOLDOWN_TIME_PROP, COOLDOWN_TIME_DEFAULT));
        this.runTime = Integer.parseInt(properties.getProperty(RUN_TIME_PROP, RUN_TIME_DEFAULT));
        this.disseminationInterval = Integer.parseInt(properties.getProperty(DISSEMINATION_INTERVAL_PROP, DISSEMINATION_INTERVAL_DEFAULT));
        final String start = properties.getProperty(START_TIME_PROP, "").trim();
        this.startTime = start.isEmpty() ? null
                : ZonedDateTime.parse(start, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant();

        subscribeNotification(DeliverNotification.NOTIFICATION_ID, this::uponDeliver);
        subscribeNotification(NewTimeslot.NOTIFICATION_ID, this::uponNewTimeslot);

        registerReplyHandler(GetMembershipReply.REPLY_ID, this::uponGetMembership);
        registerReplyHandler(AdvanceTimeslotReply.REPLY_ID, this::uponAdvanceTimeslot);

        registerTimerHandler(DisseminationTimer.TIMER_ID, this::uponDisseminationTimer);
        registerTimerHandler(StartTimer.TIMER_ID, this::uponStartTimer);
        registerTimerHandler(StopTimer.TIMER_ID, this::uponStopTimer);
        registerTimerHandler(ExitTimer.TIMER_ID, this::uponExitTimer);
    }

    @Override
    public void init(Properties props) {
        LOGGER.info("Waiting...");
        long delayMillis;
        if (startTime != null) {
            final long now = NTPClock.getCurrentTimeMillis();
            delayMillis = startTime.toEpochMilli() - now;
            if (delayMillis < 0) {
                LOGGER.warn("Start time already passed. Starting immediately.");
                delayMillis = 0;
            } else {
                LOGGER.info("Waiting until start time: {} ({} ms from now)", startTime, delayMillis);
            }
        } else {
            delayMillis = prepareTime * SECOND_IN_MILLIS;
            LOGGER.info("Start time not provided, waiting for prepare time: {} ms", delayMillis);
        }
        setupTimer(new StartTimer(), delayMillis);
    }

    private void uponStartTimer(StartTimer startTimer, long timerId) {
        LOGGER.info("Starting...");
        disseminationTimerId = setupPeriodicTimer(new DisseminationTimer(), 0, disseminationInterval);
        setupTimer(new StopTimer(), runTime * SECOND_IN_MILLIS);
    }

    private void uponDisseminationTimer(DisseminationTimer disseminationTimer, long timerId) {
        try {
            final byte[] payload = SerializationUtils.serializeToByteArray(satelliteState);
            final DisseminationRequest request = new DisseminationRequest(UUID.randomUUID(), myself, payload);
            LOGGER.debug("Sending data: msgId={}", request.getMsgId());
            sendRequest(request, disseminationProtoId);
            final long currentTime = System.currentTimeMillis();
            metricsCollector.logSent(request.getMsgId(), myself.toString(), currentTime);
            satelliteState.update(currentTime);
        } catch (Exception e) {
            LOGGER.error("Error: {}", e.getMessage());
        }
    }

    private void uponDeliver(DeliverNotification notification, short sourceProto) {
        try {
            LOGGER.debug("Received data: msgId={} from {}", notification.getMsgId(), notification.getSender());
            final SatelliteState ss = SerializationUtils.deserializeFromByteArray(notification.getMsg(), SatelliteState.class);
            final long now = System.currentTimeMillis();
            metricsCollector.logReceived(notification.getMsgId(), notification.getSender().toString(), now, notification.getHopCount());
            swarmData.addData(notification.getSender(), ss);
            LOGGER.info("Data: \n{}", ss);

            final SatelliteState predictedActualState = new SatelliteState(ss.getInitialPosition(), ss.getInitialTimestamp());
            predictedActualState.update(now);
            final double error = ss.getPosition().distance(predictedActualState.getPosition());
            final long propagationDelay = now - ss.getTimestamp();
            metricsCollector.logError(notification.getSender().toString(), now, error, propagationDelay);
        } catch (Exception e) {
            LOGGER.error("Error: {}", e.getMessage());
        }
    }

    private void uponNewTimeslot(NewTimeslot notification, short sourceProto) {
        LOGGER.info("New timeslot received: {}", notification.getTimeslot());
        swarmData.setCurrentTimeslot(notification.getTimeslot());
    }

    // -------------------------- PTB-FLA BABEL ADAPTER HANDLERS --------------------------
    private void uponGetMembership(GetMembershipReply reply, short sourceProto) {
        LOGGER.info("Membership received: {}", reply.getMembership());
    }

    private void uponAdvanceTimeslot(AdvanceTimeslotReply reply, short sourceProto) {
        LOGGER.info("Timeslot was advanced successfully");
    }
    // ------------------------------------------------------------------------------------

    private void uponStopTimer(StopTimer stopTimer, long timerId) {
        LOGGER.info("Stopping...");
        this.cancelTimer(disseminationTimerId);
        setupTimer(new ExitTimer(), cooldownTime * SECOND_IN_MILLIS);
    }

    private void uponExitTimer(ExitTimer exitTimer, long timerId) {
        LOGGER.info("Exiting...");
        LOGGER.info("Swarm data: {}", swarmData.getDataForCurrentTimeslot());
        try {
            metricsCollector.exportMessageMetricsToFile();
            metricsCollector.exportStateMetricsToFile(swarmData);
            metricsCollector.exportErrorMetricsToFile();
            LOGGER.info("Metrics exported to {}", metricsCollector.getMetricsPath());
        } catch (IOException e) {
            LOGGER.error("Failed to export metrics: {}", e.getMessage());
        }
        System.exit(0);
    }
}