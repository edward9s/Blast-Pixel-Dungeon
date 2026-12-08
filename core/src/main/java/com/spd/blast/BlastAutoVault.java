package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.VaultFlameTraps;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Invisibility;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfPurity;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultCircleScanTreasureRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultFlamesTreasureRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultHardLaserTreasureRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultLaserTreasureRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultManyScansRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultTreasureRoom;
import com.watabou.utils.PathFinder;

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultLaser;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultSentry;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.ConeAOE;

/** One-turn vault machinery forecast; never assumes test invulnerability protects the hero. */
final class BlastAutoVault {
    private static final int HAZARD_LOOKAHEAD = 16;

    private BlastAutoVault() {}

    /**
     * Find a safe staging tile next to a temporarily blocked route to unexplored
     * floor. A caller at the staging tile must advance one turn and re-plan.
     */
    static int stagingCell(Hero hero, Level level, boolean[] safe, int[] distances) {
        if (!(level instanceof VaultLevel)) return -1;
        boolean[] danger = imminent(hero, level, false);
        int best = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < danger.length; cell++) {
            if (!danger[cell] || level.solid[cell] || level.pit[cell]) continue;
            boolean unexploredBeyond = false;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int next = cell + offset;
                if (level.insideMap(next) && !level.solid[next] && !level.pit[next]
                        && !level.visited[next] && !level.mapped[next]
                        && !hero.fieldOfView[next]) {
                    unexploredBeyond = true;
                    break;
                }
            }
            if (!unexploredBeyond) continue;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int stand = cell + offset;
                if (!level.insideMap(stand) || !safe[stand]
                        || distances[stand] == Integer.MAX_VALUE) continue;
                if (distances[stand] < shortest) {
                    best = stand;
                    shortest = distances[stand];
                }
            }
        }
        return best;
    }

    private static boolean periodic(VaultFlameTraps flames, int cell) {
        return flames.afterTriggerCooldowns != null && flames.afterTriggerCooldowns[cell] > 0
                && flames.afterTriggerCooldowns[cell] > flames.triggersAfterCooldown[cell];
    }

    static boolean nearTimedHazard(Hero hero, Level level) {
        long profileStart = BlastPerformance.start();
        try {
        if (!(level instanceof VaultLevel)) return false;
        VaultFlameTraps flames = (VaultFlameTraps) level.blobs.get(VaultFlameTraps.class);
        if (flames != null && !hero.isImmune(VaultFlameTraps.class)) {
            for (int offset : PathFinder.NEIGHBOURS9) {
                int cell = hero.pos + offset;
                if (threatensNearbyStep(hero, level, cell) && periodic(flames, cell)) return true;
            }
        }
        for (Mob mob : level.mobs) {
            if (!mob.isAlive()) continue;
            if (mob instanceof VaultSentry) {
                VaultSentry sentry = (VaultSentry) mob;
                if (scanThreatensNearbyStep(hero, level, sentry)) return true;
            }
            if (!(mob instanceof VaultLaser)) continue;
            VaultLaser laser = (VaultLaser) mob;
            if (laser.afterShotCooldown == Integer.MAX_VALUE && laser.curCooldown > HAZARD_LOOKAHEAD) continue;
            validateLaser(laser);
            for (int direction : laser.laserDirs) {
                if (!beamNear(laser.pos, direction, hero.pos, level.width(), 1)) continue;
                Ballistica beam = laserBeam(laser, direction);
                for (int cell : beam.subPath(1, beam.dist)) {
                    if (threatensNearbyStep(hero, level, cell)) return true;
                }
            }
        }
        return false;
    } finally {
            BlastPerformance.end("vault-near-hazard", profileStart);
        }
    }

    /** A cardinal beam stays on its initial row or column. Other bearings use the native ray. */
    private static boolean beamNear(int origin, int direction, int cell, int width, int radius) {
        if (origin == direction) return true;
        if (origin % width == direction % width)
            return Math.abs(origin % width - cell % width) <= radius;
        if (origin / width == direction / width)
            return Math.abs(origin / width - cell / width) <= radius;
        return true;
    }

    private static boolean threatensNearbyStep(Hero hero, Level level, int cell) {
        return level.insideMap(cell) && (level.passable[cell] || cell == hero.pos)
                && level.distance(hero.pos, cell) <= 1
                && (hero.fieldOfView[cell] || level.visited[cell] || level.mapped[cell]);
    }

    private static boolean scanThreatensNearbyStep(Hero hero, Level level, VaultSentry sentry) {
        if (level.distance(hero.pos, sentry.pos) > Math.ceil(sentry.scanLength) + 1
                || sentry.curCooldown > HAZARD_LOOKAHEAD) return false;
        if (sentry.scanDirs == null || sentry.scanDirs.length == 0) {
            throw new IllegalStateException("Invalid vault sentry scan sequence");
        }
        // Use the sentry's sight. Warden vision through grass is specific to the hero.
        boolean[] sentryView = sentryView(level, sentry);
        for (int direction = 0; direction < sentry.scanDirs.length; direction++) {
            for (int cell : scanCells(sentry, direction)) {
                if (threatensNearbyStep(hero, level, cell) && sentryView[cell]) return true;
            }
        }
        return false;
    }

    private static boolean[] sentryView(Level level, VaultSentry sentry) {
        boolean[] visible = new boolean[level.length()];
        level.updateFieldOfView(sentry, visible);
        return visible;
    }

    static boolean imminentAttackAt(Hero hero, Level level) {
        long profileStart = BlastPerformance.start();
        try {
        if (!(level instanceof VaultLevel)) return false;
        for (Mob mob : level.mobs) {
            if (!mob.isAlive()) continue;
            if (mob instanceof VaultLaser) {
                VaultLaser laser = (VaultLaser) mob;
                if (laser.curCooldown > 1) continue;
                validateLaser(laser);
                int direction = laser.laserDirs[laser.laserDirIdx];
                if (!beamNear(laser.pos, direction, hero.pos, level.width(), 0)) continue;
                Ballistica beam = laserBeam(laser, direction);
                if (beam.subPath(1, beam.dist).contains(hero.pos)) return true;
            } else if (mob instanceof VaultSentry) {
                VaultSentry sentry = (VaultSentry) mob;
                if (hero.invisible == 0 && sentry.curCooldown <= 1
                        && level.distance(hero.pos, sentry.pos) <= Math.ceil(sentry.scanLength) + 1
                        && sentryView(level, sentry)[hero.pos]
                        && scanCells(sentry, sentry.scanDirIdx).contains(hero.pos)) {
                    return true;
                }
            }
        }
        return false;
    } finally {
            BlastPerformance.end("vault-imminent-attack", profileStart);
        }
    }

    static VaultTreasureRoom timedTreasureRoom(Hero hero, Level level) {
        if (!(level instanceof VaultLevel)) return null;
        RegularLevel regular = (RegularLevel) level;
        Room inside = regular.room(hero.pos);
        if (inside != null) return isTimedTreasureRoom(inside) ? (VaultTreasureRoom) inside : null;
        for (Room room : regular.rooms()) {
            if (!isTimedTreasureRoom(room)) continue;
            VaultTreasureRoom treasure = (VaultTreasureRoom) room;
            if (treasure.entrance() != null && hero.pos == level.pointToCell(treasure.entrance()))
                return treasure;
        }
        return null;
    }

    private static boolean isTimedTreasureRoom(Room room) {
        return room instanceof VaultLaserTreasureRoom || room instanceof VaultHardLaserTreasureRoom
                || room instanceof VaultCircleScanTreasureRoom || room instanceof VaultManyScansRoom;
    }

    static boolean hasTimedTreasure(Hero hero, Level level, Room room) {
        for (Heap heap : level.heaps.valueList()) {
            if (room.inside(level.cellToPoint(heap.pos)) && treasureAction(hero, heap) != null)
                return true;
        }
        return false;
    }

    static int timedTreasureGoal(Hero hero, Level level, boolean[] passable) {
        VaultTreasureRoom room = timedTreasureRoom(hero, level);
        if (room == null || room.entrance() == null) return -1;
        BlastAutoGoal target = timedTreasure(hero, level, room, passable);
        if (target != null) return target.cell;
        return hasTimedTreasure(hero, level, room) ? -1 : level.pointToCell(room.entrance());
    }

    static BlastAutoGoal timedTreasure(Hero hero, Level level, boolean[] passable) {
        Room room = timedTreasureRoom(hero, level);
        return room == null ? null : timedTreasure(hero, level, room, passable);
    }

    private static BlastAutoGoal timedTreasure(Hero hero, Level level, Room room, boolean[] passable) {
        BlastAutoGoal target = null;
        int nearest = Integer.MAX_VALUE;
        for (Heap heap : level.heaps.valueList()) {
            if (!passable[heap.pos] || !room.inside(level.cellToPoint(heap.pos))) continue;
            int distance = level.distance(hero.pos, heap.pos);
            if (distance >= nearest) continue;
            BlastAutoGoal action = treasureAction(hero, heap);
            if (action == null) continue;
            target = action;
            nearest = distance;
        }
        return target;
    }

    private static BlastAutoGoal treasureAction(Hero hero, Heap heap) {
        if (heap.type == Heap.Type.CHEST)
            return BlastAutoPlay.goalDeferred(heap) ? null : BlastAutoGoal.chest(heap);
        if (heap.type != Heap.Type.HEAP) return null;
        Item item = BlastAutoPickup.firstEligibleItem(heap,
                candidate -> !BlastAutoPlay.goalDeferred(candidate)
                        && BlastAutoPickup.canTarget(hero, heap.pos, candidate,
                                BlastAutoPickupPolicy::isInstantPickup));
        return item == null ? null : BlastAutoGoal.pickup(heap, item);
    }

    private static Ballistica laserBeam(VaultLaser laser, int direction) {
        return new Ballistica(laser.pos, direction, Ballistica.STOP_SOLID, true);
    }

    private static void validateLaser(VaultLaser laser) {
        if (laser.laserDirs == null || laser.laserDirs.length == 0
                || laser.laserDirIdx < 0 || laser.laserDirIdx >= laser.laserDirs.length) {
            throw new IllegalStateException("Invalid vault laser sequence");
        }
    }

    static void excludeVentDestinations(Hero hero, Level level, int[] turns) {
        if (hero.isImmune(VaultFlameTraps.class)) return;
        VaultFlameTraps flames = (VaultFlameTraps) level.blobs.get(VaultFlameTraps.class);
        if (flames == null) return;
        for (int cell = 0; cell < turns.length; cell++) {
            if (periodic(flames, cell)) turns[cell] = Integer.MAX_VALUE;
        }
    }

    static final class TimedRoutes {
        final int[] turns;
        final int[] firstStep;

        TimedRoutes(int length) {
            turns = new int[length];
            firstStep = new int[length];
            Arrays.fill(turns, Integer.MAX_VALUE);
            Arrays.fill(firstStep, -1);
        }

        int toward(int origin, int goal, boolean[] passable) {
            if (firstStep[goal] >= 0) return firstStep[goal];
            if (!passable[goal]) return -1;
            PathFinder.buildDistanceMap(goal, passable);
            int closest = -1;
            int remaining = PathFinder.distance[origin];
            for (int cell = 0; cell < turns.length; cell++) {
                if (turns[cell] == 0 || firstStep[cell] < 0) continue;
                int distance = PathFinder.distance[cell];
                if (distance < remaining || (distance == remaining && closest >= 0
                        && turns[cell] < turns[closest])) {
                    closest = cell;
                    remaining = distance;
                }
            }
            return closest < 0 ? -1 : firstStep[closest];
        }
    }

    /** Each move or wait is checked against the hazards for the turns it takes. */
    static TimedRoutes timedRoutes(Hero hero, Level level, boolean[] passable) {
        long profileStart = BlastPerformance.start();
        try {
        VaultFlameTraps flames = (VaultFlameTraps) level.blobs.get(VaultFlameTraps.class);
        int length = passable.length;
        int moveTicks = Math.max(1, (int) Math.ceil(1f / hero.speed()));
        TimedRoutes routes = new TimedRoutes(length);
        routes.turns[hero.pos] = 0;
        routes.firstStep[hero.pos] = hero.pos;
        if (moveTicks > HAZARD_LOOKAHEAD) return routes;

        boolean[][] danger = new boolean[HAZARD_LOOKAHEAD][length];
        addLaserForecast(level, danger);
        addScanForecast(hero, level, danger, HAZARD_LOOKAHEAD / moveTicks);
        if (flames != null && !hero.isImmune(VaultFlameTraps.class)) {
            addFlameForecast(flames, passable, danger);
        }

        int[] current = new int[length];
        int[] next = new int[length];
        current[hero.pos] = hero.pos;
        BitSet reached = new BitSet(length);
        BitSet arriving = new BitSet(length);
        reached.set(hero.pos);
        for (int tick = 0; tick <= HAZARD_LOOKAHEAD - moveTicks; tick += moveTicks) {
            for (int from = reached.nextSetBit(0); from >= 0; from = reached.nextSetBit(from + 1)) {
                for (int offset : PathFinder.NEIGHBOURS9) {
                    int to = from + offset;
                    if (!level.insideMap(to) || !passable[to] || arriving.get(to)
                            || !safeForMove(danger, to, tick, moveTicks)) continue;
                    int first = tick == 0 ? to : current[from];
                    next[to] = first;
                    arriving.set(to);
                    if (routes.turns[to] == Integer.MAX_VALUE) {
                        routes.turns[to] = tick + moveTicks;
                        routes.firstStep[to] = first;
                    }
                }
            }
            if (arriving.isEmpty()) break;
            int[] previous = current;
            current = next;
            next = previous;
            BitSet previousCells = reached;
            reached = arriving;
            arriving = previousCells;
            arriving.clear();
        }
        return routes;
    } finally {
            BlastPerformance.end("vault-timed-routes", profileStart);
        }
    }

    private static boolean visibleSentry(Hero hero, Mob mob) {
        return (mob instanceof VaultLaser || mob instanceof VaultSentry)
                && mob.isAlive() && hero.fieldOfView[mob.pos];
    }

    private static BlastBombManiac sentryManiac() {
        if (!BlastAutoQuests.vaultActive() || BlastRemoteBomb.isTimedMode()) return null;
        BlastBombManiac maniac = BlastBombManiac.current();
        return maniac != null && maniac.remaining() > 0 ? maniac : null;
    }

    /** Auto-clear destroys visible vault devices before planning a crossing. */
    static boolean demolishVisibleSentry(Hero hero, Level level) {
        BlastBombManiac maniac = sentryManiac();
        if (maniac == null) return false;
        for (Mob mob : level.mobs) {
            if (!visibleSentry(hero, mob)) continue;
            BlastDemolition.SentryBomb bomb = new BlastDemolition.SentryBomb(level, mob);
            if (!maniac.blastAutoDemolishSentry(mob.pos, bomb)) continue;
            BlastLog.debug("auto-vault action=demolish-sentry cell=" + mob.pos);
            return true;
        }
        return false;
    }

    /** If a direct blast cannot reach a device, approach a reachable firing tile. */
    static int sentryApproachStep(Hero hero, Level level, boolean[] passable, TimedRoutes routes) {
        if (sentryManiac() == null) return -1;
        boolean remoteThrow = BlastSettings.testRemoteThrow();
        int step = -1;
        int turns = Integer.MAX_VALUE;
        for (Mob mob : level.mobs) {
            if (!visibleSentry(hero, mob)) continue;
            BlastDemolition.SentryBomb bomb = new BlastDemolition.SentryBomb(level, mob);
            boolean[] nearby = remoteThrow ? null : bomb.blastWarningCells(mob.pos);
            for (int stand = 0; stand < passable.length; stand++) {
                if (stand == hero.pos || !passable[stand] || !level.passable[stand]
                        || routes.turns[stand] >= turns || (nearby != null && !nearby[stand])) continue;
                int center = remoteThrow ? BlastBombTrajectory.throwPos(stand, mob.pos) : stand;
                if (!bomb.reaches(center)) continue;
                turns = routes.turns[stand];
                step = routes.firstStep[stand];
            }
        }
        return step;
    }

    private static void addFlameForecast(VaultFlameTraps flames, boolean[] passable,
                                         boolean[][] danger) {
        int length = passable.length;
        for (int cell = 0; cell < length; cell++) {
            if (!passable[cell] || !periodic(flames, cell)) continue;
            int fire = flames.cur[cell];
            int cooldown = flames.curCooldowns[cell];
            int period = flames.afterTriggerCooldowns[cell];
            for (int tick = 0; tick < HAZARD_LOOKAHEAD; tick++) {
                if (fire > 0) danger[tick][cell] = true;
                if (fire > 0) fire--;
                if (cooldown <= 0) cooldown = period;
                if (--cooldown == 0) fire += flames.triggersAfterCooldown[cell];
            }
        }
    }

    private static void addLaserForecast(Level level, boolean[][] danger) {
        for (Mob mob : level.mobs) {
            if (!(mob instanceof VaultLaser) || !mob.isAlive()) continue;
            VaultLaser laser = (VaultLaser) mob;
            if (laser.curCooldown > danger.length) continue;
            validateLaser(laser);
            int cooldown = laser.curCooldown;
            int direction = laser.laserDirIdx;
            int shots = laser.blastShotsFired();
            Ballistica[] beams = new Ballistica[laser.laserDirs.length];
            for (int tick = 0; tick < danger.length; tick++) {
                if (--cooldown > 0) continue;
                Ballistica beam = beams[direction];
                if (beam == null) beams[direction] = beam = laserBeam(laser, laser.laserDirs[direction]);
                for (int cell : beam.subPath(1, beam.dist)) danger[tick][cell] = true;
                direction = (direction + 1) % laser.laserDirs.length;
                if (++shots < laser.shotsAfterCooldown) {
                    cooldown = 1;
                } else {
                    shots = 0;
                    cooldown = laser.afterShotCooldown;
                }
            }
        }
    }

    private static void addScanForecast(Hero hero, Level level, boolean[][] danger, int maxMoves) {
        int invisibleTurns = hero.invisible == 0 ? 0 : 1;
        for (Invisibility buff : hero.buffs(Invisibility.class)) {
            invisibleTurns = Math.max(invisibleTurns, (int) buff.visualcooldown());
        }
        for (Mob mob : level.mobs) {
            if (!(mob instanceof VaultSentry) || !mob.isAlive()) continue;
            VaultSentry sentry = (VaultSentry) mob;
            if (sentry.curCooldown > danger.length
                    || level.distance(hero.pos, sentry.pos) > Math.ceil(sentry.scanLength) + maxMoves + 1)
                continue;
            int cooldown = sentry.curCooldown;
            int direction = sentry.scanDirIdx;
            int scans = sentry.blastScansMade();
            boolean[] visible = sentryView(level, sentry);
            java.util.Map<Integer, Set<Integer>> scansByDirection = new java.util.HashMap<>();
            for (int tick = 0; tick < danger.length; tick++) {
                if (--cooldown > 0) continue;
                if (tick >= invisibleTurns) {
                    for (int cell : scansByDirection.computeIfAbsent(direction, d -> scanCells(sentry, d))) {
                        if (visible[cell]) danger[tick][cell] = true;
                    }
                }
                direction = (direction + 1) % sentry.scanDirs.length;
                if (++scans < sentry.scansAfterCooldown) {
                    cooldown = 1;
                } else {
                    scans = 0;
                    cooldown = sentry.afterScanCooldown;
                }
            }
        }
    }

    private static Set<Integer> scanCells(VaultSentry sentry, int direction) {
        if (sentry.scanDirs == null || direction < 0 || direction >= sentry.scanDirs.length) {
            throw new IllegalStateException("Invalid vault sentry scan sequence");
        }
        Set<Integer> cells = new HashSet<>();
        for (int target : sentry.scanDirs[direction]) {
            Ballistica aim = new Ballistica(sentry.pos, target, Ballistica.WONT_STOP);
            ConeAOE scan = new ConeAOE(aim, sentry.scanLength, sentry.scanWidth,
                    Ballistica.STOP_SOLID | Ballistica.STOP_TARGET, true);
            if (scan.cells.isEmpty() && aim.path.size() >= 2) scan.cells.add(aim.path.get(1));
            cells.addAll(scan.cells);
        }
        return cells;
    }

    private static boolean safeForMove(boolean[][] danger, int cell, int tick, int moveTicks) {
        for (int i = tick; i < tick + moveTicks; i++) {
            if (danger[i][cell]) return false;
        }
        return true;
    }

    static boolean prepareForContinuousFlames(Hero hero, Level level, boolean[] safe,
                                               int[] distances, int destination) {
        if (!(level instanceof VaultLevel) || hero.rooted || hero.isImmune(VaultFlameTraps.class)
                || hero.belongings.lostInventory()) return false;
        PotionOfPurity potion = hero.belongings.getItem(PotionOfPurity.class);
        if (potion == null || potion.quantity() <= 0) return false;

        VaultFlamesTreasureRoom room = (VaultFlamesTreasureRoom)
                ((RegularLevel) level).room(VaultFlamesTreasureRoom.class);
        if (room == null || room.entrance() == null || !hasContinuousFlames(level, room)) return false;
        int entrance = level.pointToCell(room.entrance());
        boolean inside = room.inside(level.cellToPoint(hero.pos));
        if (destination >= 0) {
            if (distances[destination] != Integer.MAX_VALUE
                    || (!inside && !room.inside(level.cellToPoint(destination)))) return false;
        } else if (!hasBlockedTreasure(hero, level, room, distances)) {
            return false;
        }

        if (inside || hero.pos == entrance) {
            BlastLog.debug("auto-vault action=drink-purity room=continuous-flames known=" + potion.isKnown());
            potion.execute(hero, Potion.AC_DRINK);
            return true;
        }
        if (!safe[entrance] || distances[entrance] == Integer.MAX_VALUE) return false;
        hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(entrance, safe, distances));
        return true;
    }

    private static boolean hasContinuousFlames(Level level, VaultFlamesTreasureRoom room) {
        VaultFlameTraps flames = (VaultFlameTraps) level.blobs.get(VaultFlameTraps.class);
        if (flames == null || flames.afterTriggerCooldowns == null) return false;
        for (int y = room.top + 1; y < room.bottom; y++) {
            for (int x = room.left + 1; x < room.right; x++) {
                int cell = x + y * level.width();
                if (flames.afterTriggerCooldowns[cell] > 0 && !periodic(flames, cell)) return true;
            }
        }
        return false;
    }

    private static boolean hasBlockedTreasure(Hero hero, Level level, VaultFlamesTreasureRoom room,
                                              int[] distances) {
        for (Heap heap : level.heaps.valueList()) {
            if (distances[heap.pos] == Integer.MAX_VALUE && room.inside(level.cellToPoint(heap.pos))
                    && treasureAction(hero, heap) != null) return true;
        }
        return false;
    }

    static boolean[] imminent(Hero hero, Level level, boolean planTimedHazards) {
        boolean[] danger = new boolean[level.length()];
        if (!(level instanceof VaultLevel)) return danger;

        VaultFlameTraps flames = (VaultFlameTraps) level.blobs.get(VaultFlameTraps.class);
        if (flames != null && !hero.isImmune(VaultFlameTraps.class)) {
            if (flames.cur == null || flames.cur.length != danger.length
                    || (flames.afterTriggerCooldowns != null
                    && (flames.afterTriggerCooldowns.length != danger.length
                    || flames.curCooldowns == null
                    || flames.curCooldowns.length != danger.length)))
                throw new IllegalStateException("Invalid vault flame grid");
            for (int cell = 0; cell < danger.length; cell++) {
                // Leave periodic vents to the timed route rather than ordinary movement.
                danger[cell] = periodic(flames, cell) ? !planTimedHazards : flames.cur[cell] > 0;
            }
        }

        for (Mob mob : level.mobs) {
            if (!mob.isAlive()) continue;
            if (mob instanceof VaultLaser) {
                VaultLaser laser = (VaultLaser) mob;
                if (planTimedHazards || laser.curCooldown > 1) continue;
                validateLaser(laser);
                Ballistica beam = laserBeam(laser, laser.laserDirs[laser.laserDirIdx]);
                for (int cell : beam.subPath(1, beam.dist)) danger[cell] = true;
            } else if (mob instanceof VaultSentry) {
                VaultSentry sentry = (VaultSentry) mob;
                if (planTimedHazards || hero.invisible != 0 || sentry.curCooldown > 1) continue;
                boolean[] visible = sentryView(level, sentry);
                for (int cell : scanCells(sentry, sentry.scanDirIdx)) {
                    if (visible[cell]) danger[cell] = true;
                }
            }
        }
        return danger;
    }
}
