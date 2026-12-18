package pt.unl.fct.di.novasys.protocols.membership.notifications;

import pt.unl.fct.di.novasys.babel.generic.ProtoNotification;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.HashSet;
import java.util.Set;

/**
 * Babel notification emitted by {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * when one or more peers are added to the active membership view.
 *
 * <p>Subscribers such as {@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination}
 * use this notification to expand their neighbour sets and begin forwarding messages to
 * the newly reachable hosts. A single notification instance may represent multiple peers
 * (via {@link #addNeighbor}).
 */
public class NeighborUp extends ProtoNotification {
    /** Babel notification type identifier. */
    public static final short NOTIFICATION_ID = 104;
    private final Set<Host> neighbors;

    /**
     * Constructs a notification for a single neighbour that has joined the membership view.
     *
     * @param neighbor the host that has become reachable.
     */
    public NeighborUp(Host neighbor) {
        super(NOTIFICATION_ID);
        neighbors = new HashSet<>();
        neighbors.add(neighbor);
    }

    /**
     * Adds an additional neighbour to this notification.
     *
     * @param neighbor the additional host that has joined the membership view.
     */
    public void addNeighbor(Host neighbor) {
        neighbors.add(neighbor);
    }

    /**
     * Returns a defensive copy of the set of hosts that have joined the membership view.
     *
     * @return a new {@link HashSet} containing all newly reachable neighbours.
     */
    public Set<Host> getNeighbors() {
        return new HashSet<>(neighbors);
    }

    /**
     * Returns the number of neighbours carried in this notification.
     *
     * @return the count of hosts that have joined the membership view.
     */
    public int getSize() {
        return neighbors.size();
    }

    @Override
    public String toString() {
        return "NeighborUp{" +
               "neighbors=" + neighbors +
               '}';
    }
}