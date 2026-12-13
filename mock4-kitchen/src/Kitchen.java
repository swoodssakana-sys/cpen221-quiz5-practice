/*
 * Kitchen -- complete the TODOs. Do not change any method signature, the
 * tools field, the constructor, or lockOf.
 *
 * Rules (checked by the tests, like the post-quiz rule check):
 *   - Use the ReentrantLock of each tool (lockOf / tools.get). Do not use
 *     synchronized, and do not add a kitchen-wide lock: two recipes that
 *     share no tool must be able to run at the same time.
 *   - Every lock() or successful tryLock() must be matched by an unlock()
 *     in a finally block.
 */
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/** A kitchen whose tools many cooks (threads) share. Thread-safe. */
public class Kitchen {

    private final Map<String, ReentrantLock> tools = new HashMap<>();   // never changes after the constructor

    /** Creates a kitchen with these tools, each with its own lock. */
    public Kitchen(Collection<String> toolNames) {
        for (String t : toolNames) {
            tools.put(t, new ReentrantLock());
        }
    }

    /** For the tests: the lock of one tool. Do not change. */
    ReentrantLock lockOf(String tool) {
        return tools.get(tool);
    }

    /**
     * Takes every tool in needed (waiting for each as long as necessary),
     * runs recipe while holding all of them, then gives every tool back,
     * even if recipe throws (the exception then propagates to the caller).
     *
     * Must never deadlock, whatever lists other threads pass and in whatever
     * order their tools are listed.
     *
     * @throws IllegalArgumentException if needed names an unknown tool or
     *         names a tool twice; checked before any tool is taken
     */
    public void cook(List<String> needed, Runnable recipe) {
        // TODO
    }

    /**
     * Like cook, but never waits for a tool: if every tool in needed can be
     * taken right now, runs recipe, gives the tools back and returns true.
     * Otherwise gives back any tools it already took, does not run recipe,
     * and returns false.
     *
     * @throws IllegalArgumentException as for cook
     */
    public boolean tryCook(List<String> needed, Runnable recipe) {
        // TODO
        return false;
    }

    /** @return how many recipes have finished without throwing, by cook or tryCook */
    public int mealsCooked() {
        // TODO
        return 0;
    }
}
