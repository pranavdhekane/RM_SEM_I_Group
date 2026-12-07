package jcf.tests.hashmap;

import jcf.engine.CollectionTest;
import java.util.HashMap;
import java.util.Random;

public class LookupTest implements CollectionTest {

    private HashMap<Integer, Integer> map;
    private Integer[] queries;

    public void setup(int n) {
        map = new HashMap<>((int) (n / 0.75f) + 1);
        queries = new Integer[n];
        var rng = new Random(42);
        for (int i = 0; i < n; i++) map.put(i, i);
        for (int i = 0; i < n; i++) queries[i] = rng.nextInt(n);
    }

    public Object run(int n) {
        long sum = 0;
        for (Integer q : queries) sum += map.get(q);
        return sum;
    }

    public Object spaceTarget(int n, Object result) {
        return map;
    }

    public boolean verify(int n, Object result) {
        return result instanceof Long sum && sum >= 0;
    }
}
