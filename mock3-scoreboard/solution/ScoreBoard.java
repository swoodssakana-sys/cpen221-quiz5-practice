/*
 * ScoreBoard -- model solution (one correct answer; yours can differ).
 */
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

public class ScoreBoard {

    private final Map<String, Integer> scores = new HashMap<>();   // guarded by this

    /*
     * Thread safety argument:
     *   scores is final and never handed out; every read and write of it is
     *   inside a method synchronized on this (consistent locking, no data
     *   races). total and top read the whole map inside one synchronized
     *   method, so they see the scores at one moment.
     *   update calls the slow f outside the lock (L21: a critical section
     *   must not contain expensive work). To keep the update atomic anyway,
     *   it reads the old value under the lock, computes outside, then
     *   writes under the lock ONLY if the value is still the one it read;
     *   otherwise another update got in first, so it retries (L21, slide 34).
     */

    public synchronized int get(String player) {
        return scores.getOrDefault(player, 0);
    }

    public synchronized void set(String player, int score) {
        scores.put(player, score);
    }

    public void update(String player, IntUnaryOperator f) {
        while (true) {
            int before = get(player);              // short critical section 1
            int after = f.applyAsInt(before);      // slow: no lock held
            synchronized (this) {                  // short critical section 2
                if (scores.getOrDefault(player, 0) == before) {   // int ==, not Integer ==
                    scores.put(player, after);
                    return;
                }
            }
            // someone changed the score while f ran: try again with the new value
        }
    }

    public synchronized int total() {
        int sum = 0;
        for (int s : scores.values()) {
            sum += s;
        }
        return sum;
    }

    public synchronized List<String> top(int k) {
        if (k < 0) {
            throw new IllegalArgumentException("k < 0");
        }
        List<String> players = new ArrayList<>(scores.keySet());
        players.sort((a, b) -> {
            int byScore = Integer.compare(scores.get(b), scores.get(a));
            return byScore != 0 ? byScore : a.compareTo(b);
        });
        return new ArrayList<>(players.subList(0, Math.min(k, players.size())));
    }
}
