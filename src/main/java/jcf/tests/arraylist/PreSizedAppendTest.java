package jcf.tests.arraylist;

import jcf.engine.CollectionTest;
import java.util.ArrayList;

public class PreSizedAppendTest implements CollectionTest {

    public Object run(int n) {
        var list = new ArrayList<Integer>(n);
        for (int i = 0; i < n; i++) list.add(i);
        return list;
    }

    public boolean verify(int n, Object result) {
        var list = (ArrayList<?>) result;
        return list.size() == n && Integer.valueOf(n - 1).equals(list.get(n - 1));
    }
}
