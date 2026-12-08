package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blizzard;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ConfusionGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Electricity;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Freezing;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.GooWarn;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Inferno;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ParalyticGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SmokeScreen;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.StenchGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.StormCloud;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.VaultFlameTraps;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Web;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.BlobImmunity;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.levels.CavesBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.MagicalFireRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SentryRoom;
import com.watabou.utils.Point;
import com.watabou.utils.Rect;
import com.watabou.utils.PathFinder;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** Blast auto-play only: exclude active environmental hazards from movement. */
public final class BlastAutoEnvironment {
    static final int MAX_WATER_STEPS = 4;

    static final List<Class<? extends Blob>> HAZARD_TYPES = Arrays.asList(
            Fire.class, BombFire.class, Inferno.class, VaultFlameTraps.class,
            MagicalFireRoom.EternalFire.class,
            ToxicGas.class, CorrosiveGas.class, ParalyticGas.class,
            StenchGas.class, ConfusionGas.class, Electricity.class,
            StormCloud.class, Freezing.class, BombFreezing.class, Blizzard.class,
            SmokeScreen.class, Web.class, GooWarn.class);

    private BlastAutoEnvironment() {}

    /** Scope the movement exception to native trap-created blobs, not bomb or boss effects. */
    static boolean purityHazard(Class<? extends Blob> type) {
        return type == Freezing.class || type == Fire.class || type == ToxicGas.class
                || type == ConfusionGas.class || type == CorrosiveGas.class;
    }

    /** Resolve active blobs once per actor turn, not once per cell. */
    static Blob[] activeHazards(Level level) {
        return activeHazards(level, false);
    }

    static Blob[] activeHazards(Level level, boolean planFlames) {
        Blob[] active = new Blob[HAZARD_TYPES.size()];
        Hero hero = Dungeon.hero;
        boolean permanentPurity = hero != null && hero.buff(BlastTestBuffs.Purity.class) != null;
        boolean temporaryPurity = hero != null && BlastSettings.autoClear()
                && hero.buff(BlobImmunity.class) != null;
        int count = 0;
        for (Class<? extends Blob> type : HAZARD_TYPES) {
            Blob blob = level.blobs.get(type);
            if (blob == null || blob.volume <= 0) continue;
            if (type == VaultFlameTraps.class && planFlames) continue;
            if (hero != null && (type == VaultFlameTraps.class || permanentPurity
                    || (temporaryPurity && purityHazard(type))) && hero.isImmune(type)) continue;
            if (blob.cur == null || blob.cur.length != level.length()) {
                throw new IllegalStateException("Invalid environmental blob: " + type.getName());
            }
            active[count++] = blob;
        }
        return active;
    }

    /** Forecast the native cardinal water conduction before Electricity.evolve runs. */
    static boolean[] electricityDanger(Level level, Blob[] hazards) {
        Blob electricity = activeElectricity(hazards);
        return electricity == null ? null : electricityDanger(level.width(), level.water, electricity.cur);
    }

    static Blob activeElectricity(Blob[] hazards) {
        for (Blob blob : hazards) {
            if (blob == null) break;
            if (blob instanceof Electricity) return blob;
        }
        return null;
    }

    static boolean[] electricityDanger(int width, boolean[] water, int[] charge) {
        if (width <= 0 || water.length != charge.length || charge.length % width != 0) {
            throw new IllegalArgumentException("Invalid electricity map");
        }
        boolean[] danger = new boolean[charge.length];
        int[] queue = new int[charge.length];
        int end = 0;
        for (int cell = 0; cell < charge.length; cell++) {
            if (charge[cell] > 0) {
                danger[cell] = true;
                queue[end++] = cell;
            }
        }
        for (int start = 0; start < end; start++) {
            int cell = queue[start];
            int x = cell % width;
            if (cell >= width) end = conduct(cell - width, water, danger, queue, end);
            if (x > 0) end = conduct(cell - 1, water, danger, queue, end);
            if (x < width - 1) end = conduct(cell + 1, water, danger, queue, end);
            if (cell < charge.length - width)
                end = conduct(cell + width, water, danger, queue, end);
        }
        return danger;
    }

    private static int conduct(int cell, boolean[] water, boolean[] danger, int[] queue, int end) {
        if (water[cell] && !danger[cell]) {
            danger[cell] = true;
            queue[end++] = cell;
        }
        return end;
    }

    /** Native trap freezing decays; do not patrol while it blocks the remaining frontier. */
    static boolean activeTrapFreezing(Blob[] hazards) {
        for (Blob blob : hazards) {
            if (blob == null) break;
            if (blob.getClass() == Freezing.class) return true;
        }
        return false;
    }

    /** Positive blob volume at a cell marks it unsuitable for automatic movement. */
    static boolean hazardousAt(int cell, Blob[] hazards) {
        for (Blob blob : hazards) {
            if (blob == null) break;
            if (blob.cur[cell] > 0) return true;
        }
        return false;
    }

    /**
     * Emergency escape may cross gas, but never another hazard on the same tile.
     * This keeps gas escape from cutting through flames, electricity or webs.
     */
    static boolean gasOnlyAt(int cell, Blob[] hazards) {
        boolean gas = false;
        for (Blob blob : hazards) {
            if (blob == null) break;
            if (blob.cur[cell] <= 0) continue;
            if (blob instanceof ToxicGas || blob instanceof CorrosiveGas
                    || blob instanceof ParalyticGas || blob instanceof StenchGas
                    || blob instanceof ConfusionGas || blob instanceof SmokeScreen) {
                gas = true;
            } else {
                return false;
            }
        }
        return gas;
    }

    /** Find the nearest clean tile reachable by an emergency escape route. */
    static int nearestSafeExit(int origin, boolean[] safe, int[] escapeDistances) {
        if (safe == null || escapeDistances == null || safe.length != escapeDistances.length
                || origin < 0 || origin >= safe.length) {
            throw new IllegalArgumentException("Invalid escape navigation map");
        }
        int goal = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < safe.length; cell++) {
            int distance = escapeDistances[cell];
            if (cell != origin && safe[cell] && distance > 0 && distance < shortest) {
                shortest = distance;
                goal = cell;
            }
        }
        return goal;
    }

    /** Water conducts on the next PylonEnergy tick even before its blob cell is seeded. */
    static boolean pylonDanger(Blob energy, boolean water, int cell) {
        return energy != null && energy.volume > 0 && (water || energy.cur[cell] > 0);
    }

    static Blob pylonEnergy(Level level) {
        return level instanceof CavesBossLevel
                ? level.blobs.get(CavesBossLevel.PylonEnergy.class) : null;
    }

    /** Find a dry attack position, minimizing charged steps before total steps. */
    static int pylonCrossingStep(Level level, int origin, int pylon,
                                 boolean[] passable, boolean[] charged) {
        int[] costs = new int[level.length()];
        Arrays.fill(costs, Integer.MAX_VALUE);
        costs[origin] = 0;
        int chargeCost = level.length();
        PriorityQueue<PylonRoute> routes = new PriorityQueue<>(
                Comparator.comparingInt((PylonRoute route) -> route.cost)
                        .thenComparingInt(route -> route.cell));
        routes.add(new PylonRoute(origin, 0, -1));
        while (!routes.isEmpty()) {
            PylonRoute route = routes.remove();
            if (route.cost != costs[route.cell]) continue;
            if (!charged[route.cell] && level.adjacent(route.cell, pylon)) return route.first;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = route.cell + offset;
                if (!level.insideMap(cell) || !passable[cell]) continue;
                int cost = route.cost + 1 + (charged[cell] ? chargeCost : 0);
                if (cost >= costs[cell]) continue;
                costs[cell] = cost;
                routes.add(new PylonRoute(cell, cost, route.first < 0 ? cell : route.first));
            }
        }
        return -1;
    }

    private static final class PylonRoute {
        final int cell;
        final int cost;
        final int first;

        PylonRoute(int cell, int cost, int first) {
            this.cell = cell;
            this.cost = cost;
            this.first = first;
        }
    }

    /** Mark active environmental barriers once before auto-play pathfinding. */
    static boolean[] activeSpecialBarriers(Level level) {
        boolean[] dangerous = new boolean[level.length()];
        Blob energy = pylonEnergy(level);
        if (energy != null && energy.volume > 0) {
            for (int cell = 0; cell < dangerous.length; cell++) {
                dangerous[cell] = pylonDanger(energy, level.water[cell], cell);
            }
        }
        if (!(level instanceof RegularLevel)) return dangerous;

        List<Room> rooms = null;
        for (Mob mob : level.mobs) {
            if (!(mob instanceof SentryRoom.Sentry) || !mob.isAlive()) continue;
            if (rooms == null) rooms = ((RegularLevel) level).rooms();
            for (Room room : rooms) {
                if (room instanceof SentryRoom
                        && room.inside(level.cellToPoint(mob.pos))) {
                    markSentryFloors(level.map, level.width(), room, dangerous);
                    break;
                }
            }
        }
        Blob eternalFire = level.blobs.get(MagicalFireRoom.EternalFire.class);
        if (eternalFire != null && eternalFire.volume > 0) {
            if (eternalFire.cur == null || eternalFire.cur.length != level.length()) {
                throw new IllegalStateException("Invalid magical fire navigation state");
            }
            markEternalFire(eternalFire.cur, level.width(), dangerous);
            MagicalFireRoom fireRoom = (MagicalFireRoom) ((RegularLevel) level).room(MagicalFireRoom.class);
            if (fireRoom == null || fireRoom.entrance() == null) {
                throw new IllegalStateException("Active magical fire without its room");
            }
            // Free Movement must not bypass the puzzle through surrounding walls.
            markFireRoomPerimeter(level.width(), fireRoom, fireRoom.entrance(), dangerous);
        }
        return dangerous;
    }

    /** Eternal fire ignites characters on its tile and four neighboring tiles. */
    static void markEternalFire(int[] flames, int width, boolean[] dangerous) {
        if (width <= 0 || flames.length != dangerous.length || flames.length % width != 0) {
            throw new IllegalArgumentException("Invalid magical fire grid");
        }
        for (int cell = 0; cell < flames.length; cell++) {
            if (flames[cell] <= 0) continue;
            dangerous[cell] = true;
            if (cell % width > 0) dangerous[cell - 1] = true;
            if (cell % width < width - 1) dangerous[cell + 1] = true;
            if (cell >= width) dangerous[cell - width] = true;
            if (cell + width < flames.length) dangerous[cell + width] = true;
        }
    }

    /** Keep a live magical-fire room's perimeter closed except at its entrance. */
    static void markFireRoomPerimeter(int width, Rect room, Point entrance, boolean[] dangerous) {
        if (width <= 0 || dangerous.length % width != 0
                || room.left < 0 || room.top < 0 || room.left >= room.right
                || room.top >= room.bottom || room.right >= width
                || room.bottom >= dangerous.length / width
                || entrance == null || entrance.x < room.left || entrance.x > room.right
                || entrance.y < room.top || entrance.y > room.bottom
                || (entrance.x != room.left && entrance.x != room.right
                        && entrance.y != room.top && entrance.y != room.bottom)) {
            throw new IllegalArgumentException("Invalid magical fire room boundary");
        }
        for (int y = room.top; y <= room.bottom; y++) {
            for (int x = room.left; x <= room.right; x++) {
                if ((x == room.left || x == room.right || y == room.top || y == room.bottom)
                        && (x != entrance.x || y != entrance.y)) {
                    dangerous[x + y * width] = true;
                }
            }
        }
    }

    /** Special floors outside the sentry room must remain traversable. */
    static void markSentryFloors(int[] terrain, int width, Rect room, boolean[] dangerous) {
        if (width <= 0 || terrain.length != dangerous.length
                || terrain.length % width != 0 || room.left < 0 || room.top < 0
                || room.right >= width || room.bottom >= terrain.length / width) {
            throw new IllegalArgumentException("Invalid sentry room map");
        }
        for (int y = room.top + 1; y < room.bottom; y++) {
            for (int x = room.left + 1; x < room.right; x++) {
                int cell = x + y * width;
                if (terrain[cell] == Terrain.EMPTY_SP) dangerous[cell] = true;
            }
        }
    }

    /**
     * Pick the nearest safe water cell using the auto-play distance map.
     * Never seek water farther than four moves; an unreachable or unsafe
     * water cell is not an extinguishing destination.
     */
    static int nearbyWater(int origin, boolean[] water, boolean[] safe, int[] distances) {
        if (water.length != safe.length || safe.length != distances.length) {
            throw new IllegalArgumentException("Inconsistent water navigation arrays");
        }
        if (water[origin]) return -1;
        int target = -1;
        int shortest = MAX_WATER_STEPS + 1;
        for (int cell = 0; cell < water.length; cell++) {
            if (water[cell] && safe[cell] && distances[cell] > 0
                    && distances[cell] < shortest) {
                shortest = distances[cell];
                target = cell;
            }
        }
        return target;
    }
}
