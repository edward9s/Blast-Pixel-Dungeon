package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.AscensionChallenge;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.WeakFloorRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretHoardRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.watabou.utils.PathFinder;

/** Main-dungeon progression; native stairs retain their own quest and ending logic. */
final class BlastAutoClear {
    enum Action { NONE, MOVE, FALL, SHOP, SHOP_BLOCKED }

    private BlastAutoClear() {}

    static boolean returning(Hero hero) {
        return hero.belongings.getItem(Amulet.class) != null
                || hero.buff(AscensionChallenge.class) != null;
    }

    static boolean explored(Level level, boolean[] visible, boolean[] exempt) {
        for (int cell = 0; cell < level.length(); cell++) {
            if (!level.insideMap(cell) || !level.discoverable[cell] || level.pit[cell]) continue;
            if (level.map[cell] == Terrain.SECRET_DOOR) return false;
            if ((level.passable[cell] || level.avoid[cell])
                    && !level.visited[cell] && !visible[cell]
                    && (exempt == null || !exempt[cell])) {
                BlastLog.debug("auto-clear blocked reason=unexplored cell=" + cell);
                return false;
            }
        }
        return true;
    }

    /** The trap clearer already leaves looted side rooms alone. Once the treasure
     * is gone, their remaining active traps must not prevent automatic descent.
     * Keep the doorway, ordinary ground, other rooms and all remaining loot required. */
    private static boolean[] lootedTrapExemptions(Hero hero, Level level, boolean[] exempt) {
        TrapsRoom room = (TrapsRoom) ((RegularLevel) level).room(TrapsRoom.class);
        if (!BlastAutoSpecialRooms.knownEntrance(level, hero, room)
                || room.inside(level.cellToPoint(hero.pos))) return exempt;
        for (Heap heap : level.heaps.valueList()) {
            if (room.inside(level.cellToPoint(heap.pos))) return exempt;
        }
        for (int y = room.top + 1; y < room.bottom; y++) {
            for (int x = room.left + 1; x < room.right; x++) {
                int cell = x + y * level.width();
                if (level.visited[cell] || hero.fieldOfView[cell]) continue;
                Trap trap = level.traps.get(cell);
                if (trap == null || !BlastAutoTrapClearer.canDouse(trap, level.map[cell])) continue;
                if (exempt == null) exempt = new boolean[level.length()];
                exempt[cell] = true;
            }
        }
        return exempt;
    }

    /** Optional hazards are narrowly scoped to their discovered side rooms. */
    private static boolean[] explorationExemptions(Hero hero, Level level, int[] distances) {
        boolean[] exempt = BlastAutoToxicRoom.explorationExemptions(hero, level);
        if (!(level instanceof RegularLevel)) return exempt;
        exempt = lootedTrapExemptions(hero, level, exempt);
        exempt = BlastAutoSentryRoom.explorationExemptions(hero, level, exempt);
        SecretHoardRoom room = (SecretHoardRoom) ((RegularLevel) level).room(SecretHoardRoom.class);
        if (!BlastAutoSpecialRooms.knownEntrance(level, hero, room)
                || room.inside(level.cellToPoint(hero.pos))) return exempt;
        int door = level.pointToCell(room.entrance());
        if (distances[door] == Integer.MAX_VALUE) return exempt;
        boolean trapped = false;
        for (Trap trap : level.traps.valueList()) {
            if (room.inside(level.cellToPoint(trap.pos))
                    && BlastAutoSpecialRooms.knownCell(level, hero, trap.pos)
                    && BlastAutoTrapClearer.canDouse(trap, level.map[trap.pos])) {
                trapped = true;
                break;
            }
        }
        if (!trapped) return exempt;
        for (int y = room.top + 1; y < room.bottom; y++) {
            for (int x = room.left + 1; x < room.right; x++) {
                int cell = x + y * level.width();
                if (level.visited[cell] || hero.fieldOfView[cell]
                        || distances[cell] != Integer.MAX_VALUE) continue;
                boolean approachable = false;
                for (int offset : PathFinder.NEIGHBOURS8) {
                    int next = cell + offset;
                    if (room.inside(level.cellToPoint(next))
                            && distances[next] != Integer.MAX_VALUE) {
                        approachable = true;
                        break;
                    }
                }
                if (approachable) continue;
                if (exempt == null) exempt = new boolean[level.length()];
                exempt[cell] = true;
            }
        }
        return exempt;
    }

    static boolean matches(LevelTransition transition, int depth, boolean returning) {
        if (transition.destBranch != 0) return false;
        if (returning) {
            return depth == 1
                    ? transition.type == LevelTransition.Type.SURFACE && transition.destDepth == 0
                    : transition.type == LevelTransition.Type.REGULAR_ENTRANCE
                        && transition.destDepth == depth - 1;
        }
        return depth < 26 && transition.type == LevelTransition.Type.REGULAR_EXIT
                && transition.destDepth == depth + 1;
    }

    private static Action approachWell(Hero hero, Level level, WeakFloorRoom room,
                                       boolean[] safe, int[] distances) {
        int door = level.pointToCell(room.entrance());
        BlastAutoGoal.Task task = BlastAutoGoal.Task.WELL;
        int stand = -1;
        int pit = -1;
        int shortest = Integer.MAX_VALUE;
        for (int y = room.top + 1; y < room.bottom; y++) {
            for (int x = room.left + 1; x < room.right; x++) {
                int cell = x + y * level.width();
                if (level.map[cell] != Terrain.CHASM || !level.pit[cell] || level.solid[cell]
                        || !(((RegularLevel) level).room(cell) instanceof WeakFloorRoom)) continue;
                for (int offset : PathFinder.NEIGHBOURS8) {
                    int next = cell + offset;
                    if (!level.insideMap(next) || !level.passable[next] || level.pit[next]
                            || !safe[next] || !BlastAutoPlay.preferTask(task, cell, distances[next], pit, shortest)
                            || (next != door && ((RegularLevel) level).room(next) != room)) continue;
                    stand = next;
                    pit = cell;
                    shortest = distances[next];
                }
            }
        }
        if (stand < 0) {
            BlastLog.debug("auto-clear-well action=blocked reason=no-safe-adjacent-cell");
            return Action.NONE;
        }
        if (hero.pos != stand) {
            BlastLog.debug("auto-clear-well action=approach stand=" + stand + " pit=" + pit);
            final int target = pit;
            BlastAutoGoal objective = BlastAutoGoal.objective(task, target, 1,
                    () -> level.pit[target] && level.map[target] == Terrain.CHASM);
            return BlastAutoPlay.moveTask(hero, objective, stand, safe, distances) ? Action.MOVE : Action.NONE;
        }
        // Identical to the confirmed native chasm jump: preserve fall damage,
        // save/scene handling and the destination PitRoom selection.
        BlastLog.debug("auto-clear-well action=fall from=" + hero.pos + " pit=" + pit);
        Chasm.heroFall(pit);
        return Action.FALL;
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        return chooseAction(hero, safe, distances, false);
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances, boolean exhausted) {
        Level level = Dungeon.level;
        if (Dungeon.branch != 0 || level.locked || hero.rooted || hero.flying
                || hero.belongings.lostInventory()) return Action.NONE;
        boolean returning = returning(hero);
        if (!returning && BlastAutoKeys.pending(level)) {
            BlastLog.debug("auto-clear blocked reason=pending-keys depth=" + Dungeon.depth);
            return Action.NONE;
        }
        if (!returning && BlastAutoQuests.pending(hero)) return Action.NONE;
        if (!returning && BlastAutoSacrifice.knownFire(hero) != null) return Action.NONE;
        int revisit = returning ? -1 : BlastAutoKeys.returnDepth();
        if (revisit >= 0) return stairs(hero, safe, distances, revisit < Dungeon.depth, revisit);
        if (!returning && BlastAutoPlay.finishingOrdinaryGoal()) return Action.NONE;
        // Return travel follows the already explored dungeon; do not require
        // unexplored tiles on old floors or repeated farming to finish again.
        if (!returning && !exhausted && !explored(level, hero.fieldOfView,
                explorationExemptions(hero, level, distances))) return Action.NONE;

        if (!returning) {
            BlastAutoShop.Result shopping = BlastAutoShop.finishShopping(hero, safe, distances);
            if (shopping == BlastAutoShop.Result.ACTION) return Action.SHOP;
            if (shopping == BlastAutoShop.Result.BLOCKED) return Action.SHOP_BLOCKED;
        }

        // Native Chasm.heroFall uses the room type, not the visual WellID blob.
        // Prefer a reachable well. Only exhausted exploration permits skipping an inaccessible well.
        if (!returning && Dungeon.depth < 25 && level instanceof RegularLevel) {
            WeakFloorRoom well = (WeakFloorRoom) ((RegularLevel) level).room(WeakFloorRoom.class);
            if (well != null) {
                Action action = approachWell(hero, level, well, safe, distances);
                if (action != Action.NONE || !exhausted) return action;
            }
        }

        if (exhausted) BlastLog.debug("auto-clear reason=frontiers-exhausted");
        return stairs(hero, safe, distances, returning, -1);
    }

    private static Action stairs(Hero hero, boolean[] safe, int[] distances, boolean upward, int revisit) {
        Level level = Dungeon.level;
        int depth = Dungeon.depth;
        BlastAutoGoal.Task task = revisit >= 0 ? BlastAutoGoal.Task.KEY_RETURN : BlastAutoGoal.Task.STAIRS;
        int target = -1;
        int shortest = Integer.MAX_VALUE;
        LevelTransition stairs = null;
        for (LevelTransition transition : level.transitions) {
            if (!matches(transition, depth, upward)) continue;
            if (revisit >= 0 && !Dungeon.levelHasBeenGenerated(transition.destDepth, 0)) continue;
            for (int cell = 0; cell < level.length(); cell++) {
                if (!level.insideMap(cell) || !transition.inside(cell)
                        || !level.passable[cell] || !safe[cell] || level.plants.get(cell) != null
                        || !BlastAutoPlay.preferTask(task, cell, distances[cell], target, shortest)) continue;
                int terrain = level.map[cell];
                if (terrain != Terrain.EXIT && terrain != Terrain.UNLOCKED_EXIT
                        && terrain != Terrain.ENTRANCE && terrain != Terrain.ENTRANCE_SP) continue;
                target = cell;
                shortest = distances[cell];
                stairs = transition;
            }
        }
        if (target < 0) return Action.NONE;
        LevelTransition selected = stairs;
        BlastAutoGoal objective = BlastAutoGoal.objective(task, target, 0,
                () -> level.transitions.contains(selected) && (upward || !BlastAutoKeys.pending(level))
                        && (revisit < 0 || BlastAutoKeys.held(revisit)));
        if (hero.pos != target) {
            return BlastAutoPlay.moveTask(hero, objective, target, safe, distances) ? Action.MOVE : Action.NONE;
        }
        BlastAutoPlay.actOnTask(hero, objective);
        hero.curAction = new HeroAction.LvlTransition(target);
        return Action.MOVE;
    }
}
