package pt.unl.fct.di.novasys.links.manager;

import pt.unl.fct.di.novasys.network.data.Host;

import java.util.List;

/**
 * Immutable snapshot of predicted inter-satellite link states for one host.
 *
 * <p>Produced by {@link SatelliteLinksManager#computePossibleLinks(Host)} and carried
 * by the {@link pt.unl.fct.di.novasys.links.channels.events.PossibleLinkChange} channel
 * event. The membership protocol uses the two lists to proactively open or close TCP
 * connections before the orbital geometry change actually occurs.
 */
public class PossibleLinks {
    private final List<Host> possibleUpLinks;
    private final List<Host> possibleDownLinks;

    /**
     * Constructs a PossibleLinks snapshot.
     *
     * @param possibleUpLinks   hosts that the local satellite is predicted to be able to
     *                          communicate with in the current or near-future timeslot.
     * @param possibleDownLinks hosts that the local satellite is predicted to be unable
     *                          to communicate with in the current or near-future timeslot.
     */
    public PossibleLinks(List<Host> possibleUpLinks, List<Host> possibleDownLinks) {
        this.possibleUpLinks = possibleUpLinks;
        this.possibleDownLinks = possibleDownLinks;
    }

    /**
     * Returns the list of hosts predicted to be reachable from the local satellite.
     *
     * @return an unmodifiable view of the up-link candidates.
     */
    public List<Host> getPossibleUpLinks() {
        return possibleUpLinks;
    }

    /**
     * Returns the list of hosts predicted to be unreachable from the local satellite.
     *
     * @return an unmodifiable view of the down-link candidates.
     */
    public List<Host> getPossibleDownLinks() {
        return possibleDownLinks;
    }

    @Override
    public String toString() {
        return "PossibleLinks{" +
               "possibleUpLinks=" + possibleUpLinks +
               ", possibleDownLinks=" + possibleDownLinks +
               '}';
    }
}