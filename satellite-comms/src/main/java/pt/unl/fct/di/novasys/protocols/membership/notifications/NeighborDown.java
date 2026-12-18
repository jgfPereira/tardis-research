package pt.unl.fct.di.novasys.protocols.membership.notifications;

import pt.unl.fct.di.novasys.babel.generic.ProtoNotification;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.HashSet;
import java.util.Set;

/**
 * Babel notification emitted by {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * when one or more peers are removed from the active membership view.
 *
 * <p>Subscribers such as {@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination}
 * use this notification to update their neighbour sets and stop forwarding messages to
 * the affected hosts. A single notification instance may represent multiple peers (via
 * {@link #addNeighbor}).
 */
public class NeighborDown extends ProtoNotification {
    /** Babel notification type identifier. */
    public static final short NOTIFICATION_ID = 103;
    private final Set<Host> neighbors;

    /**
     * Constructs a notification for a single neighbour that has left the membership view.
     *
     * @param neighbor the host that is no longer reachable.
     */
    public NeighborDown(Host neighbor) {
        super(NOTIFICATION_ID);
        neighbors = new HashSet<>();
        neighbors.add(neighbor);
    }

    /**
     * Adds an additional neighbour to this notification.
     *
     * @param neighbor the additional host that has left the membership view.
     */
    public void addNeighbor(Host neighbor) {
        neighbors.add(neighbor);
    }

    /**
     * Returns a defensive copy of the set of hosts that have left the membership view.
     *
     * @return a new {@link HashSet} containing all affected neighbours.
     */
    public Set<Host> getNeighbors() {
        return new HashSet<>(neighbors);
    }

    /**
     * Returns the number of neighbours carried in this notification.
     *
     * @return the count of hosts that have left the membership view.
     */
    public int getSize() {
        return neighbors.size();
    }

    @Override
    public String toString() {
        return "NeighborDown{" +
               "neighbors=" + neighbors +
               '}';
    }
}