package pt.unl.fct.di.novasys.integration;

import java.util.HashMap;
import java.util.Map;

public enum RungeKuttaAlgorithms {
    RK4("rk4"),
    RK38("rk38"),
    DP54("dp54"),
    DP853("dp853"),
    HH54("hh54"),
    EULER("euler"),
    GILL("gill"),
    MIDPOINT("midpoint"),
    LUTHER("luther");

    private static final Map<String, RungeKuttaAlgorithms> LOOKUP = new HashMap<>();

    static {
        for (RungeKuttaAlgorithms type : RungeKuttaAlgorithms.values()) {
            LOOKUP.put(type.id, type);
        }
    }

    private final String id;

    RungeKuttaAlgorithms(String identifier) {
        this.id = identifier;
    }

    public static RungeKuttaAlgorithms fromString(String identifier) {
        return LOOKUP.get(identifier.toLowerCase());
    }
}