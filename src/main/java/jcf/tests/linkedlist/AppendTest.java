package jcf.tests.linkedlist;

import jcf.engine.CollectionTest;
import java.util.LinkedList;

public class AppendTest implements CollectionTest {

    public Object run(int n) {
        var list = new LinkedList<Integer>();
        for (int i = 0; i < n; i++) list.add(i);
        return list;
    }

    public boolean verify(int n, Object result) {
        var list = (LinkedList<?>) result;
        return list.size() == n && Integer.valueOf(n - 1).equals(list.getLast());
    }
}
