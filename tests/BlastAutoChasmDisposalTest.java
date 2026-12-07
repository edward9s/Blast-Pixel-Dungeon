package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ScaleArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Brimstone;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Swiftness;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.ScrollHolder;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.VelvetPouch;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfAccuracy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfArcana;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLightning;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.HandAxe;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Shortsword;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sword;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Grim;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.sprites.MissileSprite;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.Visual;
import com.watabou.utils.Callback;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

public final class BlastAutoChasmDisposalTest {
    private static final int START = 22;
    private static final int CORNER = 16;
    private static final int STAND = 17;
    private static final int CHASM = 25;

    private static final class Floor extends SewerLevel {
        final Hero hero = new Hero();
        final BlastAutoChasmDisposal disposal = new BlastAutoChasmDisposal();
        Callback landing;

        Floor() {
            Actor.clear();
            Notes.reset();
            Dungeon.level = this;
            Dungeon.hero = hero;
            Dungeon.depth = 3;
            Dungeon.branch = 0;
            Dungeon.droppedItems = new SparseArray<>();
            Dungeon.quickslot.reset();
            hero.pos = START;
            setSize(7, 7);
            rooms = new ArrayList<>();
            mobs = new HashSet<>();
            heaps = new SparseArray<>();
            blobs = new HashMap<>();
            plants = new SparseArray<>();
            traps = new SparseArray<>();
            hero.fieldOfView = heroFOV;
            map[START] = map[CORNER] = map[STAND] = Terrain.EMPTY;
            map[CHASM] = Terrain.CHASM;
            buildFlagMaps();
        }

        void fill(Item... gear) {
            for (Item item : gear) hero.belongings.backpack.items.add(item);
            fillTo(hero.belongings.backpack, hero.belongings.backpack.capacity());
        }

        BlastAutoChasmDisposal.Action act() {
            hero.curAction = null;
            PathFinder.buildDistanceMap(hero.pos, passable);
            return disposal.chooseAction(hero, passable, PathFinder.distance, disposal.selectGear(hero));
        }

        void addShop() {
            ShopRoom room = new ShopRoom();
            room.set(2, 1, 5, 5);
            rooms.add(room);
            Shopkeeper shopkeeper = new Shopkeeper();
            shopkeeper.pos = 24;
            mobs.add(shopkeeper);
        }

        void installThrowAnimation() {
            hero.sprite = new CharSprite() {
                @Override
                public void zap(int cell) {}
            };
            Group sprites = new Group() {
                @Override
                public synchronized Gizmo recycle(Class<? extends Gizmo> type) {
                    return new MissileSprite() {
                        @Override
                        public void reset(Visual from, int to, Item item, Callback callback) {
                            check(to == CHASM, "The native throw must collide with the chasm");
                            landing = callback;
                        }
                    };
                }
            };
            sprites.add(hero.sprite);
        }

        @Override
        public Heap drop(Item item, int cell) {
            Heap heap = super.drop(item, cell);
            heap.sprite = new ItemSprite() {
                @Override
                public void drop(int from) {}
            };
            return heap;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void fillTo(Bag bag, int size) {
        while (bag.items.size() < size) bag.items.add(new Item());
    }

    private static void checkThrow() {
        Floor floor = new Floor();
        Dagger better = new Dagger();
        better.level(3);
        floor.hero.belongings.weapon = better;
        Dagger spare = new Dagger();
        DriedRose rose = new DriedRose();
        RingOfHaste ring = new RingOfHaste();
        floor.fill(rose, ring, spare);
        check(floor.act() == BlastAutoChasmDisposal.Action.NONE, "Ignore undiscovered chasms");
        floor.visited[CHASM] = true;
        floor.hero.rooted = true;
        check(floor.act() == BlastAutoChasmDisposal.Action.NONE, "Rooted hero cannot approach");
        floor.hero.rooted = false;
        floor.addShop();
        floor.visited[CORNER] = floor.visited[STAND] = true;
        check(!BlastAutoPlay.chooseAction(floor.hero)
                        && floor.hero.curAction instanceof HeroAction.Move
                        && floor.hero.curAction.dst == CORNER,
                "A shop outside the hero's room does not prevent approaching a chasm");
        floor.mobs.clear();
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        check(BlastAutoPlay.chooseAction(floor.hero) && floor.landing != null,
                "Ordinary auto-play throws from the reachable ledge");
        floor.landing.call();
        check(floor.hero.belongings.backpack.items.contains(rose)
                        && !floor.hero.belongings.backpack.items.contains(spare),
                "The redundant weapon takes priority and frees exactly one slot");
        check(Dungeon.droppedItems.get(4).size() == 1 && Dungeon.droppedItems.get(4).get(0) == spare
                        && floor.heaps.get(CHASM) == null,
                "Native throwing sends the same equipment to the next floor");
        floor.landing = null;
        check(BlastAutoPlay.chooseAction(floor.hero) && floor.landing != null,
                "A full backpack starts cleanup that continues after the first slot is freed");
        floor.landing.call();
        check(Dungeon.droppedItems.get(4).size() == 2 && Dungeon.droppedItems.get(4).get(1) == ring
                        && floor.hero.belongings.backpack.items.contains(rose),
                "The spare ring reaches the lower floor and the artifact stays");
        floor.landing = null;
        check(!BlastAutoPlay.chooseAction(floor.hero) && floor.landing == null,
                "Stop when only non-spares remain");
    }

    private static void checkCleanupPriority() {
        Floor floor = new Floor();
        VelvetPouch pouch = new VelvetPouch();
        ScrollHolder scrolls = new ScrollHolder();
        fillTo(pouch, pouch.capacity() - 3);
        fillTo(scrolls, scrolls.capacity());
        floor.fill(pouch, scrolls, new RingOfHaste());
        Sungrass.Seed seed = new Sungrass.Seed();
        check(floor.hero.belongings.backpack.items.size() == floor.hero.belongings.backpack.capacity()
                        && pouch.canHold(seed) && !scrolls.canHold(new ScrollOfIdentify()),
                "The backpack and scroll holder are full while the pouch can still take a seed");

        floor.visited[CHASM] = true;
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        Heap loot = new Heap();
        loot.pos = STAND;
        loot.seen = true;
        loot.drop(seed);
        floor.heaps.put(STAND, loot);
        boolean acted = BlastAutoPlay.chooseAction(floor.hero);
        check(acted && floor.landing != null,
                "Clear a spare before picking up a seed for the pouch. Action: "
                        + floor.hero.curAction);
        floor.landing.call();
        check(!BlastAutoPlay.chooseAction(floor.hero)
                        && floor.hero.curAction instanceof HeroAction.PickUp,
                "Ordinary pickup resumes after cleanup finishes");
    }

    private static void checkNextFloor() {
        Floor floor = new Floor();
        floor.hero.belongings.backpack.items.add(new DriedRose());
        floor.visited[CHASM] = true;
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        check(!BlastAutoPlay.chooseAction(floor.hero) && floor.landing == null,
                "Cleanup from the previous floor does not carry into a backpack with space");
    }

    private static void checkArmorAtChasm() {
        Floor floor = new Floor();
        floor.hero.STR = 12;
        floor.hero.belongings.armor = new LeatherArmor();
        PlateArmor spare = new PlateArmor();
        check(!BlastAutoEquipment.canWearArmor(spare, floor.hero.STR(), null)
                        && !BlastAutoEquipment.isSaleCandidate(floor.hero, spare),
                "The plate armor is too heavy, but has higher defense than the worn armor");
        floor.fill(spare);
        floor.visited[CHASM] = true;
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        check(BlastAutoPlay.chooseAction(floor.hero) && floor.landing != null,
                "A full backpack at a reachable chasm clears ordinary armor the hero cannot wear");
        floor.landing.call();
        check(Dungeon.droppedItems.get(4).get(0) == spare,
                "The spare armor reaches the next floor intact");
    }

    private static void checkDuplicateGlyphArmorSale() {
        Floor floor = new Floor();
        floor.hero.STR = 14;
        ScaleArmor worn = new ScaleArmor();
        worn.level(3);
        worn.inscribe(new Brimstone());
        floor.hero.belongings.armor = worn;
        ScaleArmor spare = new ScaleArmor();
        spare.level(2);
        spare.inscribe(new Brimstone());
        ScaleArmor alternative = new ScaleArmor();
        alternative.level(2);
        alternative.inscribe(new Swiftness());
        Alchemize spell = new Alchemize();
        spell.quantity(20);
        ScrollHolder scrolls = new ScrollHolder();
        scrolls.items.add(spell);
        floor.fill(alternative, spare, scrolls);
        floor.visited[CHASM] = true;
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        floor.hero.sprite.visible = false;
        Statistics.reset();
        Dungeon.gold = 0;
        check(BlastAutoEquipment.spareForChasm(floor.hero) == spare,
                "The matching weaker armor is the chasm fallback");
        check(BlastAutoPlay.chooseAction(floor.hero) && floor.landing == null,
                "Sell matching weaker armor through Alchemize before throwing");
        check(!floor.hero.belongings.backpack.items.contains(spare)
                        && floor.hero.belongings.backpack.items.contains(alternative)
                        && floor.hero.belongings.armor() == worn,
                "Preserve worn armor and the spare with a different protected glyph");
        check(Dungeon.gold == spare.value() && spell.quantity() == 19,
                "Pay the armor's value in gold and spend one Alchemize");
    }

    private static void checkSpares() {
        Floor floor = new Floor();
        Hero hero = floor.hero;
        hero.STR = 12;
        hero.belongings.armor = new LeatherArmor();
        LeatherArmor upgrade = new LeatherArmor();
        upgrade.level(2);
        RingOfHaste ring = new RingOfHaste();
        DriedRose rose = new DriedRose();
        hero.belongings.backpack.items.add(upgrade);
        PlateArmor futureUpgrade = new PlateArmor();
        futureUpgrade.level(1);
        hero.belongings.backpack.items.add(futureUpgrade);
        hero.belongings.backpack.items.add(ring);
        hero.belongings.backpack.items.add(rose);
        check(BlastAutoEquipment.spareForChasm(hero) == futureUpgrade,
                "Strength-blocked upgraded armor takes precedence over accessories");
        PotionOfStrength potion = new PotionOfStrength();
        hero.belongings.backpack.items.add(potion);
        check(BlastAutoEquipment.spareForChasm(hero) == ring, "An unused ring is eligible");
        Dungeon.quickslot.setSlot(0, ring);
        check(BlastAutoEquipment.spareForChasm(hero) == null,
                "Keep spare artifacts, quickslotted rings, and armor with a strength source");
        hero.belongings.backpack.items.remove(potion);
        check(BlastAutoEquipment.spareForChasm(hero) == futureUpgrade,
                "Defer upgraded armor when no strength source remains");
    }

    private static void checkThrowWithAlchemize(Item spare, MeleeWeapon worn) {
        Floor floor = new Floor();
        floor.hero.STR = 14;
        floor.hero.belongings.weapon = worn;
        check(Shopkeeper.canSell(spare) && !BlastAutoEquipment.isSaleCandidate(floor.hero, spare),
                "The item can be sold manually but is skipped by the automatic sale");
        Alchemize spell = new Alchemize();
        floor.fill(spare, spell);
        floor.visited[CHASM] = true;
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        check(BlastAutoPlay.chooseAction(floor.hero) && floor.landing != null,
                "Carrying Alchemize must not block the throw of a spare skipped by the automatic sale");
        floor.landing.call();
        check(Dungeon.droppedItems.get(4).get(0) == spare
                        && floor.hero.belongings.backpack.items.contains(spell),
                "Send the spare to the next floor without spending Alchemize");
    }

    private static void checkStrengthBlockedWeapon() {
        Floor floor = new Floor();
        Hero hero = floor.hero;
        hero.STR = 13;
        hero.belongings.weapon = new Shortsword();
        Sword sword = new Sword();
        sword.level(0);
        sword.levelKnown = false;
        Alchemize spell = new Alchemize();
        floor.fill(sword, spell);
        check(sword.STRReq(sword.trueLevel()) > hero.STR()
                        && !BlastAutoEquipment.isSaleCandidate(hero, sword),
                "The stronger sword cannot yet be equipped or sold as redundant");
        check(BlastAutoEquipment.spareForChasm(hero) == sword,
                "Unidentified ordinary sword should be deferred without a strength source");

        PotionOfStrength potion = new PotionOfStrength();
        hero.belongings.backpack.items.add(potion);
        check(BlastAutoEquipment.spareForChasm(hero) == null, "Retain sword until strength potion is used");
        hero.belongings.backpack.items.remove(potion);

        Heap heap = new Heap();
        heap.pos = CORNER;
        heap.items.add(potion);
        floor.heaps.put(CORNER, heap);
        check(BlastAutoEquipment.spareForChasm(hero) == null, "Retain sword if floor contains strength potion");
        heap.items.clear();
        RingOfMight might = new RingOfMight();
        heap.items.add(might);
        check(BlastAutoEquipment.spareForChasm(hero) == null, "Retain sword if floor contains usable strength ring");
        floor.heaps.remove(CORNER);
        hero.belongings.backpack.items.add(might);
        check(BlastAutoEquipment.spareForChasm(hero) == null, "Retain available strength ring and sword");
        hero.belongings.backpack.items.remove(might);

        sword.level(1);
        hero.STR = 12;
        check(BlastAutoEquipment.spareForChasm(hero) == sword,
                "Upgraded gear is also deferred if its strength requirement cannot be met");
        sword.level(0);
        sword.enchant(new Grim());
        check(BlastAutoEquipment.spareForChasm(hero) == null, "Protected enchantment remains protected");
        sword.enchant(null);

        hero.STR = 13;
        floor.visited[CHASM] = true;
        hero.pos = STAND;
        floor.installThrowAnimation();
        check(floor.act() == BlastAutoChasmDisposal.Action.THROW && floor.landing != null,
                "A full backpack sends the too-heavy sword down the chasm even with Alchemize");
        floor.landing.call();
        check(Dungeon.droppedItems.get(4).get(0) == sword
                        && hero.belongings.backpack.items.contains(spell),
                "The native throw preserves the sword for the next floor");
    }

    private static void checkCursedGearDeferral() {
        DriedRose rose = new DriedRose();
        rose.cursed = true;
        RingOfHaste ring = new RingOfHaste();
        ring.cursed = true;
        WandOfLightning wand = new WandOfLightning();
        wand.cursed = true;
        Dagger upgrade = new Dagger();
        upgrade.level(3);
        upgrade.enchant(new Grim());
        upgrade.cursed = true;
        for (Item valuable : new Item[]{rose, ring, wand, upgrade}) {
            Floor floor = new Floor();
            floor.hero.STR = 12;
            floor.hero.belongings.weapon = new Dagger();
            floor.visited[CHASM] = true;
            floor.hero.pos = STAND;
            floor.installThrowAnimation();
            floor.fill(valuable);
            ScrollOfRemoveCurse scroll = new ScrollOfRemoveCurse();
            floor.hero.belongings.backpack.items.set(1, scroll);
            check(floor.act() == BlastAutoChasmDisposal.Action.NONE,
                    "Keep valuable cursed gear for the scroll already in the backpack");
            floor.hero.belongings.backpack.items.set(1, new Amulet());
            check(floor.act() == BlastAutoChasmDisposal.Action.NONE,
                    "Keep valuable cursed gear while returning to the surface");
            floor.hero.belongings.backpack.items.set(1, new Item());
            check(floor.act() == BlastAutoChasmDisposal.Action.THROW && floor.landing != null,
                    "A full backpack can send a valuable cursed item downstairs");
            floor.landing.call();
            check(Dungeon.droppedItems.get(4).get(0) == valuable && valuable.cursed,
                    "Native chasm disposal preserves the exact cursed item for the next floor");
        }
    }

    private static void checkCursedGearSaleFreesSlot() {
        Floor floor = new Floor();
        floor.hero.belongings.ring = new RingOfHaste();
        floor.hero.belongings.artifact = new TimekeepersHourglass();
        floor.hero.belongings.misc = new HornOfPlenty();
        floor.visited[CHASM] = true;
        floor.hero.pos = STAND;
        floor.installThrowAnimation();
        DriedRose rose = new DriedRose();
        rose.cursed = true;
        RingOfMight junk = new RingOfMight();
        junk.cursed = true;
        Alchemize spell = new Alchemize();
        spell.quantity(3);
        floor.fill(rose, junk, spell);
        check(floor.act() == BlastAutoChasmDisposal.Action.SELL && floor.landing == null
                        && floor.hero.belongings.contains(rose) && !floor.hero.belongings.contains(junk)
                        && spell.quantity() == 2,
                "Sell unneeded cursed gear first and keep valuable cursed gear when space opens up");
        check(floor.act() == BlastAutoChasmDisposal.Action.NONE,
                "A single empty slot is enough to keep valuable cursed gear upstairs");
    }

    private static void checkRingCleanup() {
        for (Item ring : new Item[]{new RingOfForce(), new RingOfArcana()}) {
            Floor floor = new Floor();
            floor.hero.belongings.ring = new RingOfHaste();
            floor.hero.belongings.artifact = new TimekeepersHourglass();
            floor.hero.belongings.misc = new HornOfPlenty();
            Statistics.goldCollected = 0;
            floor.visited[CHASM] = true;
            floor.hero.pos = STAND;
            floor.installThrowAnimation();
            ring.cursed = ring instanceof RingOfArcana;
            RingOfMight might = new RingOfMight();
            might.level(3);
            might.cursed = true;
            RingOfAccuracy spare = new RingOfAccuracy();
            ScrollOfRemoveCurse scroll = new ScrollOfRemoveCurse();
            Alchemize spell = new Alchemize();
            spell.quantity(3);
            floor.fill(spare, might, ring, scroll, spell);
            check(BlastAutoEquipment.spareForChasm(floor.hero) == (ring.cursed ? spare : ring),
                    "Keep cursed Force or Arcana when a scroll is available");

            check(floor.act() == BlastAutoChasmDisposal.Action.SELL
                            && !floor.hero.belongings.contains(might)
                            && floor.hero.belongings.contains(ring)
                            && floor.hero.belongings.contains(scroll),
                    "Sell cursed Might even when upgraded and keep Force or Arcana for deferral");
            if (ring.cursed) scroll.detachAll(floor.hero.belongings.backpack);
            while (floor.hero.belongings.backpack.items.size() < floor.hero.belongings.backpack.capacity()) {
                floor.hero.belongings.backpack.items.add(new Item());
            }
            check(floor.act() == BlastAutoChasmDisposal.Action.THROW && floor.landing != null,
                    "Send the second-tier ring down if space is still needed");
            floor.landing.call();
            check(Dungeon.droppedItems.get(4).get(0) == ring,
                    "The next floor receives the original ring");
        }
    }

    public static void main(String[] args) {
        new Game(GameScene.class, null);
        checkDuplicateGlyphArmorSale();
        checkArmorAtChasm();
        checkStrengthBlockedWeapon();
        checkThrowWithAlchemize(new RingOfHaste(), null);
        Shortsword upgradedSpare = new Shortsword();
        upgradedSpare.level(1);
        HandAxe worn = new HandAxe();
        worn.level(1);
        checkThrowWithAlchemize(upgradedSpare, worn);
        checkNextFloor();
        checkSpares();
        checkThrow();
        checkCleanupPriority();
        BlastSettings.setAutoClear(true);
        try {
            checkCursedGearDeferral();
            checkCursedGearSaleFreesSlot();
            checkRingCleanup();
        } finally {
            BlastSettings.setAutoClear(false);
        }
        System.out.println("BlastAutoChasmDisposalTest passed");
    }
}
