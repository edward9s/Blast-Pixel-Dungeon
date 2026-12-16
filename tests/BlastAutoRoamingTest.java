package com.spd.blast;

import com.watabou.utils.PathFinder;
import java.util.Arrays;

/** Regression checks for frontier selection, failure memory, and idle roaming. */
public final class BlastAutoRoamingTest {
    private static void equal(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + " got " + actual);
        }
    }

    private static final class Map {
        final int width = 7;
        final boolean[] safe = new boolean[49];
        final int[] distances = new int[49];
        final boolean[] visited = new boolean[49];
        final boolean[] mapped = new boolean[49];
        final boolean[] visible = new boolean[49];
        final boolean[] solid = new boolean[49];

        Map() {
            Arrays.fill(distances, Integer.MAX_VALUE);
            Arrays.fill(visited, true);
            visited[15] = false;
            visited[33] = false;
            safe[16] = true;
            safe[32] = true;
            safe[24] = true;
            distances[16] = 2;
            distances[32] = 4;
            distances[24] = 0;
        }

        int select(BlastAutoRoaming roaming, int position) {
            return roaming.chooseDestination(position, width, safe, distances,
                    visited, mapped, visible, solid);
        }
    }

    private static final class Mine {
        static final int WIDTH = 11;
        static final int START = 3 * WIDTH + 2;

        final boolean[] safe = new boolean[WIDTH * 7];
        final boolean[] passable = new boolean[safe.length];
        final boolean[] solid = new boolean[safe.length];
        final boolean[] visited = new boolean[safe.length];
        final boolean[] mapped = new boolean[safe.length];
        final boolean[] visible = new boolean[safe.length];
        final BlastAutoRoaming roaming = new BlastAutoRoaming();

        Mine(int landing) {
            PathFinder.setMapSize(WIDTH, 7);
            Arrays.fill(visited, true);
            Arrays.fill(solid, true);
            Arrays.fill(safe, START, landing + 1, true);
            floor(START);
            floor(landing);
        }

        void floor(int cell) {
            solid[cell] = false;
            safe[cell] = true;
            passable[cell] = true;
        }

        int step(int position) {
            PathFinder.buildDistanceMap(position, safe);
            return roaming.miningStep(position, WIDTH, safe, PathFinder.distance.clone(),
                    visited, mapped, visible, passable, solid);
        }
    }

    private static void mining() {
        int start = Mine.START;
        Mine crossing = new Mine(start + 4);
        crossing.visited[start + 5] = false;
        for (int step = 0; step < 4; step++) {
            equal(start + step + 1, crossing.step(start + step),
                    "three rock steps followed by the committed landing");
        }

        Mine thickRock = new Mine(start + 5);
        thickRock.visited[start + 6] = false;
        thickRock.floor(start - Mine.WIDTH);
        thickRock.floor(start - 2 * Mine.WIDTH);
        equal(start - Mine.WIDTH, thickRock.step(start),
                "a four-rock shortcut must give way to a floor route");

        Mine peek = new Mine(start);
        peek.safe[start + 1] = true;
        peek.visited[start + 2] = false;
        equal(start + 1, peek.step(start), "rock frontier with a safe return can be explored");
        equal(start, peek.step(start + 1), "a rock frontier returns to floor");
        equal(-1, peek.step(start), "an unchanged rocky frontier is exhausted");

        Mine blockedLanding = new Mine(start + 4);
        blockedLanding.visited[start + 5] = false;
        equal(start + 1, blockedLanding.step(start), "start a bounded crossing");
        blockedLanding.safe[start + 4] = false;
        equal(start, blockedLanding.step(start + 1), "a blocked landing triggers a safe retreat");

        Mine loadedInRock = new Mine(start + 6);
        equal(start + 2, loadedInRock.step(start + 3),
                "a hero loaded inside rock heads toward nearby floor");
    }

    private static void legalMiningDetour() {
        int start = Mine.START;
        int landing = start + 5;
        Mine detour = new Mine(landing);
        detour.visited[landing + 1] = false;
        // The direct line is faster but crosses four rocks. The upper route
        // also needs to cross rock, so a floor-only search cannot leave start.
        detour.safe[start - Mine.WIDTH] = true;
        for (int cell = start - 2 * Mine.WIDTH; cell < landing - 2 * Mine.WIDTH; cell++) {
            detour.floor(cell);
        }
        detour.floor(landing - Mine.WIDTH);
        int position = start;
        int rock = 0;
        for (int steps = 0; steps < 12; steps++) {
            int next = detour.step(position);
            if (next < 0) throw new AssertionError("a legal route out of the pocket exists");
            if (steps == 0) equal(start - Mine.WIDTH, next, "take the bounded detour");
            rock = detour.passable[next] ? 0 : rock + 1;
            if (rock > 3) throw new AssertionError("the detour crossed too much rock");
            if (next == landing || next == landing - Mine.WIDTH) return;
            position = next;
        }
        throw new AssertionError("the hero did not reach the far frontier");
    }

    private static void knownRockIsNotAnIdleDestination() {
        int start = Mine.START;
        Mine pocket = new Mine(start);
        pocket.floor(start + 1);
        pocket.safe[start + 2] = true;
        equal(-1, pocket.step(start), "fully explored rock has no value as a roaming goal");
    }

    private static void patrolRechecksReopenedRoute() {
        Map map = new Map();
        map.visited[33] = true;
        map.safe[16] = false;
        map.distances[16] = Integer.MAX_VALUE;
        BlastAutoRoaming roaming = new BlastAutoRoaming();
        equal(32, map.select(roaming, 24), "patrol when the only frontier is blocked");

        // The trap or temporary obstacle clears without changing solid terrain.
        map.safe[16] = true;
        map.distances[16] = 2;
        for (int i = 1; i < BlastAutoRoaming.PATROL_RECHECK_INTERVAL - 1; i++) {
            equal(32, map.select(roaming, 24), "retain patrol until the scheduled recheck");
        }
        equal(16, map.select(roaming, 24), "a reopened route preempts the retained patrol");
        for (int i = 0; i < BlastAutoRoaming.PATROL_RECHECK_INTERVAL * 2; i++) {
            equal(16, map.select(roaming, 24), "periodic checks never interrupt active exploration");
        }
    }

    private static void patrolRechecksExhaustedFrontier() {
        Map map = new Map();
        map.visited[33] = true;
        BlastAutoRoaming roaming = new BlastAutoRoaming();
        equal(16, map.select(roaming, 24), "initial frontier");
        map.distances[16] = 0;
        map.distances[24] = 1;
        map.distances[32] = 3;
        equal(32, map.select(roaming, 16), "failed observation falls back to patrol");

        map.distances[16] = 2;
        map.distances[24] = 0;
        map.distances[32] = 4;
        for (int i = 0; i < BlastAutoRoaming.PATROL_RECHECK_INTERVAL - 1; i++) {
            // Other tasks may cancel the patrol; the retry budget must survive.
            roaming.clearDestination();
            equal(32, map.select(roaming, 24), "failed frontier remains temporarily excluded");
        }
        equal(16, map.select(roaming, 24), "retry a failed frontier without restarting the game");
    }

    private static void idleRechecksExhaustedFrontier() {
        Map map = new Map();
        map.visited[33] = true;
        map.safe[32] = false;
        map.distances[32] = Integer.MAX_VALUE;
        BlastAutoRoaming roaming = new BlastAutoRoaming();
        equal(16, map.select(roaming, 24), "initial frontier");
        map.distances[16] = 0;
        map.distances[24] = 1;
        equal(-1, map.select(roaming, 16), "no idle destination after failed exploration");
        map.distances[16] = 2;
        map.distances[24] = 0;
        for (int i = 0; i < BlastAutoRoaming.PATROL_RECHECK_INTERVAL - 1; i++) {
            equal(-1, map.select(roaming, 24), "wait without repeatedly retrying the same frontier");
        }
        equal(16, map.select(roaming, 24), "stationary auto-play also retries exploration");
    }

    private static void patrolRechecksTerrainChange() {
        Map map = new Map();
        map.visited[33] = true;
        map.safe[16] = false;
        map.distances[16] = Integer.MAX_VALUE;
        BlastAutoRoaming roaming = new BlastAutoRoaming();
        equal(32, map.select(roaming, 24), "initial patrol");
        map.safe[16] = true;
        map.distances[16] = 2;
        map.solid[17] = true;
        equal(16, map.select(roaming, 24), "terrain change immediately reopens exploration");
    }

    public static void main(String[] args) {
        Map exhausted = new Map();
        Arrays.fill(exhausted.visited, true);
        BlastAutoRoaming patrol = new BlastAutoRoaming();
        int idleGoal = exhausted.select(patrol, 24);
        if (idleGoal < 0) throw new AssertionError("ordinary roaming still patrols");
        equal(-1, patrol.chooseFrontier(24, exhausted.width, exhausted.safe, exhausted.distances,
                exhausted.visited, exhausted.mapped, exhausted.visible, exhausted.solid),
                "auto-clear does not mistake a retained patrol for a frontier");
        exhausted.visited[15] = false;
        equal(16, patrol.chooseFrontier(24, exhausted.width, exhausted.safe, exhausted.distances,
                exhausted.visited, exhausted.mapped, exhausted.visible, exhausted.solid),
                "reachable unexplored frontier still has priority");
        Map stableMap = new Map();
        BlastAutoRoaming stable = new BlastAutoRoaming();
        equal(16, stableMap.select(stable, 24), "initial reachable frontier");
        for (int i = 0; i < 5; i++) {
            equal(16, stableMap.select(stable, 24),
                    "another automatic task cannot prematurely abandon roaming");
        }
        stableMap.safe[8] = true;
        stableMap.distances[8] = 5;
        equal(16, stableMap.select(stable, 24),
                "temporary navigation changes do not reset a reachable goal");
        stableMap.safe[16] = false;
        stableMap.distances[16] = Integer.MAX_VALUE;
        equal(32, stableMap.select(stable, 24), "inaccessible frontier is replaced");

        Map interruptedMap = new Map();
        interruptedMap.safe[23] = true;
        BlastAutoRoaming interruptedRoam = new BlastAutoRoaming();
        equal(16, interruptedMap.select(interruptedRoam, 24), "original roaming target");
        interruptedMap.distances[16] = 1;
        equal(16, interruptedMap.select(interruptedRoam, 23), "approaching original target");
        interruptedMap.distances[16] = 2;
        equal(16, interruptedMap.select(interruptedRoam, 24),
                "intervening task does not mark current frontier failed");

        Map map = new Map();
        BlastAutoRoaming roaming = new BlastAutoRoaming();
        equal(16, map.select(roaming, 24), "nearest frontier");

        map.distances[32] = 1;
        equal(16, map.select(roaming, 24), "retain current target");
        map.distances[32] = 4;

        map.distances[16] = 0;
        map.distances[32] = 3;
        equal(32, map.select(roaming, 16), "reject failed corner");

        map.distances[16] = 3;
        map.distances[32] = 0;
        equal(-1, map.select(roaming, 32), "exhausted frontiers");
        equal(-1, map.select(roaming, 32), "remain idle without new exploration");

        map.solid[17] = true;
        equal(16, map.select(roaming, 32), "retest after topology change");

        Map complete = new Map();
        Arrays.fill(complete.visited, true);
        BlastAutoRoaming ordinary = new BlastAutoRoaming();
        equal(32, complete.select(ordinary, 24),
                "completed exploration still roams to a distant cell");
        ordinary.clearDestination();
        complete.distances[16] = 3;
        complete.distances[32] = 2;
        equal(16, complete.select(ordinary, 24),
                "longer roaming trip preferred to short trip");
        ordinary.clearDestination();
        complete.distances[16] = 1;
        equal(32, complete.select(ordinary, 24),
                "two-step wandering preferred over one-step bounce");
        ordinary.clearDestination();
        complete.distances[32] = Integer.MAX_VALUE;
        equal(-1, complete.select(ordinary, 24),
                "avoid adjacent-only oscillation");

        Map mapped = new Map();
        mapped.mapped[15] = true;
        mapped.visited[33] = true;
        equal(32, mapped.select(new BlastAutoRoaming(), 24),
                "mapped cells do not count as frontiers");
        mapped.mapped[15] = false;
        mapped.visible[15] = true;
        equal(32, mapped.select(new BlastAutoRoaming(), 24),
                "visible cells do not count as frontiers");

        Map unreachable = new Map();
        unreachable.safe[16] = false;
        unreachable.distances[32] = Integer.MAX_VALUE;
        equal(-1, unreachable.select(new BlastAutoRoaming(), 24),
                "unreachable frontier or fallback excluded");

        Map handoff = new Map();
        BlastAutoRoaming interrupted = new BlastAutoRoaming();
        equal(16, handoff.select(interrupted, 24), "initial roam goal");
        interrupted.clearDestination();
        handoff.distances[32] = 1;
        equal(32, handoff.select(interrupted, 24),
                "farming cancels stale roaming destination");

        Map resumed = new Map();
        BlastAutoRoaming afterManual = new BlastAutoRoaming();
        int frontier = resumed.select(afterManual, 24);
        afterManual.reset();
        if (!afterManual.pendingFrontier(frontier, 24, resumed.width, resumed.visited,
                resumed.mapped, resumed.visible, resumed.solid)) {
            throw new AssertionError("An unfinished frontier survives a roaming reset");
        }
        if (afterManual.pendingFrontier(frontier, frontier, resumed.width, resumed.visited,
                resumed.mapped, resumed.visible, resumed.solid)) {
            throw new AssertionError("An arrived frontier is no longer pending");
        }
        equal(32, resumed.select(afterManual, 24),
                "an approached frontier that reveals no ground is exhausted");

        patrolRechecksReopenedRoute();
        patrolRechecksExhaustedFrontier();
        idleRechecksExhaustedFrontier();
        patrolRechecksTerrainChange();
        mining();
        legalMiningDetour();
        knownRockIsNotAnIdleDestination();
        System.out.println("BlastAutoRoamingTest passed");
    }
}
