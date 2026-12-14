package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SentryRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ToxicGasRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.shatteredpixel.shatteredpixeldungeon.tiles.CustomTilemap;
import com.watabou.utils.PathFinder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Predicate;

/** Choose Aqua Brew landing points using the actual GeyserTrap water footprint. */
final class BlastAutoAqua {
    enum Action { NONE, MOVE, THROW }
    private static final int THROW_RANGE = 8;
    private static final int SPLASH_RANGE = 2;
    private static final int SAFE_THROW_DISTANCE = 2;

    static final class Score {
        final int certain;
        final boolean opensGoal;
        final int goalProgress;
        final int newlyReachable;
        final int possible;
        final int approach;

        Score(int certain, boolean opensGoal, int goalProgress,
              int newlyReachable, int possible, int approach) {
            this.certain = certain;
            this.opensGoal = opensGoal;
            this.goalProgress = goalProgress;
            this.newlyReachable = newlyReachable;
            this.possible = possible;
            this.approach = approach;
        }
    }

    private static final class Access {
        final boolean opensGoal;
        final int goalProgress;
        final int newlyReachable;

        Access(boolean opensGoal, int goalProgress, int newlyReachable) {
            this.opensGoal = opensGoal;
            this.goalProgress = goalProgress;
            this.newlyReachable = newlyReachable;
        }

        Score score(int certain, int possible, int approach) {
            return new Score(certain, opensGoal, goalProgress, newlyReachable, possible, approach);
        }
    }

    private BlastAutoAqua() {}

    /** More certain removals, then access gained, possible removals, and movement. */
    static boolean better(Score candidate, Score previous) {
        if (previous == null) return true;
        if (candidate.certain != previous.certain)
            return candidate.certain > previous.certain;
        if (candidate.opensGoal != previous.opensGoal)
            return candidate.opensGoal;
        if (candidate.goalProgress != previous.goalProgress)
            return candidate.goalProgress > previous.goalProgress;
        if (candidate.newlyReachable != previous.newlyReachable)
            return candidate.newlyReachable > previous.newlyReachable;
        if (candidate.possible != previous.possible)
            return candidate.possible > previous.possible;
        return candidate.approach < previous.approach;
    }

    /** The first ranking key dominates all subsequent scores. Ties still need full evaluation. */
    static boolean competitiveCoverage(int certain, Score best) {
        return certain > 0 && (best == null || certain >= best.certain);
    }

    /** GeyserTrap uses the same native distance map: 0-1 certain, 2 is 2/3 chance. */
    static int countTargets(int[] sprayDistance, Iterable<Integer> trapCells, boolean certain) {
        if (trapCells == null) throw new IllegalArgumentException("Missing Aqua Brew traps");
        int count = 0;
        for (int cell : trapCells) {
            if (cell < 0 || cell >= sprayDistance.length)
                throw new IllegalArgumentException("Invalid Aqua Brew target cell");
            if (certain ? sprayDistance[cell] < 2 : sprayDistance[cell] == 2) count++;
        }
        return count;
    }

    /** Mirror Level.setCellToWater's permitted trap and floor terrain. */
    static boolean waterableTerrain(int terrain) {
        return terrain == Terrain.EMPTY || terrain == Terrain.GRASS
                || terrain == Terrain.EMBERS || terrain == Terrain.EMPTY_SP
                || terrain == Terrain.HIGH_GRASS || terrain == Terrain.FURROWED_GRASS
                || terrain == Terrain.EMPTY_DECO || terrain == Terrain.WATER
                || terrain == Terrain.TRAP || terrain == Terrain.SECRET_TRAP
                || terrain == Terrain.INACTIVE_TRAP;
    }

    static boolean canFlood(Level level, int cell) {
        if (!level.insideMap(cell) || !waterableTerrain(level.map[cell])) return false;
        int x = cell % level.width(), y = cell / level.width();
        for (CustomTilemap tile : level.customTiles) {
            int tileX = x - tile.tileX, tileY = y - tile.tileY;
            if (tileX >= 0 && tileY >= 0 && tileX < tile.tileW && tileY < tile.tileH
                    && !tile.allowWater(tileX, tileY)) return false;
        }
        return true;
    }

    /** Characters a geyser must never shove, captured once for this decision. */
    private static ArrayList<Integer> protectedPositions(Hero hero) {
        ArrayList<Integer> positions = new ArrayList<>();
        for (Char ch : Actor.chars()) {
            if (ch != hero && ch.isAlive() && (ch.alignment == Char.Alignment.ALLY
                    || !(ch instanceof Mob) || BlastAutoPlay.isAutoAttackExcluded((Mob) ch)))
                positions.add(ch.pos);
        }
        return positions;
    }

    private static boolean safeGeyser(Level level, int center, List<Integer> protectedPositions) {
        for (int pos : protectedPositions) {
            if (level.distance(center, pos) <= SPLASH_RANGE) return false;
        }
        return true;
    }

    /** Closest safe position with an unobstructed native projectile landing. */
    private static int throwingStand(Hero hero, Level level, int center,
                                     boolean[] safe, int[] distances) {
        int x = center % level.width(), y = center / level.width();
        int nearest = -1, steps = Integer.MAX_VALUE;
        for (int dy = -THROW_RANGE; dy <= THROW_RANGE; dy++) {
            int row = y + dy;
            if (row < 0 || row >= level.height()) continue;
            for (int dx = -THROW_RANGE; dx <= THROW_RANGE; dx++) {
                int col = x + dx;
                if (col < 0 || col >= level.width()) continue;
                int stand = col + row * level.width();
                int distance = Math.max(Math.abs(dx), Math.abs(dy));
                if (distance < SAFE_THROW_DISTANCE || distance > THROW_RANGE
                        || !safe[stand] || distances[stand] == Integer.MAX_VALUE
                        || distances[stand] >= steps
                         || !BlastAutoPlay.taskAvailable(BlastAutoGoal.Task.AQUA, stand, distances[stand])
                        || (hero.rooted && stand != hero.pos)
                        || new Ballistica(stand, center, Ballistica.PROJECTILE, true).collisionPos != center)
                    continue;
                nearest = stand;
                steps = distances[stand];
            }
        }
        return nearest;
    }

    /** Centers that open the same squares share the result of the path search. */
    private static Access access(Hero hero, Level level, int[] sprayDistance,
                                 ArrayList<Integer> trapCells, boolean[] safe, int[] distances,
                                 int goal, int beforeGoalDistance, Room room, Blob[] hazards,
                                 boolean[] specialBarriers, boolean[] opened,
                                 HashMap<List<Integer>, Access> byOpenCells) {
        ArrayList<Integer> openCells = new ArrayList<>(9);
        for (int cell : trapCells) {
            if (sprayDistance[cell] < 2 && !safe[cell]
                    && !BlastAutoEnvironment.hazardousAt(cell, hazards)
                    && (!specialBarriers[cell] || (room instanceof SentryRoom
                            && level.map[cell] == Terrain.EMPTY_SP))
                    && Actor.findChar(cell) == null
                    && !AutoPlayPlantSafety.isHarmful(level.plants.get(cell))) {
                openCells.add(cell);
            }
        }
        Access cached = byOpenCells.get(openCells);
        if (cached != null) return cached;
        System.arraycopy(safe, 0, opened, 0, safe.length);
        for (int cell : openCells) opened[cell] = true;
        PathFinder.buildDistanceMap(hero.pos, opened);
        int gained = 0, nearest = Integer.MAX_VALUE;
        for (int cell = 0; cell < opened.length; cell++) {
            if (PathFinder.distance[cell] == Integer.MAX_VALUE) continue;
            if (distances[cell] == Integer.MAX_VALUE) gained++;
            if (goal >= 0) nearest = Math.min(nearest, level.distance(cell, goal));
        }
        boolean opensGoal = goal >= 0 && distances[goal] == Integer.MAX_VALUE
                && PathFinder.distance[goal] != Integer.MAX_VALUE;
        Access result = new Access(opensGoal, goal >= 0 ? beforeGoalDistance - nearest : 0, gained);
        byOpenCells.put(openCells, result);
        return result;
    }

    /**
     * A landing can be normal floor, water, or a trap; only confirmed wettable
     * traps are scored. The 2/3-probability fringe never counts as guaranteed.
     */
    static Action chooseAction(Hero hero, boolean[] safe, int[] distances,
                               Room room, int goal, Blob[] hazards,
                               boolean[] specialBarriers) {
        return chooseAction(hero, safe, distances, room, goal, hazards, specialBarriers, false);
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances,
                               Room room, int goal, Blob[] hazards,
                               boolean[] specialBarriers, boolean requireRoute) {
        return chooseAction(hero, safe, distances, room, goal, hazards, specialBarriers,
                requireRoute, trap -> true);
    }

    /** Restrict scoring to priority targets without changing the actual spray footprint. */
    static Action chooseAction(Hero hero, boolean[] safe, int[] distances,
                               Room room, int goal, Blob[] hazards,
                               boolean[] specialBarriers, boolean requireRoute,
                               Predicate<Trap> targets) {
        Level level = Dungeon.level;
        validateNavigation(level, safe, distances, specialBarriers, goal);
        if (hero.belongings.lostInventory()) return Action.NONE;
        AquaBrew aqua = hero.belongings.getItem(AquaBrew.class);
        if (aqua == null || aqua.quantity() <= 0) return Action.NONE;
        boolean[] looted = room == null ? BlastAutoSpecialRooms.lootedRoomCells(level, hero, distances) : null;
        return chooseAction(hero, safe, distances, room, goal, hazards, specialBarriers,
                requireRoute, targets, looted, level.traps.valueList(), aqua);
    }

    private static void validateNavigation(Level level, boolean[] safe, int[] distances,
                                           boolean[] specialBarriers, int goal) {
        if (safe.length != level.length() || distances.length != level.length()
                || specialBarriers.length != level.length() || goal >= level.length()) {
            throw new IllegalArgumentException("Invalid Aqua Brew navigation map");
        }
    }

    /** Share the same decision's room and trap snapshot across priority and fallback scans. */
    static Action chooseAction(Hero hero, boolean[] safe, int[] distances,
                               Room room, int goal, Blob[] hazards,
                               boolean[] specialBarriers, boolean requireRoute,
                               Predicate<Trap> targets, boolean[] looted,
                               Iterable<Trap> traps, AquaBrew aqua) {
        long profileStart = BlastPerformance.start();
        try {
        Level level = Dungeon.level;
        validateNavigation(level, safe, distances, specialBarriers, goal);
        if (looted != null && looted.length != level.length()) {
            throw new IllegalArgumentException("Invalid Aqua Brew room map");
        }
        if (aqua == null || aqua.quantity() <= 0) throw new IllegalArgumentException("Missing Aqua Brew");

        ArrayList<Integer> trapCells = new ArrayList<>();
        boolean[] centers = new boolean[level.length()];
        int width = level.width();
        for (Trap trap : traps) {
            int cell = trap.pos;
            if (!level.insideMap(cell) || (looted != null && looted[cell])) continue;
            boolean vent = room instanceof ToxicGasRoom
                    && BlastAutoToxicRoom.activeVent(level, trap);
            if (!targets.test(trap) || (safe[cell] && !vent)
                    || (room != null && !room.inside(level.cellToPoint(cell)))
                    || (!(room instanceof TrapsRoom)
                            && !BlastAutoSpecialRooms.knownCell(level, hero, cell))
                    || (!BlastAutoTrapClearer.canDouse(trap, level.map[cell]) && !vent)
                    || level.plants.get(cell) != null || Actor.findChar(cell) != null
                    || !canFlood(level, cell)) continue;
            trapCells.add(cell);
            int x = cell % width, y = cell / width;
            for (int dy = -SPLASH_RANGE; dy <= SPLASH_RANGE; dy++) {
                int row = y + dy;
                if (row < 0 || row >= level.height()) continue;
                for (int dx = -SPLASH_RANGE; dx <= SPLASH_RANGE; dx++) {
                    int col = x + dx;
                    if (col >= 0 && col < width) centers[col + row * width] = true;
                }
            }
        }
        // Unlike traps, the red sentry's EMPTY_SP floor has no Trap instance.
        // The sentry planner has already verified the room entrance and unopened chest.
        if (room instanceof SentryRoom) {
            for (int y = room.top + 1; y < room.bottom; y++) {
                for (int x = room.left + 1; x < room.right; x++) {
                    int cell = x + y * width;
                    if (level.map[cell] != Terrain.EMPTY_SP || !specialBarriers[cell]
                            || !canFlood(level, cell) || level.plants.get(cell) != null
                            || Actor.findChar(cell) != null) continue;
                    trapCells.add(cell);
                    for (int dy = -SPLASH_RANGE; dy <= SPLASH_RANGE; dy++) {
                        int row = y + dy;
                        if (row < 0 || row >= level.height()) continue;
                        for (int dx = -SPLASH_RANGE; dx <= SPLASH_RANGE; dx++) {
                            int col = x + dx;
                            if (col >= 0 && col < width)
                                centers[col + row * width] = true;
                        }
                    }
                }
            }
        }
        if (trapCells.isEmpty()) return Action.NONE;

        int beforeGoalDistance = Integer.MAX_VALUE;
        if (goal >= 0) {
            for (int cell = 0; cell < level.length(); cell++) {
                if (distances[cell] != Integer.MAX_VALUE) {
                    beforeGoalDistance = Math.min(beforeGoalDistance, level.distance(cell, goal));
                }
            }
        }
        boolean[] sprayPassable = new boolean[level.length()];
        for (int i = 0; i < sprayPassable.length; i++)
            sprayPassable[i] = !level.solid[i];

        // Scratch grids belong to this search, never to a later actor turn.
        boolean[] opened = new boolean[safe.length];
        HashMap<List<Integer>, Access> byOpenCells = new HashMap<>();
        ArrayList<Integer> protectedPositions = protectedPositions(hero);
        int bestCenter = -1, bestStand = -1;
        Score best = null;
        for (int center = 0; center < centers.length; center++) {
            if (!centers[center] || !level.insideMap(center) || level.pit[center]
                    || level.solid[center] || !canFlood(level, center)
                    || Actor.findChar(center) != null || level.heaps.get(center) != null
                    || level.plants.get(center) != null
                    || !safeGeyser(level, center, protectedPositions)) continue;
            // Exactly matches GeyserTrap.activate(): traverses non-solid cells,
            // with all eight neighboring directions and a maximum of two steps.
            PathFinder.buildDistanceMap(center, sprayPassable, SPLASH_RANGE);
            int certain = countTargets(PathFinder.distance, trapCells, true);
            if (!competitiveCoverage(certain, best)) continue;

            int possible = countTargets(PathFinder.distance, trapCells, false);
            Access access = access(hero, level, PathFinder.distance, trapCells, safe, distances,
                    goal, beforeGoalDistance, room, hazards, specialBarriers, opened, byOpenCells);
            // An approach at zero distance is the best a center could achieve.
            if ((requireRoute && !access.opensGoal) || !better(access.score(certain, possible, 0), best))
                continue;
            int stand = throwingStand(hero, level, center, safe, distances);
            if (stand < 0) continue;
            Score candidate = access.score(certain, possible, distances[stand]);
            if (better(candidate, best)) {
                best = candidate;
                bestCenter = center;
                bestStand = stand;
            }
        }
        if (best == null) return Action.NONE;
        int quantity = aqua.quantity();
        BlastAutoGoal objective = BlastAutoGoal.objective(BlastAutoGoal.Task.AQUA, bestStand, 0,
                () -> Dungeon.level == level && hero.belongings.getItem(AquaBrew.class) == aqua
                        && aqua.quantity() == quantity);
        if (hero.pos != bestStand) {
            if (!BlastAutoPlay.moveTask(hero, objective, bestStand, safe, distances))
                return Action.NONE;
            BlastLog.debug("auto-aqua action=move landing=" + bestCenter
                    + " certain=" + best.certain + " possible=" + best.possible
                    + " unlocked=" + best.newlyReachable + " stand=" + bestStand);
            return Action.MOVE;
        }
        if (aqua.throwPos(hero, bestCenter) != bestCenter) return Action.NONE;
        BlastLog.debug("auto-aqua action=throw landing=" + bestCenter
                + " certain=" + best.certain + " possible=" + best.possible
                + " openedGoal=" + best.opensGoal + " unlocked=" + best.newlyReachable);
        BlastAutoPlay.actOnTask(hero, objective);
        aqua.setCurrent(hero);
        aqua.cast(hero, bestCenter);
        return Action.THROW;
    } finally {
            BlastPerformance.end("aqua-planning", profileStart);
        }
    }
}
