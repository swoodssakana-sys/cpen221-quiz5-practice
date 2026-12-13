import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

/** Hidden tests for Mock 4: Kitchen. Run with the run script, not by hand. */
public class GradingTests {

    static final List<String> TOOLS = List.of("board", "knife", "oven", "pan", "pot", "wok");

    static void allFree(Kitchen k, String when) {
        for (String t : TOOLS) {
            ReentrantLock l = k.lockOf(t);
            TestKit.check(!l.isLocked(), "the " + t + " is still locked " + when);
        }
    }

    public static void main(String[] args) {
        String source = args.length > 0 ? args[0] : "src/Kitchen.java";
        System.out.println("Mock 4: Kitchen");

        TestKit.group("rules");
        TestKit.ruleCheck(source, new String[][] {
            {"\\bsynchronized\\b", "no synchronized"},
            {"new\\s+ReentrantLock\\s*\\([\\s\\S]*new\\s+ReentrantLock\\s*\\(|\\bReadWriteLock\\b|\\bSemaphore\\b", "no extra locks (only the tools' locks)"},
        });

        TestKit.group("one thread");
        TestKit.test("cook runs the recipe and frees the tools", () -> {
            Kitchen k = new Kitchen(TOOLS);
            AtomicInteger ran = new AtomicInteger();
            k.cook(List.of("pan", "knife"), ran::incrementAndGet);
            TestKit.eq(1, ran.get(), "times the recipe ran");
            TestKit.eq(1, k.mealsCooked(), "mealsCooked()");
            allFree(k, "after cook");
        });
        TestKit.test("the recipe runs while holding every tool it needs", () -> {
            Kitchen k = new Kitchen(TOOLS);
            AtomicBoolean ok = new AtomicBoolean(false);
            k.cook(List.of("wok", "board", "oven"), () -> ok.set(
                    k.lockOf("wok").isHeldByCurrentThread()
                    && k.lockOf("board").isHeldByCurrentThread()
                    && k.lockOf("oven").isHeldByCurrentThread()
                    && !k.lockOf("pan").isLocked()));
            TestKit.check(ok.get(), "while the recipe ran, this thread did not hold exactly wok, board and oven");
        });
        TestKit.test("a recipe that throws: tools are freed and the exception propagates", () -> {
            Kitchen k = new Kitchen(TOOLS);
            TestKit.expectThrows(IllegalStateException.class,
                    () -> k.cook(List.of("pot", "pan"), () -> { throw new IllegalStateException("burnt"); }),
                    "cook with a recipe that throws");
            allFree(k, "after the recipe threw (unlock in a finally block)");
            TestKit.eq(0, k.mealsCooked(), "mealsCooked() (a recipe that threw does not count)");
        });
        TestKit.test("unknown or repeated tools are rejected before taking any tool", () -> {
            Kitchen k = new Kitchen(TOOLS);
            AtomicInteger ran = new AtomicInteger();
            TestKit.expectThrows(IllegalArgumentException.class,
                    () -> k.cook(List.of("knife", "spoon"), ran::incrementAndGet), "cook with an unknown tool");
            TestKit.expectThrows(IllegalArgumentException.class,
                    () -> k.cook(List.of("pan", "pan"), ran::incrementAndGet), "cook with a tool twice");
            TestKit.expectThrows(IllegalArgumentException.class,
                    () -> k.tryCook(List.of("spoon"), ran::incrementAndGet), "tryCook with an unknown tool");
            TestKit.eq(0, ran.get(), "times the recipe ran");
            allFree(k, "after the rejected calls");
        });
        TestKit.test("tryCook when every tool is free", () -> {
            Kitchen k = new Kitchen(TOOLS);
            AtomicInteger ran = new AtomicInteger();
            TestKit.eq(true, k.tryCook(List.of("oven", "pot"), ran::incrementAndGet), "tryCook(oven, pot)");
            TestKit.eq(1, ran.get(), "times the recipe ran");
            TestKit.eq(1, k.mealsCooked(), "mealsCooked()");
            allFree(k, "after tryCook");
        });
        TestKit.test("cook with no tools just runs the recipe", () -> {
            Kitchen k = new Kitchen(TOOLS);
            AtomicInteger ran = new AtomicInteger();
            k.cook(List.of(), ran::incrementAndGet);
            TestKit.eq(1, ran.get(), "times the recipe ran");
        });

        TestKit.group("another thread holds a tool");
        TestKit.test("tryCook does not wait, does not run, and gives back what it took", () -> {
            Kitchen k = new Kitchen(TOOLS);
            CountDownLatch holding = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread holder = TestKit.startThread("holder", () -> {
                k.lockOf("pot").lock();
                try {
                    holding.countDown();
                    release.await();
                } finally {
                    k.lockOf("pot").unlock();
                }
            }, err);
            holding.await();
            AtomicInteger ran = new AtomicInteger();
            long t0 = System.nanoTime();
            boolean got = k.tryCook(List.of("board", "knife", "pot", "wok"), ran::incrementAndGet);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            release.countDown();
            holder.join();
            TestKit.eq(false, got, "tryCook while another thread holds the pot");
            TestKit.eq(0, ran.get(), "times the recipe ran");
            TestKit.check(ms < 500, "tryCook waited " + ms + " ms: it must never wait for a tool");
            for (String t : List.of("board", "knife", "wok")) {
                TestKit.check(!k.lockOf(t).isLocked(), "tryCook kept the " + t + " after failing");
            }
        });
        TestKit.test("cook waits for a tool another thread holds", () -> {
            Kitchen k = new Kitchen(TOOLS);
            CountDownLatch holding = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread holder = TestKit.startThread("holder", () -> {
                k.lockOf("knife").lock();
                try {
                    holding.countDown();
                    release.await();
                } finally {
                    k.lockOf("knife").unlock();
                }
            }, err);
            holding.await();
            AtomicInteger ran = new AtomicInteger();
            Thread cook = TestKit.startThread("cook", () -> k.cook(List.of("board", "knife"), ran::incrementAndGet), err);
            TestKit.check(!TestKit.finishes(cook, 300), "cook finished while another thread held the knife");
            TestKit.eq(0, ran.get(), "times the recipe ran while the knife was taken");
            release.countDown();
            TestKit.check(TestKit.finishes(cook, 2000), "cook never finished after the knife was freed");
            TestKit.eq(1, ran.get(), "times the recipe ran");
            holder.join();
        });
        TestKit.test("recipes that share no tool run at the same time", () -> {
            Kitchen k = new Kitchen(TOOLS);
            CountDownLatch both = new CountDownLatch(2);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread a = TestKit.startThread("a", () -> k.cook(List.of("pan", "knife"), () -> {
                both.countDown();
                try { both.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
            }), err);
            Thread b = TestKit.startThread("b", () -> k.cook(List.of("oven", "board"), () -> {
                both.countDown();
                try { both.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
            }), err);
            TestKit.check(TestKit.finishes(a, 3000) && TestKit.finishes(b, 3000),
                    "two recipes with different tools could not run at the same time: "
                    + "lock only the tools a recipe needs");
        });

        TestKit.group("many threads");
        TestKit.test("no two recipes ever use the same tool at once", 20_000, () -> {
            Kitchen k = new Kitchen(TOOLS);
            Map<String, AtomicInteger> inUse = new ConcurrentHashMap<>();
            for (String t : TOOLS) {
                inUse.put(t, new AtomicInteger());
            }
            AtomicReference<String> clash = new AtomicReference<>();
            TestKit.runThreads(8, i -> {
                Random r = new Random(i);
                for (int n = 0; n < 1500; n++) {
                    List<String> need = new ArrayList<>(TOOLS);
                    Collections.shuffle(need, r);
                    List<String> mine = need.subList(0, 1 + r.nextInt(3));
                    k.cook(mine, () -> {
                        for (String t : mine) {
                            if (inUse.get(t).incrementAndGet() != 1) {
                                clash.compareAndSet(null, t);
                            }
                        }
                        Thread.yield();
                        for (String t : mine) {
                            inUse.get(t).decrementAndGet();
                        }
                    });
                }
            });
            TestKit.check(clash.get() == null, "two recipes used the " + clash.get() + " at the same time");
            TestKit.eq(12_000, k.mealsCooked(), "mealsCooked()");
            allFree(k, "at the end");
        });
        TestKit.test("mealsCooked counts every meal, even with no shared tool", () -> {
            Kitchen k = new Kitchen(TOOLS);
            TestKit.runThreads(8, i -> {
                for (int n = 0; n < 50_000; n++) {
                    k.cook(List.of(), () -> { });
                }
            });
            TestKit.eq(400_000, k.mealsCooked(), "mealsCooked() after 400000 meals");
        });
        TestKit.test("tools listed in opposite orders do not deadlock", 15_000, () -> {
            Kitchen k = new Kitchen(TOOLS);
            TestKit.runThreads(8, i -> {
                List<String> mine = i % 2 == 0 ? List.of("knife", "board") : List.of("board", "knife");
                for (int n = 0; n < 20_000; n++) {
                    k.cook(mine, () -> { });
                }
            });
            TestKit.eq(160_000, k.mealsCooked(), "mealsCooked()");
        });
        TestKit.test("random tool lists in random orders do not deadlock", 20_000, () -> {
            Kitchen k = new Kitchen(TOOLS);
            TestKit.runThreads(8, i -> {
                Random r = new Random(100 + i);
                for (int n = 0; n < 8000; n++) {
                    List<String> need = new ArrayList<>(TOOLS);
                    Collections.shuffle(need, r);
                    k.cook(need.subList(0, 2 + r.nextInt(4)), () -> { });
                }
            });
            TestKit.eq(64_000, k.mealsCooked(), "mealsCooked()");
            allFree(k, "at the end");
        });
        TestKit.test("tryCook and cook together: no deadlock, no tool left locked", 20_000, () -> {
            Kitchen k = new Kitchen(TOOLS);
            AtomicInteger tried = new AtomicInteger();
            TestKit.runThreads(8, i -> {
                Random r = new Random(200 + i);
                for (int n = 0; n < 6000; n++) {
                    List<String> need = new ArrayList<>(TOOLS);
                    Collections.shuffle(need, r);
                    List<String> mine = need.subList(0, 2 + r.nextInt(3));
                    if (i % 2 == 0) {
                        k.cook(mine, () -> { });
                    } else if (k.tryCook(mine, () -> { })) {
                        tried.incrementAndGet();
                    }
                }
            });
            TestKit.eq(24_000 + tried.get(), k.mealsCooked(), "mealsCooked() (cooks + successful tryCooks)");
            allFree(k, "at the end");
        });

        TestKit.report();
    }
}
