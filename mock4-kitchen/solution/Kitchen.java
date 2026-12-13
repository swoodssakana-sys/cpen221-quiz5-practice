/*
 * Kitchen -- model solution (one correct answer; yours can differ).
 */
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

public class Kitchen {

    private final Map<String, ReentrantLock> tools = new HashMap<>();   // never changes after the constructor
    private final AtomicInteger meals = new AtomicInteger();

    /*
     * Thread safety argument:
     *   tools is filled in the constructor and never changed again, so
     *   threads may read it without a lock (effectively immutable).
     *   meals is an AtomicInteger, so counting needs no lock.
     *   cook takes its locks sorted by tool name: every thread takes locks in
     *   the same global order, so there is no circular wait and no deadlock
     *   (L23, "Preventing Circular Wait").
     *   tryCook never waits: if a tryLock fails it gives back what it holds,
     *   which breaks "no preemption" (L23). It cannot deadlock.
     *   Every lock is released in a finally block, so an exception in the
     *   recipe cannot leave a tool locked forever.
     */

    public Kitchen(Collection<String> toolNames) {
        for (String t : toolNames) {
            tools.put(t, new ReentrantLock());
        }
    }

    ReentrantLock lockOf(String tool) {
        return tools.get(tool);
    }

    /** Checks needed and returns its locks sorted by tool name. */
    private List<ReentrantLock> locksInOrder(List<String> needed) {
        if (new HashSet<>(needed).size() != needed.size()) {
            throw new IllegalArgumentException("a tool is listed twice");
        }
        List<String> names = new ArrayList<>(needed);
        names.sort(null);                                   // the one global order
        List<ReentrantLock> locks = new ArrayList<>();
        for (String n : names) {
            ReentrantLock l = tools.get(n);
            if (l == null) {
                throw new IllegalArgumentException("unknown tool: " + n);
            }
            locks.add(l);
        }
        return locks;
    }

    public void cook(List<String> needed, Runnable recipe) {
        List<ReentrantLock> locks = locksInOrder(needed);
        int taken = 0;
        try {
            for (ReentrantLock l : locks) {
                l.lock();
                taken++;
            }
            recipe.run();
            meals.incrementAndGet();
        } finally {
            for (int i = taken - 1; i >= 0; i--) {
                locks.get(i).unlock();
            }
        }
    }

    public boolean tryCook(List<String> needed, Runnable recipe) {
        List<ReentrantLock> locks = locksInOrder(needed);
        int taken = 0;
        try {
            for (ReentrantLock l : locks) {
                if (!l.tryLock()) {
                    return false;                       // the finally gives back what we took
                }
                taken++;
            }
            recipe.run();
            meals.incrementAndGet();
            return true;
        } finally {
            for (int i = taken - 1; i >= 0; i--) {
                locks.get(i).unlock();
            }
        }
    }

    public int mealsCooked() {
        return meals.get();
    }
}
