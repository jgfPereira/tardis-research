package pt.unl.fct.di.novasys.protocols.app.state;

import pt.unl.fct.di.novasys.network.data.Host;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-timeslot store of satellite state data received from other nodes in the swarm.
 *
 * <p>Maintains a map from timeslot index to a nested map of sender {@link Host} to
 * received {@link SatelliteState}. The current timeslot is updated by the application
 * protocol whenever a {@link pt.unl.fct.di.novasys.protocols.membership.notifications.NewTimeslot}
 * notification arrives, ensuring that subsequently received states are attributed to
 * the correct orbital epoch.
 *
 * <p>Also provides CSV export helpers used by
 * {@link pt.unl.fct.di.novasys.protocols.metrics.MetricsCollector} to write the
 * end-of-experiment state summary.
 */
public class SwarmData {
    private static final long INITIAL_TIMESLOT = 0L;
    private static final String CSV_HEADER = "localhost,timeslot,known_states";
    private static final String CSV_DELIMITER = ",";
    private static final String STATE_DELIMITER = "=";
    private static final String STATES_SEPARATOR = ";";
    private static final String EMPTY_STATE = "";
    private static final String NEW_LINE = "\n";
    private final Map<Long, Map<Host, SatelliteState>> data;
    private long currentTimeslot;

    public SwarmData() {
        this.data = new HashMap<>();
        this.data.put(INITIAL_TIMESLOT, new HashMap<>());
        this.currentTimeslot = INITIAL_TIMESLOT;
    }

    /**
     * Updates the current timeslot index.
     *
     * <p>All calls to {@link #addData} after this point will be stored under the new
     * timeslot.
     *
     * @param currentTimeslot the new timeslot index.
     */
    public void setCurrentTimeslot(long currentTimeslot) {
        this.currentTimeslot = currentTimeslot;
    }

    /**
     * Records a received satellite state for the current timeslot.
     *
     * @param host           the sender satellite.
     * @param satelliteState the orbital state received from {@code host}.
     */
    public void addData(Host host, SatelliteState satelliteState) {
        data.computeIfAbsent(currentTimeslot, k -> new HashMap<>()).put(host, satelliteState);
    }

    /**
     * Returns the map of received satellite states for the current timeslot.
     *
     * @return a map from sender host to received state, or an empty map if no data has
     *         been received for the current timeslot.
     */
    public Map<Host, SatelliteState> getDataForCurrentTimeslot() {
        return data.getOrDefault(currentTimeslot, new HashMap<>());
    }

    /**
     * Returns a human-readable multi-line representation of all received data, grouped
     * by timeslot.
     *
     * @param hashState when {@code true}, state values are replaced by their
     *                  {@link Object#hashCode()} to reduce output verbosity.
     * @return a formatted string listing all timeslots and the states received during each.
     */
    public String getFormattedDataByTimeslot(boolean hashState) {
        final StringBuilder sb = new StringBuilder();
        data.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(timeslotEntry -> {
                    final long timeslot = timeslotEntry.getKey();
                    final Map<Host, SatelliteState> entries = timeslotEntry.getValue();
                    sb.append("Timeslot ").append(timeslot).append(":\n");
                    if (entries.isEmpty()) {
                        sb.append("  (no entries)\n");
                    } else {
                        entries.forEach((host, state) -> {
                            sb.append("  Host: ").append(host).append("\n");
                            if (hashState) {
                                sb.append("    State (hash): ").append(state.toString().hashCode()).append("\n");
                            } else {
                                sb.append("    State: ").append(state).append("\n");
                            }
                        });
                    }
                });
        return sb.toString();
    }

    /**
     * Exports all timeslot data as a CSV string.
     *
     * <p>Each row has the format {@code localHostName,timeslot,host1=stateHash1;host2=stateHash2...}.
     * The CSV header is {@code localhost,timeslot,known_states}.
     *
     * @param localHostName the string identifier of the local node, used as the first
     *                      column value.
     * @return a CSV-formatted string with one row per timeslot, sorted by timeslot
     *         ascending.
     */
    public String exportAsCSV(String localHostName) {
        final StringBuilder sb = new StringBuilder();
        sb.append(CSV_HEADER).append(NEW_LINE);
        data.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(timeslotEntry -> {
                    final long timeslot = timeslotEntry.getKey();
                    final Map<Host, SatelliteState> states = timeslotEntry.getValue();
                    sb.append(localHostName).append(CSV_DELIMITER).append(timeslot).append(CSV_DELIMITER);
                    final String statesStr = states.entrySet().stream()
                            .sorted(Map.Entry.comparingByKey(Host::compareTo))
                            .map(entry -> {
                                final String hostId = entry.getKey().toString();
                                final String stateId = String.valueOf(entry.getValue().toString().hashCode());
                                return hostId + STATE_DELIMITER + stateId;
                            })
                            .reduce((a, b) -> a + STATES_SEPARATOR + b)
                            .orElse(EMPTY_STATE);
                    sb.append(statesStr).append(NEW_LINE);
                });
        return sb.toString();
    }

    @Override
    public String toString() {
        return "SwarmData{" +
               "data (length)=" + data.values().stream().mapToInt(Map::size).sum() +
               ", currentTimeslot=" + currentTimeslot +
               '}';
    }
}