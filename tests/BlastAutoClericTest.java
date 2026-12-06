package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.Radiance;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.Smite;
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
        hero.subClass = HeroSubClass.NONE;
        tome.blastDefaultSpell(hero);
        if (tome.blastQuickSpell() != GuidingLight.INSTANCE) {
            throw new AssertionError("The starting spell must be Guiding Light");
        }
        hero.subClass = HeroSubClass.PRIEST;
        tome.blastDefaultSpell(hero);
        tome.blastDefaultSpell(hero);
        if (tome.blastQuickSpell() != Radiance.INSTANCE) {
            throw new AssertionError("Priest defaults to Radiance without toggling it off");
        }
        hero.subClass = HeroSubClass.PALADIN;
        tome.blastDefaultSpell(hero);
        if (tome.blastQuickSpell() != Smite.INSTANCE) {
            throw new AssertionError("Paladin defaults to Smite");
        }
        tome.setQuickSpell(Smite.INSTANCE);
        if (tome.blastQuickSpell() != null) {
            throw new AssertionError("The user can still clear a default spell");
        }
        System.out.println("BlastAutoClericTest passed");
    }
}
