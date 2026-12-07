package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalSpire;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalGuardian;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollGeomancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollSapper;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DarkGold;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.MiningLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.PathFinder;

/** Native mining actions and scoped movement for the troll blacksmith quest. */
final class BlastAutoBlacksmith {
    // The blacksmith awards 50 favor per piece, capped at 2,000.
    private static final int GOLD_FOR_FULL_REWARD = 40;

    private BlastAutoBlacksmith() {}

    static boolean active() {
        return Dungeon.branch == 1 && Dungeon.level instanceof MiningLevel
                && Blacksmith.Quest.given() && !Blacksmith.Quest.completed();
    }

    static boolean phase() {
        return active() && BlastSettings.testAutoPlay() && !BlastAutoPlay.isPaused();
    }

    static boolean guardianDemolition() {
        return phase() && Blacksmith.Quest.Type() == Blacksmith.Quest.CRYSTAL
                && !Blacksmith.Quest.bossBeaten();
    }

    static boolean isQuestGuardian(Mob mob) {
        return mob instanceof CrystalGuardian && guardianDemolition();
    }

    static void finishDownedGuardians(Hero hero) {
        if (!guardianDemolition()) return;
        for (Mob mob : Dungeon.level.mobs.toArray(new Mob[0])) {
            if (mob instanceof CrystalGuardian && ((CrystalGuardian) mob).recovering()) {
                mob.die(hero);
            }
        }
    }

    static boolean mine(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (!active() || hero.belongings.getItem(Pickaxe.class) == null
                || (BlastSettings.autoClear() && fullReward(hero))) return false;
        int target = -1;
        int stand = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < level.length(); cell++) {
            if (level.map[cell] != Terrain.WALL_DECO
                    || !(level.visited[cell] || level.mapped[cell]
                        || hero.fieldOfView[cell])) continue;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int next = cell + offset;
                if (!level.insideMap(next) || !safe[next]
                        || distances[next] == Integer.MAX_VALUE
                        || distances[next] >= shortest) continue;
                target = cell;
                stand = next;
                shortest = distances[next];
            }
        }
        if (target < 0) return false;
        if (hero.pos == stand) hero.curAction = new HeroAction.Mine(target);
        else if (!hero.rooted) hero.curAction = new HeroAction.Move(
                BlastAutoPlay.firstStep(stand, safe, distances));
        return hero.curAction != null;
    }
    /** The crystal spire is damaged only by its native pickaxe interaction. */
    static boolean attackBoss(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (!active() || Blacksmith.Quest.Type() != Blacksmith.Quest.CRYSTAL
                || Blacksmith.Quest.bossBeaten() || hero.belongings.getItem(Pickaxe.class) == null
                || (!(BlastSettings.autoClear() && fullReward(hero)) && !goldCollected())) return false;
        for (Mob mob : level.mobs) {
            if (mob instanceof CrystalGuardian && mob.isAlive()) return false;
        }
        for (Mob mob : level.mobs) {
            if (!(mob instanceof CrystalSpire) || !mob.isAlive()
                    || !(hero.fieldOfView[mob.pos] || level.visited[mob.pos]
                        || level.mapped[mob.pos])) continue;
            int stand = -1;
            int steps = Integer.MAX_VALUE;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = mob.pos + offset;
                if (!level.insideMap(cell) || !safe[cell]
                        || distances[cell] >= steps) continue;
                stand = cell;
                steps = distances[cell];
            }
            if (stand < 0 || (hero.rooted && hero.pos != stand)) return false;
            hero.curAction = hero.pos == stand
                    ? new HeroAction.Interact(mob)
                    : new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
            return true;
        }
        return false;
    }

    static Mob geomancerTarget(Hero hero) {
        if (!active() || Blacksmith.Quest.Type() != Blacksmith.Quest.GNOLL
                || !enoughGoldForGeomancer(hero)) return null;
        for (Mob mob : Dungeon.level.mobs) {
            if (!(mob instanceof GnollGeomancer) || !mob.isAlive() || mob.invisible > 0
                    || hero.isCharmedBy(mob)) continue;
            GnollGeomancer geomancer = (GnollGeomancer) mob;
            if (geomancer.hasSapper()) {
                for (Mob sapper : Dungeon.level.mobs) {
                    if (sapper instanceof GnollSapper && ((GnollSapper) sapper).getPartner() == geomancer
                            && BlastAutoCombat.canFight(hero, sapper)) return sapper;
                }
                return null;
            }
            if (geomancer.heroShouldInteract()) {
                return hero.belongings.getItem(Pickaxe.class) != null
                        && !geomancer.isInvulnerable(Pickaxe.class) ? geomancer : null;
            }
            return BlastAutoCombat.canFight(hero, geomancer) ? geomancer : null;
        }
        return null;
    }

    /** Special pickaxe strike for the geomancer's rock armor. */
    static boolean attackArmoredGeomancer(Hero hero, GnollGeomancer geomancer,
                                          boolean[] safe, int[] distances) {
        if (Dungeon.level.adjacent(hero.pos, geomancer.pos) && hero.fieldOfView[geomancer.pos]) {
            hero.curAction = new HeroAction.Interact(geomancer);
            return true;
        }
        if (hero.rooted) return false;
        int stand = BlastAutoPlay.nearCell(hero.pos, geomancer.pos, safe, distances);
        if (stand < 0) return false;
        hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
        return true;
    }

    static boolean fullReward(Hero hero) {
        DarkGold gold = hero.belongings.getItem(DarkGold.class);
        return gold != null && gold.quantity() >= GOLD_FOR_FULL_REWARD;
    }

    static boolean enoughGoldForGeomancer(Hero hero) {
        return fullReward(hero) || goldCollected();
    }

    static boolean goldCollected() {
        if (!active()) return false;
        for (int cell = 0; cell < Dungeon.level.length(); cell++) {
            if (Dungeon.level.map[cell] == Terrain.WALL_DECO) return false;
        }
        for (Heap heap : Dungeon.level.heaps.valueList()) {
            for (Item item : heap.items) {
                if (item instanceof DarkGold) return false;
            }
        }
        return true;
    }

}
