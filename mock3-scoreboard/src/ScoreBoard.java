/*
 * ScoreBoard -- complete the TODOs. Do not change any method signature or
 * the field.
 *
 * Rules (checked by the tests, like the post-quiz rule check):
 *   - Use synchronized for locking. Do not use java.util.concurrent
 *     (no ConcurrentHashMap, no Lock, no atomic classes).
 *   - scores is a plain HashMap: every read or write of it must hold the
 *     ScoreBoard's lock.
 */
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** Scores for a multiplayer game, shared by many threads. Thread-safe. */
public class ScoreBoard {

    private final Map<String, Integer> scores = new HashMap<>();   // guarded by this

    /** @return the player's score, or 0 if it was never set */
    public int get(String player) {
        // TODO
        return 0;
    }

    /** Sets the player's score. */
    public void set(String player, int score) {
        // TODO
    }

    /**
     * Replaces the player's score s with f.applyAsInt(s), atomically: if
     * several threads update the same player at once, no update is lost.
     *
     * f is slow (think: it asks a server how many bonus points to add). So
     * f must NOT be called while this thread holds the ScoreBoard's lock:
     * other threads must be able to use the board while f runs. f has no side
     * effects, so it may be called more than once.
     */
    public void update(String player, IntUnaryOperator f) {
        // TODO
    }

    /** @return the sum of all scores, as they were at one moment */
    public int total() {
        // TODO
        return 0;
    }

    /**
     * @param k how many players to return
     * @return the k players with the highest scores, highest first; players
     *         with equal scores in alphabetical order. All players if there
     *         are fewer than k. Taken from the scores at one moment.
     * @throws IllegalArgumentException if k < 0
     */
    public List<String> top(int k) {
        // TODO
        return null;
    }
}
