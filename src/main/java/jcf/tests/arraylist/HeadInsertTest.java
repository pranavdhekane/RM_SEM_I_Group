package jcf.tests.arraylist;

import jcf.engine.CollectionTest;
import java.util.ArrayList;

public class HeadInsertTest implements CollectionTest {

    public int[] sizes() {
        return new int[]{100, 1_000, 5_000, 20_000};
    }

    public Object run(int n) {
        var list = new ArrayList<Integer>();
        for (int i = 0; i < n; i++) list.add(0, i);
        return list;
    }

    public boolean verify(int n, Object result) {
        var list = (ArrayList<?>) result;
        return list.size() == n && Integer.valueOf(n - 1).equals(list.get(0));
    }
}
