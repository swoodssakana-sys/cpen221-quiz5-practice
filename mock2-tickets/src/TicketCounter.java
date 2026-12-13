/*
 * TicketCounter -- complete the TODOs. Do not change any method signature,
 * the fields, the constructor, or capacity().
 *
 * Rules (checked by the tests, like the post-quiz rule check):
 *   - No locks: no synchronized, no Lock / ReentrantLock.
 *   - Do not add fields. All state is in the one AtomicInteger, remaining.
 *   - Use compareAndSet (a CAS loop) where a method must check and change
 *     remaining in one atomic step.
 */
import java.util.concurrent.atomic.AtomicInteger;

/** Sells a fixed number of tickets to many threads at once. Thread-safe. */
public class TicketCounter {

    private final int capacity;
    private final AtomicInteger remaining;    // tickets not sold; 0 <= remaining <= capacity

    /**
     * @param capacity the number of tickets, at least 0
     * @throws IllegalArgumentException if capacity < 0
     */
    public TicketCounter(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity < 0");
        }
        this.capacity = capacity;
        this.remaining = new AtomicInteger(capacity);
    }

    /** @return the number of tickets this counter started with */
    public int capacity() {
        return capacity;
    }

    /** @return the number of tickets not sold */
    public int remaining() {
        // TODO
        return 0;
    }

    /** @return the number of tickets sold (capacity() - remaining()) */
    public int sold() {
        // TODO
        return 0;
    }

    /**
     * Buys n tickets if at least n are left, in one atomic step.
     *
     * @return true if the n tickets were bought; false if fewer than n were
     *         left, in which case nothing changes
     * @throws IllegalArgumentException if n <= 0
     */
    public boolean tryBuy(int n) {
        // TODO
        return false;
    }

    /**
     * Buys as many tickets as possible, up to n, in one atomic step.
     *
     * @return the number bought: min(n, tickets left at that moment); 0 if
     *         sold out
     * @throws IllegalArgumentException if n <= 0
     */
    public int buyUpTo(int n) {
        // TODO
        return 0;
    }

    /**
     * Gives n sold tickets back, in one atomic step.
     *
     * @throws IllegalArgumentException if n <= 0
     * @throws IllegalStateException    if fewer than n tickets are sold; then
     *                                  nothing changes
     */
    public void refund(int n) {
        // TODO
    }
}
