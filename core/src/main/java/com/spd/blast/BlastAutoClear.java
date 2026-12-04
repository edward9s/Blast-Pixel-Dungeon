package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.AscensionChallenge;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.WeakFloorRoom;
import com.watabou.utils.PathFinder;

/** Main-dungeon progression; native stairs retain their own quest and ending logic. */
final class BlastAutoClear {
    enum Action { NONE, MOVE, FALL }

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
                    && (exempt == null || !exempt[cell])) return false;
        }
        return true;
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

    /** The native well marker identifies the special room whose chasm leads to a PitRoom. */
    private static WeakFloorRoom knownWellRoom(Level level, boolean[] visible) {
        if (!(level instanceof RegularLevel)) return null;
        WeakFloorRoom room = (WeakFloorRoom) ((RegularLevel) level).room(WeakFloorRoom.class);
        Blob well = level.blobs.get(WeakFloorRoom.WellID.class);
        if (room == null || well == null || well.volume <= 0) return null;
        for (int y = room.top + 1; y < room.bottom; y++) {
            for (int x = room.left + 1; x < room.right; x++) {
                int cell = x + y * level.width();
                if (level.map[cell] == Terrain.CHASM
                        && (level.visited[cell] || level.mapped[cell] || visible[cell])) return room;
            }
        }
        return null;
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
                        || !(level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell])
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
        if (stand < 0) return Action.NONE;
        if (hero.pos != stand) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
            return Action.MOVE;
        }
        // Identical to the confirmed native chasm jump: preserve fall damage,
        // save/scene handling and the destination PitRoom selection.
        Chasm.heroFall(pit);
        return Action.FALL;
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (Dungeon.branch != 0 || level.locked || hero.rooted || hero.flying
                || hero.belongings.lostInventory()) return Action.NONE;
        boolean returning = returning(hero);
        // Return travel follows the already explored dungeon; do not require
        // unexplored tiles on old floors or repeated farming to finish again.
        if (!returning && !explored(level, hero.fieldOfView,
                BlastAutoToxicRoom.explorationExemptions(hero, level))) return Action.NONE;

        if (!returning && Dungeon.depth < 25) {
            WeakFloorRoom well = knownWellRoom(level, hero.fieldOfView);
            if (well != null) return approachWell(hero, level, well, safe, distances);
        }

        int goal = -1;
        int shortest = Integer.MAX_VALUE;
        for (LevelTransition transition : level.transitions) {
            if (!matches(transition, Dungeon.depth, returning)) continue;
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
        hero.curAction = hero.pos == goal
                ? new HeroAction.LvlTransition(goal)
                : new HeroAction.Move(BlastAutoPlay.firstStep(goal, safe, distances));
        return Action.MOVE;
    }
}
