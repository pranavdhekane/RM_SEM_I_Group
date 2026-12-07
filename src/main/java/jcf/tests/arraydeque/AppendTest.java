package jcf.tests.arraydeque;

import jcf.engine.CollectionTest;
import java.util.ArrayDeque;

public class AppendTest implements CollectionTest {

    public Object run(int n) {
        var deque = new ArrayDeque<Integer>();
        for (int i = 0; i < n; i++) deque.addLast(i);
        return deque;
    }

    public boolean verify(int n, Object result) {
        var deque = (ArrayDeque<?>) result;
        return deque.size() == n && Integer.valueOf(n - 1).equals(deque.peekLast());
    }
}
