package jcf.tests.treemap;

import jcf.engine.CollectionTest;
import java.util.TreeMap;

public class SortedInsertTest implements CollectionTest {

    private Integer[] keys;

    public void setup(int n) {
        keys = new Integer[n];
        for (int i = 0; i < n; i++) keys[i] = i;
    }

    public Object run(int n) {
        var map = new TreeMap<Integer, Integer>();
        for (Integer k : keys) map.put(k, k);
        return map;
    }

    public boolean verify(int n, Object result) {
        var map = (TreeMap<?, ?>) result;
        return map.size() == n && Integer.valueOf(n - 1).equals(map.lastKey());
    }
}
