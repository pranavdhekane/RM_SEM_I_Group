package jcf.tests.treemap;

import jcf.engine.CollectionTest;
import java.util.Random;
import java.util.TreeMap;

public class PutTest implements CollectionTest {

    private Integer[] keys;

    public void setup(int n) {
        keys = new Integer[n];
        for (int i = 0; i < n; i++) keys[i] = i;
        var rng = new Random(42);
        for (int i = n - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            Integer tmp = keys[i];
            keys[i] = keys[j];
            keys[j] = tmp;
        }
    }

    public Object run(int n) {
        var map = new TreeMap<Integer, Integer>();
        for (Integer k : keys) map.put(k, k);
        return map;
    }

    public boolean verify(int n, Object result) {
        var map = (TreeMap<?, ?>) result;
        return map.size() == n && Integer.valueOf(0).equals(map.firstKey());
    }
}
