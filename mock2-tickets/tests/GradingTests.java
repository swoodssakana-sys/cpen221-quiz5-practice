import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Hidden tests for Mock 2: TicketCounter. Run with the run script, not by hand. */
public class GradingTests {

    public static void main(String[] args) {
        String source = args.length > 0 ? args[0] : "src/TicketCounter.java";
        System.out.println("Mock 2: TicketCounter");

        TestKit.group("rules");
        TestKit.ruleCheck(source, new String[][] {
            {"\\bsynchronized\\b", "no synchronized"},
            {"\\b(?:Reentrant)?Lock\\b|\\bReadWriteLock\\b|\\bSemaphore\\b", "no Lock objects"},
            {"(?m)^ {4}(?=\\S)(?:private |protected |public )?(?:static )?(?:final )?(?:volatile )?[\\w<>\\[\\], ]+\\s+(?!capacity\\b|remaining\\b)\\w+\\s*(?:=[^;]*)?;\\s*$",
                "no extra fields (all state lives in remaining)"},
        });

        TestKit.group("one thread");
        TestKit.test("a new counter", () -> {
            TicketCounter c = new TicketCounter(10);
            TestKit.eq(10, c.remaining(), "remaining()");
            TestKit.eq(0, c.sold(), "sold()");
        });
        TestKit.test("tryBuy: enough tickets", () -> {
            TicketCounter c = new TicketCounter(10);
            TestKit.eq(true, c.tryBuy(4), "tryBuy(4)");
            TestKit.eq(true, c.tryBuy(6), "tryBuy(6)");
            TestKit.eq(0, c.remaining(), "remaining()");
            TestKit.eq(10, c.sold(), "sold()");
        });
        TestKit.test("tryBuy: too few tickets changes nothing", () -> {
            TicketCounter c = new TicketCounter(5);
            TestKit.eq(false, c.tryBuy(6), "tryBuy(6)");
            TestKit.eq(5, c.remaining(), "remaining()");
        });
        TestKit.test("buyUpTo takes what is left", () -> {
            TicketCounter c = new TicketCounter(7);
            TestKit.eq(5, c.buyUpTo(5), "buyUpTo(5)");
            TestKit.eq(2, c.buyUpTo(5), "buyUpTo(5) with 2 left");
            TestKit.eq(0, c.buyUpTo(1), "buyUpTo(1) when sold out");
            TestKit.eq(0, c.remaining(), "remaining()");
        });
        TestKit.test("refund gives tickets back", () -> {
            TicketCounter c = new TicketCounter(10);
            c.tryBuy(6);
            c.refund(4);
            TestKit.eq(8, c.remaining(), "remaining()");
            TestKit.eq(2, c.sold(), "sold()");
        });
        TestKit.test("refund of more than were sold throws and changes nothing", () -> {
            TicketCounter c = new TicketCounter(10);
            c.tryBuy(3);
            TestKit.expectThrows(IllegalStateException.class, () -> c.refund(4), "refund(4) after selling 3");
            TestKit.eq(7, c.remaining(), "remaining()");
        });
        TestKit.test("n <= 0 is rejected", () -> {
            TicketCounter c = new TicketCounter(10);
            TestKit.expectThrows(IllegalArgumentException.class, () -> c.tryBuy(0), "tryBuy(0)");
            TestKit.expectThrows(IllegalArgumentException.class, () -> c.buyUpTo(-1), "buyUpTo(-1)");
            TestKit.expectThrows(IllegalArgumentException.class, () -> c.refund(0), "refund(0)");
            TestKit.eq(10, c.remaining(), "remaining()");
        });
        TestKit.test("capacity 0", () -> {
            TicketCounter c = new TicketCounter(0);
            TestKit.eq(false, c.tryBuy(1), "tryBuy(1)");
            TestKit.eq(0, c.buyUpTo(3), "buyUpTo(3)");
        });

        TestKit.group("many threads");
        TestKit.test("8 threads tryBuy(1): exactly capacity tickets sold", () -> {
            for (int round = 0; round < 1500; round++) {
                TicketCounter c = new TicketCounter(50);
                AtomicInteger bought = new AtomicInteger();
                TestKit.runThreads(8, i -> {
                    for (int k = 0; k < 12; k++) {
                        if (c.tryBuy(1)) {
                            bought.incrementAndGet();
                        }
                    }
                });
                TestKit.eq(50, bought.get(), "tickets bought from 50");
                TestKit.eq(0, c.remaining(), "remaining()");
            }
        });
        TestKit.test("mixed tryBuy and buyUpTo never oversell", () -> {
            for (int round = 0; round < 1500; round++) {
                final int seed = round;
                TicketCounter c = new TicketCounter(60);
                TestKit.runThreads(8, i -> {
                    Random r = new Random(seed * 31L + i);
                    for (int k = 0; k < 12; k++) {
                        if (r.nextBoolean()) {
                            c.tryBuy(1 + r.nextInt(3));
                        } else {
                            c.buyUpTo(1 + r.nextInt(4));
                        }
                        int left = c.remaining();
                        TestKit.check(left >= 0, "remaining() went negative: " + left);
                    }
                });
                TestKit.check(c.remaining() >= 0, "remaining() is negative: " + c.remaining());
            }
        });
        TestKit.test("every ticket sold is accounted for", () -> {
            for (int round = 0; round < 100; round++) {
                final int seed = round;
                TicketCounter c = new TicketCounter(300);
                AtomicLong bought = new AtomicLong();
                TestKit.runThreads(8, i -> {
                    Random r = new Random(seed * 17L + i);
                    for (int k = 0; k < 40; k++) {
                        int n = 1 + r.nextInt(4);
                        if (r.nextBoolean()) {
                            if (c.tryBuy(n)) {
                                bought.addAndGet(n);
                            }
                        } else {
                            bought.addAndGet(c.buyUpTo(n));
                        }
                    }
                });
                TestKit.eq((long) c.sold(), bought.get(), "tickets the threads got vs sold() (round " + seed + ")");
            }
        });
        TestKit.test("refunds never push remaining past capacity", () -> {
            for (int round = 0; round < 300; round++) {
                TicketCounter c = new TicketCounter(40);
                c.tryBuy(40);
                AtomicInteger ok = new AtomicInteger();
                AtomicInteger refused = new AtomicInteger();
                TestKit.runThreads(8, i -> {
                    for (int k = 0; k < 10; k++) {
                        try {
                            c.refund(1);
                            ok.incrementAndGet();
                        } catch (IllegalStateException e) {
                            refused.incrementAndGet();
                        }
                    }
                });
                TestKit.eq(40, ok.get(), "refunds that succeeded with 40 sold (round " + round + ")");
                TestKit.eq(40, refused.get(), "refunds that threw");
                TestKit.eq(40, c.remaining(), "remaining()");
            }
        });
        TestKit.test("buys and refunds at the same time", () -> {
            TicketCounter c = new TicketCounter(1000);
            AtomicLong net = new AtomicLong();
            TestKit.runThreads(8, i -> {
                Random r = new Random(i);
                for (int k = 0; k < 20_000; k++) {
                    if (i % 2 == 0) {
                        int got = c.buyUpTo(1 + r.nextInt(3));
                        net.addAndGet(got);
                    } else {
                        try {
                            c.refund(1);
                            net.decrementAndGet();
                        } catch (IllegalStateException e) {
                            // nothing sold right now: fine
                        }
                    }
                    int left = c.remaining();
                    TestKit.check(left >= 0 && left <= 1000, "remaining() out of range: " + left);
                }
            });
            TestKit.eq(net.get(), (long) c.sold(), "tickets bought minus refunded vs sold()");
        });

        TestKit.report();
    }
}
