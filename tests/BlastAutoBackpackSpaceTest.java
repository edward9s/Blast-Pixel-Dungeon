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
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfIntuition;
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
        Floor floor = new Floor(true);
        Hero hero = floor.hero;
        VelvetPouch pouch = new VelvetPouch();
        ScrollHolder holder = new ScrollHolder();
        for (int i = 0; i < holder.capacity(); i++) holder.items.add(new Item());
        ScrollOfIdentify scroll = new ScrollOfIdentify();
        scroll.quantity(2);
        ScrollOfUpgrade upgrade = new ScrollOfUpgrade();
        ScrollOfRemoveCurse cleanse = new ScrollOfRemoveCurse();
        floor.fill(pouch, holder, scroll, upgrade, cleanse);
        Dungeon.energy = 6;
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && !hero.belongings.contains(scroll)
                        && hero.belongings.getItem(StoneOfIntuition.class).quantity() == 4
                        && pouch.items.size() == 1 && hero.belongings.contains(upgrade)
                        && hero.belongings.contains(cleanse)
                        && hero.belongings.backpack.items.size() == hero.belongings.backpack.capacity() - 1,
                "Move an entire stack to the pouch as stones and protect critical scrolls");
        check(!BlastAutoAlchemy.brewIfPossible(hero, true, true) && Dungeon.energy == 6,
                "Reverse alchemy must not refill the newly cleared main slot");

        floor = new Floor(true);
        scroll = new ScrollOfIdentify();
        floor.fill(scroll);
        check(!BlastAutoAlchemy.brewIfPossible(floor.hero, true, true)
                        && floor.hero.belongings.contains(scroll),
                "Do not convert a scroll when its stones would occupy the same slot");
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
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && Dungeon.energy == 12 && hero.belongings.contains(strength)
                        && bandolier.contains(stowed) && !hero.belongings.contains(loose),
                "Energize only the loose potion stack that frees a main slot");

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
                    "A shop or Alchemize can sell the loose potion when there is no alchemy station");
        }
    }

    private static void earlyInventoryPriority() {
        Floor floor = new Floor(true);
        Hero hero = floor.hero;
        VelvetPouch pouch = new VelvetPouch();
        PotionOfHealing potion = new PotionOfHealing();
        ScrollOfIdentify scroll = new ScrollOfIdentify();
        ScrollOfUpgrade upgrade = new ScrollOfUpgrade();
        Food food = new Food();
        floor.fill(pouch, potion, scroll, upgrade, food);
        check(BlastAutoChasmDisposal.earlyInventory(hero), "Missing specialized bags enables early inventory");
        check(BlastAutoChasmDisposal.earlyUpgrade(hero) == upgrade
                        && BlastAutoChasmDisposal.earlyFood(hero) == food,
                "Upgrade scroll and food are separate chasm candidates");
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && !hero.belongings.contains(potion)
                        && hero.belongings.contains(scroll),
                "Energize a loose potion before compressing ordinary scrolls");
        floor.fill();
        check(BlastAutoAlchemy.brewIfPossible(hero, true, true)
                        && !hero.belongings.contains(scroll)
                        && hero.belongings.getItem(StoneOfIntuition.class).quantity() == 2,
                "Convert a scroll to two runestones without a scroll holder");

        floor = new Floor(false);
        hero = floor.hero;
        Dagger worn = new Dagger();
        worn.level(3);
        hero.belongings.weapon = worn;
        Dagger spare = new Dagger();
        PlateArmor heavy = new PlateArmor();
        floor.fill(spare, heavy);
        check(BlastAutoEquipment.earlySpareForChasm(hero) == spare,
                "Defer unused melee gear before consumables");
        Dungeon.quickslot.setSlot(0, spare);
        check(BlastAutoEquipment.earlySpareForChasm(hero) == heavy,
                "Skip quickslotted gear but defer strength-blocked armor");
        floor = new Floor(false);
        floor.fill(new PotionBandolier(), new ScrollHolder());
        check(!BlastAutoChasmDisposal.earlyInventory(floor.hero),
                "Both specialized bags end early inventory management");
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

        check(disposal.chooseEarlyGear(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && !hero.belongings.contains(spare)
                        && Dungeon.droppedItems.get(11).get(0) == spare,
                "Without a chasm, the original spare is queued for the next floor");
        floor.fill();
        check(disposal.chooseAction(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && !hero.belongings.contains(upgrade)
                        && Dungeon.droppedItems.get(11).get(1) == upgrade && upgrade.quantity() == 3,
                "The full upgrade scroll stack is queued intact");
        floor.fill();
        check(disposal.chooseAction(hero, safe, distances) == BlastAutoChasmDisposal.Action.THROW
                        && !hero.belongings.contains(food)
                        && Dungeon.droppedItems.get(11).get(2) == food && food.quantity() == 2
                        && floor.heaps.get(hero.pos) == null,
                "Food also reaches the next floor without creating a ground heap");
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
            earlyInventoryPriority();
            transferWithoutChasm();
        } finally {
            BlastSettings.setAutoClear(false);
            Dungeon.customSeedText = "";
        }
        System.out.println("BlastAutoBackpackSpaceTest passed");
    }
}
