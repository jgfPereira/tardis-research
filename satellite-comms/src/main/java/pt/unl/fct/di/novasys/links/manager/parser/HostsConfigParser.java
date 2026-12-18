package pt.unl.fct.di.novasys.links.manager.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import pt.unl.fct.di.novasys.network.data.Host;

import java.io.File;
import java.net.InetAddress;
import java.util.*;

/**
 * Utility class for loading and normalising the satellite hosts configuration file.
 *
 * <p>The configuration file is a JSON object with a single {@code "hosts"} array whose
 * elements are host strings in {@code "address:port"} format. This class provides
 * static helpers to load the raw list, parse individual host strings into {@link Host}
 * objects, and produce a normalised, sorted host list that guarantees every node
 * assigns the same deterministic satellite index to each host.
 */
public final class HostsConfigParser {
    /** Default path to the hosts JSON configuration file. */
    public static final String DEFAULT_CONFIG_PATH = "./hosts.json";
    private static final String HOSTS_KEY = "hosts";
    private static final String HOST_DELIMITER = ":";

    private HostsConfigParser() {
    }

    /**
     * Parses a host string of the form {@code "address:port"} into a {@link Host}.
     *
     * @param hostStr the host string to parse.
     * @return the corresponding {@link Host} object.
     * @throws IllegalArgumentException if the string is not in the expected format or
     *                                  the address cannot be resolved.
     */
    public static Host parseHost(String hostStr) {
        try {
            final String[] parts = hostStr.split(HOST_DELIMITER);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid host format: " + hostStr);
            }
            return new Host(InetAddress.getByName(parts[0]), Integer.parseInt(parts[1]));
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid host format: " + hostStr);
        }
    }

    /**
     * Loads the host list from a JSON file and returns it normalised and sorted so
     * that every node in the constellation derives the same satellite-index mapping.
     *
     * <p>The local host ({@code myself}) is added to the set before sorting, ensuring
     * it always appears in the list even if it is absent from the configuration file.
     *
     * @param hostsConfigPath path to the JSON hosts configuration file.
     * @param myself          the local host to include in the normalised list.
     * @return a sorted, deduplicated list of host strings in {@code "address:port"} format.
     */
    public static List<String> loadNormalizedConfig(String hostsConfigPath, Host myself) {
        final List<String> hosts = loadConfig(hostsConfigPath);
        return normalizeHosts(hosts, myself);
    }

    /**
     * Loads the raw list of host strings from the JSON configuration file without
     * normalisation or sorting.
     *
     * @param hostsConfigPath path to the JSON hosts configuration file.
     * @return the raw list of host strings as found in the file.
     * @throws IllegalArgumentException if the file cannot be read or its JSON is malformed.
     */
    public static List<String> loadConfig(String hostsConfigPath) {
        try {
            final ObjectMapper mapper = new ObjectMapper();
            final JsonNode root = mapper.readTree(new File(hostsConfigPath));
            return mapper.convertValue(root.get(HOSTS_KEY), List.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error parsing configuration file: " + e.getMessage());
        }
    }

    /**
     * Normalises a list of host strings by adding {@code myself}, deduplicating, and
     * sorting lexicographically.
     *
     * <p>Lexicographic sort order is intentional: it guarantees that every node in the
     * constellation derives the same mapping from host string to satellite index when the
     * same set of hosts is provided.
     *
     * @param hosts  the raw list of host strings to normalise.
     * @param myself the local host to add if not already present.
     * @return a sorted, deduplicated list of host strings.
     */
    public static List<String> normalizeHosts(List<String> hosts, Host myself) {
        final Set<String> hostSet = new HashSet<>(hosts);
        hostSet.add(myself.toString());
        final List<String> normalized = new ArrayList<>(hostSet);
        Collections.sort(normalized);
        return normalized;
    }
}