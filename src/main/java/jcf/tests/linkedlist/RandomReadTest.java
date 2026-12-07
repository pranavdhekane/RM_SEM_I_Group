package jcf.tests.linkedlist;

import jcf.engine.CollectionTest;
import java.util.LinkedList;
import java.util.Random;

public class RandomReadTest implements CollectionTest {

    private LinkedList<Integer> list;
    private int[] indices;

    public int[] sizes() {
        return new int[]{100, 1_000, 5_000, 15_000};
    }

    public void setup(int n) {
        list = new LinkedList<>();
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
