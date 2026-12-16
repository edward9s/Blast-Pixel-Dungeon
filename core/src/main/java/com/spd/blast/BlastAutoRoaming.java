package com.spd.blast;

import com.watabou.utils.PathFinder;
import com.watabou.utils.Random;
import java.util.Arrays;
import java.util.function.IntPredicate;

/** Explore unknown boundaries first, then roam across known reachable terrain. */
final class BlastAutoRoaming {
    private static final int MIN_DISTANT_STEPS = 3;
    private static final int MAX_ROCK_STEPS = 3;
    static final int PATROL_RECHECK_INTERVAL = 24;

    private final IntPredicate deferred;
    private int destination = -1;
    private boolean frontierDestination;
    private boolean[] exhaustedFrontiers;
    private boolean[] solidSnapshot;
    private int patrolDecisions;
    private final PathFinder.Path crossing = new PathFinder.Path();
    private int crossingPosition = -1;

    BlastAutoRoaming() {
        this(cell -> false);
    }

    BlastAutoRoaming(IntPredicate deferred) {
        this.deferred = deferred;
    }

    void reset() {
        clearDestination();
        exhaustedFrontiers = null;
        solidSnapshot = null;
        patrolDecisions = 0;
        crossing.clear();
        crossingPosition = -1;
    }

    int destination() {
        return destination;
    }

    boolean hasFrontier() {
        return frontierDestination;
    }

    void clearDestination() {
        destination = -1;
        frontierDestination = false;
    }

    int chooseDestination(int position, int width, boolean[] safe, int[] distances,
                          boolean[] visited, boolean[] mapped, boolean[] visible,
                          boolean[] solid) {
        // Retry exploration at low frequency while patrolling or unable to move.
        // Keep active frontier routes and reuse the caller's distance map.
        if (!frontierDestination && ++patrolDecisions >= PATROL_RECHECK_INTERVAL) {
            if (exhaustedFrontiers != null) Arrays.fill(exhaustedFrontiers, false);
            clearDestination();
            patrolDecisions = 0;
        }
        return chooseDestination(position, width, safe, distances, visited, mapped, visible,
                solid, safe, true, deferred);
    }

    int chooseFrontier(int position, int width, boolean[] safe, int[] distances,
                       boolean[] visited, boolean[] mapped, boolean[] visible,
                       boolean[] solid) {
        return chooseDestination(position, width, safe, distances, visited, mapped, visible,
                solid, safe, false, deferred);
    }

    int chooseUnfilteredFrontier(int position, int width, boolean[] safe, int[] distances,
                                 boolean[] visited, boolean[] mapped, boolean[] visible,
                                 boolean[] solid) {
        return chooseDestination(position, width, safe, distances, visited, mapped, visible,
                solid, safe, false, cell -> false);
    }

    private int chooseDestination(int position, int width, boolean[] safe, int[] distances,
                                  boolean[] visited, boolean[] mapped, boolean[] visible,
                                  boolean[] solid, boolean[] fallback, boolean allowPatrol, IntPredicate excluded) {
        int length = safe.length;
        if (width < 3 || length % width != 0 || distances.length != length
                || visited.length != length || mapped.length != length
                || visible.length != length || solid.length != length
                || position < 0 || position >= length) {
            throw new IllegalArgumentException("Invalid auto-roaming map");
        }

        // Topology changes reopen failed frontiers immediately; ordinary patrols
        // also retry periodically. Temporary movement failures use the progress guard.
        refreshFrontiers(solid);

        arrive(position, width, visited, mapped, visible);

        // Keep a reachable goal. The common navigation guard handles stalled moves.
        if (destination >= 0 && (allowPatrol || frontierDestination) && safe[destination]
                && distances[destination] != Integer.MAX_VALUE
                && !excluded.test(destination)) {
            if (frontierDestination) patrolDecisions = 0;
            return destination;
        }
        clearDestination();

        int shortest = Integer.MAX_VALUE;
        int ties = 0;
        for (int cell = 0; cell < length; cell++) {
            int steps = distances[cell];
            if (cell == position || !safe[cell] || exhaustedFrontiers[cell]
                    || steps <= 0 || steps == Integer.MAX_VALUE || steps > shortest
                    || excluded.test(cell) || !hasUnknownNeighbor(cell, width, visited, mapped, visible)) {
                continue;
            }
            if (steps < shortest) {
                shortest = steps;
                destination = cell;
                ties = 1;
            } else if (Random.Int(++ties) == 0) {
                destination = cell;
            }
        }
        if (destination >= 0) {
            frontierDestination = true;
            patrolDecisions = 0;
            return destination;
        }

        if (!allowPatrol) return -1;

        // When exploration is complete, pick a distant known safe destination.
        // Avoid one-cell shuttling where there is no meaningful route.
        int distant = -1;
        int distantCount = 0;
        int other = -1;
        int otherCount = 0;
        for (int cell = 0; cell < length; cell++) {
            int steps = distances[cell];
            if (cell == position || !fallback[cell] || exhaustedFrontiers[cell]
                    || steps <= 1 || steps == Integer.MAX_VALUE || excluded.test(cell)) continue;
            if (steps >= MIN_DISTANT_STEPS) {
                if (Random.Int(++distantCount) == 0) distant = cell;
            } else if (Random.Int(++otherCount) == 0) {
                other = cell;
            }
        }
        destination = distant >= 0 ? distant : other;
        return destination;
    }

    int miningStep(int position, int width, boolean[] safe, int[] distances,
                   boolean[] visited, boolean[] mapped, boolean[] visible,
                   boolean[] passable, boolean[] solid) {
        boolean[] floor = new boolean[safe.length];
        for (int cell = 0; cell < safe.length; cell++) {
            floor[cell] = safe[cell] && passable[cell];
        }
        if (!passable[position]) {
            arrive(position, width, visited, mapped, visible);
            if (!crossing.isEmpty() && crossing.getFirst() == position) {
                crossing.removeFirst();
                crossingPosition = position;
            }
            if (crossingPosition == position && !crossing.isEmpty()
                    && floor[crossing.getLast()] && crossing.stream().allMatch(cell -> safe[cell])) {
                return crossing.getFirst();
            }
            // Recover after loading in rock or after the planned landing becomes unsafe.
            crossing.clear();
            clearDestination();
            int landing = -1;
            int shortest = Integer.MAX_VALUE;
            for (int cell = 0; cell < floor.length; cell++) {
                if (floor[cell] && distances[cell] < shortest) {
                    shortest = distances[cell];
                    landing = cell;
                }
            }
            return landing < 0 ? -1 : PathFinder.getStep(position, landing, safe);
        }

        crossing.clear();
        boolean[] goals = floor.clone();
        for (int cell = 0; cell < safe.length; cell++) {
            if (safe[cell] && !goals[cell]) goals[cell] = adjacentFloor(cell, floor) >= 0;
        }
        MiningRoutes routes = new MiningRoutes(position, width, safe, floor);
        int goal = chooseDestination(position, width, goals, routes.distances, visited, mapped,
                visible, solid, floor, true, deferred);
        if (goal < 0) return -1;
        PathFinder.Path route = routes.routeTo(goal);
        if (!floor[goal]) route.add(adjacentFloor(goal, floor));
        for (int cell : route) {
            crossing.add(cell);
            if (floor[cell]) break;
        }
        crossingPosition = position;
        return crossing.getFirst();
    }

    private static int adjacentFloor(int cell, boolean[] floor) {
        // Roaming only admits interior cells, so the neighbors are inside the array.
        for (int offset : PathFinder.NEIGHBOURS8) {
            if (floor[cell + offset]) return cell + offset;
        }
        return -1;
    }

    /** A cell reached through rock and the same cell reached from floor can have different exits. */
    private static final class MiningRoutes {
        private static final int STATES_PER_CELL = MAX_ROCK_STEPS + 1;

        private final int start;
        private final int[] previous;
        private final int[] reached;
        private final int[] distances;

        MiningRoutes(int position, int width, boolean[] safe, boolean[] floor) {
            int length = safe.length;
            int height = length / width;
            start = position * STATES_PER_CELL;
            previous = new int[length * STATES_PER_CELL];
            reached = new int[length];
            distances = new int[length];
            Arrays.fill(previous, -1);
            Arrays.fill(distances, Integer.MAX_VALUE);

            int[] queue = new int[previous.length];
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            previous[start] = start;
            reached[position] = start;
            distances[position] = 0;
            for (int steps = 1; head < tail; steps++) {
                int layerEnd = tail;
                while (head < layerEnd) {
                    int state = queue[head++];
                    int cell = state / STATES_PER_CELL;
                    int rock = state % STATES_PER_CELL;
                    int x = cell % width;
                    int y = cell / width;
                    for (int ny = Math.max(0, y - 1); ny <= Math.min(height - 1, y + 1); ny++) {
                        for (int nx = Math.max(0, x - 1); nx <= Math.min(width - 1, x + 1); nx++) {
                            int next = nx + ny * width;
                            if (next == cell || !safe[next]) continue;
                            int nextRock = floor[next] ? 0 : rock + 1;
                            if (nextRock > MAX_ROCK_STEPS) continue;
                            int nextState = next * STATES_PER_CELL + nextRock;
                            if (previous[nextState] >= 0) continue;
                            previous[nextState] = state;
                            queue[tail++] = nextState;
                            if (distances[next] == Integer.MAX_VALUE) {
                                distances[next] = steps;
                                reached[next] = nextState;
                            }
                        }
                    }
                }
            }
        }

        PathFinder.Path routeTo(int goal) {
            PathFinder.Path route = new PathFinder.Path();
            for (int state = reached[goal]; state != start; state = previous[state]) {
                route.addFirst(state / STATES_PER_CELL);
            }
            return route;
        }
    }

    boolean pendingFrontier(int cell, int position, int width, boolean[] visited,
                            boolean[] mapped, boolean[] visible, boolean[] solid) {
        boolean unknown = hasUnknownNeighbor(cell, width, visited, mapped, visible);
        if (cell != position && unknown) return true;
        if (cell == position && unknown) {
            refreshFrontiers(solid);
            exhaustedFrontiers[cell] = true;
        }
        if (destination == cell) clearDestination();
        return false;
    }

    boolean frontierRevealed(int cell, int width, boolean[] visited, boolean[] mapped, boolean[] visible) {
        return !hasUnknownNeighbor(cell, width, visited, mapped, visible);
    }

    private void refreshFrontiers(boolean[] solid) {
        if (exhaustedFrontiers == null) {
            exhaustedFrontiers = new boolean[solid.length];
            solidSnapshot = solid.clone();
        } else if (!Arrays.equals(solidSnapshot, solid)) {
            Arrays.fill(exhaustedFrontiers, false);
            System.arraycopy(solid, 0, solidSnapshot, 0, solid.length);
            // Do not let a retained patrol delay exploration after a terrain change.
            if (!frontierDestination) clearDestination();
            patrolDecisions = 0;
        }
    }

    private void arrive(int position, int width, boolean[] visited, boolean[] mapped, boolean[] visible) {
        if (destination != position) return;
        if (frontierDestination && hasUnknownNeighbor(position, width, visited, mapped, visible)) {
            exhaustedFrontiers[position] = true;
        }
        clearDestination();
    }

    private static boolean hasUnknownNeighbor(int cell, int width, boolean[] visited,
                                               boolean[] mapped, boolean[] visible) {
        int height = visited.length / width;
        int x = cell % width;
        int y = cell / width;
        for (int dy = -1; dy <= 1; dy++) {
            int ny = y + dy;
            if (ny <= 0 || ny >= height - 1) continue;
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx;
                if (nx <= 0 || nx >= width - 1) continue;
                int adjacent = nx + ny * width;
                if (!visited[adjacent] && !mapped[adjacent] && !visible[adjacent]) {
                    return true;
                }
            }
        }
        return false;
    }
}
