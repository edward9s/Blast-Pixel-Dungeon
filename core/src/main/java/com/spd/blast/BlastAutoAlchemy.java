package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Blindness;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.EnergyCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Recipe;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.PotionBandolier;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.ScrollHolder;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.VelvetPouch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.UnstableSpellbook;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MeatPie;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Pasty;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfAquaticRejuvenation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfHoneyedHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.ExoticPotion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.PotionOfShielding;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.PotionOfStormClouds;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfTransmutation;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ExoticScroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfDivination;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.Runestone;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfAugmentation;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfDetectMagic;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfEnchantment;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant.Seed;
import com.shatteredpixel.shatteredpixeldungeon.plants.Rotberry;
import com.shatteredpixel.shatteredpixeldungeon.plants.Starflower;
import com.shatteredpixel.shatteredpixeldungeon.plants.Stormvine;
import com.watabou.utils.Reflection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;

/** Idle alchemy using a known pot or a ready equipped toolkit. */
final class BlastAutoAlchemy {

    private static final int LEVITATION_RESERVE = 2;
    static final int REMOVE_CURSE_STOCK = 9;
    private static final int LOW_STOCK = 2;
    private static final int POT_ALCHEMIZE_STOCK = 32;
    private static final int POT_AQUA_STOCK = 16;
    private static final Recipe DIVINATION = new ExoticScroll.ScrollToExotic();
    private static final Recipe PIE = new MeatPie.Recipe();
    private static final Recipe SELL = new Alchemize.Recipe();
    private static final Recipe AQUA = new AquaBrew.Recipe();
    private static final Recipe CLOUDS = new ExoticPotion.PotionToExotic();
    private static final Recipe POTION = new Potion.SeedToPotion();
    private static final Scroll.StoneToScroll SCROLL = new Scroll.StoneToScroll();
    private static final Scroll.ScrollToStone STONE = new Scroll.ScrollToStone();

    private enum Restock {
        ALCHEMIZE("Alchemize"), AQUA("AquaBrew");

        private final String item;
        private Level level;
        private String lastReason;

        Restock(String item) {
            this.item = item;
        }

        boolean blocked(String reason) {
            if (BlastSettings.debugLog()
                    && (level != Dungeon.level || !reason.equals(lastReason))) {
                level = Dungeon.level;
                lastReason = reason;
                BlastLog.debug("auto-alchemy item=" + item + " blocked=" + reason);
            }
            return false;
        }

        void crafted(Item result) {
            lastReason = null;
            BlastLog.debug("auto-alchemy action=brew item=" + result.getClass().getSimpleName()
                    + " quantity=" + result.quantity());
        }
    }

    private BlastAutoAlchemy() {}

    /** Current sight, previously explored tiles, and mapped tiles all reveal a pot. */
    static boolean knownPot(Level level) {
        return knownPot(level.map, level.heroFOV, level.visited, level.mapped);
    }

    /** Isolated from Level so that discovery rules can be regression tested. */
    static boolean knownPot(int[] terrain, boolean[] visible,
                            boolean[] visited, boolean[] mapped) {
        for (int cell = 0; cell < terrain.length; cell++) {
            if (terrain[cell] == Terrain.ALCHEMY
                    && (visible[cell] || visited[cell] || mapped[cell])) return true;
        }
        return false;
    }

    /** Select exactly one native pie ingredient of each kind from the inventory. */
    static ArrayList<Item> pieIngredients(Iterable<? extends Food> foods) {
        Food pasty = null;
        Food ration = null;
        Food meat = null;
        for (Food food : foods) {
            if (food.quantity() <= 0) continue;
            if (pasty == null && food instanceof Pasty) pasty = food;
            else if (ration == null && food.getClass() == Food.class) ration = food;
            else if (meat == null && BlastAutoFood.pieMeat(food)) meat = food;
        }
        if (pasty == null || ration == null || meat == null) return null;

        ArrayList<Item> ingredients = new ArrayList<>(3);
        ingredients.add(pasty);
        ingredients.add(ration);
        ingredients.add(meat);
        return ingredients;
    }

    private static AlchemistsToolkit availableToolkit(Hero hero, boolean allowSwap) {
        AlchemistsToolkit equipped = BlastAutoClearGear.equippedToolkit(hero);
        if (equipped != null && equipped.canBrewNow(hero)) return equipped;
        if (!allowSwap || hero.belongings.lostInventory() || hero.buff(MagicImmune.class) != null
                || Dungeon.level instanceof VaultLevel) return null;
        AlchemistsToolkit toolkit = equipped != null
                ? equipped : hero.belongings.getItem(AlchemistsToolkit.class);
        if (toolkit == null || toolkit.cursed || !toolkit.blastIsMaxLevel()) return null;
        return equipped != null || BlastAutoClearGear.canEquipToolkit(hero) ? toolkit : null;
    }

    /** Prefer the known pot when global energy suffices; otherwise use portable alchemy. */
    static boolean shouldUseToolkit(boolean potKnown, int globalEnergy,
                                    int toolkitEnergy, int cost) {
        return (!potKnown || globalEnergy < cost)
                && globalEnergy + toolkitEnergy >= cost;
    }

    /** Divination reveals item types, including types absent from the backpack. */
    static boolean hasUnknownTypes() {
        return !Potion.allKnown() || !Scroll.allKnown() || !Ring.allKnown();
    }

    static boolean reserveForDivination(Hero hero, Scroll scroll) {
        if (!(scroll instanceof ScrollOfIdentify || scroll instanceof ScrollOfDivination)
                || !hasUnknownTypes()) return false;
        return scroll instanceof ScrollOfDivination || knownPot(Dungeon.level)
                || availableToolkit(hero, BlastSettings.autoClear()) != null;
    }

    static boolean divineIfPossible(Hero hero, boolean allowToolkitSwap) {
        if (hero.belongings.lostInventory()) return false;
        ScrollOfDivination divination = hero.belongings.getItem(ScrollOfDivination.class);
        ScrollOfIdentify identify = hero.belongings.getItem(ScrollOfIdentify.class);
        if (divination == null && identify == null) return false;
        if (!hasUnknownTypes() || hero.buff(Blindness.class) != null
                || hero.buff(MagicImmune.class) != null) return false;
        UnstableSpellbook.bookRecharge book = hero.buff(UnstableSpellbook.bookRecharge.class);
        if (book != null && book.isCursed()) return false;

        if (divination != null && divination.quantity() > 0) {
            return BlastAutoEquipment.useAutomatically(() -> divination.blastRead(hero));
        }
        if (identify == null || identify.quantity() <= 0) return false;

        boolean potKnown = knownPot(Dungeon.level);
        AlchemistsToolkit toolkit = availableToolkit(hero, allowToolkitSwap);
        if (!potKnown && toolkit == null) return false;
        if (waitingForSpace(hero, new ScrollOfDivination())) return false;
        return brew(hero, potKnown, toolkit, hero.belongings.getAllItems(Seed.class),
                DIVINATION, ingredients(identify), 0);
    }

    /** Perform at most one alchemy action per actor turn. */
    static boolean brewIfPossible(Hero hero, boolean safeHere, boolean allowToolkitSwap) {
        if (!safeHere || BlastAutoPlay.hasVisibleEnemy(hero)) return false;

        boolean potKnown = knownPot(Dungeon.level);
        AlchemistsToolkit toolkit = availableToolkit(hero, allowToolkitSwap);
        boolean toolkitReady = toolkit != null && toolkit.canBrewNow(hero);
        if (!potKnown && toolkit == null) {
            if (BlastSettings.debugLog()) {
                if (needsRestock(hero.belongings.getItem(Alchemize.class), LOW_STOCK))
                    Restock.ALCHEMIZE.blocked("no-pot-or-ready-toolkit");
                if (needsRestock(hero.belongings.getItem(AquaBrew.class), LOW_STOCK))
                    Restock.AQUA.blocked("no-pot-or-ready-toolkit");
            }
            return false;
        }

        if ((potKnown || toolkitReady) && Dungeon.isChallenged(Challenges.NO_HEALING)
                && energizeBlockedHealing(hero)) return true;

        if (allowToolkitSwap && BlastAutoTrinkets.brew(hero, potKnown, toolkit)) return true;
        if (manageConsumables(hero, potKnown, toolkit)) return true;

        if ((potKnown || toolkitReady) && (energize(hero, hero.belongings.getItem(BlastPhasePotion.class))
                || energize(hero, hero.belongings.getItem(BlastBombproofScroll.class)))) return true;

        ArrayList<Seed> seeds = hero.belongings.getAllItems(Seed.class);
        ArrayList<Runestone> stones = hero.belongings.getAllItems(Runestone.class);
        VelvetPouch pouch = hero.belongings.getItem(VelvetPouch.class);
        if (pouch != null && !hasSlot(pouch)) {
            stones.sort(Comparator.comparingInt(Item::quantity));
            if (brewScroll(hero, potKnown, toolkit, seeds, stones, pouch)
                    || brewPotion(hero, potKnown, toolkit, seeds, pouch)
                    || brewAlchemize(hero, potKnown, toolkit, seeds, stones, LOW_STOCK, pouch)) return true;
        }

        if (brew(hero, potKnown, toolkit, seeds, PIE,
                pieIngredients(hero.belongings.getAllItems(Food.class)), 0)) return true;

        // Refill either nearly empty stock before using a pot for larger reserves.
        if (brewAlchemize(hero, potKnown, toolkit, seeds, stones, LOW_STOCK, null)
                || brewAqua(hero, potKnown, toolkit, seeds, LOW_STOCK)) return true;
        if (potKnown && !toolkitReady && (brewAlchemize(hero, potKnown, null, seeds, stones, POT_ALCHEMIZE_STOCK, null)
                || brewAqua(hero, potKnown, null, seeds, POT_AQUA_STOCK))) return true;

        if (brewScroll(hero, potKnown, toolkit, seeds, stones, null)) return true;

        return brewPotion(hero, potKnown, toolkit, seeds, null);
    }

    private static boolean brewPotion(Hero hero, boolean potKnown, AlchemistsToolkit toolkit,
                                      ArrayList<Seed> seeds, VelvetPouch pouch) {
        PotionBandolier bandolier = hero.belongings.getItem(PotionBandolier.class);
        if (bandolier == null && pouch == null) return false;

        HashMap<Class<?>, Integer> stock = new HashMap<>();
        for (Potion potion : hero.belongings.getAllItems(Potion.class)) {
            stock.merge(potion.getClass(), potion.quantity(), Integer::sum);
        }
        int highest = 0;
        for (Class<? extends Potion> type : Potion.SeedToPotion.types.values()) {
            if (type != PotionOfStrength.class) highest = Math.max(highest, stock.getOrDefault(type, 0));
        }

        ArrayList<Seed> candidates = seeds;
        if (pouch != null) {
            candidates = new ArrayList<>(seeds);
            candidates.sort(Comparator.comparingInt(Item::quantity));
        }

        ArrayList<Item> mixed = new ArrayList<>(3);
        for (Seed seed : candidates) {
            if (pouch != null && !pouch.items.contains(seed)) continue;
            Class<? extends Potion> type = Potion.SeedToPotion.types.get(seed.getClass());
            if (type == null || seed instanceof Rotberry.Seed
                    || (Dungeon.isChallenged(Challenges.NO_HEALING) && type == PotionOfHealing.class)
                    || !belowHighestStock(stock.getOrDefault(type, 0), highest)) continue;

            if (seed.quantity() >= 3 && canStoreRestock(hero, Reflection.newInstance(type))
                    && brew(hero, potKnown, toolkit, seeds, POTION, ingredients(seed, seed, seed), 0)) {
                return true;
            }
            if (fuelSeed(seed)) {
                for (int i = 0; i < seed.quantity() && mixed.size() < 3; i++) mixed.add(seed);
            }
        }
        return mixed.size() == 3
                && (hasSlot(bandolier) || mainSpaceForRestock(hero))
                && brew(hero, potKnown, toolkit, seeds, POTION, mixed, 0);
    }

    private static boolean brewScroll(Hero hero, boolean potKnown, AlchemistsToolkit toolkit,
                                      ArrayList<Seed> seeds, ArrayList<Runestone> stones, VelvetPouch pouch) {
        if (hero.belongings.getItem(ScrollHolder.class) == null) return false;
        HashMap<Class<?>, Integer> stock = new HashMap<>();
        for (Scroll scroll : hero.belongings.getAllItems(Scroll.class)) {
            stock.merge(scroll.getClass(), scroll.quantity(), Integer::sum);
        }
        int highest = 0;
        for (Class<?> type : Generator.Category.SCROLL.classes) {
            if (type != ScrollOfUpgrade.class && type != ScrollOfTransmutation.class) {
                highest = Math.max(highest, stock.getOrDefault(type, 0));
            }
        }

        for (boolean important : new boolean[]{true, false}) {
            for (Runestone stone : stones) {
                if (stone.quantity() < 2 || importantStone(stone) != important) continue;
                if (pouch != null && !pouch.items.contains(stone)) continue;
                ArrayList<Item> inputs = ingredients(stone, stone);
                Scroll output = SCROLL.outputFor(inputs);
                if (output != null && restockScroll(output, stock.getOrDefault(output.getClass(), 0), highest)
                        && canStoreRestock(hero, output)
                        && brew(hero, potKnown, toolkit, seeds, SCROLL, inputs, 0)) return true;
            }
        }
        return false;
    }

    private static boolean restockScroll(Scroll scroll, int quantity, int highest) {
        if (scroll instanceof ScrollOfUpgrade || scroll instanceof ScrollOfTransmutation) return true;
        if (scroll instanceof ScrollOfRemoveCurse && quantity < REMOVE_CURSE_STOCK) return true;
        return belowHighestStock(quantity, highest);
    }

    private static boolean belowHighestStock(int quantity, int highest) {
        return highest == 0 || quantity < highest;
    }

    private static boolean brewAlchemize(Hero hero, boolean potKnown, AlchemistsToolkit toolkit,
                                         ArrayList<Seed> seeds, ArrayList<Runestone> stones,
                                         int minimumStock, VelvetPouch pouch) {
        if (pouch == null && !needsRestock(hero.belongings.getItem(Alchemize.class), minimumStock)) return false;
        if (waitingForSpace(hero, new Alchemize())) return Restock.ALCHEMIZE.blocked("output-on-floor");
        Seed seed = null;
        for (Seed candidate : seeds) {
            if (fuelSeed(candidate) && (seed == null || candidate.quantity() > seed.quantity())) {
                seed = candidate;
            }
        }
        if (seed == null) return Restock.ALCHEMIZE.blocked("no-eligible-seed");
        boolean foundStone = false;
        for (Runestone stone : stones) {
            if (stone.quantity() <= 0 || importantStone(stone)) continue;
            if (pouch != null && !pouch.items.contains(stone) && !pouch.items.contains(seed)) continue;
            foundStone = true;
            if (brew(hero, potKnown, toolkit, seeds, SELL, ingredients(seed, stone), 0)) return true;
        }
        return foundStone ? false : Restock.ALCHEMIZE.blocked("no-eligible-runestone");
    }

    static boolean canBrewLevitation(int quantity, boolean autoClear) {
        return quantity > (autoClear ? 0 : LEVITATION_RESERVE);
    }

    private static boolean brewAqua(Hero hero, boolean potKnown, AlchemistsToolkit toolkit,
                                    ArrayList<Seed> seeds, int minimumStock) {
        if (!needsRestock(hero.belongings.getItem(AquaBrew.class), minimumStock)) return false;
        if (waitingForSpace(hero, new AquaBrew())) return Restock.AQUA.blocked("output-on-floor");
        PotionOfStormClouds clouds = hero.belongings.getItem(PotionOfStormClouds.class);
        if (clouds != null) {
            return brew(hero, potKnown, toolkit, seeds, AQUA, ingredients(clouds), 0);
        }
        PotionOfLevitation levitation = hero.belongings.getItem(PotionOfLevitation.class);
        if (levitation == null) return Restock.AQUA.blocked("no-clouds-or-levitation");
        if (!canBrewLevitation(levitation.quantity(), BlastSettings.autoClear()))
            return Restock.AQUA.blocked("levitation-reserve");
        PotionOfStormClouds intermediate = new PotionOfStormClouds();
        return brew(hero, potKnown, toolkit, seeds, CLOUDS, ingredients(levitation),
                AQUA.cost(ingredients(intermediate)));
    }

    private static boolean manageConsumables(Hero hero, boolean potKnown, AlchemistsToolkit toolkit) {
        Bag backpack = hero.belongings.backpack;
        if (hero.belongings.lostInventory()) return false;
        // Each specialized bag controls only its own space-management recipe.
        if (hero.belongings.getItem(PotionBandolier.class) == null) {
            Potion potion = BlastAutoEquipment.potionForSpace(hero);
            if (potion != null && potion.energyVal() > 0) {
                if (!potKnown && prepareToolkit(hero, toolkit)) return true;
                return energize(hero, potion);
            }
        }
        // Keep converting eligible scrolls until the holder is obtained, even with free slots.
        if (hero.belongings.getItem(ScrollHolder.class) != null) return false;
        Scroll scroll = null;
        for (Item item : backpack.items) {
            if (!(item instanceof Scroll) || item instanceof ScrollOfUpgrade
                    || item instanceof ScrollOfRemoveCurse || item.quantity() <= 0 || Dungeon.quickslot.contains(item)
                    || (item instanceof ScrollOfIdentify && hasUnknownTypes())) continue;
            Runestone output = STONE.outputFor((Scroll) item);
            if (output != null && (backpack.items.size() <= backpack.capacity()
                    || fitsWithoutMainSlot(backpack, output))
                    && (scroll == null || item.quantity() < scroll.quantity())) scroll = (Scroll) item;
        }
        if (scroll == null) return false;
        if (!potKnown && prepareToolkit(hero, toolkit)) return true;

        int quantity = scroll.quantity();
        Item result = STONE.brew(ingredients(scroll));
        if (result == null) throw new IllegalStateException("Selected scroll did not produce a runestone");
        result.quantity(result.quantity() * quantity);
        scroll.detachAll(backpack);
        if (!result.collect()) throw new IllegalStateException("Reserved runestone space disappeared");
        BlastLog.debug("auto-alchemy action=compress-scroll item=" + scroll.getClass().getSimpleName()
                + " quantity=" + quantity);
        finishBrew(hero, quantity);
        return true;
    }

    private static boolean mainSpaceForRestock(Hero hero) {
        Bag backpack = hero.belongings.backpack;
        return backpack.capacity() - backpack.items.size() > (BlastSettings.autoClear() ? 1 : 0);
    }

    private static boolean fitsWithoutMainSlot(Bag backpack, Item output) {
        for (Item held : backpack.items) {
            if ((held instanceof Bag && ((Bag) held).canHold(output))
                    || (output.stackable && output.isSimilar(held))) return true;
        }
        return false;
    }

    /** Stock-up recipes must leave the newly freed slot for pickups. */
    private static boolean canStoreRestock(Hero hero, Item output) {
        return (mainSpaceForRestock(hero) || fitsWithoutMainSlot(hero.belongings.backpack, output))
                && canStore(hero, output);
    }

    private static boolean needsRestock(Item stock, int minimum) {
        return stock == null || stock.quantity() < minimum;
    }

    /** Native Pharmacophobia makes these four potions poison the hero instead of healing/shielding. */
    static boolean pharmacophobiaPotion(Potion potion) {
        return potion instanceof PotionOfHealing || potion instanceof PotionOfShielding
                || potion instanceof ElixirOfAquaticRejuvenation
                || potion instanceof ElixirOfHoneyedHealing;
    }

    private static boolean energizeBlockedHealing(Hero hero) {
        for (Potion potion : hero.belongings.getAllItems(Potion.class)) {
            if (pharmacophobiaPotion(potion) && potion.quantity() > 0
                    && !Dungeon.quickslot.contains(potion) && potion.energyVal() > 0)
                return energize(hero, potion);
        }
        return false;
    }

    private static boolean energize(Hero hero, Item item) {
        if (item == null || item.quantity() <= 0) return false;
        int energy = item.energyVal();
        item.detachAll(hero.belongings.backpack);
        Dungeon.energy += energy;
        BlastLog.debug("auto-alchemy action=energize item="
                + item.getClass().getSimpleName() + " energy=" + energy);
        hero.spendAndNext(Actor.TICK);
        return true;
    }

    private static boolean hasSlot(Bag bag) {
        return bag != null && bag.items.size() < bag.capacity();
    }

    private static boolean canStore(Hero hero, Item result) {
        return BlastAutoPickup.canCollect(hero, result, BlastAutoPickupPolicy::isInstantPickup);
    }

    // Leave one batch waiting for pickup when the bags cannot take the result.
    private static boolean waitingForSpace(Hero hero, Item result) {
        if (canStore(hero, result)) return false;
        for (Heap heap : Dungeon.level.heaps.valueList()) {
            if (heap.type != Heap.Type.HEAP) continue;
            for (Item item : heap.items) {
                if (item.getClass() == result.getClass()) return true;
            }
        }
        return false;
    }

    private static boolean importantStone(Runestone stone) {
        return stone instanceof StoneOfEnchantment || stone instanceof StoneOfDetectMagic
                || stone instanceof StoneOfAugmentation;
    }

    private static boolean fuelSeed(Seed seed) {
        return seed.quantity() > 0 && !(seed instanceof Rotberry.Seed
                || seed instanceof Starflower.Seed || seed instanceof Stormvine.Seed);
    }

    private static ArrayList<Item> ingredients(Item... items) {
        ArrayList<Item> result = new ArrayList<>(items.length);
        Collections.addAll(result, items);
        return result;
    }

    /** Plan seed fuel without mutating inventory, even when it covers only part of the cost. */
    private static ArrayList<Seed> energySeeds(int missing, ArrayList<Seed> seeds,
                                                ArrayList<Item> ingredients) {
        ArrayList<Seed> fuel = new ArrayList<>();
        for (Seed seed : seeds) {
            if (missing <= 0) break;
            if (!fuelSeed(seed)) continue;
            int unit = seed.energyVal() / seed.quantity();
            int available = seed.quantity() - Collections.frequency(ingredients, seed);
            while (missing > 0 && available-- > 0) {
                fuel.add(seed);
                missing -= unit;
            }
        }
        return fuel;
    }

    private static int fuelEnergy(Iterable<? extends Item> fuel) {
        int energy = 0;
        for (Item item : fuel) energy += item.energyVal() / item.quantity();
        return energy;
    }

    static boolean potionFuel(Potion potion) {
        return !(potion instanceof PotionOfLevitation) && potion.quantity() > 0 && potion.energyVal() > 0;
    }

    /** Plan the number of bottles needed, protecting the recipe's own inputs. */
    static ArrayList<Fuel> energyPotions(int missing, Iterable<Potion> potions, ArrayList<Item> ingredients) {
        ArrayList<Fuel> fuel = new ArrayList<>();
        ArrayList<Potion> candidates = new ArrayList<>();
        for (Potion potion : potions) {
            if (potionFuel(potion)) candidates.add(potion);
        }
        candidates.sort(Comparator.comparing(
                potion -> potion instanceof PotionOfStormClouds || potion instanceof AquaBrew));
        for (Potion potion : candidates) {
            if (missing <= 0) break;
            int available = potion.quantity() - Collections.frequency(ingredients, potion);
            if (available > 0) {
                Fuel portion = new Fuel(potion, available, missing);
                fuel.add(portion);
                missing -= portion.energy;
            }
        }
        return fuel;
    }

    static final class Fuel {
        final Item item;
        final int quantity;
        final int energy;

        Fuel(Item item, int available, int missing) {
            this.item = item;
            // Native energy can round at the stack level, as with Aqua Brew.
            Item preview = item.duplicate();
            int amount = available;
            int value = preview.quantity(amount).energyVal();
            if (amount > 1 && value > missing) {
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
                throw new IllegalStateException("Alchemy fuel differs from the planned stack");
            }
            Dungeon.energy += energy;
        }
    }

    private static boolean brew(Hero hero, boolean potKnown, AlchemistsToolkit toolkit,
                                ArrayList<Seed> seeds, Recipe recipe, ArrayList<Item> ingredients,
                                int nextCost) {
        Restock restock = recipe == SELL ? Restock.ALCHEMIZE
                : (recipe == AQUA || recipe == CLOUDS ? Restock.AQUA : null);
        if (ingredients == null || !recipe.testIngredients(ingredients)) {
            if (restock != null) restock.blocked("invalid-ingredients");
            return false;
        }

        int cost = recipe.cost(ingredients) + nextCost;
        int portable = toolkit == null ? 0 : toolkit.availableEnergy();
        // Plan all fuel before modifying either ingredients or energy.
        ArrayList<Seed> fuel = energySeeds(cost - Dungeon.energy - portable, seeds, ingredients);
        int plannedEnergy = Dungeon.energy + fuelEnergy(fuel);
        ArrayList<Fuel> fuelPotions = new ArrayList<>();
        if (plannedEnergy + portable < cost && (potKnown || toolkit != null)) {
            fuelPotions = energyPotions(cost - plannedEnergy - portable,
                    hero.belongings.getAllItems(Potion.class), ingredients);
            for (Fuel portion : fuelPotions) plannedEnergy += portion.energy;
        }
        if (plannedEnergy + portable < cost) {
            if (restock != null) restock.blocked("insufficient-energy");
            return false;
        }

        boolean useToolkit = toolkit != null && shouldUseToolkit(potKnown, plannedEnergy, portable, cost);
        if (useToolkit && prepareToolkit(hero, toolkit)) return true;

        Item result = recipe.brew(ingredients);
        if (result == null) throw new IllegalStateException("Validated alchemy recipe produced no item");
        if (recipe == CLOUDS) {
            PotionOfStormClouds clouds = (PotionOfStormClouds) result;
            // Let the native Aqua recipe use the temporary potion without revealing its type.
            clouds.anonymize();
            result = AQUA.brew(ingredients(clouds));
            if (result == null) throw new IllegalStateException("Storm clouds did not produce aqua brew");
        }

        // Recipes decrement live stacks, including shared stacks used for several inputs.
        for (Item ingredient : ingredients) {
            if (ingredient.quantity() == 0 && hero.belongings.contains(ingredient)) {
                ingredient.detachAll(hero.belongings.backpack);
            }
        }
        for (Seed seed : fuel) {
            Item consumed = seed.detach(hero.belongings.backpack);
            Dungeon.energy += consumed.energyVal();
        }
        for (Fuel portion : fuelPotions) {
            portion.energize(hero);
            BlastLog.debug("auto-alchemy action=energize-potion item="
                    + portion.item.getClass().getSimpleName() + " energy=" + portion.energy);
        }
        spendEnergy(cost, useToolkit ? toolkit : null);
        if (!result.collect()) {
            Dungeon.level.drop(result, hero.pos);
            if (restock != null) {
                BlastLog.debug("auto-alchemy action=drop item=" + result.getClass().getSimpleName()
                        + " reason=output-full");
            }
        }
        if (restock != null) restock.crafted(result);
        finishBrew(hero, recipe == CLOUDS ? 2 : 1);
        return true;
    }

    static boolean prepareToolkit(Hero hero, AlchemistsToolkit toolkit) {
        if (toolkit.canBrewNow(hero)) return false;
        if (!toolkit.isEquipped(hero)) return BlastAutoClearGear.equipToolkit(hero, toolkit);
        // The native toolkit buff clears a max-level toolkit's warm-up on its next turn.
        hero.spendAndNext(Actor.TICK);
        return true;
    }

    static void spendEnergy(int cost, AlchemistsToolkit toolkit) {
        if (toolkit != null) cost = toolkit.consumeEnergy(cost);
        Dungeon.energy -= cost;
        Catalog.countUses(EnergyCrystal.class, cost);
    }

    static void finishBrew(Hero hero, int recipes) {
        Statistics.itemsCrafted += recipes;
        Badges.validateItemsCrafted();
        Item.updateQuickslot();
        hero.spendAndNext(Actor.TICK);
    }
}
