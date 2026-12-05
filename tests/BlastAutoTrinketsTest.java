package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.EtherealChains;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.CrackedSpyglass;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.EyeOfNewt;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.FerretTuft;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.MimicTooth;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.ParchmentScrap;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.PetrifiedSeed;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.RatSkull;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.SaltCube;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.ShardOfOblivion;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.Trinket;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.SparseArray;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public final class BlastAutoTrinketsTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static Hero hero(boolean potKnown, int energy) {
        Actor.clear();
        Statistics.itemsCrafted = 0;
        Dungeon.energy = energy;
        Dungeon.quickslot.reset();
        Hero hero = Dungeon.hero = new Hero();
        SewerLevel level = new SewerLevel() {
            {
                setSize(7, 7);
                mobs = new HashSet<>();
                heaps = new SparseArray<>();
            }
        };
        Dungeon.level = level;
        hero.pos = 24;
        hero.fieldOfView = level.heroFOV;
        level.map[hero.pos] = potKnown ? Terrain.ALCHEMY : Terrain.EMPTY;
        level.visited[hero.pos] = true;
        return hero;
    }

    private static TrinketCatalyst catalystWith(Trinket... offers) {
        TrinketCatalyst catalyst = new TrinketCatalyst();
        Bundle bundle = new Bundle();
        catalyst.storeInBundle(bundle);
        bundle.put("rolled_trinkets", Arrays.asList(offers));
        catalyst.restoreFromBundle(bundle);
        return catalyst;
    }

    private static void preferenceOrder() {
        Trinket[] preference = {new PetrifiedSeed(), new ShardOfOblivion(), new ParchmentScrap(),
                new MimicTooth(), new CrackedSpyglass(), new SaltCube(), new FerretTuft(), new RatSkull()};
        for (int i = 0; i + 1 < preference.length; i++) {
            check(BlastAutoTrinkets.choose(Arrays.asList(preference[i + 1], preference[i])) == preference[i],
                    "Choose a higher-ranked native offer regardless of draw order");
        }
        List<Trinket> unranked = Arrays.asList(new RatSkull(), new EyeOfNewt());
        check(BlastAutoTrinkets.choose(unranked) == unranked.get(0),
                "Keep the native random order for the fallback");
    }

    private static void makeAndMaxTrinket() {
        Hero hero = hero(true, 2);
        TrinketCatalyst catalyst = catalystWith(new SaltCube(), new MimicTooth(),
                new PetrifiedSeed(), new ShardOfOblivion());
        Sungrass.Seed seeds = new Sungrass.Seed();
        seeds.quantity(4);
        PotionOfHealing healing = new PotionOfHealing();
        healing.quantity(5);
        PotionOfLevitation levitation = new PotionOfLevitation();
        Collections.addAll(hero.belongings.backpack.items, catalyst, seeds, healing, levitation);
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, false)
                        && hero.belongings.contains(catalyst) && healing.quantity() == 5,
                "Ordinary auto-play leaves the catalyst and supplies alone");

        check(BlastAutoAlchemy.brewIfPossible(hero, true, true), "Craft at a known pot");
        PetrifiedSeed trinket = hero.belongings.getItem(PetrifiedSeed.class);
        check(trinket != null && trinket.level() == 3 && !hero.belongings.contains(catalyst)
                        && Dungeon.energy == 4 && Statistics.itemsCrafted == 4,
                "Make the highest-ranked offer and buy all three native upgrades");
        check(!hero.belongings.contains(seeds) && healing.quantity() == 1
                        && hero.belongings.contains(levitation),
                "Fuel the upgrades from seeds and only as many potions as required");
    }

    private static void resumePartialUpgrade() {
        Hero hero = hero(true, 0);
        AquaBrew aqua = new AquaBrew();
        aqua.quantity(8);
        PotionOfLevitation levitation = new PotionOfLevitation();
        Collections.addAll(hero.belongings.backpack.items, new SaltCube(), aqua, levitation);
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && hero.belongings.getItem(SaltCube.class).level() == 1
                        && aqua.quantity() == 4 && Dungeon.energy == 0,
                "Charge each tranche at its native rate and keep the unused part of a rounded stack");
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && aqua.quantity() == 4 && hero.belongings.contains(levitation),
                "Keep supplies when even the next level is unaffordable");
        Dungeon.energy = 18;
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && hero.belongings.getItem(SaltCube.class).level() == 3
                        && Dungeon.energy == 0 && aqua.quantity() == 4,
                "Resume a saved or partly upgraded trinket when enough energy becomes available");
    }

    private static void warmPortableToolkit() {
        Hero hero = hero(false, 30);
        hero.belongings.artifact = new EtherealChains();
        hero.belongings.misc = new TimekeepersHourglass();
        AlchemistsToolkit toolkit = new AlchemistsToolkit();
        toolkit.transferUpgrade(10);
        TrinketCatalyst catalyst = catalystWith(new FerretTuft(), new SaltCube(),
                new MimicTooth(), new CrackedSpyglass());
        Collections.addAll(hero.belongings.backpack.items, catalyst, toolkit);
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && toolkit.isEquipped(hero) && hero.belongings.contains(catalyst)
                        && Dungeon.energy == 30,
                "Equip the maxed toolkit for the catalyst without consuming inputs before warm-up");
        hero.buff(AlchemistsToolkit.kitEnergy.class).act();
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && hero.belongings.getItem(MimicTooth.class).level() == 3
                        && Dungeon.energy == 0,
                "Use the ready toolkit to finish the same offer");
    }

    public static void main(String[] args) {
        new Game(GameScene.class, null);
        Potion.initColors();
        // A seeded test run avoids displaying achievement popups without a scene.
        Dungeon.customSeedText = "trinket test";
        try {
            preferenceOrder();
            makeAndMaxTrinket();
            resumePartialUpgrade();
            warmPortableToolkit();
        } finally {
            Dungeon.customSeedText = "";
        }
        System.out.println("BlastAutoTrinketsTest passed");
    }
}
