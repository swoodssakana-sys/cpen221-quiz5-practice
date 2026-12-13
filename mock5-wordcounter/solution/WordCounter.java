/*
 * WordCounter -- model solution (one correct answer; yours can differ).
 */
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

public class WordCounter {

    static final int STRIPES = 8;

    private final List<Map<String, Integer>> stripes = new ArrayList<>();  // stripe i holds the words w with stripeOf(w) == i
    private final ReentrantLock[] locks = new ReentrantLock[STRIPES];       // locks[i] guards stripes.get(i)

    /*
     * Thread safety argument:
     *   stripes (the list) and locks never change after the constructor.
     *   Each stripe's map is read and written only while holding its lock
     *   (consistent locking). Operations that need several stripes (addPair,
     *   total) take the locks in increasing stripe number, the one global
     *   order, so there is no circular wait. They hold all of them while
     *   reading or changing, so they are atomic. Every lock() has its
     *   unlock() in a finally block.
     */

    public WordCounter() {
        for (int i = 0; i < STRIPES; i++) {
            stripes.add(new HashMap<>());
            locks[i] = new ReentrantLock();
        }
    }

    static int stripeOf(String word) {
        return Math.floorMod(word.hashCode(), STRIPES);
    }

    ReentrantLock lockFor(String word) {
        return locks[stripeOf(word)];
    }

    /** Adds one to word's count; the caller holds word's stripe lock. */
    private void bump(String word) {
        stripes.get(stripeOf(word)).merge(word, 1, Integer::sum);
    }

    public void add(String word) {
        ReentrantLock l = lockFor(word);
        l.lock();
        try {
            bump(word);
        } finally {
            l.unlock();
        }
    }

    public int count(String word) {
        ReentrantLock l = lockFor(word);
        l.lock();
        try {
            return stripes.get(stripeOf(word)).getOrDefault(word, 0);
        } finally {
            l.unlock();
        }
    }

    public void addPair(String w1, String w2) {
        int a = Math.min(stripeOf(w1), stripeOf(w2));    // lock order: lower stripe first
        int b = Math.max(stripeOf(w1), stripeOf(w2));
        locks[a].lock();
        try {
            locks[b].lock();                             // same stripe: re-entrant, so this is fine
            try {
                bump(w1);
                bump(w2);
            } finally {
                locks[b].unlock();
            }
        } finally {
            locks[a].unlock();
        }
    }

    public int total() {
        int taken = 0;
        try {
            for (ReentrantLock l : locks) {               // all stripes, in increasing order
                l.lock();
                taken++;
            }
            int sum = 0;
            for (Map<String, Integer> s : stripes) {
                for (int c : s.values()) {
                    sum += c;
                }
            }
            return sum;
        } finally {
            for (int i = taken - 1; i >= 0; i--) {
                locks[i].unlock();
            }
        }
    }
}
