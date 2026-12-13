/*
 * SafeBank -- model solution (one correct answer; yours can differ).
 */
public class SafeBank {

    private final Account[] accounts;   // accounts[i] has id i; never changes

    /*
     * Thread safety argument:
     *   accounts is final and the array never changes after the constructor,
     *   so it can be read without a lock (immutable).
     *   Each Account's balance is guarded by that Account's own lock
     *   (consistent locking: every read and write is inside synchronized (a)).
     *   transfer needs two locks; it always takes the lower id first, so all
     *   threads take locks in one global order and there is no circular wait.
     */

    public SafeBank(int n, int initial) {
        accounts = new Account[n];
        for (int i = 0; i < n; i++) {
            accounts[i] = new Account(i, initial);
        }
    }

    Account account(int id) {
        return accounts[id];
    }

    public int balance(int id) {
        Account a = accounts[id];
        synchronized (a) {
            return a.balance();
        }
    }

    public void deposit(int id, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        Account a = accounts[id];
        synchronized (a) {
            a.setBalance(a.balance() + amount);
        }
    }

    public boolean withdraw(int id, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        Account a = accounts[id];
        synchronized (a) {                    // check and act in ONE critical section
            if (a.balance() < amount) {
                return false;
            }
            a.setBalance(a.balance() - amount);
            return true;
        }
    }

    public boolean transfer(int from, int to, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        if (from == to) {
            return balance(from) >= amount;
        }
        Account first = accounts[Math.min(from, to)];    // lock order: lower id first
        Account second = accounts[Math.max(from, to)];
        synchronized (first) {
            synchronized (second) {
                Account src = accounts[from];
                Account dst = accounts[to];
                if (src.balance() < amount) {
                    return false;
                }
                src.setBalance(src.balance() - amount);
                dst.setBalance(dst.balance() + amount);
                return true;
            }
        }
    }

    public int total() {
        int sum = 0;
        for (Account a : accounts) {
            synchronized (a) {
                sum += a.balance();
            }
        }
        return sum;
    }
}
