import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A tiny test harness for concurrent code. Plain Java, no libraries, so it
 * runs anywhere with a JDK (17 or newer).
 *
 * Every test runs in its own thread with a time limit. If the time runs out,
 * the harness asks the JVM whether threads are deadlocked on monitors or
 * Locks, and says so. Passing these tests does not prove code is
 * thread-safe: a race that never happened during the run goes unnoticed.
 */
public final class TestKit {

    private TestKit() { }

    /** A test body; it may throw anything. */
    @FunctionalInterface
    public interface Body { void run() throws Throwable; }

    /** Code run by each worker thread; i is the worker's number, 0 to n - 1. */
    @FunctionalInterface
    public interface Worker { void run(int i) throws Throwable; }

    private static int total = 0;
    private static int passed = 0;
    private static final List<String> FAILED = new ArrayList<>();
    private static String group = "";

    /** Starts a group of tests (printed as a heading). */
    public static void group(String name) {
        group = name;
        System.out.println();
        System.out.println("== " + name);
    }

    /** Runs one test with a time limit in milliseconds. */
    public static void test(String name, long timeoutMs, Body body) {
        total++;
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread t = new Thread(() -> {
            try {
                body.run();
            } catch (Throwable e) {
                error.set(e);
            }
        }, "test: " + name);
        t.setDaemon(true);
        long start = System.nanoTime();
        t.start();
        try {
            t.join(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        String result;
        if (t.isAlive()) {
            String dead = deadlockReport();
            result = dead != null
                    ? "DEADLOCK: " + dead
                    : "TIMED OUT after " + timeoutMs + " ms (an infinite loop, a thread"
                      + " that never gives a lock back, or a deadlock the JVM cannot see)";
        } else if (error.get() != null) {
            Throwable e = error.get();
            result = e instanceof AssertionError
                    ? e.getMessage()
                    : "threw " + e.getClass().getName()
                      + (e.getMessage() == null ? "" : ": " + e.getMessage());
        } else {
            result = null;
        }
        if (result == null) {
            passed++;
            System.out.printf("  PASS  %s  (%d ms)%n", name, ms);
        } else {
            FAILED.add(group + " / " + name);
            System.out.printf("  FAIL  %s%n        %s%n", name, result);
        }
    }

    /** Runs a test with the default time limit of 10 seconds. */
    public static void test(String name, Body body) {
        test(name, 10_000, body);
    }

    /** Fails the current test with message unless cond is true. */
    public static void check(boolean cond, String message) {
        if (!cond) {
            throw new AssertionError(message);
        }
    }

    /** Fails the current test unless expected equals actual. */
    public static void eq(Object expected, Object actual, String what) {
        boolean same = expected == null ? actual == null : expected.equals(actual);
        if (!same) {
            throw new AssertionError(what + ": expected " + expected + " but got " + actual);
        }
    }

    /** Fails the current test unless r throws an exception of the given class. */
    public static void expectThrows(Class<? extends Throwable> kind, Body r, String what) {
        try {
            r.run();
        } catch (Throwable e) {
            if (kind.isInstance(e)) {
                return;
            }
            throw new AssertionError(what + ": expected " + kind.getSimpleName()
                    + " but got " + e.getClass().getSimpleName());
        }
        throw new AssertionError(what + ": expected " + kind.getSimpleName()
                + " but nothing was thrown");
    }

    /**
     * Starts n threads that all begin at the same moment, waits for all of
     * them, and rethrows the first exception any of them threw.
     */
    public static void runThreads(int n, Worker w) throws Throwable {
        CountDownLatch go = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread[] ts = new Thread[n];
        for (int i = 0; i < n; i++) {
            final int id = i;
            ts[i] = new Thread(() -> {
                try {
                    go.await();
                    w.run(id);
                } catch (Throwable e) {
                    error.compareAndSet(null, e);
                }
            }, "worker-" + i);
            ts[i].setDaemon(true);
            ts[i].start();
        }
        go.countDown();
        for (Thread t : ts) {
            t.join();
        }
        if (error.get() != null) {
            throw error.get();
        }
    }

    /** Starts r in a new daemon thread and returns the thread. */
    public static Thread startThread(String name, Body r, AtomicReference<Throwable> error) {
        Thread t = new Thread(() -> {
            try {
                r.run();
            } catch (Throwable e) {
                if (error != null) {
                    error.compareAndSet(null, e);
                }
            }
        }, name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    /** Sleeps without a checked exception. */
    public static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Waits up to ms for t to finish; returns whether it finished. */
    public static boolean finishes(Thread t, long ms) throws InterruptedException {
        t.join(ms);
        return !t.isAlive();
    }

    /**
     * Rule check on a source file: comments and string literals are removed,
     * then each forbidden pattern is searched for. Prints a warning for each
     * one found and returns how many rules were broken. A broken rule is
     * reported as a failed test, like the post-quiz rule check would.
     */
    public static void ruleCheck(String sourcePath, String[][] rules) {
        String src;
        try {
            src = Files.readString(Path.of(sourcePath), StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("  (rule check skipped: cannot read " + sourcePath + ")");
            return;
        }
        String code = stripCommentsAndStrings(src);
        for (String[] rule : rules) {
            total++;
            Matcher m = Pattern.compile(rule[0]).matcher(code);
            if (m.find()) {
                int line = code.substring(0, m.start()).split("\n", -1).length;
                FAILED.add("rules / " + rule[1]);
                System.out.printf("  FAIL  rule: %s%n        found \"%s\" on line %d%n",
                        rule[1], m.group().trim(), line);
            } else {
                passed++;
                System.out.printf("  PASS  rule: %s%n", rule[1]);
            }
        }
    }

    static String stripCommentsAndStrings(String s) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '/') {
                while (i < s.length() && s.charAt(i) != '\n') {
                    i++;
                }
            } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '*') {
                int end = s.indexOf("*/", i + 2);
                int stop = end < 0 ? s.length() : end + 2;
                for (int k = i; k < stop; k++) {
                    out.append(s.charAt(k) == '\n' ? '\n' : ' ');
                }
                i = stop;
            } else if (c == '"' || c == '\'') {
                out.append(c);
                i++;
                while (i < s.length() && s.charAt(i) != c && s.charAt(i) != '\n') {
                    if (s.charAt(i) == '\\') {
                        i++;
                    }
                    i++;
                }
                out.append(c);
                i++;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static String deadlockReport() {
        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        long[] ids = mx.findDeadlockedThreads();
        if (ids == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder("these threads are each waiting for a lock another one holds:");
        for (ThreadInfo info : mx.getThreadInfo(ids)) {
            if (info != null) {
                sb.append("\n          ").append(info.getThreadName())
                  .append(" waits for ").append(info.getLockName())
                  .append(", held by ").append(info.getLockOwnerName());
            }
        }
        return sb.toString();
    }

    /** Prints the score and exits (exiting also stops any stuck threads). */
    public static void report() {
        System.out.println();
        System.out.println("==================================================");
        System.out.printf("Score: %d / %d tests passed (%d%%)%n", passed, total,
                total == 0 ? 0 : Math.round(100.0 * passed / total));
        if (!FAILED.isEmpty()) {
            System.out.println("Failed:");
            for (String f : FAILED) {
                System.out.println("  - " + f);
            }
        }
        System.out.println("Passing does not prove your code is thread-safe; it only means no");
        System.out.println("problem showed up in this run. Run it a few times.");
        System.out.flush();
        System.exit(FAILED.isEmpty() ? 0 : 1);
    }
}
