package jcf.tests.hashmap;

import jcf.engine.CollectionTest;
import java.util.HashMap;

public class HashCollisionTest implements CollectionTest {

    static final class CollidingKey implements Comparable<CollidingKey> {
        final int id;

        CollidingKey(int id) {
            this.id = id;
        }

        public int hashCode() {
            return 1; // Forces every entry into the same bucket (triggers treeification)
        }

        public boolean equals(Object o) {
            return o instanceof CollidingKey other && this.id == other.id;
        }

        public int compareTo(CollidingKey other) {
            return Integer.compare(this.id, other.id);
        }
    }

    private CollidingKey[] keys;

    public int[] sizes() {
        return new int[]{100, 1_000, 5_000, 20_000};
    }

    public void setup(int n) {
        keys = new CollidingKey[n];
        for (int i = 0; i < n; i++) keys[i] = new CollidingKey(i);
    }

    public Object run(int n) {
        var map = new HashMap<CollidingKey, Integer>();
        for (int i = 0; i < n; i++) map.put(keys[i], i);
        return map;
    }

    public boolean verify(int n, Object result) {
        var map = (HashMap<?, ?>) result;
        return map.size() == n && Integer.valueOf(n - 1).equals(map.get(keys[n - 1]));
    }
}
