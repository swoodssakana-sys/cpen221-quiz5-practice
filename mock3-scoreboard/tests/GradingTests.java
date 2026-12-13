import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Hidden tests for Mock 3: ScoreBoard. Run with the run script, not by hand. */
public class GradingTests {

    public static void main(String[] args) {
        String source = args.length > 0 ? args[0] : "src/ScoreBoard.java";
        System.out.println("Mock 3: ScoreBoard");

        TestKit.group("rules");
        TestKit.ruleCheck(source, new String[][] {
            {"java\\.util\\.concurrent|\\bConcurrentHashMap\\b|\\bReentrantLock\\b|\\bAtomic[A-Z]\\w*",
                "no java.util.concurrent"},
            {"Collections\\s*\\.\\s*synchronized", "no Collections.synchronizedMap"},
        });

        TestKit.group("one thread");
        TestKit.test("a player never set scores 0", () -> {
            ScoreBoard b = new ScoreBoard();
            TestKit.eq(0, b.get("ana"), "get(\"ana\")");
        });
        TestKit.test("set then get", () -> {
            ScoreBoard b = new ScoreBoard();
            b.set("ana", 12);
            b.set("ben", -3);
            b.set("ana", 20);
            TestKit.eq(20, b.get("ana"), "get(\"ana\")");
            TestKit.eq(-3, b.get("ben"), "get(\"ben\")");
        });
        TestKit.test("update applies f to the current score", () -> {
            ScoreBoard b = new ScoreBoard();
            b.set("ana", 5);
            b.update("ana", s -> s * 3);
            b.update("cy", s -> s + 7);
            TestKit.eq(15, b.get("ana"), "get(\"ana\")");
            TestKit.eq(7, b.get("cy"), "get(\"cy\") (starts at 0)");
        });
        TestKit.test("total", () -> {
            ScoreBoard b = new ScoreBoard();
            TestKit.eq(0, b.total(), "total() of an empty board");
            b.set("a", 4);
            b.set("b", 10);
            b.set("a", 1);
            TestKit.eq(11, b.total(), "total()");
        });
        TestKit.test("top orders by score, then name", () -> {
            ScoreBoard b = new ScoreBoard();
            b.set("dee", 50);
            b.set("ana", 70);
            b.set("cy", 50);
            b.set("ben", 90);
            TestKit.eq(List.of("ben", "ana", "cy"), b.top(3), "top(3)");
            TestKit.eq(List.of("ben", "ana", "cy", "dee"), b.top(10), "top(10)");
            TestKit.eq(List.of(), b.top(0), "top(0)");
        });
        TestKit.test("top(-1) throws", () -> {
            ScoreBoard b = new ScoreBoard();
            TestKit.expectThrows(IllegalArgumentException.class, () -> b.top(-1), "top(-1)");
        });
        TestKit.test("top returns a new list each time", () -> {
            ScoreBoard b = new ScoreBoard();
            b.set("ana", 1);
            try {
                b.top(5).add("zed");
            } catch (UnsupportedOperationException e) {
                // fine too
            }
            TestKit.eq(List.of("ana"), b.top(5), "top(5) after changing an earlier result");
        });

        TestKit.group("many threads");
        TestKit.test("8 threads update one player: no lost updates", 20_000, () -> {
            ScoreBoard b = new ScoreBoard();
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 150; k++) {
                    b.update("ana", s -> {
                        Thread.yield();
                        return s + 1;
                    });
                }
            });
            TestKit.eq(1200, b.get("ana"), "score after 1200 updates of +1");
        });
        TestKit.test("updates mixed with sets on other players", 20_000, () -> {
            ScoreBoard b = new ScoreBoard();
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 150; k++) {
                    if (i < 4) {
                        b.update("p", s -> {
                            Thread.yield();
                            return s + 2;
                        });
                    } else {
                        b.set("other" + i, k);
                    }
                }
            });
            TestKit.eq(1200, b.get("p"), "score after 600 updates of +2");
        });
        TestKit.test("f is not called while holding the board's lock", () -> {
            ScoreBoard b = new ScoreBoard();
            AtomicBoolean held = new AtomicBoolean(false);
            b.update("ana", s -> {
                if (Thread.holdsLock(b)) {
                    held.set(true);
                }
                return s + 1;
            });
            TestKit.check(!held.get(), "f ran while the thread held the ScoreBoard's lock "
                    + "(critical section too long: call f outside synchronized)");
            TestKit.eq(1, b.get("ana"), "get(\"ana\")");
        });
        TestKit.test("other threads can use the board while a slow f runs", () -> {
            ScoreBoard b = new ScoreBoard();
            b.set("ana", 1);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread slow = TestKit.startThread("slow update", () -> b.update("ana", s -> {
                TestKit.sleep(800);
                return s + 1;
            }), err);
            TestKit.sleep(150);                         // the slow f is running now
            Thread quick = TestKit.startThread("quick", () -> {
                b.set("ben", 5);
                b.get("ana");
                b.total();
                b.top(3);
            }, err);
            TestKit.check(TestKit.finishes(quick, 300),
                    "set/get/total/top waited for a slow f in another thread to finish: "
                    + "do not hold the lock while calling f");
            TestKit.check(TestKit.finishes(slow, 3000), "the slow update never finished");
            TestKit.eq(2, b.get("ana"), "get(\"ana\") after the slow update");
        });
        TestKit.test("a set during a slow update is not lost or overwritten", () -> {
            ScoreBoard b = new ScoreBoard();
            b.set("ana", 10);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread slow = TestKit.startThread("slow update", () -> b.update("ana", s -> {
                TestKit.sleep(400);
                return s * 2;
            }), err);
            TestKit.sleep(100);
            b.set("ana", 100);                        // changes the score while f runs
            TestKit.check(TestKit.finishes(slow, 5000), "the slow update never finished");
            TestKit.eq(200, b.get("ana"),
                    "update must apply f to the score that is there when it writes (100 * 2); "
                    + "writing f(10) = 20 loses the set");
        });
        TestKit.test("top and total while other threads write: no exceptions", 20_000, () -> {
            ScoreBoard b = new ScoreBoard();
            java.util.concurrent.atomic.AtomicInteger writing = new java.util.concurrent.atomic.AtomicInteger(4);
            TestKit.runThreads(6, i -> {
                if (i < 4) {
                    for (int k = 0; k < 5000; k++) {
                        b.set("p" + i + "-" + k, k);      // a new player each time
                    }
                    writing.decrementAndGet();
                } else {
                    int k = 0;
                    while (writing.get() > 0) {           // read for as long as anyone writes
                        if (++k % 20 == 0) {
                            b.top(3);
                        } else {
                            b.total();
                        }
                    }
                }
            });
            TestKit.eq(20_000, b.top(100_000).size(), "number of players");
        });

        TestKit.report();
    }
}
