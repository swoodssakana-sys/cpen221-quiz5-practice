/*
 * SafeBank -- complete the TODOs. Do not change any method signature,
 * the constructor, or account(int).
 *
 * Rules (checked by the tests, like the post-quiz rule check):
 *   - Lock individual Account objects: synchronized (account) { ... }.
 *   - Do not lock the bank itself: no synchronized methods in this class and
 *     no synchronized (this).
 *   - Do not use java.util.concurrent (no Lock, no atomic classes).
 */
public class SafeBank {

    private final Account[] accounts;   // accounts[i] has id i; never changes

    /**
     * Creates n accounts with ids 0 to n - 1, each holding initial.
     *
     * @param n       the number of accounts, at least 1
     * @param initial the starting balance of each account, at least 0
     */
    public SafeBank(int n, int initial) {
        accounts = new Account[n];
        for (int i = 0; i < n; i++) {
            accounts[i] = new Account(i, initial);
        }
    }

    /** For the tests: the Account object with this id. Do not change. */
    Account account(int id) {
        return accounts[id];
    }

    /**
     * @param id an account id
     * @return the balance of that account
     */
    public int balance(int id) {
        // TODO
        return 0;
    }

    /**
     * Adds amount to an account.
     *
     * @throws IllegalArgumentException if amount <= 0
     */
    public void deposit(int id, int amount) {
        // TODO
    }

    /**
     * Takes amount out of an account, if it holds at least that much.
     *
     * @return true if the money was taken; false if the balance was too small,
     *         in which case nothing changes
     * @throws IllegalArgumentException if amount <= 0
     */
    public boolean withdraw(int id, int amount) {
        // TODO
        return false;
    }

    /**
     * Moves amount from account from to account to, atomically: no other
     * thread can see the money in neither account or in both. If from == to,
     * nothing changes and the result is whether that account holds at least
     * amount.
     *
     * Must never deadlock, whatever transfers other threads are making.
     *
     * @return true if the money was moved (or from == to and the balance is at
     *         least amount); false if from holds less than amount, in which
     *         case nothing changes
     * @throws IllegalArgumentException if amount <= 0
     */
    public boolean transfer(int from, int to, int amount) {
        // TODO
        return false;
    }

    /**
     * @return the sum of all balances. Only needs to be exact when no other
     *         method is running at the same time, but it must not read any
     *         balance without holding that account's lock.
     */
    public int total() {
        // TODO
        return 0;
    }
}
