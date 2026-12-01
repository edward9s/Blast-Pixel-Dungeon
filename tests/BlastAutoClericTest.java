package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.GuidingLight;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;

public final class BlastAutoClericTest {
    public static void main(String[] args) {
        Hero hero = Dungeon.hero = new Hero();
        HolyTome tome = new HolyTome();
        hero.belongings.artifact = tome;
        if (BlastAutoCleric.readySpell(tome, hero) != null) {
            throw new AssertionError("An unassigned indicator must not choose a fallback");
        }
        tome.setQuickSpell(GuidingLight.INSTANCE);
        if (BlastAutoCleric.readySpell(tome, hero) != GuidingLight.INSTANCE) {
            throw new AssertionError("The indicator's attack spell must be selected");
        }
        tome.setQuickSpell(HolyWeapon.INSTANCE);
        if (BlastAutoCleric.readySpell(tome, hero) != HolyWeapon.INSTANCE) {
            throw new AssertionError("Reassigning the indicator must take effect immediately");
        }
        tome.cursed = true;
        if (BlastAutoCleric.readySpell(tome, hero) != null) {
            throw new AssertionError("A cursed tome must not cast its assigned spell");
        }
        tome.cursed = false;
        tome.setQuickSpell(HolyWeapon.INSTANCE);
        if (BlastAutoCleric.readySpell(tome, hero) != null) {
            throw new AssertionError("Clearing the indicator must disable automatic casting");
        }
        System.out.println("BlastAutoClericTest passed");
    }
}
