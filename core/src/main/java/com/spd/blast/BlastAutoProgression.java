package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;

/** Use the same random choices as the native shuffle buttons, without opening windows. */
final class BlastAutoProgression {
    private BlastAutoProgression() {}

    /** Returns true only for an item action that starts an animated turn. */
    static boolean chooseAction(Hero hero) {
        if (hero.belongings.lostInventory()) return false;
        TengusMask mask = hero.belongings.getItem(TengusMask.class);
        if (mask != null && hero.subClass == HeroSubClass.NONE) {
            mask.chooseRandom(hero);
            return true;
        }

        KingsCrown crown = hero.belongings.getItem(KingsCrown.class);
        Armor armor = hero.belongings.armor();
        if (crown != null && armor != null && hero.armorAbility == null) {
            crown.upgradeRandomArmor(hero, armor);
            return true;
        }

        for (int tier = 1; tier <= hero.talents.size(); tier++) {
            if (hero.talentPointsAvailable(tier) > 0) {
                hero.randomizeTalents(tier, false, hero::upgradeTalent);
            }
        }
        return false;
    }
}
