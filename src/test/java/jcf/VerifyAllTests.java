package jcf;

import jcf.engine.CollectionTest;
import jcf.engine.Engine;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Automatically verifies every test discovered under {@code jcf.tests.*}.
 */
class VerifyAllTests {

    @TestFactory
    Stream<DynamicTest> verifyAll() {
        List<CollectionTest> tests = Engine.discoverTests();
        assertFalse(tests.isEmpty(), "No tests found under jcf.tests");

        return tests.stream().flatMap(t -> Arrays.stream(t.sizes()).mapToObj(n ->
                DynamicTest.dynamicTest(t.collection() + " :: " + t.scenario() + " (n=" + n + ")", () -> {
                    t.setup(n);
                    Object result = t.run(n);
                    assertTrue(t.verify(n, result), "verify() failed for " + t.scenario() + " at n=" + n);
                    Engine.SpaceMetrics space = Engine.measureSpace(t.spaceTarget(n, result), n);
                    assertTrue(space.totalBytes() > 0, "Expected positive retained bytes for " + t.scenario());
                    if (space.backingCapacity() != null) {
                        assertTrue(space.utilization() != null && space.utilization() >= 0.0 && space.utilization() <= 100.0,
                                "Invalid utilization for " + t.scenario());
                        assertTrue(space.wastedBytes() != null && space.wastedBytes() >= 0 && space.wastedBytes() <= space.totalBytes(),
                                "wastedBytes out of bounds for " + t.scenario());
                    }
                })
        ));
    }
}
