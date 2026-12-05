package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.CrackedSpyglass;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.FerretTuft;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.MimicTooth;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.ParchmentScrap;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.PetrifiedSeed;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.SaltCube;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.ShardOfOblivion;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.Trinket;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant.Seed;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Craft the best of the native catalyst offers and buy as many upgrades as possible. */
final class BlastAutoTrinkets {
    private static final TrinketCatalyst.Recipe CREATE = new TrinketCatalyst.Recipe();
    private static final Trinket.UpgradeTrinket UPGRADE = new Trinket.UpgradeTrinket();
    private static final List<Class<? extends Trinket>> PREFERRED = Arrays.asList(
            PetrifiedSeed.class, ShardOfOblivion.class, ParchmentScrap.class, MimicTooth.class,
            CrackedSpyglass.class, SaltCube.class, FerretTuft.class);

    private BlastAutoTrinkets() {}

    static Trinket choose(List<Trinket> offers) {
        for (Class<? extends Trinket> type : PREFERRED) {
            for (Trinket offer : offers) {
                if (offer.getClass() == type) return offer;
            }
        }
        // Native offers are drawn in random order. Reuse that order across toolkit warm-up.
        return offers.get(0);
    }

    static boolean brew(Hero hero, boolean potKnown, AlchemistsToolkit toolkit) {
        TrinketCatalyst catalyst = hero.belongings.getItem(TrinketCatalyst.class);
        Trinket trinket = catalyst == null ? hero.belongings.getItem(Trinket.class) : null;
        ArrayList<Item> ingredients = new ArrayList<>(1);
        if (catalyst == null) {
            if (trinket == null) return false;
            ingredients.add(trinket);
            if (!UPGRADE.testIngredients(ingredients)) return false;
        } else {
            ingredients.add(catalyst);
        }

        ArrayList<Item> supplies = new ArrayList<>();
        for (Seed seed : hero.belongings.getAllItems(Seed.class)) {
            if (seed.quantity() > 0 && seed.energyVal() > 0) supplies.add(seed);
        }
        for (Potion potion : hero.belongings.getAllItems(Potion.class)) {
            if (!(potion instanceof PotionOfStrength)
                    && potion.quantity() > 0 && potion.energyVal() > 0) supplies.add(potion);
        }

        int portable = toolkit == null ? 0 : toolkit.availableEnergy();
        int budget = Dungeon.energy + portable;
        for (Item item : supplies) budget += item.energyVal();

        int cost = catalyst == null ? 0 : CREATE.cost(ingredients);
        if (budget < cost) return false;
        if (catalyst != null) {
            trinket = choose(catalyst.blastOffers());
            ingredients.set(0, trinket);
        }

        int upgrades = 0;
        while (UPGRADE.testIngredients(ingredients)) {
            int next = UPGRADE.cost(ingredients);
            if (cost + next > budget) break;
            cost += next;
            upgrades++;
            ingredients.set(0, UPGRADE.sampleOutput(ingredients));
        }
        if (catalyst == null && upgrades == 0) return false;

        int energy = Dungeon.energy;
        ArrayList<Fuel> fuel = new ArrayList<>();
        for (Item item : supplies) {
            if (energy + portable >= cost) break;
            Fuel portion = new Fuel(item, cost - energy - portable);
            fuel.add(portion);
            energy += portion.energy;
        }

        boolean useToolkit = toolkit != null && BlastAutoAlchemy.shouldUseToolkit(potKnown, energy, portable, cost);
        if (useToolkit && BlastAutoAlchemy.prepareToolkit(hero, toolkit)) return true;

        for (Fuel portion : fuel) portion.energize(hero);
        // Reveal consumed potions after spending the planned quantities so identification
        // cannot change the energy value of another portion midway through the batch.
        for (Fuel portion : fuel) {
            if (portion.item instanceof Potion && !portion.item.isIdentified()) portion.item.identify();
        }
        BlastAutoAlchemy.spendEnergy(cost, useToolkit ? toolkit : null);

        if (catalyst != null) {
            catalyst.detachAll(hero.belongings.backpack);
            Catalog.countUse(catalyst.getClass());
            trinket.identify();
        } else {
            trinket.detachAll(hero.belongings.backpack);
        }
        ingredients.set(0, trinket);
        for (int i = 0; i < upgrades; i++) {
            ingredients.set(0, UPGRADE.brew(ingredients));
        }

        Item result = ingredients.get(0);
        if (!result.collect()) Dungeon.level.drop(result, hero.pos);
        BlastLog.debug("auto-alchemy action=trinket item=" + result.getClass().getSimpleName()
                + " level=" + result.level() + " energy=" + cost);
        BlastAutoAlchemy.finishBrew(hero, upgrades + (catalyst == null ? 0 : 1));
        return true;
    }

    private static final class Fuel {
        final Item item;
        final int quantity;
        final int energy;

        Fuel(Item item, int missing) {
            this.item = item;
            int amount = item.quantity();
            int value = item.energyVal();
            if (amount > 1 && value > missing) {
                // Some stacks, such as Aqua Brew, round energy at the stack level.
                Item preview = item.duplicate();
                amount = 1;
                value = preview.quantity(amount).energyVal();
                while (value < missing) value = preview.quantity(++amount).energyVal();
            }
            quantity = amount;
            energy = value;
        }

        void energize(Hero hero) {
            Item consumed = quantity == item.quantity()
                    ? item.detachAll(hero.belongings.backpack) : item.split(quantity);
            if (consumed == null || consumed.energyVal() != energy) {
                throw new IllegalStateException("Trinket fuel differs from the planned stack");
            }
            Dungeon.energy += energy;
        }
    }
}
