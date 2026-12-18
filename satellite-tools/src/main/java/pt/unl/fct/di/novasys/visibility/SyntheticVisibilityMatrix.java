package pt.unl.fct.di.novasys.visibility;

import org.hipparchus.util.Pair;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class SyntheticVisibilityMatrix {
    public static final String CONNECTIVITY_PERCENTAGE_PROP = "synthetic_visibility_connectivity_percentage";
    public static final String CONNECTIVITY_PERCENTAGE_DEFAULT = "0.7";
    public static final String IS_CONNECTED_PROP = "synthetic_visibility_is_connected";
    public static final String IS_CONNECTED_DEFAULT = "true";
    private static final int SEED = 42;
    private final int numSats;
    private final int timeslots;
    private final double connectivityPercentage;
    private final boolean isConnected;
    private final Set<Pair<Integer, Integer>> visibilityMap;

    public SyntheticVisibilityMatrix(int numSats, int timeslots, double connectivityPercentage, boolean isConnected) {
        this.numSats = numSats;
        this.timeslots = timeslots;
        this.connectivityPercentage = connectivityPercentage;
        this.isConnected = isConnected;
        this.visibilityMap = generateMatrix();
    }

    public static void main(String[] args) {
        final int numSats = 10;
        final int timeslots = 5;
        final double connectivityPercentage = 0.7;
        final SyntheticVisibilityMatrix visibilityMatrix = new SyntheticVisibilityMatrix(numSats, timeslots, connectivityPercentage, true);
        System.out.println(visibilityMatrix);
    }

    private Set<Pair<Integer, Integer>> generateMatrix() {
        final int maxEdges = numSats * (numSats - 1) / 2;
        final int targetEdges = (int) Math.round(connectivityPercentage * maxEdges);
        final Random rand = new Random(SEED);
        final Set<Pair<Integer, Integer>> edges = new HashSet<>();
        if (isConnected) {
            for (int i = 0; i < numSats - 1; i++) {
                edges.add(new Pair<>(i, i + 1));
            }
        }
        while (edges.size() < targetEdges) {
            final int a = rand.nextInt(numSats);
            final int b = rand.nextInt(numSats);
            if (a != b) {
                final Pair<Integer, Integer> edge = a < b ? new Pair<>(a, b) : new Pair<>(b, a);
                edges.add(edge);
            }
        }
        return edges;
    }

    public boolean areVisible(int satA, int satB) {
        final Pair<Integer, Integer> edge = satA < satB ? new Pair<>(satA, satB) : new Pair<>(satB, satA);
        return visibilityMap.contains(edge);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < numSats; i++) {
            for (int j = i + 1; j < numSats; j++) {
                sb.append("  Satellite ").append(i);
                if (areVisible(i, j)) {
                    sb.append(" is visible to Satellite ");
                } else {
                    sb.append(" is NOT visible to Satellite ");
                }
                sb.append(j).append("\n");
            }
        }
        return sb.toString();
    }
}