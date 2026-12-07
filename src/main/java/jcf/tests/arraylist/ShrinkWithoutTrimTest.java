package jcf.tests.arraylist;

import jcf.engine.CollectionTest;
import java.util.ArrayList;

public class ShrinkWithoutTrimTest implements CollectionTest {

    public Object run(int n) {
        var list = new ArrayList<Integer>(n);
        for (int i = 0; i < n; i++) list.add(i);

        int keep = Math.max(1, n / 10);
        for (int i = n - 1; i >= keep; i--) list.remove(i);
        return list;
    }

    public boolean verify(int n, Object result) {
        return ((ArrayList<?>) result).size() == Math.max(1, n / 10);
    }
}
