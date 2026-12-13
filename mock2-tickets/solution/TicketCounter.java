/*
 * TicketCounter -- model solution (one correct answer; yours can differ).
 */
import java.util.concurrent.atomic.AtomicInteger;

public class TicketCounter {

    private final int capacity;
    private final AtomicInteger remaining;    // tickets not sold; 0 <= remaining <= capacity

    /*
     * Thread safety argument:
     *   capacity is final and immutable. All mutable state is in one
     *   AtomicInteger, so there are no data races. Every method that checks
     *   remaining and then changes it does both in one compareAndSet: if
     *   another thread changed remaining in between, the CAS fails and the
     *   loop reads the new value and decides again. So no two threads can
     *   both buy the last ticket, and refunds can never push remaining past
     *   capacity.
     */

    public TicketCounter(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity < 0");
        }
        this.capacity = capacity;
        this.remaining = new AtomicInteger(capacity);
    }

    public int capacity() {
        return capacity;
    }

    public int remaining() {
        return remaining.get();
    }

    public int sold() {
        return capacity - remaining.get();
    }

    public boolean tryBuy(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("n <= 0");
        }
        while (true) {
            int left = remaining.get();
            if (left < n) {
                return false;                         // decided on a value we read: no change made
            }
            if (remaining.compareAndSet(left, left - n)) {
                return true;
            }
            // someone else changed remaining: read it again and retry
        }
    }

    public int buyUpTo(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("n <= 0");
        }
        while (true) {
            int left = remaining.get();
            int take = Math.min(n, left);
            if (take == 0) {
                return 0;
            }
            if (remaining.compareAndSet(left, left - take)) {
                return take;
            }
        }
    }

    public void refund(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("n <= 0");
        }
        while (true) {
            int left = remaining.get();
            if (capacity - left < n) {
                throw new IllegalStateException("only " + (capacity - left) + " tickets sold");
            }
            if (remaining.compareAndSet(left, left + n)) {
                return;
            }
        }
    }
}
