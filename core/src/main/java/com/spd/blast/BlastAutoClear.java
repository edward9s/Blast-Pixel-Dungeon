package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.AscensionChallenge;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.Key;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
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
                            || !safe[next] || distances[next] >= shortest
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
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
            return Action.MOVE;
        }
        // Identical to the confirmed native chasm jump: preserve fall damage,
        // save/scene handling and the destination PitRoom selection.
        BlastLog.debug("auto-clear-well action=fall from=" + hero.pos + " pit=" + pit);
        Chasm.heroFall(pit);
        return Action.FALL;
    }

    /** Mandatory descent gate: inspect the actual floor, not just visible loot. */
    static boolean pendingKeys(Level level, int depth) {
        for (Heap heap : level.heaps.valueList()) {
            for (Item item : heap.items) {
                if (item instanceof Key && item.quantity() > 0) {
                    BlastLog.debug("auto-clear blocked reason=uncollected-key cell=" + heap.pos);
                    return true;
                }
            }
        }
        // Native pickup records keys in the journal rather than in the backpack.
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
            if (record.depth() == depth && record.quantity() > 0) {
                BlastLog.debug("auto-clear blocked reason=unused-key type="
                        + record.type().getSimpleName() + " quantity=" + record.quantity());
                return true;
            }
        }
        return false;
    }

    /** Derive the destination from native journal records every turn and after reload. */
    static int keyTargetDepth(int depth) {
        int target = -1;
        int nearest = Integer.MAX_VALUE;
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
            int other = record.depth();
            if (record.quantity() <= 0 || other == depth || other < 1 || other > 26) continue;
            int distance = Math.abs(other - depth);
            if (distance < nearest || (distance == nearest && other < target)) {
                target = other;
                nearest = distance;
            }
        }
        return target;
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        return chooseAction(hero, safe, distances, false);
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances, boolean exhausted) {
        Level level = Dungeon.level;
        if (Dungeon.branch != 0 || level.locked || hero.rooted || hero.flying
                || hero.belongings.lostInventory()) return Action.NONE;
        boolean returning = returning(hero);
        if (!returning && BlastAutoQuests.pending(hero)) return Action.NONE;
        // Return travel follows the already explored dungeon; do not require
        // unexplored tiles on old floors or repeated farming to finish again.
        if (!returning && !exhausted && !explored(level, hero.fieldOfView,
                explorationExemptions(hero, level, distances))) return Action.NONE;

        int keyTarget = -1;
        if (!returning) {
            // Exhausted exploration must never bypass mandatory keys.
            if (pendingKeys(level, Dungeon.depth)) return Action.NONE;
            keyTarget = keyTargetDepth(Dungeon.depth);
            BlastAutoShop.Result shopping = BlastAutoShop.finishShopping(hero, safe, distances);
            if (shopping == BlastAutoShop.Result.ACTION) return Action.SHOP;
            if (shopping == BlastAutoShop.Result.BLOCKED) return Action.SHOP_BLOCKED;
        }

        // Native Chasm.heroFall uses the room type, not the visual WellID blob.
        // Prefer a reachable well. Only exhausted exploration permits skipping an inaccessible well.
        if (!returning && keyTarget < 0 && Dungeon.depth < 25
                && !Dungeon.levelHasBeenGenerated(Dungeon.depth + 1, 0)
                && level instanceof RegularLevel) {
            WeakFloorRoom well = (WeakFloorRoom) ((RegularLevel) level).room(WeakFloorRoom.class);
            if (well != null) {
                Action action = approachWell(hero, level, well, safe, distances);
                if (action != Action.NONE || !exhausted) return action;
            }
        }

        boolean ascending = returning || (keyTarget > 0 && keyTarget < Dungeon.depth);
        int goal = -1;
        int shortest = Integer.MAX_VALUE;
        for (LevelTransition transition : level.transitions) {
            if (!matches(transition, Dungeon.depth, ascending)) continue;
            for (int cell = 0; cell < level.length(); cell++) {
                if (!level.insideMap(cell) || !transition.inside(cell)
                        || !level.passable[cell] || !safe[cell]
                        || level.plants.get(cell) != null || distances[cell] >= shortest) continue;
                int terrain = level.map[cell];
                if (terrain != Terrain.EXIT && terrain != Terrain.UNLOCKED_EXIT
                        && terrain != Terrain.ENTRANCE && terrain != Terrain.ENTRANCE_SP) continue;
                goal = cell;
                shortest = distances[cell];
            }
        }
        if (goal < 0) return Action.NONE;
        if (keyTarget > 0) {
            BlastLog.debug("auto-clear action=key-revisit depth=" + keyTarget + " goal=" + goal);
        } else if (exhausted) {
            BlastLog.debug("auto-clear reason=frontiers-exhausted goal=" + goal);
        }
        hero.curAction = hero.pos == goal
                ? new HeroAction.LvlTransition(goal)
                : new HeroAction.Move(BlastAutoPlay.firstStep(goal, safe, distances));
        return Action.MOVE;
    }
}
