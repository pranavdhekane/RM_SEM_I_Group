# JCF Performance Benchmarking

Empirical benchmarking framework for comparing **time complexity**, **space complexity**, and **GC allocation** across Java Collections Framework implementations.

## Requirements
- **Java 17+** (verified with OpenJDK 17)
- No separate Maven install needed — uses the included Maven Wrapper (`.\mvnw.cmd` on Windows, `./mvnw` on macOS/Linux).

---

## Project Layout

```text
src/
├── main/java/jcf/
│   ├── engine/                     # One-time framework (no edits needed)
│   │   ├── CollectionTest.java     # Tiny test contract
│   │   └── Engine.java             # Auto-discovery + JMH + JOL + Big-O + JSON
│   └── tests/                      # Your tests (1 file = 1 test)
│       └── arraylist/
│           ├── AppendTest.java
│           ├── PreSizedAppendTest.java
│           ├── HeadInsertTest.java
│           ├── RandomReadTest.java
│           └── ShrinkWithoutTrimTest.java
└── test/java/jcf/
    └── VerifyAllTests.java         # Auto-runs JUnit checks on all tests
```

---

## How to Work Using This Project

Follow this workflow whenever you add a new scenario or a new Java collection:

1. **Create 1 test file** under `src/main/java/jcf/tests/<collection>/` (for example, `tests/linkedlist/HeadInsertTest.java` or `tests/hashmap/CollisionTest.java`) implementing `CollectionTest`.
   - You only write `run(int n)` and `verify(int n, Object result)` (plus optional `setup(int n)`, `sizes()`, or `spaceTarget(...)` if needed).
   - Never edit `engine/`, `VerifyAllTests.java`, or `pom.xml`.
2. **Verify correctness first (JUnit):**
   ```powershell
   .\mvnw.cmd test
   ```
   Make sure all dynamic checks pass before trusting any numbers.
3. **Do a fast smoke benchmark:**
   ```powershell
   .\mvnw.cmd compile exec:exec "-Djcf.filter=MyNewTest" "-Djcf.quick=true"
   ```
   Check the terminal summary and `results/logs.json` to confirm time, memory, and Big-O look reasonable.
4. **Collect final research data (full mode):**
   Close heavy background apps and run without `-Djcf.quick=true` so JMH uses multiple JVM forks and longer warmups:
   ```powershell
   .\mvnw.cmd compile exec:exec
   ```
5. **Analyze `results/results.json` for your paper:**
   Use the recorded `medianTimeNs`, `meanTimeNs`, `stdDevNs`, `timeErrorNs`, `timeRelErrorPercent`, `measurementQuality`, `gcAllocBytesPerOp`, `totalRetainedBytes`, `bytesPerElement`, `utilizationPercent`, `wastedSlotBytes`, `logLogSlope`, and `logLogRSquared` across sizes $N$ for data preparation, plots, and hypothesis testing. (If any row reports `HIGH_VARIANCE`, re-run with heavy background apps closed and without `-Djcf.quick=true`.)

---

## How to Run

### 1. Verify Correctness (JUnit)
```powershell
.\mvnw.cmd test
```

### 2. Run Full Benchmarks (Time + Space + JSON Export)
```powershell
.\mvnw.cmd compile exec:exec
```

### 3. Quick Mode & Filtering
Run faster iterations while testing new scenarios:
```powershell
.\mvnw.cmd compile exec:exec "-Djcf.quick=true"
```

Filter by collection, scenario, or class name:
```powershell
.\mvnw.cmd compile exec:exec "-Djcf.filter=ArrayList" "-Djcf.quick=true"
.\mvnw.cmd compile exec:exec "-Djcf.filter=AppendTest" "-Djcf.quick=true"
```

---

## Outputs (JSON)
Running `exec:exec` saves:
- `results/results.json` — Environment metadata, estimated Big-O (`estimatedTotalComplexity`, `estimatedPerElementComplexity`, `logLogSlope`, `logLogRSquared`), and per-size metrics (`meanTimeNs`, `medianTimeNs`, `stdDevNs`, `timeErrorNs`, `timeRelErrorPercent`, `measurementQuality`, `perElementNs`, `gcAllocBytesPerOp`, `totalRetainedBytes`, `bytesPerElement`, `backingCapacity`, `utilizationPercent`, `wastedSlotBytes`).
- `results/logs.json` — Timestamped JSON execution logs.

---

## Adding a New Test
Create **one** new `.java` file under `src/main/java/jcf/tests/<collection>/` (no edits to `engine/`, `VerifyAllTests.java`, or `pom.xml` needed). Collection and scenario names are inferred automatically from the folder and class name:

```java
package jcf.tests.arraylist;

import jcf.engine.CollectionTest;
import java.util.ArrayList;

public class MyNewTest implements CollectionTest {

    public Object run(int n) {
        var list = new ArrayList<Integer>();
        for (int i = 0; i < n; i++) list.add(i);
        return list;
    }

    public boolean verify(int n, Object result) {
        return ((ArrayList<?>) result).size() == n;
    }
}
```
Then run `.\mvnw.cmd test` or `.\mvnw.cmd compile exec:exec`.
