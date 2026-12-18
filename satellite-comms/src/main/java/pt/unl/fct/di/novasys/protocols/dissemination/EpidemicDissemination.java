package pt.unl.fct.di.novasys.protocols.dissemination;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pt.unl.fct.di.novasys.babel.core.GenericProtocol;
import pt.unl.fct.di.novasys.babel.exceptions.HandlerRegistrationException;
import pt.unl.fct.di.novasys.babel.generic.ProtoMessage;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.protocols.app.DisseminationApp;
import pt.unl.fct.di.novasys.protocols.dissemination.messages.DisseminationMessage;
import pt.unl.fct.di.novasys.protocols.dissemination.notifications.DeliverNotification;
import pt.unl.fct.di.novasys.protocols.dissemination.requests.DisseminationRequest;
import pt.unl.fct.di.novasys.protocols.membership.notifications.ChannelCreated;
import pt.unl.fct.di.novasys.protocols.membership.notifications.NeighborDown;
import pt.unl.fct.di.novasys.protocols.membership.notifications.NeighborUp;
import pt.unl.fct.di.novasys.utils.HostSetUtils;

import java.util.*;

/**
 * Epidemic (gossip) dissemination protocol for the satellite swarm use-case.
 *
 * <p>Implements a probabilistic broadcast over the membership view maintained by
 * {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}.
 * Each message is forwarded to a random subset of current neighbours; duplicate
 * messages are suppressed by tracking received message identifiers in an in-memory
 * set.
 *
 * <h3>Notifications consumed</h3>
 * <ul>
 *   <li>{@link NeighborUp} – adds the new peer to the forwarding set.</li>
 *   <li>{@link NeighborDown} – removes the peer from the forwarding set.</li>
 *   <li>{@link ChannelCreated} – registers this protocol as a shared user of the
 *       channel created by the membership protocol and flushes any requests that
 *       arrived before the channel was ready.</li>
 * </ul>
 *
 * <h3>Notifications emitted</h3>
 * <ul>
 *   <li>{@link DeliverNotification} – delivered to subscribing protocols (e.g.,
 *       {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp}) whenever a
 *       previously unseen message is received.</li>
 * </ul>
 *
 * <h3>Requests handled</h3>
 * <ul>
 *   <li>{@link DisseminationRequest} – triggers the first dissemination of a message
 *       originated by the local application layer.</li>
 * </ul>
 *
 * <h3>Key configuration properties</h3>
 * <ul>
 *   <li>{@code fanout} (default -1) – number of neighbours to forward each message to;
 *       -1 means flood to all neighbours except the sender.</li>
 * </ul>
 */
public class EpidemicDissemination extends GenericProtocol {
    /** Babel protocol identifier for this dissemination protocol. */
    public static final short PROTOCOL_ID = 200;
    /** Human-readable name used when registering with the Babel runtime. */
    public static final String PROTOCOL_NAME = "EpidemicDissemination";
    private static final Logger LOGGER = LogManager.getLogger(EpidemicDissemination.class.getName());
    private static final String FANOUT_PROP = "fanout";
    private static final String FANOUT_DEFAULT = "-1"; // -1 means flood
    private static final int DEFAULT_CHANNEL_ID = -1;
    private final Host myself;
    private final Set<Host> neighbors;
    private final Set<UUID> received;
    private final int fanout;
    private final Queue<DisseminationRequest> pendingRequests;
    private boolean isChannelReady;
    private int channelId;

    /**
     * Constructs the epidemic dissemination protocol and registers all handlers.
     *
     * <p>The channel is not yet known at construction time; message serializers and
     * handlers are registered lazily when the {@link ChannelCreated} notification is
     * received. Any {@link DisseminationRequest} that arrives before that point is
     * queued and processed once the channel is ready.
     *
     * @param props  application-level configuration; reads the {@code fanout} property.
     * @param myself the local host identifier used to exclude self from forwarding targets.
     * @throws HandlerRegistrationException if a request or notification handler
     *                                      conflicts with an already registered handler.
     */
    public EpidemicDissemination(Properties props, Host myself) throws HandlerRegistrationException {
        super(PROTOCOL_NAME, PROTOCOL_ID);
        this.myself = myself;
        neighbors = new HashSet<>();
        received = new HashSet<>();
        isChannelReady = false;
        fanout = Integer.parseInt(props.getProperty(FANOUT_PROP, FANOUT_DEFAULT));
        channelId = DEFAULT_CHANNEL_ID;
        pendingRequests = new LinkedList<>();

        registerRequestHandler(DisseminationRequest.REQUEST_ID, this::uponDisseminationRequest);

        subscribeNotification(NeighborUp.NOTIFICATION_ID, this::uponNeighbourUp);
        subscribeNotification(NeighborDown.NOTIFICATION_ID, this::uponNeighbourDown);
        subscribeNotification(ChannelCreated.NOTIFICATION_ID, this::uponChannelCreated);
    }

    @Override
    public void init(Properties props) {
    }

    private void uponChannelCreated(ChannelCreated notification, short sourceProto) {
        channelId = notification.getChannelId();
        registerSharedChannel(channelId);
        registerMessageSerializer(channelId, DisseminationMessage.MSG_ID, DisseminationMessage.serializer);
        try {
            registerMessageHandler(channelId, DisseminationMessage.MSG_ID, this::uponDissemination, this::uponMsgFail);
        } catch (HandlerRegistrationException e) {
            LOGGER.error("Error registering message handler: " + e.getMessage());
            System.exit(-1);
        }
        isChannelReady = true;
        processPendingRequests();
    }

    private void processPendingRequests() {
        while (!pendingRequests.isEmpty()) {
            final DisseminationRequest req = pendingRequests.poll();
            LOGGER.debug("Processing pending dissemination request {}", req.getMsgId());
            uponDisseminationRequest(req, DisseminationApp.PROTOCOL_ID);
        }
    }

    private void uponDisseminationRequest(DisseminationRequest request, short sourceProto) {
        if (!isChannelReady) {
            LOGGER.debug("Channel not ready, storing dissemination request {}", request.getMsgId());
            pendingRequests.add(request);
            return;
        }
        final DisseminationMessage msg = new DisseminationMessage(request.getMsgId(), request.getSender(), sourceProto, request.getMsg());
        uponDissemination(msg, myself, getProtoId(), channelId);
    }

    private void uponDissemination(DisseminationMessage msg, Host from, short sourceProto, int channelId) {
        LOGGER.debug("Received dissemination message {} from {}", msg, from);
        if (received.add(msg.getMid())) {
            if (!from.equals(myself)) {
                msg.incrementHopCount();
            }
            triggerNotification(new DeliverNotification(msg.getMid(), msg.getSender(), msg.getContent(), msg.getHopCount()));
            Set<Host> targets;
            if (fanout == Integer.parseInt(FANOUT_DEFAULT)) {
                targets = new HashSet<>(neighbors);
                targets.remove(from);
                targets.remove(myself);
            } else {
                targets = HostSetUtils.getRandomSubset(neighbors, fanout, from);
                targets.remove(myself);
            }
            LOGGER.debug("neighbors-size={}, neighbors={}", neighbors.size(), neighbors);
            for (final Host host : targets) {
                sendMessage(msg, host);
                LOGGER.debug("Sent {} to {}", msg, host);
            }
        }
    }

    private void uponMsgFail(ProtoMessage msg, Host host, short destProto, Throwable throwable, int channelId) {
        LOGGER.error("Message {} to {} failed because {}", msg, host, throwable);
    }

    private void uponNeighbourUp(NeighborUp notification, short sourceProto) {
        for (final Host h : notification.getNeighbors()) {
            neighbors.add(h);
            LOGGER.info("New neighbor: " + h);
        }
    }

    private void uponNeighbourDown(NeighborDown notification, short sourceProto) {
        for (final Host h : notification.getNeighbors()) {
            neighbors.remove(h);
            LOGGER.info("Neighbor down: " + h);
        }
    }
}