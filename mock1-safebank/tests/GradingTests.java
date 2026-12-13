import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Hidden tests for Mock 1: SafeBank. Run with the run script, not by hand. */
public class GradingTests {

    public static void main(String[] args) {
        String source = args.length > 0 ? args[0] : "src/SafeBank.java";
        System.out.println("Mock 1: SafeBank");

        TestKit.group("rules");
        TestKit.ruleCheck(source, new String[][] {
            {"\\bsynchronized\\b(?!\\s*\\()", "no synchronized methods in SafeBank (lock Account objects instead)"},
            {"synchronized\\s*\\(\\s*this\\s*\\)", "no synchronized (this)"},
            {"java\\.util\\.concurrent|\\bReentrantLock\\b|\\bAtomic[A-Z]\\w*", "no java.util.concurrent"},
        });

        TestKit.group("one thread");
        TestKit.test("balance of a new account", () -> {
            SafeBank b = new SafeBank(3, 50);
            TestKit.eq(50, b.balance(2), "balance(2)");
        });
        TestKit.test("deposit adds", () -> {
            SafeBank b = new SafeBank(2, 10);
            b.deposit(1, 25);
            TestKit.eq(35, b.balance(1), "balance(1)");
            TestKit.eq(10, b.balance(0), "balance(0)");
        });
        TestKit.test("withdraw: enough money", () -> {
            SafeBank b = new SafeBank(1, 100);
            TestKit.eq(true, b.withdraw(0, 100), "withdraw(0, 100)");
            TestKit.eq(0, b.balance(0), "balance after");
        });
        TestKit.test("withdraw: too little money changes nothing", () -> {
            SafeBank b = new SafeBank(1, 30);
            TestKit.eq(false, b.withdraw(0, 31), "withdraw(0, 31)");
            TestKit.eq(30, b.balance(0), "balance after");
        });
        TestKit.test("transfer moves money", () -> {
            SafeBank b = new SafeBank(3, 100);
            TestKit.eq(true, b.transfer(2, 0, 40), "transfer(2, 0, 40)");
            TestKit.eq(140, b.balance(0), "balance(0)");
            TestKit.eq(60, b.balance(2), "balance(2)");
            TestKit.eq(100, b.balance(1), "balance(1)");
        });
        TestKit.test("transfer: too little money changes nothing", () -> {
            SafeBank b = new SafeBank(2, 10);
            TestKit.eq(false, b.transfer(0, 1, 11), "transfer(0, 1, 11)");
            TestKit.eq(10, b.balance(0), "balance(0)");
            TestKit.eq(10, b.balance(1), "balance(1)");
        });
        TestKit.test("transfer to the same account", () -> {
            SafeBank b = new SafeBank(2, 10);
            TestKit.eq(true, b.transfer(1, 1, 10), "transfer(1, 1, 10)");
            TestKit.eq(false, b.transfer(1, 1, 11), "transfer(1, 1, 11)");
            TestKit.eq(10, b.balance(1), "balance(1)");
        });
        TestKit.test("amounts <= 0 are rejected", () -> {
            SafeBank b = new SafeBank(2, 10);
            TestKit.expectThrows(IllegalArgumentException.class, () -> b.deposit(0, 0), "deposit(0, 0)");
            TestKit.expectThrows(IllegalArgumentException.class, () -> b.withdraw(0, -5), "withdraw(0, -5)");
            TestKit.expectThrows(IllegalArgumentException.class, () -> b.transfer(0, 1, 0), "transfer(0, 1, 0)");
            TestKit.eq(20, b.total(), "total after");
        });
        TestKit.test("total", () -> {
            SafeBank b = new SafeBank(5, 7);
            b.deposit(3, 3);
            TestKit.eq(38, b.total(), "total()");
        });

        TestKit.group("many threads");
        TestKit.test("8 threads deposit into one account: no lost deposits", () -> {
            SafeBank b = new SafeBank(1, 0);
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 20_000; k++) {
                    b.deposit(0, 1);
                }
            });
            TestKit.eq(160_000, b.balance(0), "balance after 160000 deposits of 1");
        });
        TestKit.test("8 threads withdraw: the balance never goes negative", () -> {
            for (int round = 0; round < 400; round++) {
                SafeBank b = new SafeBank(1, 40);
                AtomicInteger ok = new AtomicInteger();
                Account acct = b.account(0);
                TestKit.runThreads(9, i -> {
                    if (i == 8) {                 // a disturber: keeps grabbing the lock briefly
                        for (int k = 0; k < 300; k++) {
                            synchronized (acct) {
                                Thread.yield();
                            }
                        }
                        return;
                    }
                    for (int k = 0; k < 10; k++) {
                        if (b.withdraw(0, 1)) {
                            ok.incrementAndGet();
                        }
                    }
                });
                TestKit.eq(40, ok.get(), "successful withdrawals of 1 from a balance of 40");
                TestKit.eq(0, b.balance(0), "balance after");
            }
        });
        TestKit.test("random transfers keep the total the same", () -> {
            SafeBank b = new SafeBank(6, 1000);
            TestKit.runThreads(8, i -> {
                Random r = new Random(i);
                for (int k = 0; k < 30_000; k++) {
                    int from = r.nextInt(6);
                    int to = r.nextInt(6);
                    b.transfer(from, to, 1 + r.nextInt(50));
                }
            });
            TestKit.eq(6000, b.total(), "total after 240000 transfers");
            for (int a = 0; a < 6; a++) {
                TestKit.check(b.balance(a) >= 0, "account " + a + " went negative: " + b.balance(a));
            }
        });
        TestKit.test("transfers in opposite directions do not deadlock", 15_000, () -> {
            SafeBank b = new SafeBank(2, 1_000_000);
            TestKit.runThreads(8, i -> {
                for (int k = 0; k < 50_000; k++) {
                    if (i % 2 == 0) {
                        b.transfer(0, 1, 1);
                    } else {
                        b.transfer(1, 0, 1);
                    }
                }
            });
            TestKit.eq(2_000_000, b.total(), "total");
        });
        TestKit.test("a ring of transfers (0->1, 1->2, 2->0) does not deadlock", 15_000, () -> {
            SafeBank b = new SafeBank(3, 1_000_000);
            TestKit.runThreads(9, i -> {
                int from = i % 3;
                for (int k = 0; k < 30_000; k++) {
                    b.transfer(from, (from + 1) % 3, 1);
                }
            });
            TestKit.eq(3_000_000, b.total(), "total");
        });

        TestKit.group("locks the right objects");
        TestKit.test("transfer(1, 2) is not blocked while another thread holds account 5", () -> {
            SafeBank b = new SafeBank(8, 100);
            Account five = b.account(5);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread t;
            synchronized (five) {
                t = TestKit.startThread("transfer", () -> b.transfer(1, 2, 10), err);
                TestKit.check(TestKit.finishes(t, 2000),
                        "transfer(1, 2, 10) waited while account 5 was locked: "
                        + "lock only the two accounts involved, not the whole bank");
            }
            TestKit.eq(110, b.balance(2), "balance(2)");
        });
        TestKit.test("transfer(5, 6) waits while another thread holds account 5", () -> {
            SafeBank b = new SafeBank(8, 100);
            Account five = b.account(5);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread t;
            synchronized (five) {
                t = TestKit.startThread("transfer", () -> b.transfer(5, 6, 10), err);
                TestKit.check(!TestKit.finishes(t, 300),
                        "transfer(5, 6, 10) finished while account 5 was locked by another thread: "
                        + "it must lock the Account objects themselves");
            }
            TestKit.check(TestKit.finishes(t, 2000), "transfer(5, 6, 10) never finished after account 5 was released");
            TestKit.eq(110, b.balance(6), "balance(6)");
        });
        TestKit.test("withdraw and balance wait while the account is locked", () -> {
            SafeBank b = new SafeBank(4, 100);
            Account two = b.account(2);
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread w;
            Thread r;
            synchronized (two) {
                w = TestKit.startThread("withdraw", () -> b.withdraw(2, 5), err);
                r = TestKit.startThread("balance", () -> b.balance(2), err);
                TestKit.check(!TestKit.finishes(w, 300), "withdraw(2, 5) did not lock account 2");
                TestKit.check(!TestKit.finishes(r, 100), "balance(2) did not lock account 2");
            }
            TestKit.check(TestKit.finishes(w, 2000) && TestKit.finishes(r, 2000), "they never finished");
            TestKit.eq(95, b.balance(2), "balance(2)");
        });

        TestKit.report();
    }
}
