package pt.unl.fct.di.novasys.protocols.membership;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pt.unl.fct.di.novasys.babel.core.GenericProtocol;
import pt.unl.fct.di.novasys.babel.exceptions.HandlerRegistrationException;
import pt.unl.fct.di.novasys.babel.generic.ProtoMessage;
import pt.unl.fct.di.novasys.babel.internal.BabelMessage;
import pt.unl.fct.di.novasys.channel.tcp.events.*;
import pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel;
import pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannelRegistry;
import pt.unl.fct.di.novasys.links.channels.events.NewTimeslotEvent;
import pt.unl.fct.di.novasys.links.channels.events.PossibleLinkChange;
import pt.unl.fct.di.novasys.links.manager.PossibleLinks;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.protocols.membership.messages.SampleMessage;
import pt.unl.fct.di.novasys.protocols.membership.notifications.ChannelCreated;
import pt.unl.fct.di.novasys.protocols.membership.notifications.NeighborDown;
import pt.unl.fct.di.novasys.protocols.membership.notifications.NeighborUp;
import pt.unl.fct.di.novasys.protocols.membership.notifications.NewTimeslot;
import pt.unl.fct.di.novasys.protocols.membership.replies.AdvanceTimeslotReply;
import pt.unl.fct.di.novasys.protocols.membership.replies.GetMembershipReply;
import pt.unl.fct.di.novasys.protocols.membership.requests.AdvanceTimeslotRequest;
import pt.unl.fct.di.novasys.protocols.membership.requests.ChangeSatelliteStatusRequest;
import pt.unl.fct.di.novasys.protocols.membership.requests.ConfirmMembershipRequest;
import pt.unl.fct.di.novasys.protocols.membership.requests.GetMembershipRequest;
import pt.unl.fct.di.novasys.protocols.membership.timers.SampleTimer;
import pt.unl.fct.di.novasys.protocols.membership.timers.TTLTimer;
import pt.unl.fct.di.novasys.protocols.membership.ttl.TTLManager;
import pt.unl.fct.di.novasys.utils.HostSetUtils;
import pt.unl.fct.di.novasys.utils.NetworkInterfaceUtils;

import java.io.IOException;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gossip-based opportunistic membership protocol for satellite swarm networks.
 *
 * <p>This Babel protocol maintains a dynamic view of reachable peers by combining
 * gossip-based membership sampling with orbit-aware link prediction. It creates and
 * owns the {@link RestrictedTCPChannel}, which enforces physical-layer visibility
 * constraints before allowing TCP connections between satellites.
 *
 * <h3>Notifications emitted</h3>
 * <ul>
 *   <li>{@link ChannelCreated} – fired once during {@link #init} to advertise the
 *       channel identifier to dependent protocols such as
 *       {@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination}.</li>
 *   <li>{@link NeighborUp} – fired when a new peer joins the active membership view,
 *       i.e., when an outbound TCP connection completes successfully.</li>
 *   <li>{@link NeighborDown} – fired when a peer is removed from the active membership
 *       view, either due to connection loss, TTL expiry, a predicted link-down event, or
 *       an explicit {@link ChangeSatelliteStatusRequest}.</li>
 *   <li>{@link NewTimeslot} – relays the timeslot counter emitted by the channel when
 *       the underlying orbit simulation advances to the next orbital epoch.</li>
 * </ul>
 *
 * <h3>Requests handled</h3>
 * <ul>
 *   <li>{@link GetMembershipRequest} – returns a snapshot of the current membership
 *       set via a {@link pt.unl.fct.di.novasys.protocols.membership.replies.GetMembershipReply}.</li>
 *   <li>{@link ConfirmMembershipRequest} – allows an external protocol to correct the
 *       membership view; if flagged incorrect the current set is replaced and connections
 *       are re-established.</li>
 *   <li>{@link AdvanceTimeslotRequest} – drives the {@link ManualOrbitPropagationSimulation}
 *       forward by one timeslot and briefly blocks all communications during the transition.</li>
 *   <li>{@link ChangeSatelliteStatusRequest} – marks a satellite as operational or
 *       non-operational in the link manager and immediately removes it from membership
 *       when deactivated.</li>
 * </ul>
 *
 * <h3>Key configuration properties</h3>
 * <ul>
 *   <li>{@code sample_size} (default 10) – number of hosts included in each gossip sample.</li>
 *   <li>{@code sample_fanout} (default 10) – number of peers targeted per gossip round.</li>
 *   <li>{@code sample_random} (default true) – when true each target receives a freshly
 *       randomised sample; when false all targets receive the same sample.</li>
 *   <li>{@code sample_timeout} (default 2000 ms) – period of the {@link SampleTimer}.</li>
 *   <li>{@code ttl} (default 10000 ms) – inactivity duration after which a peer is
 *       considered stale and removed from membership.</li>
 *   <li>{@code ttl_timeout} (default 30000 ms) – period of the {@link TTLTimer} that
 *       periodically scans for stale hosts.</li>
 *   <li>{@code contact} – optional {@code host:port} bootstrap contact.</li>
 * </ul>
 */
public class GossipOpportunisticMembership extends GenericProtocol {
    /** Babel protocol identifier for this membership protocol. */
    public static final short PROTOCOL_ID = 100;
    /** Human-readable name used when registering with the Babel runtime. */
    public static final String PROTOCOL_NAME = "GossipOpportunisticMembership";
    private static final Logger LOGGER = LogManager.getLogger(GossipOpportunisticMembership.class.getName());
    private static final String SAMPLE_SIZE_PROP = "sample_size";
    private static final String SAMPLE_SIZE_DEFAULT = "10";
    private static final String SAMPLE_FANOUT_PROP = "sample_fanout";
    private static final String SAMPLE_FANOUT_DEFAULT = "10";
    private static final String SAMPLE_RANDOM_PROP = "sample_random";
    private static final String SAMPLE_RANDOM_DEFAULT = "true";
    private static final String SAMPLE_TIMEOUT_PROP = "sample_timeout";
    private static final String SAMPLE_TIMEOUT_DEFAULT = "2000";
    private static final String TTL_PROP = "ttl";
    private static final String TTL_DEFAULT = "10000";
    private static final String TTL_TIMEOUT_PROP = "ttl_timeout";
    private static final String TTL_TIMEOUT_DEFAULT = "30000";
    private static final int MIN_TTL = 0;
    private static final String CONTACT_PROP = "contact";
    private static final String CONTACT_DELIMITER = ":";
    private final Host myself;
    private final int channelId;
    private final Set<Host> membership;
    private final Set<Host> pending;
    private final int sampleSize;
    private final int sampleFanout;
    private final boolean sampleRandom;
    private final int sampleTimeout;
    private final TTLManager ttlManager;
    private final AtomicBoolean blockCommunication;

    /**
     * Constructs and fully wires the membership protocol.
     *
     * <p>A {@link RestrictedTCPChannel} is created and registered with all required
     * message, timer, and channel-event handlers. Configuration is read from {@code props}
     * using the property keys declared as private constants in this class.
     *
     * @param props  application-level configuration properties; must contain at least
     *               the {@code address} and {@code port} keys used by the channel.
     * @param myself the local host identifier ({@code address:port}) of this node.
     * @throws IOException                  if the underlying TCP channel cannot bind.
     * @throws HandlerRegistrationException if a handler for a message, timer, or request
     *                                      type has already been registered.
     */
    public GossipOpportunisticMembership(Properties props, Host myself) throws IOException, HandlerRegistrationException {
        super(PROTOCOL_NAME, PROTOCOL_ID);
        this.myself = myself;
        membership = new HashSet<>();
        pending = new HashSet<>();

        sampleSize = Integer.parseInt(props.getProperty(SAMPLE_SIZE_PROP, SAMPLE_SIZE_DEFAULT));
        sampleFanout = Integer.parseInt(props.getProperty(SAMPLE_FANOUT_PROP, SAMPLE_FANOUT_DEFAULT));
        sampleRandom = Boolean.parseBoolean(props.getProperty(SAMPLE_RANDOM_PROP, SAMPLE_RANDOM_DEFAULT));
        sampleTimeout = Integer.parseInt(props.getProperty(SAMPLE_TIMEOUT_PROP, SAMPLE_TIMEOUT_DEFAULT));

        final int ttl = Integer.parseInt(props.getProperty(TTL_PROP, TTL_DEFAULT));
        final int ttlTimeout = Integer.parseInt(props.getProperty(TTL_TIMEOUT_PROP, TTL_TIMEOUT_DEFAULT));
        ttlManager = new TTLManager(ttl, ttlTimeout);
        blockCommunication = new AtomicBoolean(false);

        final Properties channelProps = new Properties();
        channelProps.setProperty(RestrictedTCPChannel.ADDRESS_KEY, props.getProperty(NetworkInterfaceUtils.ADDRESS_PROP));
        channelProps.setProperty(RestrictedTCPChannel.PORT_KEY, props.getProperty(NetworkInterfaceUtils.PORT_PROP));
        channelProps.setProperty(RestrictedTCPChannel.METRICS_INTERVAL_KEY, props
                .getProperty(RestrictedTCPChannel.METRICS_INTERVAL_KEY, RestrictedTCPChannel.DEFAULT_METRICS_INTERVAL));
        channelProps.setProperty(RestrictedTCPChannel.HEARTBEAT_INTERVAL_KEY, props
                .getProperty(RestrictedTCPChannel.HEARTBEAT_INTERVAL_KEY, RestrictedTCPChannel.DEFAULT_HB_INTERVAL));
        channelProps.setProperty(RestrictedTCPChannel.HEARTBEAT_TOLERANCE_KEY, props
                .getProperty(RestrictedTCPChannel.HEARTBEAT_TOLERANCE_KEY, RestrictedTCPChannel.DEFAULT_HB_TOLERANCE));
        channelProps.setProperty(RestrictedTCPChannel.CONNECT_TIMEOUT_KEY, props
                .getProperty(RestrictedTCPChannel.CONNECT_TIMEOUT_KEY, RestrictedTCPChannel.DEFAULT_CONNECT_TIMEOUT));
        channelProps.setProperty(RestrictedTCPChannel.TRIGGER_SENT_KEY,
                props.getProperty(RestrictedTCPChannel.TRIGGER_SENT_KEY, RestrictedTCPChannel.DEFAULT_TRIGGER_SENT));
        channelProps.setProperty(RestrictedTCPChannel.GEOPHYSICAL_DATA_PATH_PROP, props.getProperty(
                RestrictedTCPChannel.GEOPHYSICAL_DATA_PATH_PROP, RestrictedTCPChannel.GEOPHYSICAL_DATA_PATH_DEFAULT));
        channelProps.setProperty(RestrictedTCPChannel.SYNTHETIC_VISIBILITY_PROP, props.getProperty(
                RestrictedTCPChannel.SYNTHETIC_VISIBILITY_PROP, RestrictedTCPChannel.SYNTHETIC_VISIBILITY_DEFAULT));
        channelProps.setProperty(RestrictedTCPChannel.TOTAL_VISIBILITY_PROP, props.getProperty(
                RestrictedTCPChannel.TOTAL_VISIBILITY_PROP, RestrictedTCPChannel.TOTAL_VISIBILITY_DEFAULT));
        channelProps.setProperty(RestrictedTCPChannel.HOSTS_CONFIG_PATH_PROP, props.getProperty(
                RestrictedTCPChannel.HOSTS_CONFIG_PATH_PROP, RestrictedTCPChannel.HOSTS_CONFIG_PATH_DEFAULT));
        channelProps.setProperty(RestrictedTCPChannel.ORBIT_CONFIG_PATH_PROP, props.getProperty(
                RestrictedTCPChannel.ORBIT_CONFIG_PATH_PROP, RestrictedTCPChannel.ORBIT_CONFIG_PATH_DEFAULT));
        channelProps.setProperty(RestrictedTCPChannel.SIMULATION_MODE_PROP, props.getProperty(
                RestrictedTCPChannel.SIMULATION_MODE_PROP, RestrictedTCPChannel.SIMULATION_MODE_DEFAULT));
        // The channel constructs the orbit scheduler from this subset of properties.
        for (String key : new String[]{"simulation_start_date", "simulation_time_step"}) {
            final String value = props.getProperty(key);
            if (value != null) {
                channelProps.setProperty(key, value);
            }
        }
        channelId = createChannel(RestrictedTCPChannel.NAME, channelProps);

        registerRequestHandler(GetMembershipRequest.REQUEST_ID, this::uponGetMembershipRequest);
        registerRequestHandler(ConfirmMembershipRequest.REQUEST_ID, this::uponConfirmMembershipRequest);
        registerRequestHandler(AdvanceTimeslotRequest.REQUEST_ID, this::uponAdvanceTimeslotRequest);
        registerRequestHandler(ChangeSatelliteStatusRequest.REQUEST_ID, this::uponChangeSatelliteStatusRequest);

        registerMessageSerializer(channelId, SampleMessage.MSG_ID, SampleMessage.serializer);

        registerMessageHandler(channelId, SampleMessage.MSG_ID, this::uponSample, this::uponMsgFail);

        registerTimerHandler(SampleTimer.TIMER_ID, this::uponSampleTimer);
        registerTimerHandler(TTLTimer.TIMER_ID, this::uponTTLTimer);

        registerChannelEventHandler(channelId, OutConnectionDown.EVENT_ID, this::uponOutConnectionDown);
        registerChannelEventHandler(channelId, OutConnectionFailed.EVENT_ID, this::uponOutConnectionFailed);
        registerChannelEventHandler(channelId, OutConnectionUp.EVENT_ID, this::uponOutConnectionUp);
        registerChannelEventHandler(channelId, InConnectionUp.EVENT_ID, this::uponInConnectionUp);
        registerChannelEventHandler(channelId, InConnectionDown.EVENT_ID, this::uponInConnectionDown);
        registerChannelEventHandler(channelId, ChannelMetrics.EVENT_ID, this::uponChannelMetrics);
        registerChannelEventHandler(channelId, PossibleLinkChange.EVENT_ID, this::uponPossibleLinkChange);
        registerChannelEventHandler(channelId, NewTimeslotEvent.EVENT_ID, this::uponNewTimeslot);
    }

    @Override
    public void init(Properties props) {
        triggerNotification(new ChannelCreated(channelId));
        if (props.containsKey(CONTACT_PROP) && !props.getProperty(CONTACT_PROP).isEmpty()) {
            final String contact = props.getProperty(CONTACT_PROP);
            try {
                final String[] contactParts = contact.split(CONTACT_DELIMITER);
                final Host contactHost = new Host(InetAddress.getByName(contactParts[0]), Integer.parseInt(contactParts[1]));
                pending.add(contactHost);
                openConnection(contactHost);
            } catch (Exception e) {
                LOGGER.error("Invalid '{}' on configuration: '{}'", CONTACT_PROP, contact, e);
                System.exit(-1);
            }
        }
        setupPeriodicTimer(new SampleTimer(), this.sampleTimeout, this.sampleTimeout);
        final long ttl = ttlManager.getTTL();
        if (ttl > MIN_TTL) {
            final int ttlTimeout = ttlManager.getTTLTimeout();
            setupPeriodicTimer(new TTLTimer(), ttlTimeout, ttlTimeout);
        }
    }

    private void uponGetMembershipRequest(GetMembershipRequest request, short sourceProto) {
        LOGGER.debug("Received membership request from protocol {}", sourceProto);
        sendReply(new GetMembershipReply(new HashSet<>(membership)), sourceProto);
    }

    private void uponConfirmMembershipRequest(ConfirmMembershipRequest request, short sourceProto) {
        LOGGER.debug("Received membership confirmation from protocol {}", sourceProto);
        if (!request.isMembershipCorrect() && !request.getCorrectMembership().isEmpty()) {
            membership.clear();
            final Set<Host> correctMembership = request.getCorrectMembership();
            for (final Host h : correctMembership) {
                if (!h.equals(myself) && !pending.contains(h)) {
                    pending.add(h);
                    openConnection(h);
                }
            }
        }
        blockCommunication.set(false);
        RestrictedTCPChannelRegistry.getInstance().setBlockCommunication(false);
    }

    private void uponAdvanceTimeslotRequest(AdvanceTimeslotRequest request, short sourceProto) {
        LOGGER.debug("Received advance timeslot request from protocol {}", sourceProto);
        final RestrictedTCPChannel<BabelMessage> channel = RestrictedTCPChannelRegistry.getInstance();
        channel.advanceTimeslot(request.getTimeslot(), request.getEphemerides());
        blockCommunication.set(true);
        channel.setBlockCommunication(true);
        sendReply(new AdvanceTimeslotReply(), sourceProto);
    }

    private void uponChangeSatelliteStatusRequest(ChangeSatelliteStatusRequest request, short sourceProto) {
        LOGGER.debug("Received change satellite status request from protocol {}", sourceProto);
        final RestrictedTCPChannel<BabelMessage> channel = RestrictedTCPChannelRegistry.getInstance();
        final Host satellite = request.getSatellite();
        final boolean status = request.getStatus();
        channel.changeSatelliteStatus(satellite, status);
        if (!status && membership.contains(satellite)) {
            membership.remove(satellite);
            triggerNotification(new NeighborDown(satellite));
            triggerNotification(new pt.unl.fct.di.novasys.protocols.membership.notifications.NeighborDown(satellite)); // for nimbus support
        }
    }

    private void uponSample(SampleMessage msg, Host from, short sourceProto, int channelId) {
        LOGGER.debug("Received sample {} from {}", msg, from);
        ttlManager.updateLastSeen(from);
        for (final Host h : msg.getSample()) {
            if (!h.equals(myself) && !membership.contains(h) && !pending.contains(h)) {
                pending.add(h);
                openConnection(h);
            }
        }
    }

    private void uponMsgFail(ProtoMessage msg, Host host, short destProto, Throwable throwable, int channelId) {
        LOGGER.error("Message {} to {} failed, reason: {}", msg, host, throwable);
    }

    private void uponSampleTimer(SampleTimer timer, long timerId) {
        LOGGER.debug("Sample Timer: membership ({} hosts) -> {}, pending ({} hosts) -> {}", membership.size(), membership, pending.size(), pending);
        if (blockCommunication.get()) {
            LOGGER.debug("Ignoring sample timer since communication is blocked");
            return;
        }
        if (!membership.isEmpty()) {
            final Set<Host> targets = HostSetUtils.getRandomSubset(membership, sampleFanout, null);
            sendMembershipSample(targets);
        }
    }

    private void sendMembershipSample(Set<Host> targets) {
        if (sampleRandom) {
            for (final Host target : targets) {
                sendRandomMembershipSample(target);
            }
        } else {
            final Set<Host> subset = HostSetUtils.getRandomSubset(membership, sampleSize, null);
            for (final Host target : targets) {
                sendSameMembershipSample(target, new HashSet<>(subset));
            }
        }
    }

    private void sendRandomMembershipSample(Host target) {
        final Set<Host> subset = HostSetUtils.getRandomSubset(membership, sampleSize, target);
        subset.add(myself);
        sendMessage(new SampleMessage(subset), target);
    }

    private void sendSameMembershipSample(Host target, Set<Host> subset) {
        subset.add(myself);
        if (subset.remove(target)) {
            final Set<Host> s = HostSetUtils.getRandomSubset(membership, 1, target);
            subset.addAll(s);
        }
        sendMessage(new SampleMessage(subset), target);
    }

    private void uponOutConnectionUp(OutConnectionUp event, int channelId) {
        final Host peer = event.getNode();
        LOGGER.debug("Connection to {} is up", peer);
        pending.remove(peer);
        ttlManager.updateLastSeen(peer);
        if (membership.add(peer)) {
            triggerNotification(new NeighborUp(peer));
            triggerNotification(new pt.unl.fct.di.novasys.babel.protocols.membership.notifications.NeighborUp(peer)); // for nimbus support
            sendRandomMembershipSample(peer);
        }
    }

    private void uponOutConnectionDown(OutConnectionDown event, int channelId) {
        final Host peer = event.getNode();
        LOGGER.debug("Connection to {} is down because {}", peer, event.getCause());
        membership.remove(peer);
        triggerNotification(new NeighborDown(peer));
        triggerNotification(new pt.unl.fct.di.novasys.babel.protocols.membership.notifications.NeighborDown(peer)); // for nimbus support
    }

    private void uponOutConnectionFailed(OutConnectionFailed<ProtoMessage> event, int channelId) {
        final Host peer = event.getNode();
        LOGGER.debug("Connection to {} failed because: {}", peer, event.getCause());
        pending.remove(peer);
    }

    private void uponInConnectionUp(InConnectionUp event, int channelId) {
        final Host peer = event.getNode();
        LOGGER.debug("Connection from {} is up", peer);
        openConnection(peer);
    }

    private void uponInConnectionDown(InConnectionDown event, int channelId) {
        final Host peer = event.getNode();
        LOGGER.debug("Connection from {} is down because: {}", peer, event.getCause());
        membership.remove(peer);
        triggerNotification(new NeighborDown(peer));
        triggerNotification(new pt.unl.fct.di.novasys.babel.protocols.membership.notifications.NeighborDown(peer)); // for nimbus support
    }

    private void uponChannelMetrics(ChannelMetrics event, int channelId) {
        final StringBuilder sb = new StringBuilder("Channel Metrics:\n");
        sb.append("In channels:\n");
        event.getInConnections()
                .forEach(c -> sb.append(String.format("\t%s: msgOut=%s (%s) msgIn=%s (%s)\n", c.getPeer(), c.getSentAppMessages(),
                        c.getSentAppBytes(), c.getReceivedAppMessages(), c.getReceivedAppBytes())));
        event.getOldInConnections()
                .forEach(c -> sb.append(String.format("\t%s: msgOut=%s (%s) msgIn=%s (%s) (old)\n", c.getPeer(), c.getSentAppMessages(),
                        c.getSentAppBytes(), c.getReceivedAppMessages(), c.getReceivedAppBytes())));
        sb.append("Out channels:\n");
        event.getOutConnections()
                .forEach(c -> sb.append(String.format("\t%s: msgOut=%s (%s) msgIn=%s (%s)\n", c.getPeer(), c.getSentAppMessages(),
                        c.getSentAppBytes(), c.getReceivedAppMessages(), c.getReceivedAppBytes())));
        event.getOldOutConnections()
                .forEach(c -> sb.append(String.format("\t%s: msgOut=%s (%s) msgIn=%s (%s) (old)\n", c.getPeer(), c.getSentAppMessages(),
                        c.getSentAppBytes(), c.getReceivedAppMessages(), c.getReceivedAppBytes())));
        sb.setLength(sb.length() - 1);
        LOGGER.info(sb);
    }

    private void uponPossibleLinkChange(PossibleLinkChange event, int channelId) {
        LOGGER.debug("Possible link change: host '{}' is now in position '{}' with possible up and down links '{}'",
                event.getHost(), event.getPosition(), event.getPossibleLinks());
        final PossibleLinks possibleLinks = event.getPossibleLinks();
        handlePossibleUpLinks(possibleLinks.getPossibleUpLinks());
        handlePossibleDownLinks(possibleLinks.getPossibleDownLinks());
    }

    private void handlePossibleUpLinks(List<Host> possibleUpLinks) {
        for (final Host possibleUpLink : possibleUpLinks) {
            if (!possibleUpLink.equals(myself) && !membership.contains(possibleUpLink) && !pending.contains(possibleUpLink)) {
                pending.add(possibleUpLink);
                openConnection(possibleUpLink);
            }
        }
    }

    private void handlePossibleDownLinks(List<Host> possibleDownLinks) {
        for (final Host possibleDownLink : possibleDownLinks) {
            if (membership.contains(possibleDownLink)) {
                membership.remove(possibleDownLink);
                triggerNotification(new NeighborDown(possibleDownLink));
                triggerNotification(new pt.unl.fct.di.novasys.babel.protocols.membership.notifications.NeighborDown(possibleDownLink)); // for nimbus support
            }
        }
    }

    private void uponTTLTimer(TTLTimer timer, long timerId) {
        LOGGER.debug("TTL Timer: checking stale hosts in membership");
        final Set<Host> staleHosts = ttlManager.getStaleHosts();
        for (final Host staleHost : staleHosts) {
            if (membership.remove(staleHost)) {
                LOGGER.debug("Removed stale host {} from membership (TTL expired)", staleHost);
                triggerNotification(new NeighborDown(staleHost));
                triggerNotification(new pt.unl.fct.di.novasys.babel.protocols.membership.notifications.NeighborDown(staleHost)); // for nimbus support
            }
            ttlManager.remove(staleHost);
        }
    }

    private void uponNewTimeslot(NewTimeslotEvent event, int channelId) {
        LOGGER.debug("New timeslot event received for host: {} with current timeslot {}", event.getHost(), event.getTimeslot());
        triggerNotification(new NewTimeslot(event.getTimeslot()));
    }
}