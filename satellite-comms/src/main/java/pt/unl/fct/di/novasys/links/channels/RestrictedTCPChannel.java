package pt.unl.fct.di.novasys.links.channels;

import io.netty.channel.EventLoopGroup;
import io.netty.util.concurrent.Promise;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.channel.ChannelListener;
import pt.unl.fct.di.novasys.channel.base.SingleThreadedBiChannel;
import pt.unl.fct.di.novasys.channel.tcp.ConnectionState;
import pt.unl.fct.di.novasys.channel.tcp.ConnectionState.State;
import pt.unl.fct.di.novasys.channel.tcp.events.*;
import pt.unl.fct.di.novasys.links.channels.events.NewTimeslotEvent;
import pt.unl.fct.di.novasys.links.channels.events.PossibleLinkChange;
import pt.unl.fct.di.novasys.links.manager.PossibleLinks;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;
import pt.unl.fct.di.novasys.links.manager.listeners.NewTimeslotListener;
import pt.unl.fct.di.novasys.links.manager.listeners.PositionUpdateListener;
import pt.unl.fct.di.novasys.links.manager.simulation.ManualOrbitPropagationSimulation;
import pt.unl.fct.di.novasys.links.manager.simulation.OrbitPropagationSimulation;
import pt.unl.fct.di.novasys.links.manager.simulation.SimulationMode;
import pt.unl.fct.di.novasys.network.AttributeValidator;
import pt.unl.fct.di.novasys.network.Connection;
import pt.unl.fct.di.novasys.network.ISerializer;
import pt.unl.fct.di.novasys.network.NetworkManager;
import pt.unl.fct.di.novasys.network.data.Attributes;
import pt.unl.fct.di.novasys.network.data.Host;

import java.io.IOException;
import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Orbit-aware TCP channel for inter-satellite communication in the Babel framework.
 *
 * <p>Extends the standard Babel {@code SingleThreadedBiChannel} with two satellite-specific
 * constraints:
 * <ol>
 *   <li><strong>Visibility gating</strong> – outbound connections and inbound acceptances
 *       are only permitted when the two satellites are mutually visible according to
 *       {@link SatelliteLinksManager#canCommunicate}. This enforces the physical-layer
 *       link restrictions derived from orbital mechanics.</li>
 *   <li><strong>Orbital simulation integration</strong> – the channel implements
 *       {@link PositionUpdateListener} and {@link NewTimeslotListener} so that the orbit
 *       simulation can drive position updates and timeslot advances directly into the
 *       channel event loop. On every position update a {@link PossibleLinkChange} channel
 *       event is delivered to the registered protocol; on every new timeslot a
 *       {@link NewTimeslotEvent} is delivered.</li>
 * </ol>
 *
 * <p>A single shared instance per JVM is managed by {@link RestrictedTCPChannelRegistry}.
 * The channel is registered with Babel via {@link RestrictedTCPChannelInitializer}.
 *
 * <h3>Channel events delivered to protocols</h3>
 * <ul>
 *   <li>{@code OutConnectionUp} / {@code OutConnectionDown} / {@code OutConnectionFailed}</li>
 *   <li>{@code InConnectionUp} / {@code InConnectionDown}</li>
 *   <li>{@link PossibleLinkChange} – position-triggered link forecast update.</li>
 *   <li>{@link NewTimeslotEvent} – timeslot counter advance from the orbit simulation.</li>
 *   <li>{@code ChannelMetrics} – optional periodic throughput metrics.</li>
 * </ul>
 *
 * <h3>Key configuration properties</h3>
 * <ul>
 *   <li>{@code address} / {@code port} – local bind address (required).</li>
 *   <li>{@code heartbeat_interval} (default 1000 ms) / {@code heartbeat_tolerance}
 *       (default 3000 ms) – TCP keep-alive parameters.</li>
 *   <li>{@code connect_timeout} (default 1000 ms) – outbound connection timeout.</li>
 *   <li>{@code metrics_interval} (default -1, disabled) – {@code ChannelMetrics}
 *       delivery period in milliseconds.</li>
 *   <li>{@code trigger_sent} (default false) – whether to fire {@code messageSent}
 *       callbacks after successful writes.</li>
 *   <li>{@code hosts_config_path} (default {@code ./hosts.json}) – topology file.</li>
 *   <li>{@code orbit_config_path} (default {@code ./config-orbit.properties}) – orbit
 *       propagation parameters.</li>
 *   <li>{@code simulation_mode} (default {@code dynamic}) – selects
 *       {@link DynamicOrbitPropagationSimulation} or
 *       {@link ManualOrbitPropagationSimulation}.</li>
 *   <li>{@code synthetic_visibility} (default false) – use a pre-computed random
 *       visibility matrix instead of real orbital mechanics.</li>
 *   <li>{@code total_visibility} (default false) – when true every pair of satellites
 *       is treated as always visible (useful for debugging).</li>
 * </ul>
 *
 * @param <T> the message type carried over the channel; in practice {@code BabelMessage}.
 */
public class RestrictedTCPChannel<T> extends SingleThreadedBiChannel<T, T> implements AttributeValidator, PositionUpdateListener, NewTimeslotListener {
    /** Channel type name registered with the Babel channel factory. */
    public static final String NAME = "RestrictedTCPChannel";
    /** Property key for the local bind address. */
    public static final String ADDRESS_KEY = "address";
    /** Property key for the local bind port. */
    public static final String PORT_KEY = "port";
    /** Property key for an externally provided Netty {@code EventLoopGroup}. */
    public static final String WORKER_GROUP_KEY = "worker_group";
    /** Property key controlling whether successful message sends fire a callback. */
    public static final String TRIGGER_SENT_KEY = "trigger_sent";
    /** Property key for the {@code ChannelMetrics} delivery interval in milliseconds. */
    public static final String METRICS_INTERVAL_KEY = "metrics_interval";
    /** Property key for the TCP heartbeat send interval in milliseconds. */
    public static final String HEARTBEAT_INTERVAL_KEY = "heartbeat_interval";
    /** Property key for the maximum acceptable heartbeat gap in milliseconds. */
    public static final String HEARTBEAT_TOLERANCE_KEY = "heartbeat_tolerance";
    /** Property key for the outbound TCP connection timeout in milliseconds. */
    public static final String CONNECT_TIMEOUT_KEY = "connect_timeout";
    /** Connection attribute key under which the listen address is exchanged during handshake. */
    public static final String LISTEN_ADDRESS_ATTRIBUTE = "listen_address";
    /** Default TCP listen port. */
    public static final String DEFAULT_PORT = "9876";
    /** Default heartbeat send interval (1 second). */
    public static final String DEFAULT_HB_INTERVAL = "1000";
    /** Default maximum heartbeat gap before declaring the connection dead (3 seconds). */
    public static final String DEFAULT_HB_TOLERANCE = "3000";
    /** Default outbound connection timeout (1 second). */
    public static final String DEFAULT_CONNECT_TIMEOUT = "1000";
    /** Default metrics interval value; negative means metrics are disabled. */
    public static final String DEFAULT_METRICS_INTERVAL = "-1";
    /** Default value for {@code trigger_sent}: sent callbacks are disabled. */
    public static final String DEFAULT_TRIGGER_SENT = "false";
    /** Connection direction constant indicating an outbound connection. */
    public static final int CONNECTION_OUT = 0;
    /** Connection direction constant indicating an inbound connection. */
    public static final int CONNECTION_IN = 1;
    /** Property key for the hosts topology configuration file path. */
    public static final String HOSTS_CONFIG_PATH_PROP = "hosts_config_path";
    /** Default hosts topology configuration file path. */
    public static final String HOSTS_CONFIG_PATH_DEFAULT = "./hosts.json";
    /** Property key for the orbit propagation configuration file path. */
    public static final String ORBIT_CONFIG_PATH_PROP = "orbit_config_path";
    /** Default orbit propagation configuration file path. */
    public static final String ORBIT_CONFIG_PATH_DEFAULT = "./config-orbit.properties";
    /** Property key selecting the orbit simulation mode ({@code dynamic} or {@code manual}). */
    public static final String SIMULATION_MODE_PROP = "simulation_mode";
    /** Default simulation mode: real-time dynamic orbit propagation. */
    public static final String SIMULATION_MODE_DEFAULT = "dynamic";
    /** Property key for the geophysical data directory used by the orbit propagator. */
    public static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    /** Default geophysical data directory. */
    public static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    /** Property key enabling the synthetic (random) inter-satellite visibility matrix. */
    public static final String SYNTHETIC_VISIBILITY_PROP = "synthetic_visibility";
    /** Default synthetic visibility setting: use real orbital mechanics. */
    public static final String SYNTHETIC_VISIBILITY_DEFAULT = "false";
    /** Property key enabling total (omniscient) visibility between all satellites. */
    public static final String TOTAL_VISIBILITY_PROP = "total_visibility";
    /** Default total visibility setting: visibility is constrained by orbital geometry. */
    public static final String TOTAL_VISIBILITY_DEFAULT = "false";
    private static final Logger LOGGER = LogManager.getLogger(RestrictedTCPChannel.class);
    private static final short TCP_MAGIC_NUMBER = 17669;
    private static final String CONNECTION_OUT_KEY = "OUT";
    private static final String CONNECTION_IN_KEY = "IN";
    private final NetworkManager<T> network;
    private final ChannelListener<T> listener;
    private final Attributes attributes;
    private final Map<Host, LinkedList<Connection<T>>> inConnections;
    private final Map<Host, ConnectionState<T>> outConnections;
    private final boolean triggerSent;
    private final boolean metrics;
    private final SatelliteLinksManager satelliteLinksManager;
    private final Host listenAddress;
    private final OrbitPropagationSimulation simulation;
    private List<Pair<Host, Connection<T>>> oldIn;
    private List<Pair<Host, ConnectionState<T>>> oldOUt;

    /**
     * Creates and starts the orbit-aware TCP channel.
     *
     * <p>Binds the server socket, initialises the {@link SatelliteLinksManager}, starts
     * the selected orbit propagation simulation, and optionally schedules a periodic
     * {@code ChannelMetrics} event.
     *
     * @param serializer   the Babel message serialiser/deserialiser.
     * @param listener     the {@code ChannelListener} that will receive events and messages
     *                     (usually the Babel core).
     * @param properties   channel configuration; {@code address} is mandatory, all other
     *                     keys fall back to their {@code DEFAULT_*} constants.
     * @throws IOException              if the server socket cannot be bound.
     * @throws IllegalArgumentException if the {@code address} property is absent.
     */
    public RestrictedTCPChannel(ISerializer<T> serializer, ChannelListener<T> listener, Properties properties) throws IOException {
        super(NAME);
        this.listener = listener;
        if (properties.containsKey(ADDRESS_KEY)) {
            final InetAddress addr = InetAddress.getByName(properties.getProperty(ADDRESS_KEY));
            final int port = Integer.parseInt(properties.getProperty(PORT_KEY, DEFAULT_PORT));
            final int hbInterval = Integer.parseInt(properties.getProperty(HEARTBEAT_INTERVAL_KEY, DEFAULT_HB_INTERVAL));
            final int hbTolerance = Integer.parseInt(properties.getProperty(HEARTBEAT_TOLERANCE_KEY, DEFAULT_HB_TOLERANCE));
            final int connTimeout = Integer.parseInt(properties.getProperty(CONNECT_TIMEOUT_KEY, DEFAULT_CONNECT_TIMEOUT));
            final int metricsInterval = Integer.parseInt(properties.getProperty(METRICS_INTERVAL_KEY, DEFAULT_METRICS_INTERVAL));
            this.triggerSent = Boolean.parseBoolean(properties.getProperty(TRIGGER_SENT_KEY, DEFAULT_TRIGGER_SENT));

            listenAddress = new Host(addr, port);
            final String hostsConfigPath = properties.getProperty(HOSTS_CONFIG_PATH_PROP, HOSTS_CONFIG_PATH_DEFAULT);
            final String orbitConfigPath = properties.getProperty(ORBIT_CONFIG_PATH_PROP, ORBIT_CONFIG_PATH_DEFAULT);
            final boolean syntheticVisibility = Boolean.parseBoolean(properties.getProperty(SYNTHETIC_VISIBILITY_PROP, SYNTHETIC_VISIBILITY_DEFAULT));
            final boolean totalVisibility = Boolean.parseBoolean(properties.getProperty(TOTAL_VISIBILITY_PROP, TOTAL_VISIBILITY_DEFAULT));
            this.satelliteLinksManager = new SatelliteLinksManager(hostsConfigPath, orbitConfigPath, listenAddress, syntheticVisibility, totalVisibility);
            this.satelliteLinksManager.registerPositionUpdateListener(this);
            this.satelliteLinksManager.registerNewTimeslotListener(this);

            this.metrics = metricsInterval > 0;
            final EventLoopGroup eventExecutors = properties.containsKey(WORKER_GROUP_KEY) ?
                    (EventLoopGroup) properties.get(WORKER_GROUP_KEY) : NetworkManager.createNewWorkerGroup();
            this.network = new NetworkManager<>(serializer, this, hbInterval, hbTolerance, connTimeout, eventExecutors);
            this.network.createServerSocket(this, listenAddress, this, eventExecutors);

            this.attributes = new Attributes();
            this.attributes.putShort(CHANNEL_MAGIC_ATTRIBUTE, TCP_MAGIC_NUMBER);
            this.attributes.putHost(LISTEN_ADDRESS_ATTRIBUTE, listenAddress);

            this.inConnections = new HashMap<>();
            this.outConnections = new HashMap<>();

            if (this.metrics) {
                this.oldIn = new LinkedList<>();
                this.oldOUt = new LinkedList<>();
                this.loop.scheduleAtFixedRate(this::triggerMetricsEvent, metricsInterval, metricsInterval, TimeUnit.MILLISECONDS);
            }

            final SimulationMode simulationMode = SimulationMode.fromString(properties.getProperty(SIMULATION_MODE_PROP, SIMULATION_MODE_DEFAULT));
            simulation = simulationMode.getSimulation(properties, satelliteLinksManager);
            simulation.start();
        } else {
            throw new IllegalArgumentException("RestrictedTCPChannel requires binding address");
        }
    }

    void triggerMetricsEvent() {
        this.listener.deliverEvent(new ChannelMetrics(this.oldIn, this.oldOUt, this.inConnections, this.outConnections));
    }

    protected void onOpenConnection(Host peer, int connection) {
        final ConnectionState<T> conState = this.outConnections.get(peer);
        if (conState == null) {
            if (satelliteLinksManager.canCommunicate(listenAddress, peer)) {
                LOGGER.debug("[R_TCP_CHANNEL] (onOpenConnection) creating connection to: " + peer);
                this.outConnections.put(peer, new ConnectionState<>(this.network.createConnection(peer, this.attributes, this)));
            } else {
                LOGGER.debug("[R_TCP_CHANNEL] (onOpenConnection) connection from " + listenAddress + " to " + peer + " not allowed/visible");
            }
        } else if (conState.getState() == State.DISCONNECTING) {
            LOGGER.debug("[R_TCP_CHANNEL] (onOpenConnection) reopening after close to: " + peer);
            conState.setState(State.DISCONNECTING_RECONNECT);
        } else {
            LOGGER.debug("[R_TCP_CHANNEL] (onOpenConnection) ignored: " + peer);
        }
    }

    protected void onSendMessage(T msg, Host peer, int connection) {
        LOGGER.debug("[R_TCP_CHANNEL] (onSendMessage) SendMessage " + msg + " " + peer + " " + (connection == CONNECTION_IN ? CONNECTION_IN_KEY : CONNECTION_OUT_KEY));
        if (connection <= 0) {
            final ConnectionState<T> conState = this.outConnections.get(peer);
            if (conState != null) {
                if (conState.getState() != State.CONNECTING && conState.getState() != State.DISCONNECTING_RECONNECT) {
                    if (conState.getState() == State.CONNECTED) {
                        this.sendWithListener(msg, peer, conState.getConnection());
                        LOGGER.debug("[R_TCP_CHANNEL] (onSendMessage) Message sent to " + peer);
                    } else if (conState.getState() == State.DISCONNECTING) {
                        conState.getQueue().add(msg);
                        conState.setState(State.DISCONNECTING_RECONNECT);
                        LOGGER.debug("[R_TCP_CHANNEL] (onSendMessage) Connection is in state disconnecting --> Message queued to " + conState.getQueue());
                    }
                } else {
                    conState.getQueue().add(msg);
                    LOGGER.debug("[R_TCP_CHANNEL] (onSendMessage) Connection is in state connecting or disconnecting_reconnect --> Message queued to " + conState.getQueue());
                }
            } else {
                this.listener.messageFailed(msg, peer, new IllegalArgumentException("No outgoing connection"));
                LOGGER.error("[R_TCP_CHANNEL] (onSendMessage) No outgoing connection for " + peer);
            }
        } else if (connection == 1) {
            final LinkedList<Connection<T>> inConnList = this.inConnections.get(peer);
            if (inConnList != null) {
                this.sendWithListener(msg, peer, inConnList.getLast());
                LOGGER.debug("[R_TCP_CHANNEL] (onSendMessage) Message sent to " + peer);
            } else {
                this.listener.messageFailed(msg, peer, new IllegalArgumentException("No incoming connection"));
                LOGGER.error("[R_TCP_CHANNEL] (onSendMessage) No incoming connection for " + peer);
            }
        } else {
            this.listener.messageFailed(msg, peer, new IllegalArgumentException("Invalid connection: " + connection));
            LOGGER.error("[R_TCP_CHANNEL] (onSendMessage) Invalid connection (message failed) " + connection);
        }
    }

    private void sendWithListener(T msg, Host peer, Connection<T> established) {
        final Promise<Void> promise = this.loop.newPromise();
        promise.addListener(future -> {
            if (future.isSuccess() && this.triggerSent) {
                this.listener.messageSent(msg, peer);
            } else if (!future.isSuccess()) {
                this.listener.messageFailed(msg, peer, future.cause());
            }
        });
        established.sendMessage(msg, promise);
    }

    protected void onOutboundConnectionUp(Connection<T> conn) {
        LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionUp) OutboundConnectionUp " + conn.getPeer());
        final ConnectionState<T> conState = this.outConnections.get(conn.getPeer());
        if (conState == null) {
            LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionUp) no conState");
            throw new AssertionError("ConnectionUp with no conState: " + conn);
        } else if (conState.getState() == State.CONNECTED) {
            LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionUp) already connected");
            throw new AssertionError("ConnectionUp in CONNECTED state: " + conn);
        } else {
            if (conState.getState() == State.CONNECTING && satelliteLinksManager.canCommunicate(listenAddress, conn.getPeer())) {
                LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionUp) ConnectionUp " + conn.getPeer());
                conState.setState(State.CONNECTED);
                conState.getQueue().forEach(m -> this.sendWithListener(m, conn.getPeer(), conn));
                conState.getQueue().clear();
                this.listener.deliverEvent(new OutConnectionUp(conn.getPeer()));
            }
        }
    }

    protected void onCloseConnection(Host peer, int connection) {
        LOGGER.debug("[R_TCP_CHANNEL] (onCloseConnection) CloseConnection " + peer);
        final ConnectionState<T> conState = this.outConnections.get(peer);
        if (conState != null && (conState.getState() == State.CONNECTED || conState.getState() == State.CONNECTING
                                 || conState.getState() == State.DISCONNECTING_RECONNECT)) {
            conState.setState(State.DISCONNECTING);
            conState.getQueue().clear();
            conState.getConnection().disconnect();
            LOGGER.debug("[R_TCP_CHANNEL] (onCloseConnection) Connection closed " + peer);
        }
    }

    protected void onOutboundConnectionDown(Connection<T> conn, Throwable cause) {
        LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionDown) OutboundConnectionDown " + conn.getPeer() + (cause != null ? " " + cause : ""));
        final ConnectionState<T> conState = this.outConnections.remove(conn.getPeer());
        if (conState == null) {
            LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionDown) no conState");
            throw new AssertionError("ConnectionDown with no conState: " + conn);
        } else if (conState.getState() == State.CONNECTING) {
            LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionDown) already connected");
            throw new AssertionError("ConnectionDown in CONNECTING state: " + conn);
        } else {
            if (conState.getState() == State.CONNECTED) {
                LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionDown) connection down");
                this.listener.deliverEvent(new OutConnectionDown(conn.getPeer(), cause));
            } else if (conState.getState() == State.DISCONNECTING_RECONNECT) {
                if (satelliteLinksManager.canCommunicate(listenAddress, conn.getPeer())) {
                    LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionDown) connectionDown ---> reconnecting");
                    this.outConnections.put(conn.getPeer(), new ConnectionState<>(this.network.createConnection(conn.getPeer(), this.attributes, this), conState.getQueue()));
                } else {
                    LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionDown) connectionDown ---> not reconnecting because not allowed/visible");
                }
            }
            if (this.metrics) {
                this.oldOUt.add(Pair.of(conn.getPeer(), conState));
            }
        }
    }

    protected void onOutboundConnectionFailed(Connection<T> conn, Throwable cause) {
        LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionFailed) OutboundConnectionFailed " + conn.getPeer() + (cause != null ? " " + cause : ""));
        final ConnectionState<T> conState = this.outConnections.remove(conn.getPeer());
        if (conState == null) {
            LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionFailed) no conState");
            throw new AssertionError("ConnectionFailed with no conState: " + conn);
        } else {
            if (conState.getState() == State.CONNECTING) {
                LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionFailed) connection failed");
                this.listener.deliverEvent(new OutConnectionFailed<>(conn.getPeer(), conState.getQueue(), cause));
            } else if (conState.getState() == State.DISCONNECTING_RECONNECT) {
                if (satelliteLinksManager.canCommunicate(listenAddress, conn.getPeer())) {
                    LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionFailed) reconnecting");
                    this.outConnections.put(conn.getPeer(), new ConnectionState<>(this.network.createConnection(conn.getPeer(), this.attributes, this), conState.getQueue()));
                } else {
                    LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionFailed) not reconnecting because not allowed/visible");
                }
            } else if (conState.getState() == State.CONNECTED) {
                LOGGER.debug("[R_TCP_CHANNEL] (onOutboundConnectionFailed) already connected");
                throw new AssertionError("ConnectionFailed in state: " + conState.getState() + " - " + conn);
            }
            if (this.metrics) {
                this.oldOUt.add(Pair.of(conn.getPeer(), conState));
            }
        }
    }

    protected void onInboundConnectionUp(Connection<T> con) {
        Host clientSocket;
        try {
            clientSocket = con.getPeerAttributes().getHost(LISTEN_ADDRESS_ATTRIBUTE);
            LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionUp) clientSocket: " + clientSocket);
        } catch (IOException e) {
            LOGGER.error("[R_TCP_CHANNEL] (onInboundConnectionUp) Inbound connection without valid listen address in connectionUp: " + e.getMessage());
            con.disconnect();
            return;
        }

        final LinkedList<Connection<T>> inConnList = this.inConnections.computeIfAbsent(clientSocket, k -> new LinkedList<>());
        inConnList.add(con);
        if (inConnList.size() == 1) {
            if (satelliteLinksManager.canCommunicate(listenAddress, clientSocket)) {
                LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionUp)  InboundConnectionUp " + clientSocket);
                this.listener.deliverEvent(new InConnectionUp(clientSocket));
            } else {
                LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionUp)  InboundConnectionUp " + clientSocket + " failed because not allowed/visible");
            }
        } else {
            LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionUp) Multiple InboundConnectionUp " + inConnList.size() + clientSocket);
        }
    }

    protected void onInboundConnectionDown(Connection<T> con, Throwable cause) {
        Host clientSocket;
        try {
            clientSocket = con.getPeerAttributes().getHost(LISTEN_ADDRESS_ATTRIBUTE);
            LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionDown) clientSocket: " + clientSocket);
        } catch (IOException e) {
            LOGGER.error("[R_TCP_CHANNEL] (onInboundConnectionDown) Inbound connection without valid listen address in connectionDown: " + e.getMessage());
            con.disconnect();
            return;
        }

        final LinkedList<Connection<T>> inConnList = this.inConnections.get(clientSocket);
        if (inConnList != null && !inConnList.isEmpty()) {
            if (!inConnList.remove(con)) {
                LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionDown) Connection not in list");
                throw new AssertionError("No connection in InboundConnectionDown " + clientSocket);
            } else {
                if (inConnList.isEmpty()) {
                    LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionDown) InboundConnectionDown " + clientSocket + (cause != null ? " " + cause : ""));
                    this.listener.deliverEvent(new InConnectionDown(clientSocket, cause));
                    this.inConnections.remove(clientSocket);
                } else {
                    LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionDown) Extra InboundConnectionDown " + inConnList.size() + clientSocket);
                }
                if (this.metrics) {
                    this.oldIn.add(Pair.of(clientSocket, con));
                }
            }
        } else {
            LOGGER.debug("[R_TCP_CHANNEL] (onInboundConnectionDown) No connections in list");
            throw new AssertionError("No connections in InboundConnectionDown " + clientSocket);
        }
    }

    public void onServerSocketBind(boolean success, Throwable cause) {
        if (success) {
            LOGGER.debug("[R_TCP_CHANNEL] (onServerSocketBind) Server socket ready");
        } else {
            LOGGER.error("[R_TCP_CHANNEL] (onServerSocketBind)Server socket bind failed: " + cause);
        }
    }

    public void onServerSocketClose(boolean success, Throwable cause) {
        LOGGER.debug("[R_TCP_CHANNEL] (onServerSocketClose) Server socket closed. " + (success ? "" : "Cause: " + cause));
    }

    public void onDeliverMessage(T msg, Connection<T> conn) {
        Host host;
        if (conn.isInbound()) {
            try {
                host = conn.getPeerAttributes().getHost(LISTEN_ADDRESS_ATTRIBUTE);
                LOGGER.debug("[R_TCP_CHANNEL] (onDeliverMessage) Inbound connection from " + host);
            } catch (IOException e) {
                LOGGER.error("[R_TCP_CHANNEL] (onDeliverMessage) Inbound connection without valid listen address in deliver message: " + e.getMessage());
                conn.disconnect();
                return;
            }
        } else {
            host = conn.getPeer();
            LOGGER.debug("[R_TCP_CHANNEL] (onDeliverMessage) Outbound connection from " + host);
        }
        LOGGER.debug("[R_TCP_CHANNEL] (onDeliverMessage) DeliverMessage " + msg + " " + host + " " + (conn.isInbound() ? CONNECTION_IN_KEY : CONNECTION_OUT_KEY));
        this.listener.deliverMessage(msg, host);
    }

    public boolean validateAttributes(Attributes attr) {
        final Short channel = attr.getShort(CHANNEL_MAGIC_ATTRIBUTE);
        return channel != null && channel == TCP_MAGIC_NUMBER;
    }

    @Override
    public void onPositionUpdated(Host host, Vector3D newPosition) {
        LOGGER.debug("[R_TCP_CHANNEL] (onPositionUpdated) Position updated for host " + host + " to " + newPosition);
        final PossibleLinks possibleLinks = satelliteLinksManager.computePossibleLinks(host);
        if (host.equals(listenAddress)) {
            this.listener.deliverEvent(new PossibleLinkChange(host, newPosition, possibleLinks));
        }
    }

    @Override
    public void onNewTimeslot(Host host, long timeslot) {
        LOGGER.debug("[R_TCP_CHANNEL] (onNewTimeslot) New timeslot for host " + host + ": " + timeslot);
        if (host.equals(listenAddress)) {
            this.listener.deliverEvent(new NewTimeslotEvent(host, timeslot));
        }
    }

    /**
     * Advances the orbit simulation to the given timeslot and updates satellite positions
     * and velocities from the supplied ephemerides.
     *
     * <p>This method is only valid when the channel was started with
     * {@link SimulationMode#MANUAL}; a warning is logged and the call is ignored
     * in {@link SimulationMode#DYNAMIC} mode.
     *
     * @param timeslot    the target timeslot index to jump to.
     * @param ephemerides a map from each {@link Host} to a six-element list of
     *                    {@code float} orbital elements: [x, y, z, vx, vy, vz] in km
     *                    and km/s respectively.
     */
    public void advanceTimeslot(int timeslot, Map<Host, List<Float>> ephemerides) {
        if (!(simulation instanceof ManualOrbitPropagationSimulation)) {
            LOGGER.warn("advanceTimeslot can only be called in ManualOrbitPropagationSimulation mode");
            return;
        }
        ((ManualOrbitPropagationSimulation) simulation).advanceTimeslot(timeslot, ephemerides);
    }

    /**
     * Toggles a global communication block on the underlying link manager.
     *
     * <p>When {@code block} is {@code true} all calls to
     * {@link SatelliteLinksManager#canCommunicate} return {@code false}, effectively
     * preventing any new connections and stopping outbound message delivery until
     * {@code block} is set back to {@code false}.
     *
     * @param block {@code true} to block all communications; {@code false} to resume.
     */
    public void setBlockCommunication(boolean block) {
        satelliteLinksManager.setBlockCommunication(block);
    }

    /**
     * Marks a satellite as operational or non-operational in the link manager.
     *
     * <p>A non-operational satellite is excluded from all visibility computations,
     * effectively severing its links from the perspective of this node.
     *
     * @param satellite the host whose operational status is being changed.
     * @param status    {@code true} to mark the satellite as operational; {@code false}
     *                  to mark it as failed/offline.
     */
    public void changeSatelliteStatus(Host satellite, boolean status) {
        satelliteLinksManager.changeStatus(satellite, status);
    }
}