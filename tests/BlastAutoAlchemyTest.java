package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.PotionOfStormClouds;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.PotionOfShielding;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfAquaticRejuvenation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfHoneyedHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.food.ChargrilledMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.food.FrozenCarpaccio;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MeatPie;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MysteryMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Pasty;
import com.shatteredpixel.shatteredpixeldungeon.items.food.SmallRation;
import com.shatteredpixel.shatteredpixeldungeon.items.food.StewedMeat;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfDivination;
import com.watabou.utils.Reflection;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.noosa.Game;
import com.watabou.utils.SparseArray;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

/** Real SPD recipe and ingredient-policy tests without a game scene. */
public final class BlastAutoAlchemyTest {

    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
    }

    private static void ingredients(Food pasty, Food ration, Food meat) {
        ArrayList<Item> inputs = BlastAutoAlchemy.pieIngredients(
                Arrays.asList(meat, ration, pasty));
        check(inputs != null, "three valid inputs selected");
        check(inputs.get(0) == pasty, "pasty source kept");
        check(inputs.get(1) == ration, "ration source kept");
        check(inputs.get(2) == meat, "meat source kept");
        MeatPie.Recipe recipe = new MeatPie.Recipe();
        check(recipe.testIngredients(inputs), "native recipe accepts selected inputs");
        check(recipe.cost(inputs) == 6, "native energy cost");
    }

    private static void knownPotDiscovery() {
        int[] terrain = {Terrain.EMPTY, Terrain.ALCHEMY, Terrain.EMPTY};
        boolean[] visible = new boolean[3];
        boolean[] visited = new boolean[3];
        boolean[] mapped = new boolean[3];

        check(!BlastAutoAlchemy.knownPot(terrain, visible, visited, mapped),
                "unknown pot cannot trigger automatic alchemy");

        visible[1] = true;
        check(BlastAutoAlchemy.knownPot(terrain, visible, visited, mapped),
                "currently visible pot qualifies");
        visible[1] = false;

        visited[1] = true;
        check(BlastAutoAlchemy.knownPot(terrain, visible, visited, mapped),
                "previously seen pot qualifies after leaving sight");
        visited[1] = false;

        mapped[1] = true;
        check(BlastAutoAlchemy.knownPot(terrain, visible, visited, mapped),
                "magic-mapped pot qualifies");
        mapped[1] = false;

        visible[0] = true;
        visited[2] = true;
        check(!BlastAutoAlchemy.knownPot(terrain, visible, visited, mapped),
                "knowledge of unrelated tiles must not reveal an unseen pot");

        check(!BlastAutoAlchemy.knownPot(new int[] {Terrain.EMPTY},
                new boolean[] {true}, new boolean[] {true}, new boolean[] {true}),
                "mapped terrain without a pot must not trigger alchemy");
    }

    private static void toolkitEnergyPolicy() {
        check(!BlastAutoAlchemy.shouldUseToolkit(true, 6, 6, 6),
                "known pot uses global energy first");
        check(BlastAutoAlchemy.shouldUseToolkit(false, 0, 6, 6),
                "toolkit-only energy works without a pot");
        check(BlastAutoAlchemy.shouldUseToolkit(false, 3, 3, 6),
                "toolkit and global energy can be combined");
        check(BlastAutoAlchemy.shouldUseToolkit(false, 6, 0, 6),
                "ready empty toolkit can provide portable alchemy with global energy");
        check(BlastAutoAlchemy.shouldUseToolkit(true, 3, 3, 6),
                "toolkit supplements insufficient pot energy");
        check(!BlastAutoAlchemy.shouldUseToolkit(false, 2, 3, 6),
                "insufficient combined energy cannot brew");
        check(!BlastAutoAlchemy.shouldUseToolkit(true, 2, 3, 6),
                "known pot with insufficient combined energy cannot brew");
    }

    private static void pharmacophobiaPotionPolicy() {
        check(BlastAutoAlchemy.pharmacophobiaPotion(new PotionOfHealing()), "healing blocked");
        check(BlastAutoAlchemy.pharmacophobiaPotion(new PotionOfShielding()), "shielding blocked");
        check(BlastAutoAlchemy.pharmacophobiaPotion(new ElixirOfAquaticRejuvenation()), "aquatic healing blocked");
        check(BlastAutoAlchemy.pharmacophobiaPotion(new ElixirOfHoneyedHealing()), "honeyed healing blocked");
        check(!BlastAutoAlchemy.pharmacophobiaPotion(new PotionOfFrost()), "frost unaffected");
    }

    private static void levitationReserve() {
        for (int quantity = 0; quantity <= 3; quantity++) {
            check(BlastAutoAlchemy.canBrewLevitation(quantity, true) == (quantity > 0),
                    "Auto-clear can brew Aqua with any positive levitation stock: " + quantity);
            check(BlastAutoAlchemy.canBrewLevitation(quantity, false) == (quantity > 2),
                    "Ordinary auto-play retains two levitation potions: " + quantity);
        }
    }

    private static void surplusPotionFuel() {
        Potion frost = new PotionOfFrost();
        Potion levitation = new PotionOfLevitation();
        Potion strength = new PotionOfStrength();
        Potion clouds = new PotionOfStormClouds();
        Potion aqua = new AquaBrew();
        frost.quantity(3);
        levitation.quantity(4);
        aqua.quantity(8);
        ArrayList<Item> inputs = new ArrayList<>();
        inputs.add(clouds);
        ArrayList<BlastAutoAlchemy.Fuel> fuel = BlastAutoAlchemy.energyPotions(8,
                Arrays.asList(aqua, frost, levitation, clouds), inputs);
        check(fuel.size() == 1 && fuel.get(0).item == frost && fuel.get(0).quantity == 2,
                "Use regular potions first and stop at the energy requirement");
        check(frost.quantity() == 3 && levitation.quantity() == 4 && aqua.quantity() == 8,
                "Planning never consumes inventory");
        fuel = BlastAutoAlchemy.energyPotions(strength.energyVal() + 6,
                Arrays.asList(levitation, strength, clouds, aqua), inputs);
        check(fuel.size() == 2 && fuel.get(0).item == strength && fuel.get(0).quantity == 1
                        && fuel.get(1).item == aqua && fuel.get(1).quantity == 4 && fuel.get(1).energy == 6,
                "Use the final strength potion and the native energy of a partial Aqua Brew stack");
        check(BlastAutoAlchemy.energyPotions(30, Arrays.asList(levitation, clouds), inputs).isEmpty(),
                "Never energize levitation or take the clouds required for the recipe");
    }

    private static void maxedToolkitOnDemand() {
        new Game(GameScene.class, null);
        Actor.clear();
        Statistics.itemsCrafted = 0;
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
        Dungeon.quickslot.reset();
        Dungeon.energy = 5;

        CloakOfShadows cloak = new CloakOfShadows();
        RingOfEnergy energy = new RingOfEnergy();
        RingOfWealth wealth = new RingOfWealth();
        hero.belongings.artifact = cloak;
        hero.belongings.ring = energy;
        hero.belongings.misc = wealth;
        AlchemistsToolkit toolkit = new AlchemistsToolkit();
        toolkit.transferUpgrade(10);
        hero.belongings.backpack.items.add(toolkit);
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && !BlastAutoClearGear.equipAccessories(hero),
                "Keep the toolkit in the pack with no recipe");

        Pasty pasty = new Pasty();
        Food ration = new Food();
        MysteryMeat meat = new MysteryMeat();
        pasty.quantity(2);
        ration.quantity(2);
        meat.quantity(2);
        Collections.addAll(hero.belongings.backpack.items, pasty, ration, meat);
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, true) && !toolkit.isEquipped(hero),
                "Missing energy leaves the loadout alone");
        Dungeon.energy = 6;
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, false),
                "Ordinary auto-play does not swap in a portable toolkit");

        level.map[hero.pos] = Terrain.ALCHEMY;
        level.visited[hero.pos] = true;
        Dungeon.energy = 0;
        PotionOfFrost frost = new PotionOfFrost();
        hero.belongings.backpack.items.add(frost);
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true) && !toolkit.isEquipped(hero)
                        && !hero.belongings.contains(frost) && Dungeon.energy == 0,
                "A known pot uses the last frost potion to fund a meat pie without swapping");
        level.map[hero.pos] = Terrain.EMPTY;
        Dungeon.energy = 6;
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && toolkit.isEquipped(hero) && !wealth.isEquipped(hero)
                        && pasty.quantity() == 1 && Dungeon.energy == 6,
                "Equip the toolkit only when it enables a recipe and leave inputs intact");
        check(!toolkit.canBrewNow(hero) && BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && pasty.quantity() == 1,
                "Allow the equipped toolkit to finish its native warm-up");
        hero.buff(AlchemistsToolkit.kitEnergy.class).act();
        check(toolkit.canBrewNow(hero) && BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && Statistics.itemsCrafted == 2 && Dungeon.energy == 0,
                "Brew when the native toolkit becomes ready");
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && BlastAutoClearGear.equipAccessories(hero)
                        && hero.belongings.artifact() == cloak && hero.belongings.ring() == energy
                        && hero.belongings.misc() == wealth
                        && hero.belongings.backpack.items.contains(toolkit),
                "Restore the shared ring when the recipes are done");
        check(!BlastAutoClearGear.equipAccessories(hero), "Keep the restored accessory loadout");
    }

    private static void brewAquaFromUnknownLevitation() {
        Actor.clear();
        Potion.initColors();
        Statistics.itemsCrafted = 0;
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
        level.map[hero.pos] = Terrain.ALCHEMY;
        level.visited[hero.pos] = true;
        Dungeon.quickslot.reset();

        PotionOfLevitation levitation = new PotionOfLevitation();
        check(!levitation.isIdentified(), "Start with unidentified levitation");
        hero.belongings.backpack.items.add(levitation);
        boolean autoClear = BlastSettings.autoClear();
        BlastSettings.setAutoClear(true);
        try {
            Dungeon.energy = 11;
            check(!BlastAutoAlchemy.brewIfPossible(hero, true, true)
                            && hero.belongings.contains(levitation)
                            && levitation.quantity() == 1 && Dungeon.energy == 11,
                    "Both steps must be funded before consuming levitation");

            Dungeon.energy = 12;
            check(BlastAutoAlchemy.brewIfPossible(hero, true, true),
                    "Brew from the last unidentified levitation during auto-clear");
            AquaBrew aqua = hero.belongings.getItem(AquaBrew.class);
            check(aqua != null && aqua.quantity() == 8
                            && !hero.belongings.contains(levitation)
                            && Dungeon.energy == 0 && Statistics.itemsCrafted == 2,
                    "Collect the native batch and charge both recipes");
            check(!levitation.isIdentified(), "Brewing keeps the potion type unidentified");
        } finally {
            BlastSettings.setAutoClear(autoClear);
        }
    }

    private static void divinationPriority() {
        Actor.clear();
        Potion.initColors();
        Scroll.initLabels();
        Ring.initGems();
        Statistics.itemsCrafted = 0;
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
        Dungeon.quickslot.reset();
        ScrollOfIdentify identify = new ScrollOfIdentify();
        identify.quantity(2);
        hero.belongings.backpack.items.add(identify);
        Dungeon.energy = 6;

        check(BlastAutoAlchemy.hasUnknownTypes(), "Unknown types need not be in the backpack");
        check(!BlastAutoAlchemy.divineIfPossible(hero, false)
                        && identify.quantity() == 2 && Dungeon.energy == 6,
                "No alchemy source leaves the scroll and energy intact");

        level.map[hero.pos] = Terrain.ALCHEMY;
        level.visited[hero.pos] = true;
        Dungeon.energy = 5;
        check(!BlastAutoAlchemy.divineIfPossible(hero, false)
                        && !BlastAutoAlchemy.brewIfPossible(hero, true, false)
                        && BlastAutoAlchemy.reserveForDivination(hero, identify)
                        && identify.quantity() == 2 && Dungeon.energy == 5,
                "Insufficient energy must not compress the reserved scroll");

        Dungeon.energy = 6;
        check(BlastAutoAlchemy.divineIfPossible(hero, false)
                        && identify.quantity() == 1 && Dungeon.energy == 0
                        && hero.belongings.getItem(ScrollOfDivination.class) != null
                        && Statistics.itemsCrafted == 1,
                "Craft exactly one native divination before ordinary scroll compression");

        for (Class<? extends Potion> type : new HashSet<>(Potion.getUnknown()))
            Reflection.newInstance(type).setKnown();
        for (Class<? extends Scroll> type : new HashSet<>(Scroll.getUnknown()))
            Reflection.newInstance(type).setKnown();
        check(BlastAutoAlchemy.hasUnknownTypes(), "Unknown ring types alone still justify divination");
        for (Class<? extends Ring> type : new HashSet<>(Ring.getUnknown()))
            Reflection.newInstance(type).setKnown();
        check(!BlastAutoAlchemy.hasUnknownTypes()
                        && !BlastAutoAlchemy.reserveForDivination(hero, identify)
                        && !BlastAutoAlchemy.divineIfPossible(hero, false)
                        && identify.quantity() == 1,
                "All types known: do not craft or read another divination");
    }

    public static void main(String[] args) {
        knownPotDiscovery();
        toolkitEnergyPolicy();
        levitationReserve();
        surplusPotionFuel();
        pharmacophobiaPotionPolicy();
        Pasty pasty = new Pasty();
        Food ration = new Food();
        MysteryMeat meat = new MysteryMeat();
        pasty.quantity(2);
        ration.quantity(2);
        meat.quantity(2);

        ingredients(pasty, ration, meat);
        ingredients(pasty, ration, new StewedMeat());
        ingredients(pasty, ration, new ChargrilledMeat());
        ingredients(pasty, ration, new FrozenCarpaccio());

        check(BlastAutoAlchemy.pieIngredients(Collections.emptyList()) == null,
                "no materials");
        check(BlastAutoAlchemy.pieIngredients(Arrays.asList(ration, meat)) == null,
                "pasty missing");
        check(BlastAutoAlchemy.pieIngredients(Arrays.asList(pasty, meat)) == null,
                "ration missing");
        check(BlastAutoAlchemy.pieIngredients(Arrays.asList(pasty, ration)) == null,
                "meat missing");
        check(BlastAutoAlchemy.pieIngredients(Arrays.asList(
                pasty, new SmallRation(), meat)) == null,
                "small ration is not a native pie ingredient");
        Food emptyRation = new Food();
        emptyRation.quantity(0);
        check(BlastAutoAlchemy.pieIngredients(Arrays.asList(
                pasty, emptyRation, meat)) == null,
                "zero-quantity food ignored");

        ArrayList<Item> inputs = BlastAutoAlchemy.pieIngredients(
                Arrays.asList(pasty, ration, meat));
        check(new MeatPie.Recipe().brew(inputs) instanceof MeatPie,
                "use native recipe output");
        check(pasty.quantity() == 1 && ration.quantity() == 1 && meat.quantity() == 1,
                "native recipe consumes exactly one of each");

        maxedToolkitOnDemand();
        brewAquaFromUnknownLevitation();
        divinationPriority();
        System.out.println("BlastAutoAlchemyTest passed");
    }
}
