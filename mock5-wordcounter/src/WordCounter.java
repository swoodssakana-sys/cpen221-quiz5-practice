/*
 * WordCounter -- complete the TODOs. Do not change any method signature,
 * the fields, the constructor, stripeOf or lockFor.
 *
 * Rules (checked by the tests, like the post-quiz rule check):
 *   - Fine-grained locking: stripes.get(i) is guarded by locks[i] and by
 *     nothing else. Do not use synchronized and do not add other locks.
 *   - Every lock() must be matched by an unlock() in a finally block.
 */
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/** Counts words for many threads at once, with one lock per stripe. Thread-safe. */
public class WordCounter {

    static final int STRIPES = 8;

    private final List<Map<String, Integer>> stripes = new ArrayList<>();  // stripe i holds the words w with stripeOf(w) == i
    private final ReentrantLock[] locks = new ReentrantLock[STRIPES];       // locks[i] guards stripes.get(i)

    public WordCounter() {
        for (int i = 0; i < STRIPES; i++) {
            stripes.add(new HashMap<>());
            locks[i] = new ReentrantLock();
        }
    }

    /** @return the stripe that holds word */
    static int stripeOf(String word) {
        return Math.floorMod(word.hashCode(), STRIPES);
    }

    /** For the tests: the lock of word's stripe. Do not change. */
    ReentrantLock lockFor(String word) {
        return locks[stripeOf(word)];
    }

    /** Counts one more occurrence of word. Locks only word's stripe. */
    public void add(String word) {
        // TODO
    }

    /** @return how many times word has been added */
    public int count(String word) {
        // TODO
        return 0;
    }

    /**
     * Counts one more occurrence of each of the two words, atomically: no
     * other thread can see one counted without the other. Must never
     * deadlock, whatever other threads are doing. w1 and w2 may be the same
     * word, or in the same stripe.
     */
    public void addPair(String w1, String w2) {
        // TODO
    }

    /**
     * @return the total number of words added, as it was at one moment: no
     *         addPair may be half counted. Must never deadlock.
     */
    public int total() {
        // TODO
        return 0;
    }
}
