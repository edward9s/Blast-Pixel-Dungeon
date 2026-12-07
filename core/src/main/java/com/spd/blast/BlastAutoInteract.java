package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultTokenDoor;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultMirror;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DwarfToken;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SkeletonKey;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.CrystalVaultRoom;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.WornKey;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.PathFinder;

/** Automated native interactions with discovered containers and keyed doors. */
public final class BlastAutoInteract {
    private static int doorToEnter = -1;
    private static int unlockStand;
    private static Level lastChestLogLevel;
    private static String lastChestBlock;

    private BlastAutoInteract() {}

    /** Remember the doorway after the native unlock callback succeeds. */
    public static void planDoorEntry(Hero hero, int door) {
        doorToEnter = door;
        unlockStand = hero.pos;
        BlastAutoPlay.completedTask(BlastAutoGoal.Task.LOCK, door, "door-opened");
    }

    static void clearDoorEntry() {
        doorToEnter = -1;
    }

    /** Continue an automatic unlock only after the door becomes safely traversable. */
    static boolean enterUnlockedDoor(Hero hero, boolean[] safe) {
        int door = doorToEnter;
        clearDoorEntry();
        if (door < 0 || hero.pos != unlockStand || hero.rooted || !safe[door]
                || Actor.findChar(door) != null) return false;

        int terrain = Dungeon.level.map[door];
        if (terrain != Terrain.DOOR && terrain != Terrain.OPEN_DOOR && terrain != Terrain.EMPTY) {
            return false;
        }
        hero.curAction = new HeroAction.Move(door);
        return true;
    }

    static boolean canOpen(Heap.Type type, int goldenKeys, int crystalKeys) {
        switch (type) {
            case CHEST:
            case SKELETON:
            case REMAINS:
                return true;
            case LOCKED_CHEST:
                return goldenKeys > 0;
            case CRYSTAL_CHEST:
                return crystalKeys > 0;
            default:
                return false;
        }
    }

    static boolean canUnlock(int terrain, int ironKeys, int crystalKeys, int wornKeys) {
        switch (terrain) {
            case Terrain.LOCKED_DOOR:
                return ironKeys > 0;
            case Terrain.CRYSTAL_DOOR:
                return crystalKeys > 0;
            case Terrain.LOCKED_EXIT:
                return wornKeys > 0;
            default:
                return false;
        }
    }

    static Heap localChest(Hero hero, Room room, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        Heap nearest = null;
        int shortest = Integer.MAX_VALUE;
        for (Heap heap : level.heaps.valueList()) {
            if (heap.type != Heap.Type.CHEST || !heap.seen || BlastAutoPlay.goalDeferred(heap)
                    || !room.inside(level.cellToPoint(heap.pos))) continue;
            int stand = nearestStand(level, heap.pos, true, safe, distances);
            if (stand < 0 || distances[stand] >= shortest) continue;
            if (stand != hero.pos && (hero.rooted || !room.inside(level.cellToPoint(
                    BlastAutoPlay.firstStep(stand, safe, distances))))) continue;
            nearest = heap;
            shortest = distances[stand];
        }
        return nearest;
    }

    static HeroAction chestAction(Hero hero, Heap heap, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (heap.type != Heap.Type.CHEST || level.heaps.get(heap.pos) != heap) return null;
        int stand = nearestStand(level, heap.pos, true, safe, distances);
        if (stand == hero.pos) return new HeroAction.OpenChest(heap.pos);
        if (stand < 0 || hero.rooted) return null;
        return new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
    }

    /** Chooses one safe native action using auto-play's existing distance map. */
    static boolean chooseAction(Hero hero, boolean[] safe, int[] distances) {
        return chooseAction(hero, safe, distances, true);
    }

    static boolean chooseKeys(Hero hero, boolean[] safe, int[] distances) {
        return chooseAction(hero, safe, distances, false, true);
    }

    static boolean chooseAction(Hero hero, boolean[] safe, int[] distances, boolean allowChest) {
        return chooseAction(hero, safe, distances, allowChest, false);
    }

    private static boolean chooseAction(Hero hero, boolean[] safe, int[] distances,
                                        boolean allowChest, boolean keysOnly) {
        Level level = Dungeon.level;
        if (safe.length != level.length() || distances.length != level.length()) {
            throw new IllegalArgumentException("Invalid auto-interaction distance map");
        }

        if (!keysOnly && chooseVaultInteraction(hero, level, safe, distances)) return true;

        // Journal keys are valid on the main branch only, like native SPD.
        int goldenKeys = 0;
        int crystalKeys = 0;
        int ironKeys = 0;
        int wornKeys = 0;
        if (Dungeon.branch == 0) {
            goldenKeys = Notes.keyCount(new GoldenKey(Dungeon.depth));
            crystalKeys = Notes.keyCount(new CrystalKey(Dungeon.depth));
            ironKeys = Notes.keyCount(new IronKey(Dungeon.depth));
            wornKeys = Notes.keyCount(new WornKey(Dungeon.depth));
        }

        SkeletonKey skeletonKey = BlastAutoArtifacts.skeletonKey(hero);
        if (!keysOnly && demolishLastCrystalChest(hero, safe, distances, crystalKeys, skeletonKey)) return true;

        int target = -1;
        int stand = -1;
        int steps = Integer.MAX_VALUE;
        Heap chest = null;
        boolean artifact = false;
        int bestPriority = Integer.MIN_VALUE;
        boolean autoClear = BlastAutoQuests.automaticTransition(hero);

        for (Heap heap : level.heaps.valueList()) {
            if (!heap.seen || heap.type == Heap.Type.CHEST
                    && (!allowChest || BlastAutoPlay.goalDeferred(heap))) continue;
            boolean locked = heap.type == Heap.Type.LOCKED_CHEST || heap.type == Heap.Type.CRYSTAL_CHEST;
            boolean nativeOpen = canOpen(heap.type, goldenKeys, crystalKeys);
            if (keysOnly && (!locked || !nativeOpen)) continue;
            boolean useArtifact = locked && !(autoClear && nativeOpen) && skeletonKey != null
                    && skeletonKey.blastCanOpen(hero, heap.pos);
            if (!useArtifact && !nativeOpen) continue;
            int candidate = nearestStand(level, heap.pos, !useArtifact, safe, distances);
            if (candidate < 0 && useArtifact && canOpen(heap.type, goldenKeys, crystalKeys)) {
                useArtifact = false;
                candidate = nearestStand(level, heap.pos, true, safe, distances);
            }
            int priority = BlastAutoCrystalRooms.priority(level, hero, heap.pos, true);
            if (autoClear && locked && nativeOpen) priority += 100;
            if (candidate >= 0 && (locked
                    ? betterLock(heap.pos, target, priority, bestPriority, distances[candidate], steps)
                    : !BlastAutoPlay.retainedTask(BlastAutoGoal.Task.LOCK, target)
                        && BlastAutoCrystalRooms.replace(priority, bestPriority, distances[candidate], steps))) {
                target = heap.pos;
                stand = candidate;
                steps = distances[candidate];
                chest = heap;
                artifact = useArtifact;
                bestPriority = priority;
            }
        }

        if (ironKeys > 0 || crystalKeys > 0 || wornKeys > 0 || skeletonKey != null) {
            for (int cell = 0; cell < level.length(); cell++) {
                if (!(level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell])) continue;
                int terrain = level.map[cell];
                boolean nativeUnlock = canUnlock(terrain, ironKeys, crystalKeys, wornKeys);
                if (keysOnly && !nativeUnlock) continue;
                boolean useArtifact = !(autoClear && nativeUnlock) && skeletonKey != null
                        && (terrain == Terrain.LOCKED_DOOR || terrain == Terrain.CRYSTAL_DOOR)
                        && Actor.findChar(cell) == null && skeletonKey.blastCanOpen(hero, cell);
                if (!useArtifact && !nativeUnlock) continue;
                int candidate = nearestStand(level, cell, false, safe, distances);
                int priority = BlastAutoCrystalRooms.priority(level, hero, cell, false);
                if (autoClear && nativeUnlock) priority += 100;
                if (candidate >= 0 && betterLock(cell, target, priority, bestPriority,
                        distances[candidate], steps)) {
                    target = cell;
                    stand = candidate;
                    steps = distances[candidate];
                    chest = null;
                    artifact = useArtifact;
                    bestPriority = priority;
                }
            }
        }

        if (target < 0) return false;
        if (chest != null && chest.type == Heap.Type.CHEST) {
            BlastAutoPlay.trackChest(hero, chest, hero.pos == stand);
        }
        BlastAutoGoal lock = null;
        if (chest == null || chest.type == Heap.Type.LOCKED_CHEST || chest.type == Heap.Type.CRYSTAL_CHEST) {
            final Heap lockedChest = chest;
            final int cell = target;
            final int terrain = level.map[cell];
            final Heap.Type type = chest == null ? null : chest.type;
            lock = BlastAutoGoal.objective(BlastAutoGoal.Task.LOCK, cell, 1,
                    () -> lockedChest == null ? level.map[cell] == terrain
                            : level.heaps.get(cell) == lockedChest && lockedChest.type == type);
        }
        if (hero.pos == stand) {
            if (lock != null) BlastAutoPlay.actOnTask(hero, lock);
            if (artifact) {
                if (!skeletonKey.blastOpen(hero, target)) {
                    throw new IllegalStateException("Selected artifact lock became unavailable: " + target);
                }
                if (chest == null) planDoorEntry(hero, target);
                else BlastAutoPlay.completedTask(BlastAutoGoal.Task.LOCK, target, "chest-opened");
                return true;
            }
            if (lock != null && chest != null) BlastAutoPlay.openingTaskChest(chest);
            hero.curAction = chest != null ? new HeroAction.OpenChest(target)
                    : new HeroAction.Unlock(target);
        } else if (lock != null) {
            return BlastAutoPlay.moveTask(hero, lock, stand, safe, distances);
        } else {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
        }
        return true;
    }

    private static boolean chooseVaultInteraction(Hero hero, Level level, boolean[] safe, int[] distances) {
        // Run the vault interaction effects without opening dialogs.
        // Approach only when the token threshold or an unclaimed reward is present.
        for (Mob mob : level.mobs) {
            boolean ready = mob instanceof VaultTokenDoor
                    && hero.belongings.getItem(DwarfToken.class) != null
                    && hero.belongings.getItem(DwarfToken.class).quantity() >= 10;
            ready |= mob instanceof VaultMirror && ((VaultMirror) mob).reward != null;
            if (!ready || !mob.isAlive()) continue;
            boolean discovered = hero.fieldOfView[mob.pos]
                    || (BlastAutoQuests.vaultActive()
                        && (level.visited[mob.pos] || level.mapped[mob.pos]
                            || level.adjacent(hero.pos, mob.pos)));
            if (!discovered) continue;
            int candidate = nearestStand(level, mob.pos, false, safe, distances);
            if (candidate < 0 || !BlastAutoPlay.taskAvailable(BlastAutoGoal.Task.VAULT, mob.pos,
                    distances[candidate])) continue;
            BlastAutoGoal task = BlastAutoGoal.objective(BlastAutoGoal.Task.VAULT, mob.pos, 1,
                    () -> mob.isAlive() && level.mobs.contains(mob)
                            && (!(mob instanceof VaultMirror) || ((VaultMirror) mob).reward != null));
            if (hero.pos == candidate) {
                if (mob instanceof VaultTokenDoor) {
                    if (!((VaultTokenDoor) mob).autoUnlock(hero))
                        throw new IllegalStateException("Vault token door became unavailable");
                    if (BlastAutoQuests.vaultActive()) planDoorEntry(hero, mob.pos);
                } else {
                    if (!((VaultMirror) mob).autoCollect(hero))
                        throw new IllegalStateException("Vault mirror reward became unavailable");
                }
                BlastAutoPlay.completedTask(BlastAutoGoal.Task.VAULT, mob.pos, "vault-interaction");
                hero.spendAndNext(Actor.TICK);
                return true;
            } else {
                return BlastAutoPlay.moveTask(hero, task, candidate, safe, distances);
            }
        }
        return false;
    }

    private static boolean betterLock(int cell, int target, int priority, int bestPriority,
                                      int distance, int steps) {
        BlastAutoGoal.Task task = BlastAutoGoal.Task.LOCK;
        return BlastAutoPlay.taskAvailable(task, cell, distance) && (priority > bestPriority
                || priority == bestPriority && BlastAutoPlay.preferTask(task, cell, distance, target, steps));
    }

    /** Recover the unchosen crystal vault chest after all crystal keys are spent. */
    private static boolean demolishLastCrystalChest(Hero hero, boolean[] safe,
                                                    int[] distances, int crystalKeys,
                                                    SkeletonKey skeletonKey) {
        Level level = Dungeon.level;
        if (!(level instanceof RegularLevel) || Dungeon.branch != 0
                || !BlastSettings.testAutoPlay()) return false;
        boolean timed = BlastRemoteBomb.isTimedMode();
        boolean hasRemote = hero.buff(BlastRemoteBomb.class) != null;
        if (!BlastSettings.debugLog() && (crystalKeys != 0 || timed || !hasRemote)) return false;
        CrystalVaultRoom room = (CrystalVaultRoom)
                ((RegularLevel) level).room(CrystalVaultRoom.class);
        if (room == null) return false;
        Heap chest = null;
        int remaining = 0;
        for (Heap heap : level.heaps.valueList()) {
            if (heap.type == Heap.Type.CRYSTAL_CHEST
                    && room.inside(level.cellToPoint(heap.pos))) {
                remaining++;
                if (heap.seen || hero.fieldOfView[heap.pos]
                        || level.visited[heap.pos] || level.mapped[heap.pos]) chest = heap;
            }
        }
        if (chest == null) return false;
        if (crystalKeys != 0) return crystalChestBlocked(chest.pos, "crystal-key-available");
        if (chest.seen && skeletonKey != null && skeletonKey.blastCanOpen(hero, chest.pos)
                && nearestStand(level, chest.pos, false, safe, distances) >= 0) return false;
        if (remaining != 1) return crystalChestBlocked(chest.pos, "multiple-chests");
        if (timed) return crystalChestBlocked(chest.pos, "timed-mode");
        if (!hasRemote) return crystalChestBlocked(chest.pos, "no-remote-control");
        BlastBombManiac maniac = BlastBombManiac.current();
        if (maniac == null || maniac.remaining() == 0) {
            return crystalChestBlocked(chest.pos, "no-bomb-charge");
        }
        Bomb bomb = maniac.bombAt(0);
        boolean remote = BlastSettings.testRemoteThrow();
        int best = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < level.length(); cell++) {
            if (!safe[cell] || distances[cell] == Integer.MAX_VALUE
                    || distances[cell] >= shortest) continue;
            int center = remote ? BlastBombTrajectory.throwPos(cell, chest.pos) : cell;
            if (!level.insideMap(center) || !bomb.blastWarningCells(center)[chest.pos])
                continue;
            if (remote && center != chest.pos) continue;
            best = cell;
            shortest = distances[cell];
        }
        if (best < 0) {
            return crystalChestBlocked(chest.pos, remote ? "no-throw-position" : "no-placement-position");
        }
        if (hero.rooted && best != hero.pos) return crystalChestBlocked(chest.pos, "rooted");
        if (best != hero.pos) {
            hero.curAction = new HeroAction.Move(
                    BlastAutoPlay.firstStep(best, safe, distances));
            return true;
        }
        boolean started = remote ? maniac.blastAutoDemolishChest(chest.pos)
                : maniac.blastAutoDemolishChestNearby();
        if (!started) return crystalChestBlocked(chest.pos, "bomb-action-rejected");
        lastChestBlock = null;
        BlastLog.debug("auto-crystal action=demolish chest=" + chest.pos);
        if (!remote) hero.spendAndNext(1f);
        return true;
    }

    private static boolean crystalChestBlocked(int cell, String reason) {
        if (BlastSettings.debugLog()) {
            String trace = "auto-crystal chest=" + cell + " blocked=" + reason;
            if (lastChestLogLevel != Dungeon.level || !trace.equals(lastChestBlock)) {
                lastChestLogLevel = Dungeon.level;
                lastChestBlock = trace;
                BlastLog.debug(trace);
            }
        }
        return false;
    }

    /** Containers allow standing on their cell; doors require an adjacent cell. */
    static int nearestStand(Level level, int target, boolean includeTarget,
                                    boolean[] safe, int[] distances) {
        int stand = -1;
        int steps = Integer.MAX_VALUE;
        if (includeTarget && level.insideMap(target) && safe[target]
                && distances[target] < steps) {
            stand = target;
            steps = distances[target];
        }
        for (int offset : PathFinder.NEIGHBOURS8) {
            int cell = target + offset;
            if (!level.insideMap(cell) || !safe[cell]) continue;
            if (distances[cell] < steps) {
                stand = cell;
                steps = distances[cell];
            }
        }
        return stand;
    }
}
