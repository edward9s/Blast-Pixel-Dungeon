package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.GuidingLight;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWard;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWeapon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChaliceOfBlood;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SandalsOfNature;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SkeletonKey;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TalismanOfForesight;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.UnstableSpellbook;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.ConeAOE;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant.Seed;
import com.shatteredpixel.shatteredpixeldungeon.plants.Rotberry;
import com.watabou.utils.PathFinder;
import com.watabou.utils.Point;

import java.util.BitSet;
import java.util.List;

/** Spend renewable artifact charges on native actions that train the equipped artifact. */
final class BlastAutoArtifacts {
    private final BitSet scanned = new BitSet();

    void reset() {
        scanned.clear();
    }

    static boolean trainStealth(Hero hero) {
        CloakOfShadows cloak = trainable(hero, CloakOfShadows.class);
        return hero.invisible == 0 && cloak != null && cloak.blastStartStealth(hero);
    }

    static boolean trainInCombat(Hero hero) {
        MasterThievesArmband armband = trainable(hero, MasterThievesArmband.class);
        HolyTome tome = trainable(hero, HolyTome.class);
        if (armband == null && tome == null) return false;
        for (Mob target : BlastAutoCombat.enemies(hero)) {
            if (!hero.fieldOfView[target.pos]) continue;
            if (armband != null && armband.blastSteal(hero, target)) return true;
            if (tome != null && GuidingLight.INSTANCE.blastCast(tome, hero, target)) return true;
        }
        return false;
    }

    boolean trainWhileIdle(Hero hero) {
        AlchemistsToolkit toolkit = trainable(hero, AlchemistsToolkit.class);
        if (toolkit != null && toolkit.blastEnergize(hero)) return true;

        ChaliceOfBlood chalice = trainable(hero, ChaliceOfBlood.class);
        if (chalice != null && chalice.blastPrick(hero)) return true;
        // Scrying and spells dispel existing stealth before it can train the cloak.
        if (hero.invisible > 0) return false;

        TalismanOfForesight talisman = trainable(hero, TalismanOfForesight.class);
        if (talisman != null && talisman.blastCanScry(hero) && scry(hero, talisman)) return true;

        HolyTome tome = trainable(hero, HolyTome.class);
        if (tome != null && hero.buff(HolyWard.HolyArmBuff.class) == null
                && tome.canCast(hero, HolyWard.INSTANCE)) {
            hero.busy();
            HolyWard.INSTANCE.onCast(tome, hero);
            return true;
        }
        if (tome != null && hero.buff(HolyWeapon.HolyWepBuff.class) == null
                && tome.canCast(hero, HolyWeapon.INSTANCE)) {
            hero.busy();
            HolyWeapon.INSTANCE.onCast(tome, hero);
            return true;
        }
        return false;
    }

    static boolean feed(Hero hero) {
        HornOfPlenty horn = trainable(hero, HornOfPlenty.class);
        if (horn != null && horn.isEquipped(hero)) {
            Food food = BlastAutoFood.surplusForHorn(hero.belongings.getAllItems(Food.class));
            if (food != null && horn.blastFeed(hero, food)) return true;
        }

        SandalsOfNature sandals = trainable(hero, SandalsOfNature.class);
        if (sandals != null && sandals.isEquipped(hero)) {
            Seed seed = null;
            for (Seed candidate : hero.belongings.getAllItems(Seed.class)) {
                if (!(candidate instanceof Rotberry.Seed) && candidate.quantity() > 0
                        && sandals.canUseSeed(candidate)
                        && (seed == null || candidate.quantity() > seed.quantity())) {
                    seed = candidate;
                }
            }
            if (seed != null && sandals.blastFeed(hero, seed)) return true;
        }

        UnstableSpellbook spellbook = trainable(hero, UnstableSpellbook.class);
        if (spellbook != null && spellbook.isEquipped(hero)) {
            List<Scroll> scrolls = hero.belongings.getAllItems(Scroll.class);
            int removeCurse = 0;
            for (Scroll scroll : scrolls) {
                if (scroll instanceof ScrollOfRemoveCurse) removeCurse += scroll.quantity();
            }
            for (Scroll scroll : scrolls) {
                if (scroll.quantity() <= 0 || scroll instanceof ScrollOfUpgrade
                        || (scroll instanceof ScrollOfRemoveCurse
                            && removeCurse <= BlastAutoAlchemy.REMOVE_CURSE_STOCK)) continue;
                if (spellbook.blastFeed(hero, scroll)) return true;
            }
        }

        return false;
    }

    private boolean scry(Hero hero, TalismanOfForesight talisman) {
        Level level = Dungeon.level;
        Point from = level.cellToPoint(hero.pos);
        int best = -1;
        int bestUnmapped = 0;
        int bestUnscanned = 0;
        ConeAOE bestCone = null;
        for (int offset : PathFinder.NEIGHBOURS8) {
            Point direction = level.cellToPoint(hero.pos + offset);
            int dx = direction.x - from.x;
            int dy = direction.y - from.y;
            int horizontal = dx == 0 ? level.width() + level.height()
                    : dx < 0 ? from.x : level.width() - 1 - from.x;
            int vertical = dy == 0 ? level.width() + level.height()
                    : dy < 0 ? from.y : level.height() - 1 - from.y;
            int target = hero.pos + Math.min(horizontal, vertical) * offset;
            if (target == hero.pos || level.adjacent(hero.pos, target)) continue;
            ConeAOE cone = talisman.blastScryPreview(hero, target);
            if (cone == null) continue;

            int unmapped = 0;
            int unscanned = 0;
            for (int cell : cone.cells) {
                if (!level.discoverable[cell] || scanned.get(cell)) continue;
                unscanned++;
                if (!level.visited[cell] && !level.mapped[cell]) unmapped++;
            }
            if (unmapped > bestUnmapped || unmapped == bestUnmapped && unscanned > bestUnscanned) {
                best = target;
                bestUnmapped = unmapped;
                bestUnscanned = unscanned;
                bestCone = cone;
            }
        }
        if (bestCone == null) return false;
        for (int cell : bestCone.cells) scanned.set(cell);
        talisman.blastScry(hero, best);
        return true;
    }

    static SkeletonKey skeletonKey(Hero hero) {
        SkeletonKey key = trainable(hero, SkeletonKey.class);
        return key != null && key.isEquipped(hero) ? key : null;
    }

    static boolean canUseSand(Hero hero) {
        return trainable(hero, TimekeepersHourglass.class) != null;
    }

    private static <T extends Artifact> T trainable(Hero hero, Class<T> type) {
        T artifact = hero.belongings.getItem(type);
        return artifact != null && !artifact.cursed && artifact.blastCanGainLevels()
                ? artifact : null;
    }
}
