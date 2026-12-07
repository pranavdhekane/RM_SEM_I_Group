package jcf.engine;

import java.util.Locale;
import java.util.Map;

/**
 * Contract for any collection test under {@code jcf.tests.<collection>.*}.
 * Collection name and scenario name are automatically inferred from the package and class name.
 */
public interface CollectionTest {

    Map<String, String> KNOWN_COLLECTIONS = Map.ofEntries(
            Map.entry("arraylist", "ArrayList"),
            Map.entry("linkedlist", "LinkedList"),
            Map.entry("arraydeque", "ArrayDeque"),
            Map.entry("hashmap", "HashMap"),
            Map.entry("treemap", "TreeMap"),
            Map.entry("hashset", "HashSet"),
            Map.entry("treeset", "TreeSet"),
            Map.entry("linkedhashmap", "LinkedHashMap"),
            Map.entry("linkedhashset", "LinkedHashSet"),
            Map.entry("priorityqueue", "PriorityQueue"),
            Map.entry("concurrenthashmap", "ConcurrentHashMap"),
            Map.entry("copyonwritearraylist", "CopyOnWriteArrayList"),
            Map.entry("arrayblockingqueue", "ArrayBlockingQueue"),
            Map.entry("vector", "Vector"),
            Map.entry("stack", "Stack")
    );

    default String collection() {
        String pkg = getClass().getPackageName();
        String last = pkg.contains(".") ? pkg.substring(pkg.lastIndexOf('.') + 1) : pkg;
        String mapped = KNOWN_COLLECTIONS.get(last.toLowerCase(Locale.ROOT));
        if (mapped != null) return mapped;
        return last.isEmpty() ? "Unknown" : Character.toUpperCase(last.charAt(0)) + last.substring(1);
    }

    default String scenario() {
        String name = getClass().getSimpleName();
        return name.endsWith("Test") ? name.substring(0, name.length() - 4) : name;
    }

    default int[] sizes() {
        return new int[]{100, 1_000, 10_000, 100_000};
    }

    default void setup(int n) {}

    Object run(int n);

    default Object spaceTarget(int n, Object result) {
        return result;
    }

    boolean verify(int n, Object result);
}
