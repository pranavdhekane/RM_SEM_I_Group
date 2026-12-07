package jcf.tests.hashmap;

import jcf.engine.CollectionTest;
import java.util.HashMap;
import java.util.Random;

public class PreSizedPutTest implements CollectionTest {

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
        var map = new HashMap<Integer, Integer>((int) (n / 0.75f) + 1);
        for (Integer k : keys) map.put(k, k);
        return map;
    }

    public boolean verify(int n, Object result) {
        var map = (HashMap<?, ?>) result;
        return map.size() == n && Integer.valueOf(n - 1).equals(map.get(n - 1));
    }
}
