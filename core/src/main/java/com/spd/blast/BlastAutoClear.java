package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.AscensionChallenge;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;

/** Main-dungeon progression; native stairs retain their own quest and ending logic. */
final class BlastAutoClear {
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

    static boolean chooseAction(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (Dungeon.branch != 0 || level.locked || hero.rooted || hero.flying
                || hero.belongings.lostInventory()) return false;
        boolean returning = returning(hero);
        // Return travel follows the already explored dungeon; do not require
        // unexplored tiles on old floors or repeated farming to finish again.
        if (!returning && !explored(level, hero.fieldOfView,
                BlastAutoToxicRoom.explorationExemptions(hero, level))) return false;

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
        if (goal < 0) return false;
        hero.curAction = hero.pos == goal
                ? new HeroAction.LvlTransition(goal)
                : new HeroAction.Move(BlastAutoPlay.firstStep(goal, safe, distances));
        return true;
    }
}
