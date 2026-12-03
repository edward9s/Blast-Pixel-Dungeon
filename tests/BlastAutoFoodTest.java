package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.items.food.Blandfruit;
import com.shatteredpixel.shatteredpixeldungeon.items.food.ChargrilledMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.food.FrozenCarpaccio;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MeatPie;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MysteryMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Pasty;
import com.shatteredpixel.shatteredpixeldungeon.items.food.SmallRation;
import com.shatteredpixel.shatteredpixeldungeon.items.food.StewedMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.PotionOfCleansing;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;

import java.util.Arrays;
import java.util.Collections;

/** Regression checks for native starvation food selection and pie ingredient reserves. */
public final class BlastAutoFoodTest {

    private static void same(Food expected, Food actual, String label) {
        if (expected != actual) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        Food ration = new Food();
        ration.quantity(2);
        SmallRation smallRation = new SmallRation();
        smallRation.quantity(3);
        MysteryMeat rawMeat = new MysteryMeat();
        rawMeat.quantity(50);
        Blandfruit rawFruit = new Blandfruit();
        rawFruit.quantity(40);
        Blandfruit cookedFruit = new Blandfruit();
        cookedFruit.potionAttrib = new PotionOfHealing();
        cookedFruit.quantity(4);

        same(null, BlastAutoFood.mostAbundant(Collections.emptyList()), "no food");
        same(null, BlastAutoFood.bestFitWithin(Collections.emptyList(), 450, 1f),
                "no usable food within hunger budget");
        same(null, BlastAutoFood.mostAbundant(Collections.singletonList(rawFruit)),
                "uncooked blandfruit must not trigger an empty eating action");
        same(rawMeat, BlastAutoFood.mostAbundant(Arrays.asList(rawMeat, rawFruit)),
                "raw meat is an automatic food candidate");
        same(rawMeat, BlastAutoFood.mostAbundant(Arrays.asList(
                rawMeat, rawFruit, ration, smallRation)),
                "largest available stack wins, including raw meat");
        same(cookedFruit, BlastAutoFood.mostAbundant(Arrays.asList(
                smallRation, cookedFruit)), "cooked fruit is edible");
        ration.quantity(3);
        same(ration, BlastAutoFood.mostAbundant(Arrays.asList(ration, smallRation)),
                "equal quantity preserves inventory order");
        rawMeat.quantity(3);
        same(rawMeat, BlastAutoFood.mostAbundant(Arrays.asList(rawMeat, smallRation)),
                "raw meat wins equal-stack ties when first");
        rawMeat.quantity(50);
        ration.quantity(0);
        same(smallRation, BlastAutoFood.mostAbundant(Arrays.asList(ration, smallRation)),
                "empty stack is ignored");

        Pasty pasty = new Pasty();
        pasty.quantity(3);
        MeatPie pie = new MeatPie();
        pie.quantity(1);
        same(null, BlastAutoFood.mostAbundant(Collections.singletonList(pasty)),
                "never eat pasty automatically");
        same(pie, BlastAutoFood.mostAbundant(Arrays.asList(pasty, pie)),
                "finished meat pie remains edible");

        ration.quantity(3);
        rawMeat.quantity(3);
        smallRation.quantity(1);
        same(smallRation, BlastAutoFood.mostAbundant(Arrays.asList(
                pasty, ration, rawMeat, smallRation)),
                "all three rations and meats remain reserved for three pasties");

        ration.quantity(5);
        rawMeat.quantity(4);
        same(ration, BlastAutoFood.mostAbundant(Arrays.asList(pasty, ration, rawMeat)),
                "eat surplus ration before protected meat (2 versus 1)");

        ration.quantity(4);
        rawMeat.quantity(3);
        same(null, BlastAutoFood.surplusForHorn(Arrays.asList(pasty, ration, rawMeat, pie)),
                "save the last ordinary meal, finished pies and all reserved ingredients");
        ration.quantity(5);
        same(ration, BlastAutoFood.surplusForHorn(Arrays.asList(pasty, ration, rawMeat, pie)),
                "feed an excess ration when one meal remains");

        ration.quantity(1);
        same(null, BlastAutoFood.foodForHorn(Collections.singletonList(ration), false),
                "normal mode keeps the last ration");
        same(ration, BlastAutoFood.foodForHorn(Collections.singletonList(ration), true),
                "test mode feeds the last ration");
        same(pasty, BlastAutoFood.foodForHorn(Collections.singletonList(pasty), true),
                "test mode feeds reserved pasties");
        same(pie, BlastAutoFood.foodForHorn(Collections.singletonList(pie), true),
                "test mode feeds finished pies");
        same(rawMeat, BlastAutoFood.foodForHorn(Arrays.asList(rawFruit, rawMeat), true),
                "test mode feeds usable meat but rejects uncooked blandfruit");
        same(null, BlastAutoFood.foodForHorn(Collections.singletonList(rawFruit), true),
                "unusable raw fruit does not start a feeding action");

        ration.quantity(3);
        rawMeat.quantity(8);
        same(rawMeat, BlastAutoFood.mostAbundant(Arrays.asList(pasty, ration, rawMeat)),
                "eat only surplus meat when ration supply exactly matches pasties");

        ChargrilledMeat grilled = new ChargrilledMeat();
        grilled.quantity(4);
        StewedMeat stewed = new StewedMeat();
        stewed.quantity(2);
        FrozenCarpaccio frozen = new FrozenCarpaccio();
        frozen.quantity(1);
        rawMeat.quantity(1);
        pasty.quantity(8);
        ration.quantity(0);
        same(null, BlastAutoFood.mostAbundant(Arrays.asList(
                pasty, rawMeat, grilled, stewed, frozen, ration)),
                "all native pie-compatible meat variants count toward the reserve");
        pasty.quantity(5);
        same(grilled, BlastAutoFood.mostAbundant(Arrays.asList(
                pasty, rawMeat, grilled, stewed, frozen)),
                "surplus mixed meats are edible without consuming protected total");

        // A meal may span several native turns, but never spend more satiety than is missing.
        ration.quantity(2);
        rawMeat.quantity(2);
        pasty.quantity(0);
        same(rawMeat, BlastAutoFood.bestFitWithin(Arrays.asList(ration, rawMeat), 150, 1f),
                "fit 150-point meat rather than waste a 300-point ration");
        same(null, BlastAutoFood.bestFitWithin(Collections.singletonList(ration), 150, 1f),
                "do not eat a ration whose energy would overflow");
        same(ration, BlastAutoFood.bestFitWithin(Collections.singletonList(ration), 300, 1f),
                "exactly matching ration remains edible");
        same(ration, BlastAutoFood.bestFitWithin(Collections.singletonList(ration), 100, 1f / 3f),
                "diet challenge uses actual reduced food satiety");
        same(null, BlastAutoFood.bestFitWithin(Collections.singletonList(rawMeat), 100, 0.67f),
                "cursed horn satiety still must fit remaining hunger");
        same(rawMeat, BlastAutoFood.bestFitWithin(Collections.singletonList(rawMeat), 101, 0.67f),
                "cursed horn reduced food satiety may fit");
        same(pie, BlastAutoFood.pieAtStarving(Collections.singletonList(pie), 450, false),
                "meat pie becomes eligible at full starvation");
        same(null, BlastAutoFood.pieAtStarving(Collections.singletonList(pie), 449, false),
                "do not eat meat pie after earlier food has reduced hunger");
        same(null, BlastAutoFood.pieAtStarving(Collections.singletonList(pie), 450, true),
                "do not replace an active WellFed buff");
        same(null, BlastAutoFood.pieAtStarving(Collections.emptyList(), 450, false),
                "do not select a missing pie");
        pie.quantity(0);
        same(null, BlastAutoFood.pieAtStarving(Collections.singletonList(pie), 450, false),
                "do not select an empty pie stack");
        pie.quantity(1);
        same(null, BlastAutoFood.bestFitWithin(Collections.singletonList(pie), 450, 1f),
                "normal food selector leaves meat pies to the starvation-specific rule");
        same(null, BlastAutoFood.bestFitWithin(Collections.singletonList(pie), 450, 1f / 3f),
                "diet challenge cannot bypass the meat-pie starvation rule");
        ration.quantity(1);
        rawMeat.quantity(5);
        same(ration, BlastAutoFood.bestFitWithin(Arrays.asList(rawMeat, ration), 450, 1f),
                "larger fitting ration takes priority over a larger stack of meat");
        // Cleansing satisfies 450 hunger but is reserved until ordinary food
        // runs out, and only when the hunger indicator is still showing.
        PotionOfCleansing cleansing = new PotionOfCleansing();
        if (BlastAutoFood.cleansingIfHungry(
                Collections.singletonList(cleansing), (int) Hunger.HUNGRY - 1) != null) {
            throw new AssertionError("Do not waste cleansing when no longer hungry");
        }
        if (BlastAutoFood.cleansingIfHungry(
                Collections.singletonList(cleansing), (int) Hunger.HUNGRY) != cleansing) {
            throw new AssertionError("Cleansing must remove the remaining hungry state");
        }
        if (BlastAutoFood.cleansingIfHungry(
                Collections.singletonList(cleansing), (int) Hunger.STARVING) != cleansing) {
            throw new AssertionError("Cleansing must be eligible at full starvation");
        }
        if (BlastAutoFood.cleansingIfHungry(
                Collections.emptyList(), (int) Hunger.STARVING) != null) {
            throw new AssertionError("Do not use a missing cleansing potion");
        }
        cleansing.quantity(0);
        if (BlastAutoFood.cleansingIfHungry(
                Collections.singletonList(cleansing), (int) Hunger.STARVING) != null) {
            throw new AssertionError("Do not use an empty cleansing stack");
        }
        System.out.println("BlastAutoFoodTest passed");
    }
}
