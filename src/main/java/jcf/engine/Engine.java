package jcf.engine;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.profile.GCProfiler;
import org.openjdk.jmh.results.Result;
import org.openjdk.jmh.results.RunResult;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;
import org.openjdk.jol.info.GraphLayout;
import org.openjdk.jol.vm.VM;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * One-time benchmark engine: auto-discovers tests under {@code jcf.tests.*},
 * verifies correctness, measures JMH time + JOL space, fits Big-O, and writes JSON.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
public class Engine {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

    @State(Scope.Thread)
    public static class JmhState {
        @Param({""})
        public String testClass;

        @Param({"0"})
        public int n;

        CollectionTest test;

        @Setup(Level.Trial)
        public void init() throws Exception {
            test = (CollectionTest) Class.forName(testClass).getDeclaredConstructor().newInstance();
            test.setup(n);
        }
    }

    @Benchmark
    public void execute(JmhState state, Blackhole bh) {
        bh.consume(state.test.run(state.n));
    }

    public static void main(String[] args) throws Exception {
        String filter = args.length > 0 ? args[0].toLowerCase(Locale.ROOT)
                : System.getProperty("jcf.filter", "").toLowerCase(Locale.ROOT);
        boolean quick = Boolean.parseBoolean(System.getProperty("jcf.quick", "false"));

        List<CollectionTest> tests = discoverTests().stream()
                .filter(t -> filter.isEmpty()
                        || t.collection().toLowerCase(Locale.ROOT).contains(filter)
                        || t.scenario().toLowerCase(Locale.ROOT).contains(filter)
                        || t.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains(filter)
                        || t.getClass().getName().toLowerCase(Locale.ROOT).contains(filter))
                .toList();

        List<Map<String, Object>> logs = new ArrayList<>();
        List<Map<String, Object>> reports = new ArrayList<>();
        log(logs, "INFO", null, null, null, "Discovered " + tests.size() + " test(s)" + (quick ? " [quick]" : ""));

        Path resultsPath = Path.of("results", "results.json");
        Path logsPath = Path.of("results", "logs.json");

        try {
            for (CollectionTest test : tests) {
                System.out.printf("%n=== %s :: %s ===%n", test.collection(), test.scenario());
                List<Map<String, Object>> rows = new ArrayList<>();
                List<Integer> sizes = new ArrayList<>();
                List<Double> times = new ArrayList<>();

                for (int n : test.sizes()) {
                    try {
                        test.setup(n);
                        Object sample = test.run(n);
                        if (!test.verify(n, sample)) {
                            throw new IllegalStateException("Verification failed for " + test.scenario() + " at n=" + n);
                        }

                        SpaceMetrics space = measureSpace(test.spaceTarget(n, sample), n);
                        sample = null;

                        JmhMetrics time = runJmh(test.getClass().getName(), n, quick);
                        sizes.add(n);
                        times.add(time.medianNs());

                        double relErr = time.meanNs() > 0 ? time.errNs() * 100.0 / time.meanNs() : 0.0;
                        String quality = relErr <= 35.0 ? "OK" : "HIGH_VARIANCE";
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("n", n);
                        row.put("meanTimeNs", round2(time.meanNs()));
                        row.put("medianTimeNs", round2(time.medianNs()));
                        row.put("stdDevNs", round2(time.stdDevNs()));
                        row.put("timeErrorNs", round2(time.errNs()));
                        row.put("timeRelErrorPercent", round2(relErr));
                        row.put("measurementQuality", quality);
                        row.put("perElementNs", round2(n > 0 ? time.meanNs() / n : time.meanNs()));
                        row.put("gcAllocBytesPerOp", round2(time.allocBytes()));
                        row.put("activeElements", space.activeElements());
                        row.put("totalRetainedBytes", space.totalBytes());
                        row.put("bytesPerElement", round2(space.bytesPerElement()));
                        row.put("backingCapacity", space.backingCapacity());
                        row.put("utilizationPercent", space.utilization() == null ? null : round2(space.utilization()));
                        row.put("wastedSlotBytes", space.wastedBytes());
                        rows.add(row);

                        String line = String.format("n=%-7d | median=%.1f ns | mean=%.1f +/- %.1f ns (%.1f%%) | alloc=%.0f B | space=%d B (%.1f B/elem) [%s]",
                                n, time.medianNs(), time.meanNs(), time.errNs(), relErr, time.allocBytes(),
                                space.totalBytes(), space.bytesPerElement(), quality);
                        System.out.println("  " + line);
                        log(logs, "OK".equals(quality) ? "INFO" : "WARN", test.collection(), test.scenario(), n, line);
                    } catch (Exception e) {
                        log(logs, "ERROR", test.collection(), test.scenario(), n, e.toString());
                        throw e;
                    }
                }

                Complexity complex = estimateComplexity(sizes, times);
                Map<String, Object> report = new LinkedHashMap<>();
                report.put("collection", test.collection());
                report.put("scenario", test.scenario());
                report.put("estimatedTotalComplexity", complex.total());
                report.put("estimatedPerElementComplexity", complex.perElement());
                report.put("logLogSlope", complex.slope());
                report.put("logLogRSquared", complex.rSquared());
                report.put("measurements", rows);
                reports.add(report);

                System.out.printf("  -> Big-O: total=%s, per-item=%s (slope=%.3f, R^2=%.3f)%n",
                        complex.total(), complex.perElement(), complex.slope(), complex.rSquared());
            }

            writeJson(resultsPath, buildResultsPayload(reports, quick));
            System.out.println("\nSaved -> " + resultsPath.toAbsolutePath());
        } finally {
            writeJson(logsPath, Map.of("generatedAt", Instant.now().toString(), "entries", logs));
            System.out.println("Logs  -> " + logsPath.toAbsolutePath());
        }
    }

    // --- Discovery ---

    public static List<CollectionTest> discoverTests() {
        String pkg = "jcf.tests";
        String pkgPath = pkg.replace('.', '/');
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        Set<String> names = new LinkedHashSet<>();

        try {
            Enumeration<URL> urls = cl.getResources(pkgPath);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                if ("file".equals(url.getProtocol())) {
                    Path root = Path.of(url.toURI());
                    try (Stream<Path> walk = Files.walk(root)) {
                        walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".class"))
                            .forEach(p -> {
                                String rel = root.relativize(p).toString();
                                if (!rel.contains("$")) {
                                    names.add(pkg + "." + rel.substring(0, rel.length() - 6)
                                            .replace(File.separatorChar, '.').replace('/', '.'));
                                }
                            });
                    }
                } else if ("jar".equals(url.getProtocol())) {
                    try (JarFile jar = ((JarURLConnection) url.openConnection()).getJarFile()) {
                        Enumeration<JarEntry> entries = jar.entries();
                        while (entries.hasMoreElements()) {
                            String entry = entries.nextElement().getName();
                            if (entry.startsWith(pkgPath) && entry.endsWith(".class") && !entry.contains("$")) {
                                names.add(entry.substring(0, entry.length() - 6).replace('/', '.'));
                            }
                        }
                    }
                }
            }

            List<CollectionTest> out = new ArrayList<>();
            for (String name : names) {
                Class<?> cls = Class.forName(name);
                if (!cls.isInterface() && !Modifier.isAbstract(cls.getModifiers())
                        && CollectionTest.class.isAssignableFrom(cls)) {
                    out.add((CollectionTest) cls.getDeclaredConstructor().newInstance());
                }
            }
            out.sort(Comparator.comparing(CollectionTest::collection).thenComparing(CollectionTest::scenario));
            return out;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to discover tests under " + pkg, e);
        }
    }

    // --- Space (JOL) ---

    public record SpaceMetrics(int activeElements, long totalBytes, double bytesPerElement,
                               Integer backingCapacity, Double utilization, Long wastedBytes) {}

    public static SpaceMetrics measureSpace(Object target, int fallbackCount) {
        if (target == null) return new SpaceMetrics(0, 0L, 0.0, null, null, null);

        long total = GraphLayout.parseInstance(target).totalSize();
        int active = target instanceof Collection<?> c ? c.size()
                : target instanceof Map<?, ?> m ? m.size()
                : target.getClass().isArray() ? Array.getLength(target)
                : fallbackCount;
        double perElem = active > 0 ? (double) total / active : (double) total;

        Integer cap = findBackingCapacity(target, 0);
        Double util = cap != null && cap > 0 ? Math.min(100.0, active * 100.0 / cap) : null;
        int slotBytes = Math.max(1, VM.current().arrayIndexScale("java.lang.Object"));
        Long wasted = cap != null && cap > 0 ? (long) Math.max(0, cap - active) * slotBytes : null;
        return new SpaceMetrics(active, total, perElem, cap, util, wasted);
    }

    private static final String[] BACKING_ARRAY_FIELDS = {"elementData", "elements", "table", "queue", "items"};
    private static final String[] WRAPPER_FIELDS = {"map", "m", "c", "list", "q"};

    private static Integer findBackingCapacity(Object target, int depth) {
        if (target == null || depth > 1) return null;
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (String field : BACKING_ARRAY_FIELDS) {
                try {
                    Field f = c.getDeclaredField(field);
                    f.setAccessible(true);
                    Object arr = f.get(target);
                    if (arr != null && arr.getClass().isArray()) return Array.getLength(arr);
                } catch (Exception ignored) {}
            }
        }
        if (depth == 0) {
            for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (String field : WRAPPER_FIELDS) {
                    try {
                        Field f = c.getDeclaredField(field);
                        f.setAccessible(true);
                        Integer innerCap = findBackingCapacity(f.get(target), depth + 1);
                        if (innerCap != null) return innerCap;
                    } catch (Exception ignored) {}
                }
            }
        }
        return null;
    }

    // --- Time (JMH) & Complexity ---

    private record JmhMetrics(double meanNs, double medianNs, double stdDevNs, double errNs, double allocBytes) {}
    private record Complexity(String total, String perElement, double slope, double rSquared) {}

    private static JmhMetrics runJmh(String testClass, int n, boolean quick) throws Exception {
        Options opt = new OptionsBuilder()
                .include(Engine.class.getSimpleName() + "\\.execute")
                .param("testClass", testClass)
                .param("n", String.valueOf(n))
                .forks(quick ? 1 : 2)
                .warmupIterations(quick ? 4 : 5)
                .warmupTime(TimeValue.milliseconds(quick ? 200 : 400))
                .measurementIterations(quick ? 5 : 6)
                .measurementTime(TimeValue.milliseconds(quick ? 250 : 500))
                .addProfiler(GCProfiler.class)
                .jvmArgsAppend(jmhJvmArgs())
                .shouldDoGC(true)
                .build();

        RunResult r = new Runner(opt).run().iterator().next();
        Result<?> primary = r.getPrimaryResult();
        Result<?> gc = r.getSecondaryResults().get("gc.alloc.rate.norm");
        double err = Double.isNaN(primary.getScoreError()) ? 0.0 : primary.getScoreError();
        double median = primary.getStatistics().getPercentile(50);
        double stdDev = primary.getStatistics().getStandardDeviation();
        return new JmhMetrics(primary.getScore(), median, stdDev, err, gc != null ? gc.getScore() : 0.0);
    }

    /** Appends heap stabilization and JDK-version-appropriate flags so JMH forks run cleanly. */
    private static String[] jmhJvmArgs() {
        List<String> existing = ManagementFactory.getRuntimeMXBean().getInputArguments();
        List<String> args = new ArrayList<>();
        if (existing.stream().noneMatch(a -> a.startsWith("-Xms"))) {
            args.add("-Xms512m");
        }
        if (existing.stream().noneMatch(a -> a.startsWith("-Xmx"))) {
            args.add("-Xmx2g");
        }
        args.add("--add-opens");
        args.add("java.base/java.util=ALL-UNNAMED");
        args.add("--add-opens");
        args.add("java.base/java.lang=ALL-UNNAMED");

        int feature = Runtime.version().feature();
        if (feature >= 21 && !existing.contains("-XX:+EnableDynamicAgentLoading")) {
            args.add("-XX:+EnableDynamicAgentLoading");
        }
        if (feature >= 22 && !existing.contains("--enable-native-access=ALL-UNNAMED")) {
            args.add("--enable-native-access=ALL-UNNAMED");
        }
        if (feature >= 24 && !existing.contains("--sun-misc-unsafe-memory-access=allow")) {
            args.add("--sun-misc-unsafe-memory-access=allow");
        }
        return args.toArray(String[]::new);
    }

    private static Complexity estimateComplexity(List<Integer> sizes, List<Double> times) {
        if (sizes.size() < 2) return new Complexity("InsufficientData", "InsufficientData", 0.0, 1.0);

        List<Integer> fitSizes = new ArrayList<>();
        List<Double> fitTimes = new ArrayList<>();
        for (int i = 0; i < sizes.size(); i++) {
            if (sizes.get(i) >= 1000) {
                fitSizes.add(sizes.get(i));
                fitTimes.add(times.get(i));
            }
        }
        if (fitSizes.size() < 3) {
            fitSizes = sizes;
            fitTimes = times;
        }

        double sumX = 0, sumY = 0;
        for (int i = 0; i < fitSizes.size(); i++) {
            sumX += Math.log(fitSizes.get(i));
            sumY += Math.log(Math.max(1e-9, fitTimes.get(i)));
        }
        double meanX = sumX / fitSizes.size(), meanY = sumY / fitSizes.size();
        double num = 0, den = 0;
        for (int i = 0; i < fitSizes.size(); i++) {
            double dx = Math.log(fitSizes.get(i)) - meanX;
            double dy = Math.log(Math.max(1e-9, fitTimes.get(i))) - meanY;
            num += dx * dy;
            den += dx * dx;
        }
        double slope = den == 0 ? 0.0 : num / den;
        double intercept = meanY - slope * meanX;
        double ssTot = 0, ssRes = 0;
        for (int i = 0; i < fitSizes.size(); i++) {
            double x = Math.log(fitSizes.get(i));
            double y = Math.log(Math.max(1e-9, fitTimes.get(i)));
            double dy = y - meanY;
            double pred = intercept + slope * x;
            ssTot += dy * dy;
            ssRes += (y - pred) * (y - pred);
        }
        double rSquared = ssTot == 0 ? 1.0 : Math.max(0.0, 1.0 - ssRes / ssTot);
        String[] pair = classifyPair(slope);
        return new Complexity(pair[0], pair[1], round3(slope), round3(rSquared));
    }

    private static String[] classifyPair(double s) {
        if (s < 0.15) return new String[]{"O(1)", "O(1)"};
        if (s < 0.55) return new String[]{"O(log n)", "O(1)"};
        if (s < 1.15) return new String[]{"O(n)", "O(1)"};
        if (s < 1.55) return new String[]{"O(n log n)", "O(log n)"};
        if (s < 2.40) return new String[]{"O(n^2)", "O(n)"};
        return new String[]{"O(n^k)", "O(n^(k-1))"};
    }

    private static double round3(double v) {
        return round(v, 1000.0);
    }

    // --- JSON & Logs ---

    private static Map<String, Object> buildResultsPayload(List<Map<String, Object>> reports, boolean quick) {
        Map<String, Object> env = new LinkedHashMap<>();
        env.put("javaVersion", System.getProperty("java.version"));
        env.put("osName", System.getProperty("os.name"));
        env.put("osArch", System.getProperty("os.arch"));
        env.put("cpuCores", Runtime.getRuntime().availableProcessors());
        env.put("maxHeapMB", Runtime.getRuntime().maxMemory() / (1024 * 1024));
        env.put("mode", quick ? "quick" : "full");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("generatedAt", Instant.now().toString());
        out.put("environment", env);
        out.put("benchmarks", reports);
        return out;
    }

    private static void writeJson(Path path, Object payload) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(payload), StandardCharsets.UTF_8);
    }

    private static void log(List<Map<String, Object>> logs, String level,
                            String collection, String scenario, Integer n, String msg) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", Instant.now().toString());
        entry.put("level", level);
        entry.put("collection", collection);
        entry.put("scenario", scenario);
        entry.put("n", n);
        entry.put("message", msg);
        logs.add(entry);
    }

    private static double round2(double v) {
        return round(v, 100.0);
    }

    private static double round(double v, double scale) {
        return Double.isNaN(v) || Double.isInfinite(v) ? 0.0 : Math.round(v * scale) / scale;
    }
}
