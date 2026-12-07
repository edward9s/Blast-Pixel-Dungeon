package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.watabou.utils.PathFinder;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Measures approaches to a goal and remembers which goals are waiting for a change. */
final class BlastAutoGoalProgress {
    private static final int MOVE_LIMIT = 8;
    private static final int BLOCKED_LIMIT = 3;
    private static final int WAIT_LIMIT = 16;

    private static final class Deferred {
        final BlastAutoGoal goal;
        final int position;
        final int neighbors;
        boolean reachable;

        Deferred(BlastAutoGoal goal, int position, boolean[] safe, int[] distances) {
            this.goal = goal;
            this.position = position;
            neighbors = openNeighbors(safe, position, -1);
            reachable = reachable(goal, distances);
        }
    }

    private final BitSet visited = new BitSet();
    private final Map<Object, Deferred> deferred = new HashMap<>();
    private BlastAutoGoal current;
    private int best;
    private int moves;
    private int blocked;
    private int waits;
    private int next = -1;
    private int reached = -1;
    private Heap opening;

    void reset() {
        begin(null);
        opening = null;
        deferred.clear();
    }

    void clear() {
        begin(null);
    }

    private void begin(BlastAutoGoal goal) {
        current = goal;
        best = Integer.MAX_VALUE;
        moves = blocked = waits = 0;
        next = reached = -1;
        visited.clear();
    }

    void observe(int position) {
        if (next >= 0) reached = next == position ? position : -1;
        next = -1;
        if (opening != null) {
            if (opening.type == Heap.Type.HEAP) completed("chest-opened");
            opening = null;
        }
    }

    void opening(Heap chest) {
        opening = chest;
    }

    void completed(String reason) {
        for (Deferred task : deferred.values()) retry(task.goal, reason);
        deferred.clear();
    }

    boolean deferred(Object key) {
        return deferred.containsKey(key);
    }

    boolean hasDeferredFrontier() {
        for (Deferred task : deferred.values()) {
            if (task.goal.kind == BlastAutoGoal.Kind.FRONTIER) return true;
        }
        return false;
    }

    void refresh(int position, boolean[] safe, int[] distances) {
        for (Iterator<Deferred> iterator = deferred.values().iterator(); iterator.hasNext();) {
            Deferred task = iterator.next();
            if (task.goal.kind != BlastAutoGoal.Kind.FRONTIER && !task.goal.present()) {
                iterator.remove();
                continue;
            }
            boolean reachable = reachable(task.goal, distances);
            int opened = openNeighbors(safe, task.position, position) & ~task.neighbors;
            if (reachable && (!task.reachable || opened != 0)) {
                iterator.remove();
                retry(task.goal, "route-reopened");
            }
            task.reachable = reachable;
        }
    }

    /** A new route estimate at the same tile, or another visit to it, is not progress. */
    private void sample(BlastAutoGoal goal, int position, int remaining) {
        if (current == null || !current.key().equals(goal.key())) {
            begin(goal);
        }
        if (remaining != Integer.MAX_VALUE
                && (best == Integer.MAX_VALUE || reached == position && !visited.get(position) && remaining < best)) {
            best = remaining;
            moves = blocked = waits = 0;
        }
        visited.set(position);
        reached = -1;
    }

    boolean move(BlastAutoGoal goal, int position, int step, int remaining,
                 boolean[] safe, int[] distances) {
        // A longer detour may need more than the retry budget to get closer.
        // Keep its budget high so returning to an old tile still ends the attempt.
        boolean newDetour = reached == position && !visited.get(position) && !visited.get(step);
        sample(goal, position, remaining);
        if (moves >= MOVE_LIMIT && !newDetour) {
            defer(goal, position, safe, distances, "no-progress");
            return false;
        }
        moves++;
        blocked = 0;
        next = step;
        return true;
    }

    boolean waitForWindow(BlastAutoGoal goal, int position, int remaining,
                          boolean[] safe, int[] distances) {
        sample(goal, position, remaining);
        blocked = 0;
        if (++waits > WAIT_LIMIT) {
            defer(goal, position, safe, distances, "window-expired");
            return false;
        }
        return true;
    }

    boolean blocked(BlastAutoGoal goal, int position, boolean[] safe, int[] distances) {
        sample(goal, position, Integer.MAX_VALUE);
        if (++blocked >= BLOCKED_LIMIT) {
            defer(goal, position, safe, distances,
                    reachable(goal, distances) ? "no-progress" : "route-blocked");
            return true;
        }
        if (blocked == 1) {
            BlastLog.debug("auto-goal target=" + goal.description()
                    + " state=blocked retry=next-safe-route");
        }
        return false;
    }

    void suspend(BlastAutoGoal goal, int position, boolean[] safe, int[] distances) {
        defer(goal, position, safe, distances, "route-blocked");
    }

    private void defer(BlastAutoGoal goal, int position, boolean[] safe, int[] distances, String reason) {
        deferred.put(goal.key(), new Deferred(goal, position, safe, distances));
        begin(null);
        BlastLog.debug("auto-goal target=" + goal.description() + " state=deferred reason=" + reason
                + " retry=route-reopened-or-task-completed");
    }

    private static boolean reachable(BlastAutoGoal goal, int[] distances) {
        if (distances[goal.cell] != Integer.MAX_VALUE) return true;
        if (goal.radius == 0) return false;
        int width = Dungeon.level.width();
        int x = goal.cell % width;
        for (int dy = -goal.radius; dy <= goal.radius; dy++) {
            for (int dx = -goal.radius; dx <= goal.radius; dx++) {
                int cell = goal.cell + dx + dy * width;
                if (x + dx >= 0 && x + dx < width && cell >= 0 && cell < distances.length
                        && distances[cell] != Integer.MAX_VALUE) return true;
            }
        }
        return false;
    }

    private static int openNeighbors(boolean[] safe, int position, int occupied) {
        int mask = 0;
        for (int i = 0; i < PathFinder.NEIGHBOURS8.length; i++) {
            int cell = position + PathFinder.NEIGHBOURS8[i];
            if (cell != occupied && safe[cell]) mask |= 1 << i;
        }
        return mask;
    }

    private static void retry(BlastAutoGoal goal, String reason) {
        BlastLog.debug("auto-goal target=" + goal.description() + " state=retry reason=" + reason);
    }
}
