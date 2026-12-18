package pt.unl.fct.di.novasys.utils;

import pt.unl.fct.di.novasys.network.data.Host;

import java.util.*;

public final class HostSetUtils {
    private static final Random random = new Random();

    private HostSetUtils() {
    }

    public static Set<Host> getRandomSubset(Set<Host> set, int size, Host exclude) {
        if (set == null || set.isEmpty() || size <= 0) {
            return Collections.emptySet();
        }
        final List<Host> list = new ArrayList<>(set);
        if (exclude != null) {
            list.remove(exclude);
        }
        Collections.shuffle(list);
        return new HashSet<>(list.subList(0, Math.min(size, list.size())));
    }

    public static Host getRandom(Set<Host> set) {
        if (set == null || set.isEmpty()) {
            return null;
        }
        final List<Host> list = new ArrayList<>(set);
        return list.get(random.nextInt(list.size()));
    }
}