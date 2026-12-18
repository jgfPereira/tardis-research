package pt.unl.fct.di.novasys.protocols.membership.notifications;

import pt.unl.fct.di.novasys.babel.generic.ProtoNotification;

/**
 * Babel notification emitted by {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * during {@code init} to advertise the Babel channel identifier to protocols that share
 * the same channel.
 *
 * <p>{@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination}
 * subscribes to this notification to register itself as a shared channel user and
 * install its own message handlers and serializers on the
 * {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel}.
 */
public class ChannelCreated extends ProtoNotification {
    /** Babel notification type identifier. */
    public static final short NOTIFICATION_ID = 102;
    private final int channelId;

    /**
     * Constructs the notification carrying the newly created channel's identifier.
     *
     * @param channelId the Babel channel identifier returned by
     *                  {@code GenericProtocol.createChannel}.
     */
    public ChannelCreated(int channelId) {
        super(NOTIFICATION_ID);
        this.channelId = channelId;
    }

    /**
     * Returns the Babel channel identifier.
     *
     * @return the identifier to be passed to {@code registerSharedChannel}.
     */
    public int getChannelId() {
        return channelId;
    }

    @Override
    public String toString() {
        return "ChannelCreated{" +
               "channelId=" + channelId +
               '}';
    }
}