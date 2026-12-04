package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.EtherealChains;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.MiningLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.watabou.utils.BArray;
import com.watabou.utils.PathFinder;

/** Mobility is optional: normal movement and dedicated puzzle routes keep priority. */
final class BlastAutoMobility {
    private static final int RESERVE = 2;
    private static final int MIN_SAVING = 3;

    private BlastAutoMobility() {}

    private static boolean available(Hero hero) {
        return !hero.rooted && !hero.flying && !hero.belongings.lostInventory()
                && !(Dungeon.level instanceof MiningLevel) && !(Dungeon.level instanceof VaultLevel);
    }

    private static EtherealChains chains(Hero hero) {
        return available(hero) ? hero.belongings.getItem(EtherealChains.class) : null;
    }

    private static int[] connected(Hero hero, Level level) {
        PathFinder.buildDistanceMap(hero.pos, BArray.or(level.passable, level.avoid, null));
        return PathFinder.distance.clone();
    }

    private static boolean landing(Hero hero, EtherealChains chains, int cell,
                                   boolean[] safe, int[] connected) {
        return safe[cell] && connected[cell] != Integer.MAX_VALUE
                && chains.blastCanPull(hero, cell);
    }

    /** Save charges for emergencies unless a normal route has a substantial detour. */
    static boolean shortcut(Hero hero, int goal, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (goal < 0 || level.locked || distances[goal] == Integer.MAX_VALUE
                || distances[goal] < MIN_SAVING + 2 || hero.invisible > 0) return false;
        EtherealChains chains = chains(hero);
        if (chains == null || chains.blastPullRange(hero) <= RESERVE) return false;
        int[] connected = connected(hero, level);
        PathFinder.buildDistanceMap(goal, safe);
        int[] remaining = PathFinder.distance;
        int best = -1;
        int saving = MIN_SAVING - 1;
        int cost = Integer.MAX_VALUE;
        for (int cell = 0; cell < safe.length; cell++) {
            if (remaining[cell] == Integer.MAX_VALUE || !landing(hero, chains, cell, safe, connected))
                continue;
            int use = level.distance(hero.pos, cell);
            if (use + RESERVE > chains.blastPullRange(hero)) continue;
            int gain = distances[goal] - remaining[cell] - use;
            if (gain > saving || (gain == saving && gain >= MIN_SAVING && use < cost)) {
                best = cell;
                saving = gain;
                cost = use;
            }
        }
        return pull(hero, chains, best, "shortcut");
    }

    /** Jump straight out of a hazard only when the ordinary adjacent dodge failed. */
    static boolean escapeHazard(Hero hero, boolean[] safe) {
        EtherealChains chains = chains(hero);
        if (chains == null || chains.blastPullRange(hero) == 0) return false;
        Level level = Dungeon.level;
        int[] connected = connected(hero, level);
        int best = -1;
        int cost = Integer.MAX_VALUE;
        for (int cell = 0; cell < safe.length; cell++) {
            if (!landing(hero, chains, cell, safe, connected)) continue;
            int use = level.distance(hero.pos, cell);
            if (use < cost) {
                best = cell;
                cost = use;
            }
        }
        return pull(hero, chains, best, "hazard-escape");
    }

    /** Prefer a longer escape from an invulnerable enemy over one walking step. */
    static boolean escapeThreat(Hero hero, int threat, int step, boolean[] safe) {
        EtherealChains chains = chains(hero);
        Level level = Dungeon.level;
        int separation = Math.max(level.distance(hero.pos, threat),
                step < 0 ? 0 : level.distance(step, threat));
        if (chains != null && chains.blastPullRange(hero) > 0) {
            int[] connected = connected(hero, level);
            int best = -1;
            int farthest = separation;
            int cost = Integer.MAX_VALUE;
            for (int cell = 0; cell < safe.length; cell++) {
                if (!landing(hero, chains, cell, safe, connected)) continue;
                int distance = level.distance(cell, threat);
                int use = level.distance(hero.pos, cell);
                if (distance > farthest || (distance == farthest && best >= 0 && use < cost)) {
                    best = cell;
                    farthest = distance;
                    cost = use;
                }
            }
            if (pull(hero, chains, best, "enemy-escape")) return true;
        }
        return step >= 0 && level.distance(hero.pos, threat) <= 2 && freezeEscape(hero, 2);
    }

    static boolean freezeEscape(Hero hero, int steps) {
        if (!available(hero) || steps < 2) return false;
        TimekeepersHourglass hourglass = hero.belongings.getItem(TimekeepersHourglass.class);
        if (hourglass == null || !hourglass.blastFreezeForEscape(hero, steps)) return false;
        BlastLog.debug("auto-artifact item=TimekeepersHourglass action=escape steps=" + steps);
        return true;
    }

    private static boolean pull(Hero hero, EtherealChains chains, int cell, String reason) {
        if (cell < 0 || !chains.blastPull(hero, cell)) return false;
        BlastLog.debug("auto-artifact item=EtherealChains action=" + reason + " target=" + cell);
        return true;
    }
}
