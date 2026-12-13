import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Hidden tests for Mock 5: WordCounter. Run with the run script, not by hand. */
public class GradingTests {

    /** Finds n words, one in each of n different stripes, starting from stripe 0. */
    static List<String> wordsInStripes(int n) {
        List<String> out = new ArrayList<>();
        for (int s = 0; s < n; s++) {
            for (int k = 0; ; k++) {
                String w = "w" + k;
                if (WordCounter.stripeOf(w) == s && !out.contains(w)) {
                    out.add(w);
                    break;
                }
            }
        }
        return out;
    }

    /** A word in the same stripe as w, but different from it. */
    static String sameStripeAs(String w) {
        for (int k = 0; ; k++) {
            String v = "x" + k;
            if (WordCounter.stripeOf(v) == WordCounter.stripeOf(w) && !v.equals(w)) {
                return v;
            }
        }
    }

    static void allFree(WordCounter c, List<String> words) {
        for (String w : words) {
            TestKit.check(!c.lockFor(w).isLocked(), "the lock of stripe " + WordCounter.stripeOf(w)
                    + " is still held (unlock in a finally block)");
        }
    }

    public static void main(String[] args) {
        String source = args.length > 0 ? args[0] : "src/WordCounter.java";
        System.out.println("Mock 5: WordCounter");
        List<String> w = wordsInStripes(WordCounter.STRIPES);   // w.get(i) is in stripe i

        TestKit.group("rules");
        TestKit.ruleCheck(source, new String[][] {
            {"\\bsynchronized\\b", "no synchronized"},
            {"new\\s+ReentrantLock\\s*\\([\\s\\S]*new\\s+ReentrantLock\\s*\\(|\\bReadWriteLock\\b|\\bSemaphore\\b|\\bConcurrentHashMap\\b",
                "no other locks or concurrent maps"},
        });

        TestKit.group("one thread");
        TestKit.test("a word never added counts 0", () -> {
            WordCounter c = new WordCounter();
            TestKit.eq(0, c.count("hello"), "count(\"hello\")");
            TestKit.eq(0, c.total(), "total()");
        });
        TestKit.test("add and count", () -> {
            WordCounter c = new WordCounter();
            c.add("the");
            c.add("cat");
            c.add("the");
            TestKit.eq(2, c.count("the"), "count(\"the\")");
            TestKit.eq(1, c.count("cat"), "count(\"cat\")");
            TestKit.eq(3, c.total(), "total()");
        });
        TestKit.test("addPair: words in different stripes", () -> {
            WordCounter c = new WordCounter();
            c.addPair(w.get(2), w.get(5));
            c.addPair(w.get(5), w.get(2));
            TestKit.eq(2, c.count(w.get(2)), "count of the first word");
            TestKit.eq(2, c.count(w.get(5)), "count of the second word");
            TestKit.eq(4, c.total(), "total()");
        });
        TestKit.test("addPair: the same word twice", () -> {
            WordCounter c = new WordCounter();
            c.addPair("echo", "echo");
            TestKit.eq(2, c.count("echo"), "count(\"echo\")");
            allFree(c, List.of("echo"));
        });
        TestKit.test("addPair: two words in the same stripe", () -> {
            WordCounter c = new WordCounter();
            String a = w.get(3);
            String b = sameStripeAs(a);
            c.addPair(a, b);
            TestKit.eq(1, c.count(a), "count of the first word");
            TestKit.eq(1, c.count(b), "count of the second word");
            allFree(c, List.of(a));
        });
        TestKit.test("every lock is free afterwards", () -> {
            WordCounter c = new WordCounter();
            for (String x : w) {
                c.add(x);
                c.count(x);
            }
            c.addPair(w.get(0), w.get(7));
            c.total();
            allFree(c, w);
        });

        TestKit.group("locks the right stripes");
        TestKit.test("add is not blocked by another stripe's lock", () -> {
            WordCounter c = new WordCounter();
            AtomicReference<Throwable> err = new AtomicReference<>();
            c.lockFor(w.get(1)).lock();
            try {
                Thread t = TestKit.startThread("add", () -> c.add(w.get(4)), err);
                TestKit.check(TestKit.finishes(t, 2000),
                        "add to stripe 4 waited while stripe 1 was locked: lock only the word's own stripe");
            } finally {
                c.lockFor(w.get(1)).unlock();
            }
        });
        TestKit.test("add and count wait for their own stripe's lock", () -> {
            WordCounter c = new WordCounter();
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread a;
            Thread b;
            c.lockFor(w.get(6)).lock();
            try {
                a = TestKit.startThread("add", () -> c.add(w.get(6)), err);
                b = TestKit.startThread("count", () -> c.count(w.get(6)), err);
                TestKit.check(!TestKit.finishes(a, 300), "add did not take its stripe's lock");
                TestKit.check(!TestKit.finishes(b, 100), "count did not take its stripe's lock");
            } finally {
                c.lockFor(w.get(6)).unlock();
            }
            TestKit.check(TestKit.finishes(a, 2000) && TestKit.finishes(b, 2000), "they never finished");
        });
        TestKit.test("total waits while any stripe is locked", () -> {
            WordCounter c = new WordCounter();
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread t;
            c.lockFor(w.get(7)).lock();
            try {
                t = TestKit.startThread("total", c::total, err);
                TestKit.check(!TestKit.finishes(t, 300),
                        "total() finished while stripe 7 was locked: it must hold every stripe's lock");
            } finally {
                c.lockFor(w.get(7)).unlock();
            }
            TestKit.check(TestKit.finishes(t, 2000), "total() never finished");
        });

        TestKit.group("many threads");
        TestKit.test("8 threads add: nothing lost", () -> {
            WordCounter c = new WordCounter();
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 20_000; k++) {
                    c.add(w.get(k % 8));
                }
            });
            for (String x : w) {
                TestKit.eq(20_000, c.count(x), "count of a word");
            }
            TestKit.eq(160_000, c.total(), "total()");
        });
        TestKit.test("total never sees half an addPair", 20_000, () -> {
            WordCounter c = new WordCounter();
            AtomicInteger writing = new AtomicInteger(6);
            AtomicReference<Integer> odd = new AtomicReference<>();
            TestKit.runThreads(8, i -> {
                if (i < 6) {
                    for (int k = 0; k < 30_000; k++) {
                        c.addPair(w.get(k % 8), w.get((k + 3 + i) % 8));
                    }
                    writing.decrementAndGet();
                } else {
                    while (writing.get() > 0) {
                        int t = c.total();
                        if (t % 2 != 0) {
                            odd.compareAndSet(null, t);
                        }
                    }
                }
            });
            TestKit.check(odd.get() == null, "total() returned " + odd.get()
                    + ", an odd number, while only addPair was running: it saw one word of a pair counted "
                    + "and not the other");
            TestKit.eq(360_000, c.total(), "total()");
        });
        TestKit.test("addPair in opposite orders does not deadlock", 15_000, () -> {
            WordCounter c = new WordCounter();
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 30_000; k++) {
                    if (i % 2 == 0) {
                        c.addPair(w.get(1), w.get(6));
                    } else {
                        c.addPair(w.get(6), w.get(1));
                    }
                }
            });
            TestKit.eq(240_000, c.count(w.get(1)), "count of the first word");
        });
        TestKit.test("addPair, add and total together do not deadlock", 20_000, () -> {
            WordCounter c = new WordCounter();
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 20_000; k++) {
                    switch (i % 4) {
                        case 0: c.addPair(w.get(k % 8), w.get((k * 5 + 1) % 8)); break;
                        case 1: c.addPair(w.get((k * 3 + 2) % 8), w.get(k % 8)); break;
                        case 2: c.add(w.get(k % 8)); break;
                        default: if (k % 10 == 0) { c.total(); } break;
                    }
                }
            });
            TestKit.eq(2 * 40_000 * 2 + 40_000, c.total(), "total()");
            allFree(c, w);
        });

        TestKit.report();
    }
}
