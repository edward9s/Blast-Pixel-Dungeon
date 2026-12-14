package com.spd.blast;

import com.badlogic.gdx.Preferences;
import com.watabou.utils.GameSettings;
import com.watabou.utils.PathFinder;

import java.lang.reflect.Proxy;
import java.util.Arrays;

public final class BlastAutoGoalProgressTest {
    private static final int WIDTH = 19;
    private static final int START = 10 * WIDTH + 9;
    private static final int TARGET = 14 * WIDTH + 8;

    private final boolean[] safe = new boolean[WIDTH * WIDTH];
    private final int[] distances = new int[safe.length];

    private BlastAutoGoalProgressTest() {
        Arrays.fill(safe, true);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void cycle(int[] path) {
        BlastAutoGoalProgress progress = new BlastAutoGoalProgress();
        BlastAutoGoal goal = BlastAutoGoal.frontier(TARGET);
        for (int i = 0; i < 20; i++) {
            int from = path[i % path.length];
            int to = path[(i + 1) % path.length];
            // A newly reported route can look shorter even when the hero returns
            // to exactly the same place.
            if (!progress.move(goal, from, to, 100 - i, safe, distances)) break;
            progress.observe(to);
        }
        check(progress.deferred(TARGET), "a returning route must be deferred");
        progress.refresh(START + 1, safe, distances);
        check(progress.deferred(TARGET), "changing position alone must not reopen a goal");
        progress.completed("item-collected");
        check(!progress.deferred(TARGET), "collecting another item makes the goal eligible again");
    }

    private void detour() {
        BlastAutoGoalProgress progress = new BlastAutoGoalProgress();
        BlastAutoGoal goal = BlastAutoGoal.frontier(TARGET);
        int from = START;
        int[] longer = {START - 1, START - 2, START - 3, START - 4, START - 5,
                START - 6, START - 7, START - 8, START - 8 - WIDTH,
                START - 8 - 2 * WIDTH, START - 7 - 2 * WIDTH, START - 6 - 2 * WIDTH};
        for (int i = 0; i < longer.length; i++) {
            int step = longer[i];
            check(progress.move(goal, from, step, i == 0 ? 6 : 20 - i, safe, distances),
                    "a safe detour should continue along distinct tiles");
            progress.observe(step);
            from = step;
        }
        check(!progress.deferred(TARGET), "the alternative route keeps the original goal");
    }

    private void blockedRoute() {
        BlastAutoGoalProgress progress = new BlastAutoGoalProgress();
        BlastAutoGoal goal = BlastAutoGoal.frontier(TARGET);
        distances[TARGET] = Integer.MAX_VALUE;
        check(!progress.blocked(goal, START, safe, distances), "allow a temporary obstruction");
        check(!progress.blocked(goal, START, safe, distances), "retry before deferring");
        check(progress.blocked(goal, START, safe, distances), "bounded retries must end");
        progress.refresh(START, safe, distances);
        check(progress.deferred(TARGET), "a blocked target must remain deferred");
        distances[TARGET] = 6;
        progress.refresh(START, safe, distances);
        check(!progress.deferred(TARGET), "a reopened route makes the target eligible");
    }

    private void failedMoveAndWindow() {
        BlastAutoGoalProgress progress = new BlastAutoGoalProgress();
        BlastAutoGoal goal = BlastAutoGoal.frontier(TARGET);
        for (int i = 0; i < 8; i++) {
            check(progress.move(goal, START, START + 1, 13 - i, safe, distances),
                    "attempts without movement use the retry budget");
            progress.observe(START);
        }
        check(!progress.move(goal, START, START + 1, 1, safe, distances),
                "changing the route estimate while standing still cannot reset retries");

        progress.reset();
        check(progress.waitForWindow(goal, START, 3, safe, distances),
                "a forecast safe window permits waiting");
        progress.observe(START);
        check(progress.move(goal, START, START + 1, 3, safe, distances),
                "waiting for the window keeps the original route");
        progress.observe(START + 1);
        check(progress.move(goal, START + 1, START + 2, 2, safe, distances),
                "verified approach resumes after the window");
    }

    private void aquaApproach() {
        BlastAutoGoalProgress progress = new BlastAutoGoalProgress();
        BlastAutoGoal goal = BlastAutoGoal.objective(BlastAutoGoal.Task.AQUA, TARGET, 0, () -> true);
        for (int attempt = 0; attempt < 8; attempt++) {
            check(progress.move(goal, START, START + 1, 4, safe, distances),
                    "Aqua approach uses the ordinary movement retry budget");
            progress.observe(START);
        }
        check(!progress.move(goal, START, START + 1, 4, safe, distances),
                "stalled Aqua approach yields to other tasks");
        check(progress.deferred(BlastAutoGoal.key(BlastAutoGoal.Task.AQUA, TARGET)),
                "the stalled throwing stand is deferred");
        progress.refresh(START, safe, distances);
        check(progress.deferred(goal.key()), "unchanged route does not reopen the stand");
        progress.completed("item-collected");
        check(!progress.deferred(goal.key()), "completed work permits retrying the approach");
    }

    public static void main(String[] args) {
        GameSettings.set((Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
                new Class<?>[]{Preferences.class}, (proxy, method, values) -> values[1]));
        PathFinder.setMapSize(WIDTH, WIDTH);
        BlastAutoGoalProgressTest test = new BlastAutoGoalProgressTest();
        test.cycle(new int[]{START, START + 1});
        test.cycle(new int[]{START, START + 1, START + 2, START + 2 + WIDTH,
                START + 1 + WIDTH, START + WIDTH});
        test.detour();
        test.blockedRoute();
        test.failedMoveAndWindow();
        test.aquaApproach();
        System.out.println("BlastAutoGoalProgressTest passed");
    }
}
