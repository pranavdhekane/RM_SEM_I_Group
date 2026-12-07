package jcf.tests.treeset;

import jcf.engine.CollectionTest;
import java.util.Random;
import java.util.TreeSet;

public class AddAndContainsTest implements CollectionTest {

    private Integer[] keys;

    public String collection() {
        return "TreeSet";
    }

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
        var set = new TreeSet<Integer>();
        for (Integer k : keys) set.add(k);
        int hits = 0;
        for (Integer k : keys) {
            if (set.contains(k)) hits++;
        }
        if (hits != n) throw new AssertionError("Missing key");
        return set;
    }

    public boolean verify(int n, Object result) {
        var set = (TreeSet<?>) result;
        return set.size() == n && set.contains(0) && set.contains(n - 1);
    }
}
