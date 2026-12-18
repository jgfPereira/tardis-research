package pt.unl.fct.di.novasys.integration;

import java.util.HashMap;
import java.util.Map;

/**
 * Enumeration of Adams multi-step integration algorithms supported by
 * {@link AdamsMethodsUtils}.
 *
 * <p>Each constant is associated with a string identifier used to select the algorithm
 * through the {@code adams_algorithm} configuration property.  Case-insensitive lookup
 * is provided by {@link #fromString(String)}.
 */
public enum AdamsAlgorithms {

    /** Explicit Adams-Bashforth predictor method. */
    ADAMS_BASHFORTH("adams-bashforth"),

    /** Implicit Adams-Moulton corrector method (typically used as a predictor-corrector pair with Adams-Bashforth). */
    ADAMS_MOULTON("adams-moulton");

    private static final Map<String, AdamsAlgorithms> LOOKUP = new HashMap<>();

    static {
        for (AdamsAlgorithms type : AdamsAlgorithms.values()) {
            LOOKUP.put(type.id, type);
        }
    }

    private final String id;

    AdamsAlgorithms(String identifier) {
        this.id = identifier;
    }

    /**
     * Looks up an {@code AdamsAlgorithms} constant by its string identifier.
     *
     * @param identifier case-insensitive algorithm name, e.g. {@code "adams-bashforth"}
     * @return the matching constant, or {@code null} if the identifier is unrecognised
     */
    public static AdamsAlgorithms fromString(String identifier) {
        return LOOKUP.get(identifier.toLowerCase());
    }
}