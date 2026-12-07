package jcf.tests.arraylist;

import jcf.engine.CollectionTest;
import java.util.ArrayList;
import java.util.Random;

public class RandomReadTest implements CollectionTest {

    private ArrayList<Integer> list;
    private int[] indices;

    public void setup(int n) {
        list = new ArrayList<>(n);
        indices = new int[n];
        var rng = new Random(42);
        for (int i = 0; i < n; i++) {
            list.add(i);
            indices[i] = rng.nextInt(n);
        }
    }

    public Object run(int n) {
        long sum = 0;
        for (int idx : indices) sum += list.get(idx);
        return sum;
    }

    public Object spaceTarget(int n, Object result) {
        return list;
    }

    public boolean verify(int n, Object result) {
        return result instanceof Long sum && sum >= 0;
    }
}
