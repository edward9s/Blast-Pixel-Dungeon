package com.spd.blast;

import com.badlogic.gdx.Files;
import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Swiftness;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.PotionBandolier;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.ScrollHolder;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.VelvetPouch;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfLullaby;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfIntuition;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfDeepSleep;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.SparseArray;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;

public final class BlastAutoBackpackSpaceTest {
    private static final class Floor extends SewerLevel {
        final Hero hero = new Hero();

        Floor(boolean potKnown) {
            Actor.clear();
            BlastAutoPickup.reset();
            BlastAutoEquipment.reset();
            Dungeon.level = this;
            Dungeon.hero = hero;
            Dungeon.depth = 10;
            Dungeon.branch = 0;
            Dungeon.energy = Dungeon.gold = 0;
            Dungeon.droppedItems = new SparseArray<>();
            Statistics.itemsCrafted = Statistics.goldCollected = 0;
            Dungeon.quickslot.reset();
            setSize(7, 7);
            rooms = new ArrayList<>();
            mobs = new HashSet<>();
            blobs = new HashMap<>();
            heaps = new SparseArray<>();
            traps = new SparseArray<>();
            hero.pos = 24;
            hero.sprite = new CharSprite();
            hero.fieldOfView = heroFOV;
            map[hero.pos] = potKnown ? Terrain.ALCHEMY : Terrain.EMPTY;
            visited[hero.pos] = true;
        }

        void fill(Item... items) {
            Bag backpack = hero.belongings.backpack;
            Collections.addAll(backpack.items, items);
            while (backpack.items.size() < backpack.capacity()) backpack.items.add(new Item());
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void collectMaskWhileFull() {
        Floor floor = new Floor(false);
        Hero hero = floor.hero;
        floor.fill();
        TengusMask mask = new TengusMask();
        Heap heap = new Heap();
        heap.pos = hero.pos;
        heap.seen = true;
        heap.items.add(mask);
        floor.heaps.put(heap.pos, heap);
        boolean[] safe = new boolean[floor.length()];
        int[] distances = new int[floor.length()];
        Arrays.fill(distances, Integer.MAX_VALUE);
        safe[hero.pos] = true;
        distances[hero.pos] = 0;

        BlastSettings.setAutoClear(false);
        check(!BlastAutoPickup.chooseAction(hero, safe, distances, item -> false),
                "Manual and ordinary auto-play capacity limits still apply");
        BlastSettings.setAutoClear(true);
        check(!hero.belongings.backpack.canHold(mask)
                        && BlastAutoPickup.chooseAction(hero, safe, distances, item -> false)
                        && hero.curAction instanceof HeroAction.PickUp,
                "Auto-clear targets a known mask even when the backpack is full");
        check(BlastAutoPickup.pickUp(hero, mask, heap.pos)
                        && hero.belongings.contains(mask)
                        && hero.belongings.backpack.items.size() == hero.belongings.backpack.capacity() + 1,
                "The native collection path keeps the real progression item");
        BlastAutoPickup.onPickupSuccess(hero, mask, heap.pos);
        check(!hero.belongings.backpack.canHold(new TengusMask()),
                "The exception applies only to the selected pickup");
    }

    private static void compressScrollWithoutRefillingSlot() {
        BlastSettings.setAutoClear(false);
        Floor floor = new Floor(true);
        Hero hero = floor.hero;
        VelvetPouch pouch = new VelvetPouch();
        ScrollOfLullaby scroll = new ScrollOfLullaby();
        scroll.quantity(2);
        ScrollOfUpgrade upgrade = new ScrollOfUpgrade();
        ScrollOfRemoveCurse cleanse = new ScrollOfRemoveCurse();
        floor.fill(pouch, scroll, upgrade, cleanse);
        Dungeon.energy = 6;
        check(BlastAutoAlchemy.brewIfPossible(hero, true, false)
                        && !hero.belongings.contains(scroll)
                        && hero.belongings.getItem(StoneOfDeepSleep.class).quantity() == 4
                        && hero.belongings.contains(upgrade) && hero.belongings.contains(cleanse)
                        && hero.belongings.backpack.items.size() == hero.belongings.backpack.capacity() - 1,
                "Ordinary auto-play compresses a stack without a scroll holder");
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, false) && Dungeon.energy == 6,
                "Reverse alchemy remains disabled without a scroll holder");

        floor = new Floor(true);
        scroll = new ScrollOfLullaby();
        floor.fill(scroll);
        check(BlastAutoAlchemy.brewIfPossible(floor.hero, true, false)
                        && !floor.hero.belongings.contains(scroll)
                        && floor.hero.belongings.getItem(StoneOfDeepSleep.class).quantity() == 2,
                "Before the scroll holder, convert even when stones replace the same slot");

        floor = new Floor(true);
        hero = floor.hero;
        ScrollHolder holder = new ScrollHolder();
        for (int i = 0; i < holder.capacity(); i++) holder.items.add(new Item());
        scroll = new ScrollOfLullaby();
        floor.fill(holder, new VelvetPouch(), scroll);
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, false)
                        && hero.belongings.contains(scroll),
                "Owning a scroll holder prevents compression even when it is full");

        floor = new Floor(true);
        hero = floor.hero;
        holder = new ScrollHolder();
        pouch = new VelvetPouch();
        StoneOfIntuition stones = new StoneOfIntuition();
        stones.quantity(2);
        pouch.items.add(stones);
        floor.fill(holder, pouch, new PotionBandolier());
        Dungeon.energy = 6;
        check(BlastAutoAlchemy.brewIfPossible(hero, true, false)
                        && hero.belongings.getItem(ScrollOfIdentify.class) != null
                        && holder.contains(hero.belongings.getItem(ScrollOfIdentify.class)),
                "Owning a scroll holder enables reverse alchemy in ordinary auto-play");
    }

    private static void useOnlyMainPackPotions() {
        Floor floor = new Floor(true);
        Hero hero = floor.hero;
        PotionBandolier bandolier = new PotionBandolier();
        PotionOfHealing stowed = new PotionOfHealing();
        bandolier.items.add(stowed);
        PotionOfHealing loose = new PotionOfHealing();
        loose.quantity(2);
        PotionOfStrength strength = new PotionOfStrength();
        floor.fill(bandolier, strength, loose);
        for (boolean autoClear : new boolean[]{false, true}) {
            BlastSettings.setAutoClear(autoClear);
            check(!BlastAutoAlchemy.brewIfPossible(hero, true, autoClear)
                            && Dungeon.energy == 0 && hero.belongings.contains(strength)
                            && bandolier.contains(stowed) && hero.belongings.contains(loose),
                    "Owning the potion bandolier prevents space-driven potion energizing");
        }

        floor = new Floor(true);
        hero = floor.hero;
        loose = new PotionOfHealing();
        loose.quantity(2);
        strength = new PotionOfStrength();
        floor.fill(new ScrollHolder(), strength, loose);
        BlastSettings.setAutoClear(false);
        check(BlastAutoAlchemy.brewIfPossible(hero, true, false)
                        && Dungeon.energy == 12 && hero.belongings.contains(strength)
                        && !hero.belongings.contains(loose),
                "Ordinary auto-play can energize loose potions without a potion bandolier");

        BlastSettings.setAutoClear(true);
        for (boolean inShop : new boolean[]{false, true}) {
            floor = new Floor(false);
            hero = floor.hero;
            loose = new PotionOfHealing();
            strength = new PotionOfStrength();
            Alchemize spell = new Alchemize();
            floor.fill(loose, strength, spell);
            Shopkeeper merchant = inShop ? new Shopkeeper() : null;
            check(BlastAutoEquipment.sellSpares(hero, merchant)
                            && !hero.belongings.contains(loose) && hero.belongings.contains(strength),
                    "Existing sales can free a slot without an alchemy station");
        }
    }

    private static void inventoryPriority() {
        Floor floor = new Floor(true);
        Hero hero = floor.hero;
        VelvetPouch pouch = new VelvetPouch();
        PotionOfHealing potion = new PotionOfHealing();
        ScrollOfLullaby scroll = new ScrollOfLullaby();
        ScrollOfUpgrade upgrade = new ScrollOfUpgrade();
        Food food = new Food();
        floor.fill(pouch, potion, scroll, upgrade, food);
        BlastSettings.setAutoClear(false);
        check(BlastAutoChasmDisposal.upgradeForSpace(hero) == null
                        && BlastAutoChasmDisposal.foodForSpace(hero) == null,
                "Ordinary auto-play protects upgrade scrolls and food");
        BlastSettings.setAutoClear(true);
        check(BlastAutoChasmDisposal.upgradeForSpace(hero) == upgrade
                        && BlastAutoChasmDisposal.foodForSpace(hero) == food,
                "Auto-clear may defer upgrade scrolls and food");
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && !hero.belongings.contains(potion)
                        && hero.belongings.contains(scroll),
                "Energize a loose potion before compressing ordinary scrolls");
        check(hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity(),
                "Potion conversion freed space");
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && !hero.belongings.contains(scroll)
                        && hero.belongings.getItem(StoneOfDeepSleep.class).quantity() == 2,
                "Scroll conversion continues after potion energizing frees space");

        floor = new Floor(false);
        hero = floor.hero;
        Dagger worn = new Dagger();
        worn.level(3);
        hero.belongings.weapon = worn;
        hero.belongings.armor = new LeatherArmor();
        Dagger spare = new Dagger();
        PlateArmor heavy = new PlateArmor();
        floor.fill(new PotionBandolier(), new ScrollHolder(), spare, heavy);
        for (boolean autoClear : new boolean[]{false, true}) {
            BlastSettings.setAutoClear(autoClear);
            check(BlastAutoEquipment.spareForChasm(hero) == spare,
                    "Spare gear remains eligible with both bags in either mode");
        }
        Dungeon.quickslot.setSlot(0, spare);
        check(BlastAutoEquipment.spareForChasm(hero) == heavy,
                "Skip quickslotted gear but defer strength-blocked armor");

        floor = new Floor(false);
        Food reserve = new Food();
        ScrollOfUpgrade protectedUpgrade = new ScrollOfUpgrade();
        floor.fill(new PotionBandolier(), new ScrollHolder(), reserve, protectedUpgrade);
        check(BlastAutoChasmDisposal.upgradeForSpace(floor.hero) == null
                        && BlastAutoChasmDisposal.foodForSpace(floor.hero) == reserve,
                "Both bags protect upgrade scrolls but do not prevent food deferral");
    }

    private static void transferWithoutChasm() {
        Floor floor = new Floor(false);
        Hero hero = floor.hero;
        Dagger worn = new Dagger();
        worn.level(3);
        hero.belongings.weapon = worn;
        Dagger spare = new Dagger();
        ScrollOfUpgrade upgrade = new ScrollOfUpgrade();
        upgrade.quantity(3);
        Food food = new Food();
        food.quantity(2);
        floor.fill(spare, upgrade, food);
        Arrays.fill(floor.map, Terrain.EMPTY);
        boolean[] safe = new boolean[floor.length()];
        int[] distances = new int[floor.length()];
        Arrays.fill(distances, Integer.MAX_VALUE);
        safe[hero.pos] = true;
        distances[hero.pos] = 0;
        BlastAutoChasmDisposal disposal = new BlastAutoChasmDisposal();

        BlastSettings.setAutoClear(false);
        check(disposal.chooseAction(hero, safe, distances, disposal.selectGear(hero)) == BlastAutoChasmDisposal.Action.NONE
                        && disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.NONE
                        && hero.belongings.contains(spare) && hero.belongings.contains(upgrade)
                        && hero.belongings.contains(food) && Dungeon.droppedItems.get(11) == null,
                "Ordinary auto-play does not transfer items without a chasm");
        BlastSettings.setAutoClear(true);
        check(disposal.chooseAction(hero, safe, distances, disposal.selectGear(hero)) == BlastAutoChasmDisposal.Action.THROW
                        && !hero.belongings.contains(spare)
                        && Dungeon.droppedItems.get(11).get(0) == spare,
                "Auto-clear queues the original spare on the next floor");
        floor.fill();
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && !hero.belongings.contains(upgrade)
                        && Dungeon.droppedItems.get(11).get(1) == upgrade && upgrade.quantity() == 3,
                "The full upgrade scroll stack is queued intact");
        Bag backpack = hero.belongings.backpack;
        backpack.items.remove(backpack.items.size() - 1);
        backpack.items.remove(backpack.items.size() - 1);
        floor.fill(new PotionBandolier(), new ScrollHolder());
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && !hero.belongings.contains(food)
                        && Dungeon.droppedItems.get(11).get(2) == food && food.quantity() == 2
                        && floor.heaps.get(hero.pos) == null,
                "Food reaches the next floor even after both bags are obtained");
    }

    private static void forwardFloorOverflow() {
        Floor floor = new Floor(false);
        Hero hero = floor.hero;
        Dungeon.depth = 5;
        Arrays.fill(floor.map, Terrain.EMPTY);
        floor.fill();
        Heap heap = new Heap();
        heap.pos = hero.pos;
        heap.seen = true;
        PlateArmor armor = new PlateArmor();
        armor.level(2);
        Food food = new Food();
        food.quantity(3);
        ScrollOfRemoveCurse cleanse = new ScrollOfRemoveCurse();
        heap.items.add(food);
        heap.items.add(armor);
        heap.items.add(cleanse);
        floor.heaps.put(heap.pos, heap);
        boolean[] safe = new boolean[floor.length()];
        int[] distances = new int[floor.length()];
        Arrays.fill(distances, Integer.MAX_VALUE);
        safe[hero.pos] = true;
        distances[hero.pos] = 0;
        BlastAutoChasmDisposal disposal = new BlastAutoChasmDisposal();

        BlastSettings.setAutoClear(false);
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.NONE,
                "Ordinary auto-play cannot forward ground loot directly");
        BlastSettings.setAutoClear(true);
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && Dungeon.droppedItems.get(6).get(0) == armor
                        && armor.trueLevel() == 2 && !heap.items.contains(armor)
                        && !hero.belongings.contains(armor),
                "A full backpack does not strand gear on the chasm-free fifth floor");
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && Dungeon.droppedItems.get(6).get(1) == food && food.quantity() == 3,
                "A blocked food stack is forwarded without pickup");
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.NONE
                        && heap.items.contains(cleanse),
                "The fallback does not transfer Remove Curse scrolls");
    }

    private static void protectedEquipmentBeforeFood() {
        Floor floor = new Floor(false);
        Hero hero = floor.hero;
        hero.belongings.armor = new LeatherArmor();
        PlateArmor spare = new PlateArmor();
        spare.inscribe(new Swiftness());
        spare.level(2);
        Food food = new Food();
        floor.fill(food, spare);
        Arrays.fill(floor.map, Terrain.EMPTY);
        boolean[] safe = new boolean[floor.length()];
        int[] distances = new int[floor.length()];
        Arrays.fill(distances, Integer.MAX_VALUE);
        safe[hero.pos] = true;
        distances[hero.pos] = 0;
        BlastAutoChasmDisposal disposal = new BlastAutoChasmDisposal();

        BlastSettings.setAutoClear(false);
        check(BlastAutoEquipment.spareForChasm(hero) == null,
                "Ordinary auto-play keeps protected gear");
        BlastSettings.setAutoClear(true);
        check(BlastAutoEquipment.spareForChasm(hero) == spare,
                "Protected spare equipment is transferable rather than sacrificing food");
        check(disposal.chooseAction(hero, safe, distances, disposal.selectGear(hero)) == BlastAutoChasmDisposal.Action.THROW
                        && Dungeon.droppedItems.get(11).get(0) == spare
                        && spare.trueLevel() == 2 && spare.glyph instanceof Swiftness
                        && hero.belongings.contains(food),
                "The next-floor transfer preserves the spare's level and glyph and retains food");
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.NONE,
                "Do not defer food after equipment frees a slot");
    }

    private static void distantEquipmentBeforeAllFood() {
        Floor floor = new Floor(false);
        Hero hero = floor.hero;
        Dungeon.depth = 5;
        Arrays.fill(floor.map, Terrain.EMPTY);
        Food carriedFood = new Food();
        ScrollOfUpgrade upgrade = new ScrollOfUpgrade();
        floor.fill(carriedFood, upgrade);

        Heap nearby = new Heap();
        nearby.pos = hero.pos;
        nearby.seen = true;
        Food nearbyFood = new Food();
        nearby.items.add(nearbyFood);
        floor.heaps.put(nearby.pos, nearby);

        Heap distant = new Heap();
        distant.pos = hero.pos + 1;
        distant.seen = true;
        PlateArmor armor = new PlateArmor();
        distant.items.add(armor);
        floor.heaps.put(distant.pos, distant);

        boolean[] safe = new boolean[floor.length()];
        int[] distances = new int[floor.length()];
        Arrays.fill(distances, Integer.MAX_VALUE);
        safe[nearby.pos] = safe[distant.pos] = true;
        distances[nearby.pos] = 0;
        distances[distant.pos] = 1;
        BlastAutoChasmDisposal disposal = new BlastAutoChasmDisposal();

        BlastSettings.setAutoClear(true);
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.MOVE
                        && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == distant.pos
                        && hero.belongings.contains(carriedFood) && nearby.items.contains(nearbyFood),
                "Distant blocked equipment outranks nearby food and carried consumables");
        hero.pos = distant.pos;
        distances[nearby.pos] = 1;
        distances[distant.pos] = 0;
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && Dungeon.droppedItems.get(6).get(0) == armor,
                "Forward the distant equipment first");
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && Dungeon.droppedItems.get(6).get(1) == upgrade
                        && hero.belongings.contains(carriedFood) && nearby.items.contains(nearbyFood),
                "Defer the carried upgrade before any food");
        floor.fill();
        check(disposal.chooseOverflow(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && Dungeon.droppedItems.get(6).get(2) == carriedFood
                        && nearby.items.contains(nearbyFood),
                "Only now defer food, preferring the carried stack that frees space");
    }

    public static void main(String[] args) {
        new Game(GameScene.class, null);
        FileUtils.setDefaultFileProperties(Files.FileType.Local, "");
        Badges.reset();
        Scroll.initLabels();
        Dungeon.customSeedText = "backpack test";
        try {
            collectMaskWhileFull();
            compressScrollWithoutRefillingSlot();
            useOnlyMainPackPotions();
            inventoryPriority();
            transferWithoutChasm();
            forwardFloorOverflow();
            protectedEquipmentBeforeFood();
            distantEquipmentBeforeAllFood();
        } finally {
            BlastSettings.setAutoClear(false);
            Dungeon.customSeedText = "";
        }
        System.out.println("BlastAutoBackpackSpaceTest passed");
    }
}
