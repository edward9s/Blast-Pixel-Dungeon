package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.ImpShopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Ankh;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Stylus;
import com.shatteredpixel.shatteredpixeldungeon.items.Torch;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.EtherealChains;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.MagicalHolster;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.PotionBandolier;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.food.SmallRation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfInvisibility;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfAugmentation;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLightning;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart;
import com.shatteredpixel.shatteredpixeldungeon.levels.CityBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.HallsLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.LastShopLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.ImpShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.watabou.noosa.Game;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

public final class BlastAutoShopTest {
    private static final int HERO = 24;
    private static final int SUPPLY = 25;
    private static final int BAG = 22;

    private static final class Shop extends HallsLevel {
        final Hero hero;
        final boolean[] safe;

        Shop() {
            Actor.clear();
            Dungeon.level = this;
            Dungeon.depth = 6;
            Dungeon.branch = 0;
            Dungeon.gold = 1000;
            hero = Dungeon.hero = new Hero();
            hero.pos = HERO;

            setSize(7, 7);
            rooms = new ArrayList<>();
            ShopRoom room = new ShopRoom();
            room.set(0, 0, 6, 6);
            rooms.add(room);
            heaps = new SparseArray<>();
            blobs = new HashMap<>();
            plants = new SparseArray<>();
            mobs = new HashSet<>();
            Shopkeeper shopkeeper = new Shopkeeper();
            shopkeeper.pos = 17;
            mobs.add(shopkeeper);

            safe = new boolean[length()];
            for (int cell = BAG; cell <= SUPPLY; cell++) safe[cell] = true;
        }

        void stock(int cell, Item item) {
            BlastAutoShopTest.stock(this, cell, item);
        }

        void outsideShop() {
            rooms.get(0).set(2, 0, 6, 6);
            hero.pos = BAG;
            for (int cell = BAG; cell <= SUPPLY; cell++) passable[cell] = true;
        }

        int nextStep() {
            return nextStep(false);
        }

        int nextStep(boolean finish) {
            hero.curAction = null;
            PathFinder.buildDistanceMap(hero.pos, safe);
            boolean acted = finish
                    ? BlastAutoShop.finishShopping(hero, safe, PathFinder.distance.clone()) == BlastAutoShop.Result.ACTION
                    : BlastAutoShop.chooseAction(hero, safe, PathFinder.distance.clone());
            if (!acted) return -1;
            check(hero.curAction instanceof HeroAction.Move, "Expected an approach step");
            return hero.curAction.dst;
        }
    }

    private static final class Armband extends MasterThievesArmband {
        void setCharge(int amount) {
            charge = amount;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void stock(Level level, int cell, Item item) {
        Heap heap = new Heap();
        heap.pos = cell;
        heap.type = Heap.Type.FOR_SALE;
        heap.items.add(item);
        level.heaps.put(cell, heap);
    }

    private static void supplies() {
        Shop shop = new Shop();
        Scroll scroll = new Scroll() {
            @Override public void doRead() {}
        };
        for (Item item : new Item[]{new SmallRation(), scroll, new Potion(), new StoneOfAugmentation()}) {
            shop.stock(SUPPLY, item);
            check(shop.nextStep() == SUPPLY, "Eligible supply skipped: " + item.getClass());
        }
        shop.stock(SUPPLY, new Ankh());
        check(shop.nextStep() == -1, "Unrequested merchandise was selected");
        shop.stock(SUPPLY, new Dart());
        check(shop.nextStep() == -1, "Missile selected without a holster");
        shop.hero.belongings.backpack.items.add(new MagicalHolster());
        check(shop.nextStep() == SUPPLY, "Missile skipped with a holster");
        shop.mobs.clear();
        check(shop.nextStep() == -1, "Trade attempted without a shopkeeper");
    }

    private static void buyWands() {
        Shop shop = new Shop();
        WandOfLightning wand = new WandOfLightning();
        shop.stock(SUPPLY, wand);
        check(shop.nextStep() == SUPPLY, "Usable wand skipped without a holster");

        Dungeon.gold = Shopkeeper.sellPrice(wand) - 1;
        check(shop.nextStep() == -1, "Unaffordable wand selected");
        Dungeon.gold = Shopkeeper.sellPrice(wand);
        wand.cursed = true;
        check(shop.nextStep() == -1, "Cursed wand selected");
        wand.cursed = false;

        MagicalHolster holster = new MagicalHolster();
        shop.stock(BAG, holster);
        check(shop.nextStep() == HERO - 1, "Nearby wand took priority over a new bag");
        shop.heaps.remove(BAG);

        while (shop.hero.belongings.backpack.items.size() < shop.hero.belongings.backpack.capacity()) {
            shop.hero.belongings.backpack.items.add(new Item());
        }
        check(shop.nextStep() == -1, "Wand selected with no room");
        shop.hero.belongings.backpack.items.add(holster);
        check(shop.nextStep() == SUPPLY, "Missed a wand that fits in the holster");
    }

    private static void bagsAndCapacity() {
        Shop shop = new Shop();
        PotionBandolier bandolier = new PotionBandolier();
        shop.stock(BAG, bandolier);
        shop.stock(SUPPLY, new Potion());
        check(shop.nextStep() == HERO - 1, "Nearby potion took priority over a new bag");

        while (shop.hero.belongings.backpack.items.size() < shop.hero.belongings.backpack.capacity()) {
            shop.hero.belongings.backpack.items.add(new Item());
        }
        check(shop.nextStep() == HERO - 1, "Full backpack prevented adding a bag");
        shop.hero.belongings.backpack.items.add(bandolier);
        shop.hero.belongings.backpack.items.add(new Item());
        check(shop.nextStep() == SUPPLY, "Missed a potion that fits in the bandolier");
        shop.stock(SUPPLY, new SmallRation());
        check(shop.nextStep() == -1, "Selected a ration with no space in the backpack");
    }

    private static void reserveGoldForHolster() {
        Shop shop = new Shop();
        Dungeon.depth = 11;
        MagicalHolster holster = new MagicalHolster();
        SmallRation ration = new SmallRation();
        shop.stock(BAG, holster);
        shop.stock(SUPPLY, ration);
        int price = Shopkeeper.sellPrice(holster);
        Dungeon.gold = price - 1;
        check(Dungeon.gold >= Shopkeeper.sellPrice(ration), "The cheaper supply must be affordable");
        check(shop.nextStep() == -1, "Keep gold for the unaffordable holster");
        check(Dungeon.gold == price - 1, "Saving for the holster must leave gold intact");

        Dungeon.gold = price;
        check(shop.nextStep() == HERO - 1, "Buy the holster as soon as there is enough gold");
        shop.hero.belongings.backpack.items.add(new MagicalHolster());
        Dungeon.gold = price - 1;
        check(shop.nextStep() == SUPPLY, "An already owned holster must not block supply purchases");
    }

    private static void buyAlchemize() {
        Shop shop = new Shop();
        shop.stock(BAG, new Alchemize().quantity(3));
        shop.stock(SUPPLY, new Potion());
        check(shop.nextStep() == HERO - 1, "Alchemize did not take priority when out of stock");

        Alchemize carried = new Alchemize();
        shop.hero.belongings.backpack.items.add(carried);
        check(shop.nextStep() == HERO - 1, "Alchemize was skipped with one use left");

        shop.stock(SUPPLY, new PotionBandolier());
        check(shop.nextStep() == SUPPLY, "Alchemize took priority over a new bag");

        shop.stock(SUPPLY, new Potion());
        carried.quantity(32);
        check(shop.nextStep() == HERO - 1, "Alchemize was skipped with a full reserve");
    }

    private static void buyArtifacts() {
        Shop shop = new Shop();
        for (Artifact artifact : new Artifact[]{new TimekeepersHourglass(),
                new HornOfPlenty(), new DriedRose(), new MasterThievesArmband()}) {
            shop.heaps.clear();
            shop.stock(SUPPLY, artifact);
            Dungeon.gold = Shopkeeper.sellPrice(artifact);
            check(shop.nextStep() == -1, "Ordinary auto-play policy changed");
            check(shop.nextStep(true) == SUPPLY, "Auto-clear skipped artifact: " + artifact.getClass());
            BlastSettings.setAutoClear(true);
            try {
                check(shop.nextStep() == SUPPLY, "Auto-clear skipped artifact during shop visit");
            } finally {
                BlastSettings.setAutoClear(false);
            }
            artifact.cursed = true;
            check(shop.nextStep(true) == SUPPLY, "Auto-clear skipped a cursed artifact");
            artifact.cursed = false;
            Dungeon.gold--;
            check(finish(shop) == BlastAutoShop.Result.BLOCKED && shop.hero.curAction == null,
                    "Unaffordable artifact must prevent descent");
            Dungeon.gold++;
            shop.hero.belongings.backpack.items.add(artifact);
            check(shop.nextStep(true) == -1, "Duplicate artifact selected");
            shop.hero.belongings.backpack.items.remove(artifact);
        }

        shop.heaps.clear();
        shop.stock(BAG, new TimekeepersHourglass());
        shop.stock(SUPPLY, new Alchemize());
        Dungeon.gold = 10000;
        check(shop.nextStep(true) == HERO - 1, "Artifact must precede ordinary supplies");
        shop.stock(SUPPLY, new StoneOfAugmentation());
        check(shop.nextStep(true) == SUPPLY, "Augmentation must precede artifacts");
        shop.stock(SUPPLY, new MagicalHolster());
        check(shop.nextStep(true) == SUPPLY, "Bags must precede artifacts");
    }

    private static BlastAutoShop.Result finish(Shop shop) {
        shop.hero.curAction = null;
        PathFinder.buildDistanceMap(shop.hero.pos, shop.safe);
        return BlastAutoShop.finishShopping(shop.hero, shop.safe, PathFinder.distance.clone());
    }

    private static void requiredAccessories() {
        Shop shop = new Shop();
        Item[] required = {new AlchemistsToolkit(), new EtherealChains(), new HornOfPlenty(),
                new RingOfWealth(), new RingOfSharpshooting(), new RingOfHaste(), new RingOfEnergy()};
        for (Item item : required) {
            shop.heaps.clear();
            shop.stock(SUPPLY, item);
            int price = Shopkeeper.sellPrice(item);
            Dungeon.gold = price - 1;
            check(finish(shop) == BlastAutoShop.Result.BLOCKED && shop.hero.curAction == null,
                    "Unaffordable priority accessory must prevent descent: " + item.getClass());
            Dungeon.gold = price;
            check(finish(shop) == BlastAutoShop.Result.ACTION && shop.hero.curAction.dst == SUPPLY,
                    "Required accessory must be purchased: " + item.getClass());
            shop.safe[SUPPLY] = false;
            check(finish(shop) == BlastAutoShop.Result.BLOCKED,
                    "Unreachable required accessory must prevent descent");
            shop.safe[SUPPLY] = true;
        }

        shop.heaps.clear();
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        shop.stock(SUPPLY, hourglass);
        Dungeon.gold = Shopkeeper.sellPrice(hourglass) - 1;
        check(finish(shop) == BlastAutoShop.Result.BLOCKED,
                "Even non-priority artifacts must prevent descent when unaffordable");
        shop.stock(SUPPLY, new RingOfForce());
        Dungeon.gold = 10000;
        check(finish(shop) == BlastAutoShop.Result.NONE, "Non-priority ring should not become required");

        // Sand is a repeatable upgrade, not an artifact body.
        shop.hero.belongings.backpack.items.add(hourglass);
        TimekeepersHourglass.sandBag sand = new TimekeepersHourglass.sandBag();
        shop.stock(SUPPLY, sand);
        Dungeon.gold = 0;
        check(finish(shop) == BlastAutoShop.Result.NONE,
                "Unaffordable sand must not prevent descent");
        shop.hero.belongings.backpack.items.remove(hourglass);
        Dungeon.gold = 10000;
        shop.stock(SUPPLY, new RingOfWealth());
        shop.stock(BAG, hourglass);
        check(shop.nextStep(true) == SUPPLY, "Priority ring must precede other artifacts");
        Dungeon.gold = Shopkeeper.sellPrice(hourglass)
                + Shopkeeper.sellPrice(shop.heaps.get(SUPPLY).peek()) - 1;
        shop.safe[SUPPLY] = false;
        check(finish(shop) == BlastAutoShop.Result.BLOCKED,
                "Reserve gold for priority accessories before other artifacts");
        shop.safe[SUPPLY] = true;
        Dungeon.gold = 10000;
        StoneOfAugmentation stone = new StoneOfAugmentation();
        shop.stock(BAG, stone);
        check(shop.nextStep(true) == HERO - 1, "Augmentation must precede priority accessories");
        Dungeon.gold = Shopkeeper.sellPrice(shop.heaps.get(SUPPLY).peek())
                + Shopkeeper.sellPrice(stone) - 1;
        shop.safe[BAG] = false;
        check(finish(shop) == BlastAutoShop.Result.BLOCKED,
                "Reserve gold for higher-priority required stock");
        shop.safe[BAG] = true;
    }

    private static void buySandBeforeSupplies() {
        Shop shop = new Shop();
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        shop.hero.belongings.backpack.items.add(hourglass);
        TimekeepersHourglass.sandBag sand = new TimekeepersHourglass.sandBag();
        shop.stock(BAG, sand);
        Scroll scroll = new Scroll() {
            @Override public void doRead() {}
        };
        for (Item supply : new Item[]{new Potion(), scroll}) {
            shop.stock(SUPPLY, supply);
            Dungeon.gold = Shopkeeper.sellPrice(sand) + Shopkeeper.sellPrice(supply);
            check(shop.nextStep() == HERO - 1, "Sand must precede nearby potions and scrolls");
            check(shop.nextStep(true) == HERO - 1, "Final shopping must also prioritize sand");
            Dungeon.gold = Shopkeeper.sellPrice(supply);
            if (Dungeon.gold < Shopkeeper.sellPrice(sand)) {
                check(shop.nextStep(true) == SUPPLY, "Unaffordable sand must not block supplies");
            }
        }
    }

    private static void sellRedundantRings() {
        Shop shop = new Shop();
        RingOfForce known = new RingOfForce();
        known.identify();
        RingOfForce unknown = new RingOfForce();
        shop.hero.belongings.ring = new RingOfEnergy();
        shop.hero.belongings.misc = new RingOfSharpshooting();
        shop.hero.belongings.backpack.items.add(known);
        shop.hero.belongings.backpack.items.add(unknown);
        BlastSettings.setAutoClear(true);
        try {
            check(BlastAutoClearGear.redundantRing(shop.hero, known)
                            && BlastAutoClearGear.redundantRing(shop.hero, unknown),
                    "Both lower-tier rings are redundant regardless of identification");
            check(BlastAutoEquipment.hasSellableSpares(shop.hero), "Shop sale preview must include spare rings");
            Dungeon.quickslot.setSlot(0, known);
            check(!BlastAutoClearGear.redundantRing(shop.hero, known), "Preserve quickslotted rings");
            shop.hero.belongings.misc = null;
            check(!BlastAutoClearGear.redundantRing(shop.hero, unknown)
                            && !BlastAutoEquipment.hasSellableSpares(shop.hero),
                    "Keep spare rings when a slot is open");
        } finally {
            Dungeon.quickslot.clearSlot(0);
            BlastSettings.setAutoClear(false);
        }
    }

    private static void buyStylusLast() {
        Shop shop = new Shop();
        Stylus stylus = new Stylus();
        shop.stock(SUPPLY, stylus);
        shop.stock(BAG, new Potion());
        check(shop.nextStep() == HERO - 1, "Nearby stylus took priority over a supply");

        shop.heaps.remove(BAG);
        shop.hero.belongings.backpack.items.add(new Stylus());
        check(shop.nextStep() == SUPPLY, "An owned stylus blocked another purchase");

        Dungeon.gold = Shopkeeper.sellPrice(stylus) - 1;
        check(shop.nextStep() == -1, "Selected an unaffordable stylus");
    }

    private static void buyBombs() {
        Shop shop = new Shop();
        shop.hero.belongings.backpack.items.add(new Bomb().quantity(20));
        shop.stock(SUPPLY, new Potion());
        Bomb bomb = new Bomb();
        for (Bomb stock : new Bomb[]{bomb, new Bomb.DoubleBomb()}) {
            shop.stock(BAG, stock);
            check(shop.nextStep() == HERO - 1, "Bomb stock skipped without a holster or with bombs owned");
        }

        shop.stock(SUPPLY, new Alchemize());
        check(shop.nextStep() == SUPPLY, "Bombs took priority over Alchemize");

        bomb.fuse = new Bomb.Fuse();
        shop.stock(BAG, bomb);
        shop.heaps.remove(SUPPLY);
        check(shop.nextStep() == -1, "Selected a lit bomb for purchase");
    }

    private static void armband() {
        Shop shop = new Shop();
        shop.stock(BAG, new MagicalHolster());
        shop.stock(SUPPLY, new SmallRation());
        Armband armband = new Armband();
        shop.hero.belongings.backpack.items.add(armband);
        check(shop.nextStep() == HERO - 1, "Carried armband affected gold purchases");
        shop.hero.belongings.backpack.items.remove(armband);
        shop.hero.belongings.misc = armband;
        armband.activate(shop.hero);
        check(shop.nextStep() == -1, "Uncharged, unfinished armband allowed spending gold");
        armband.setCharge(1);
        check(shop.nextStep() == SUPPLY, "Risky bag theft took priority over guaranteed food theft");
        armband.level(3);
        armband.setCharge(6);
        Dungeon.gold = 0;
        check(shop.nextStep() == HERO - 1, "Stealable bag was skipped when gold ran out");
        Dungeon.gold = 1000;
        armband.level(10);
        armband.setCharge(1);
        check(shop.nextStep() == SUPPLY, "Partially charged armband allowed a cash purchase");
        armband.setCharge(0);
        check(shop.nextStep() == HERO - 1, "Fully leveled, empty armband blocked a cash purchase");
    }

    private static void buyTorches() {
        Shop shop = new Shop();
        shop.hero.belongings.backpack.items.add(new Torch().quantity(3));
        shop.stock(BAG, new Torch());
        shop.stock(SUPPLY, new Potion());
        check(shop.nextStep() == HERO - 1, "Torch stock should take priority over ordinary supplies");

        shop.stock(SUPPLY, new Bomb());
        check(shop.nextStep() == SUPPLY, "Bombs should take priority over torches");
    }

    private static void impShop(Level level, ImpShopRoom room, int depth) {
        Actor.clear();
        Dungeon.level = level;
        Dungeon.depth = depth;
        Dungeon.gold = 1000;
        Hero hero = Dungeon.hero = new Hero();
        level.setSize(11, 11);
        room.set(1, 1, 9, 9);
        level.heaps = new SparseArray<>();
        level.blobs = new HashMap<>();
        level.mobs = new HashSet<>();

        ImpShopkeeper keeper = new ImpShopkeeper();
        keeper.pos = 60;
        level.mobs.add(keeper);
        int offer = 59;
        stock(level, offer, new Alchemize().quantity(3));

        boolean[] safe = new boolean[level.length()];
        for (int cell = 56; cell <= offer; cell++) safe[cell] = true;
        hero.pos = 56;
        PathFinder.buildDistanceMap(hero.pos, safe);
        check(!BlastAutoShop.chooseAction(hero, safe, PathFinder.distance.clone()),
                "Imp shop trading started from outside at depth " + depth);

        hero.pos = 58;
        PathFinder.buildDistanceMap(hero.pos, safe);
        check(BlastAutoShop.chooseAction(hero, safe, PathFinder.distance.clone())
                && hero.curAction instanceof HeroAction.Move && hero.curAction.dst == offer,
                "Imp shop stock was ignored at depth " + depth);

        HornOfPlenty horn = new HornOfPlenty();
        stock(level, offer, horn);
        stock(level, 57, new Alchemize());
        Dungeon.gold = Shopkeeper.sellPrice(horn) + Shopkeeper.sellPrice(new Alchemize());
        check(BlastAutoShop.chooseAction(hero, safe, PathFinder.distance.clone())
                        && hero.curAction.dst == offer,
                "The Imp's horn should take priority over ordinary stock");

        Armband armband = new Armband();
        hero.belongings.misc = armband;
        armband.activate(hero);
        armband.setCharge(0);
        hero.pos = 56;
        PathFinder.buildDistanceMap(hero.pos, safe);
        check(BlastAutoShop.finishShopping(hero, safe, PathFinder.distance.clone()) == BlastAutoShop.Result.ACTION
                        && hero.curAction.dst == 57,
                "Auto-clear should return for the horn when paying gold is possible");

        hero.pos = offer;
        hero.curAction = null;
        PathFinder.buildDistanceMap(hero.pos, safe);
        int[] distances = PathFinder.distance.clone();
        int hornPrice = Shopkeeper.sellPrice(horn);
        Dungeon.gold = hornPrice - 1;
        check(!BlastAutoShop.chooseAction(hero, safe, distances) && Dungeon.gold == hornPrice - 1,
                "An unaffordable horn must remain in stock");
        Dungeon.gold = hornPrice;
        check(BlastAutoShop.chooseAction(hero, safe, distances) && Dungeon.gold == 0
                        && hero.belongings.getItem(HornOfPlenty.class) == horn,
                "Buy the horn with gold when the armband cannot steal it");
        stock(level, offer, new HornOfPlenty());
        Dungeon.gold = hornPrice;
        check(!BlastAutoShop.chooseAction(hero, safe, distances),
                "The hero already owns the horn");

        TimekeepersHourglass.sandBag sand = new TimekeepersHourglass.sandBag();
        stock(level, offer, sand);
        Dungeon.gold = Shopkeeper.sellPrice(sand);
        check(!BlastAutoShop.chooseAction(hero, safe, distances), "No hourglass for the sand");
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        hourglass.level(4);
        hero.belongings.backpack.items.add(hourglass);
        hourglass.cursed = true;
        check(!BlastAutoShop.chooseAction(hero, safe, distances), "A cursed hourglass cannot use sand");
        hourglass.cursed = false;
        while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
            hero.belongings.backpack.items.add(new Item());
        }
        check(BlastAutoShop.chooseAction(hero, safe, distances) && Dungeon.gold == 0
                        && hourglass.level() == 5 && !hero.belongings.contains(sand),
                "Pay gold for sand and upgrade a stowed hourglass with a full backpack");
        stock(level, offer, new TimekeepersHourglass.sandBag());
        Dungeon.gold = Shopkeeper.sellPrice(sand);
        check(!BlastAutoShop.chooseAction(hero, safe, distances), "A maxed hourglass needs no more sand");
    }

    private static void finalShopping() {
        Shop shop = new Shop();
        shop.outsideShop();
        SmallRation ration = new SmallRation();
        shop.stock(SUPPLY, ration);
        int price = Shopkeeper.sellPrice(ration);
        Dungeon.gold = price - 1;
        check(shop.nextStep(true) == -1, "Final check waited for more gold");
        Dungeon.gold = price;
        check(shop.nextStep() == -1, "Ordinary auto-play returned to shop");
        check(shop.nextStep(true) == BAG + 1, "Final check missed newly affordable stock");
        shop.safe[BAG + 1] = false;
        check(shop.nextStep(true) == -1, "Final check selected unreachable stock");
        shop.safe[BAG + 1] = true;
        shop.heaps.clear();
        check(shop.nextStep(true) == -1, "Final check returned to empty shop");

        shop.hero.belongings.armor = new LeatherArmor();
        LeatherArmor spare = new LeatherArmor();
        shop.hero.belongings.backpack.items.add(spare);
        check(BlastAutoEquipment.hasSellableSpares(shop.hero), "Sale preview missed redundant armor");
        check(shop.nextStep(true) == BAG + 1, "Final check missed saleable spare");
        check(shop.hero.belongings.backpack.items.contains(spare), "Sale preview mutated inventory");
        shop.mobs.clear();
        check(shop.nextStep(true) == -1, "Final check returned without a shopkeeper");
    }

    private static BlastAutoClear.Action advance(Shop shop) {
        shop.hero.curAction = null;
        PathFinder.buildDistanceMap(shop.hero.pos, shop.safe);
        return BlastAutoClear.chooseAction(shop.hero, shop.safe, PathFinder.distance.clone());
    }

    private static void requiredStockBeforeDescent() {
        Shop shop = new Shop();
        Hero hero = shop.hero;
        hero.fieldOfView = new boolean[shop.length()];
        shop.discoverable = new boolean[shop.length()];
        shop.map[HERO] = Terrain.EXIT;
        shop.passable[HERO] = true;
        shop.transitions = new ArrayList<>();
        shop.transitions.add(new LevelTransition(shop, HERO, LevelTransition.Type.REGULAR_EXIT));

        MagicalHolster bag = new MagicalHolster();
        StoneOfAugmentation stone = new StoneOfAugmentation();
        shop.stock(BAG, bag);
        shop.stock(SUPPLY, stone);
        int bagPrice = Shopkeeper.sellPrice(bag);
        int stonePrice = Shopkeeper.sellPrice(stone);

        Armband armband = new Armband();
        hero.belongings.misc = armband;
        armband.activate(hero);
        armband.setCharge(1);
        Dungeon.gold = bagPrice + stonePrice;
        BlastSettings.setAutoClear(true);
        try {
            check(shop.nextStep() == HERO - 1, "Buy the required bag when theft is uncertain");
        } finally {
            BlastSettings.setAutoClear(false);
        }

        int optionalCell = HERO - 1;
        SmallRation ration = new SmallRation();
        shop.stock(optionalCell, ration);
        Dungeon.gold = stonePrice - 1;
        check(Dungeon.gold >= Shopkeeper.sellPrice(ration) && advance(shop) == BlastAutoClear.Action.SHOP_BLOCKED
                        && hero.curAction == null,
                "Save gold for the unaffordable required stock instead of buying a ration or leaving");
        shop.heaps.remove(optionalCell);

        Dungeon.gold = bagPrice + stonePrice - 1;
        shop.safe[BAG] = false;
        check(advance(shop) == BlastAutoClear.Action.SHOP_BLOCKED && hero.curAction == null,
                "Reserve the temporarily unreachable bag's gold ahead of augmentation");
        shop.safe[BAG] = true;

        Dungeon.gold = bagPrice;
        hero.pos = BAG;
        check(advance(shop) == BlastAutoClear.Action.SHOP && hero.belongings.getItem(MagicalHolster.class) == bag
                        && Dungeon.gold == 0, "Buy the bag with gold despite an unfinished armband");
        hero.pos = HERO;
        check(advance(shop) == BlastAutoClear.Action.SHOP_BLOCKED && hero.curAction == null,
                "An uncollected augmentation stone still blocks descent after buying the bag");

        hero.pos = SUPPLY;
        armband.setCharge(3);
        ArrayList<Item> fillers = new ArrayList<>();
        while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
            Item filler = new Item();
            fillers.add(filler);
            hero.belongings.backpack.items.add(filler);
        }
        check(advance(shop) == BlastAutoClear.Action.SHOP_BLOCKED && shop.heaps.get(SUPPLY).peek() == stone,
                "Keep both the floor and the required stock when there is no room for a purchase");
        hero.belongings.backpack.items.removeAll(fillers);
        check(advance(shop) == BlastAutoClear.Action.SHOP
                        && hero.belongings.getItem(StoneOfAugmentation.class) == stone
                        && Dungeon.gold == 0, "Steal the augmentation stone when theft is guaranteed");

        armband.setCharge(0);
        Torch torch = new Torch();
        shop.stock(SUPPLY, torch);
        shop.stock(optionalCell, ration);
        Ankh ankh = new Ankh();
        shop.stock(BAG, ankh);
        int torchPrice = Shopkeeper.sellPrice(torch);
        int rationPrice = Shopkeeper.sellPrice(ration);
        Dungeon.gold = torchPrice + rationPrice + Shopkeeper.sellPrice(ankh);

        hero.pos = HERO;
        check(advance(shop) == BlastAutoClear.Action.SHOP && hero.curAction.dst == SUPPLY,
                "Return for eligible supplies with enough gold and an uncharged armband");
        hero.pos = SUPPLY;
        check(advance(shop) == BlastAutoClear.Action.SHOP && hero.belongings.contains(torch)
                        && Dungeon.gold == rationPrice + Shopkeeper.sellPrice(ankh),
                "Pay gold for the torch");
        hero.pos = optionalCell;
        check(advance(shop) == BlastAutoClear.Action.SHOP && hero.belongings.contains(ration)
                        && Dungeon.gold == Shopkeeper.sellPrice(ankh),
                "Pay gold for the remaining eligible ration");

        hero.pos = HERO;
        check(advance(shop) == BlastAutoClear.Action.MOVE && hero.curAction instanceof HeroAction.LvlTransition
                        && shop.heaps.get(BAG).peek() == ankh,
                "Use the stairs once eligible stock has been collected and leave unrequested stock");
    }

    private static void impShops() throws ReflectiveOperationException {
        ImpShopRoom bossShop = new ImpShopRoom();
        CityBossLevel boss = new CityBossLevel();
        Field room = CityBossLevel.class.getDeclaredField("impShop");
        room.setAccessible(true);
        room.set(boss, bossShop);
        impShop(boss, bossShop, 20);

        ImpShopRoom lastShop = new ImpShopRoom();
        LastShopLevel halls = new LastShopLevel() {
            {
                rooms = new ArrayList<>();
                rooms.add(lastShop);
            }
        };
        impShop(halls, lastShop, 21);
    }

    private static void sellPotionsForRequiredStock() {
        Shop shop = new Shop();
        Hero hero = shop.hero;
        hero.sprite = new CharSprite();
        hero.sprite.visible = false;
        shop.outsideShop();
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        shop.stock(SUPPLY, hourglass);
        Dungeon.gold = 360;
        int challenges = Dungeon.challenges;
        Dungeon.challenges = Challenges.NO_HEALING;
        try {
            PotionOfHealing healing = new PotionOfHealing();
            PotionOfInvisibility invisibility = new PotionOfInvisibility();
            PotionOfLevitation levitation = new PotionOfLevitation();
            PotionOfHaste haste = new PotionOfHaste();
            invisibility.quantity(3);
            levitation.quantity(4);
            hero.belongings.backpack.items.add(healing);
            hero.belongings.backpack.items.add(invisibility);
            hero.belongings.backpack.items.add(levitation);
            hero.belongings.backpack.items.add(haste);
            Dungeon.quickslot.setSlot(0, haste);
            Armband armband = new Armband();
            for (int level = 0; level < 8; level++) armband.upgrade();
            hero.belongings.misc = armband;
            armband.activate(hero);
            armband.setCharge(2);

            check(shop.nextStep(true) == BAG + 1 && Dungeon.gold == 360,
                    "Return to the shop when there is a potion to sell for required stock");
            hero.pos = HERO;
            PathFinder.buildDistanceMap(HERO, shop.safe);
            int[] distances = PathFinder.distance.clone();
            int healingPrice = healing.value();
            check(BlastAutoShop.finishShopping(hero, shop.safe, distances) == BlastAutoShop.Result.ACTION
                            && !hero.belongings.contains(healing) && Dungeon.gold == 360 + healingPrice,
                    "Sell healing rendered unusable by Pharmacophobia first");
            for (int i = 0; i < 4; i++) {
                check(BlastAutoShop.finishShopping(hero, shop.safe, distances) == BlastAutoShop.Result.ACTION,
                        "Keep selling eligible bottles while the required purchase is unaffordable");
            }
            check(!hero.belongings.contains(invisibility) && !hero.belongings.contains(haste)
                            && levitation.quantity() == 4,
                    "Sell the final bottles, including quickslotted haste, and preserve levitation");
            check(BlastAutoShop.finishShopping(hero, shop.safe, distances) == BlastAutoShop.Result.BLOCKED
                            && shop.heaps.get(SUPPLY).peek() == hourglass,
                    "Do not sell reserved potions or take a chance on stealing the hourglass");
            Dungeon.gold = Shopkeeper.sellPrice(hourglass);
            hero.belongings.backpack.items.add(new PotionOfInvisibility());
            check(shop.nextStep(true) == SUPPLY, "Head for the required item as soon as it is affordable");
        } finally {
            Dungeon.quickslot.clearSlot(0);
            Dungeon.challenges = challenges;
        }
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        Game.version = "test";
        supplies();
        buyWands();
        bagsAndCapacity();
        reserveGoldForHolster();
        buyAlchemize();
        buyArtifacts();
        requiredAccessories();
        buyBombs();
        buyTorches();
        buySandBeforeSupplies();
        sellRedundantRings();
        buyStylusLast();
        armband();
        impShops();
        finalShopping();
        requiredStockBeforeDescent();
        sellPotionsForRequiredStock();
        System.out.println("BlastAutoShopTest passed");
    }
}
