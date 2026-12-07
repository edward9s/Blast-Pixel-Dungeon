package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Dewdrop;
import com.shatteredpixel.shatteredpixeldungeon.items.EnergyCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChaliceOfBlood;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.WornKey;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.LostBackpack;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.Runestone;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfCorruption;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLivingEarth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfRegrowth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfWarding;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Grim;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Greatsword;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.util.ArrayList;
import java.util.function.Predicate;

/** Automatic pickup: stackables plus separate, Blast-only instant pickups. */
public final class BlastAutoPickupTest {
    private static final Predicate<Item> BLAST_INSTANT = BlastAutoPickupPolicy::isInstantPickup;

    private static void check(boolean expected, Item item) {
        if (BlastAutoPickup.isPickupType(item, BLAST_INSTANT) != expected) {
            throw new AssertionError("Incorrect pickup selection for " + item.getClass().getName());
        }
    }

    private static void checkFullBackpack(Hero hero, Item spare, Item upgrade, Item weaker) {
        Alchemize spell = new Alchemize();
        hero.belongings.backpack.items.add(spell);
        hero.belongings.backpack.items.add(spare);
        while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
            hero.belongings.backpack.items.add(new Item());
        }

        if (BlastAutoPickup.canCollect(hero, upgrade, BLAST_INSTANT)
                || !BlastAutoPickup.canCollectFromHeap(hero, upgrade, BLAST_INSTANT)
                || !BlastAutoPickup.canCollectFromHeap(hero, weaker, BLAST_INSTANT)
                || BlastAutoPickup.canCollectFromHeap(hero, new Greatsword(), BLAST_INSTANT)) {
            throw new AssertionError("A full backpack should make room for upgrades and gear for sale");
        }
        if (!hero.belongings.backpack.items.contains(spare) || spell.quantity() != 1) {
            throw new AssertionError("Checking loot eligibility must not perform the sale");
        }

        hero.belongings.backpack.items.remove(spell);
        hero.belongings.backpack.items.add(new Item());
        if (BlastAutoPickup.canCollectFromHeap(hero, upgrade, BLAST_INSTANT)
                || BlastAutoPickup.canCollectFromHeap(hero, weaker, BLAST_INSTANT)) {
            throw new AssertionError("A full backpack cannot make room without Alchemize");
        }
        hero.belongings.backpack.items.remove(spare);
        hero.belongings.backpack.items.add(spell);
        if (BlastAutoPickup.canCollectFromHeap(hero, upgrade, BLAST_INSTANT)
                || BlastAutoPickup.canCollectFromHeap(hero, weaker, BLAST_INSTANT)) {
            throw new AssertionError("Only gear eligible for sale can make room for an upgrade");
        }
    }

    private static void testFullBackpack() {
        Hero armed = Dungeon.hero = new Hero();
        armed.belongings.weapon = new Dagger();
        Dagger upgrade = new Dagger();
        upgrade.level(3);
        checkFullBackpack(armed, new Dagger(), upgrade, new Dagger());

        Dagger protectedSpare = new Dagger();
        protectedSpare.enchant(new Grim());
        armed.belongings.backpack.items.set(0, protectedSpare);
        if (BlastAutoPickup.canCollectFromHeap(armed, upgrade, BLAST_INSTANT)) {
            throw new AssertionError("Protected equipment must not be sold to make space");
        }

        Hero armored = Dungeon.hero = new Hero();
        armored.STR = 14;
        armored.belongings.armor = new LeatherArmor();
        LeatherArmor better = new LeatherArmor();
        better.level(3);
        checkFullBackpack(armored, new LeatherArmor(), better, new LeatherArmor());
        Dungeon.hero = null;
    }

    private static void testBombPickupPriority() {
        Level level = Dungeon.level = new SewerLevel() {
            {
                rooms = new ArrayList<>();
            }
        };
        level.setSize(7, 7);
        level.heaps = new SparseArray<>();
        level.traps = new SparseArray<>();
        Hero hero = Dungeon.hero = new Hero();
        hero.pos = 24;
        hero.fieldOfView = level.heroFOV;

        Bomb bomb = new Bomb();
        Heap bombs = new Heap();
        bombs.pos = hero.pos - 2;
        bombs.seen = true;
        bombs.items.add(bomb);
        level.heaps.put(bombs.pos, bombs);

        Heap potions = new Heap();
        potions.pos = hero.pos + 1;
        potions.seen = true;
        potions.items.add(new PotionOfHealing());
        level.heaps.put(potions.pos, potions);

        boolean[] safe = new boolean[level.length()];
        for (int cell = bombs.pos; cell <= potions.pos; cell++) safe[cell] = true;
        PathFinder.buildDistanceMap(hero.pos, safe);
        int[] distances = PathFinder.distance.clone();
        if (!BlastAutoPickup.chooseAction(hero, safe, distances, BLAST_INSTANT)
                || !(hero.curAction instanceof HeroAction.Move) || hero.curAction.dst != hero.pos - 1) {
            throw new AssertionError("A known bomb should be collected before ordinary loot");
        }

        bomb.fuse = new Bomb.Fuse();
        if (!BlastAutoPickup.chooseAction(hero, safe, distances, BLAST_INSTANT)
                || !(hero.curAction instanceof HeroAction.Move) || hero.curAction.dst != potions.pos) {
            throw new AssertionError("A lit bomb must not attract auto-pickup");
        }

        BlastAutoGoal carried = BlastAutoPickup.findGoal(hero, safe, distances, BLAST_INSTANT, null, null);
        PotionOfHealing other = new PotionOfHealing();
        potions.items.addFirst(other);
        if (BlastAutoPickup.findGoal(hero, safe, distances, BLAST_INSTANT, carried, null) != carried) {
            throw new AssertionError("Another eligible item on top must not replace the retained item");
        }

        bombs.items.clear();
        TengusMask mask = new TengusMask();
        bombs.items.add(mask);
        if (BlastAutoPickup.findGoal(hero, safe, distances, BLAST_INSTANT, carried, null).item != mask) {
            throw new AssertionError("A progression pickup must preempt ordinary retained loot");
        }
        bombs.items.clear();
        potions.items.remove(carried.item);
        if (BlastAutoPickup.findGoal(hero, safe, distances, BLAST_INSTANT, carried, null).item != other) {
            throw new AssertionError("The retained item must be forgotten when it disappears");
        }
        bombs.items.add(mask);
        if (!BlastAutoPickup.chooseAction(hero, safe, distances, BLAST_INSTANT)
                || !(hero.curAction instanceof HeroAction.Move) || hero.curAction.dst != hero.pos - 1) {
            throw new AssertionError("Progression rewards must precede closer ordinary loot");
        }
        potions.items.addFirst(new LostBackpack());
        if (!BlastAutoPickup.chooseAction(hero, safe, distances, BLAST_INSTANT)
                || !(hero.curAction instanceof HeroAction.Move) || hero.curAction.dst != potions.pos) {
            throw new AssertionError("Recovering lost inventory must take precedence");
        }
        BlastAutoPickup.reset();
        Dungeon.level = null;
        Dungeon.hero = null;
    }

    private static void testProgressionPickup() {
        Hero hero = Dungeon.hero = new Hero();
        Item[] rewards = {new TengusMask(), new KingsCrown(), new Amulet(), new EscapeCrystal()};
        for (Item reward : rewards) {
            check(true, reward);
            if (!BlastAutoPickup.isPickupType(reward, item -> false)
                    || BlastAutoPickup.bypassesBackpack(reward, BLAST_INSTANT)
                    || !BlastAutoPickup.canCollectFromHeap(hero, reward, BLAST_INSTANT)) {
                throw new AssertionError("Progression item must use normal inventory capacity: "
                        + reward.getClass().getName());
            }
        }
        while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
            hero.belongings.backpack.items.add(new Item());
        }
        for (Item reward : rewards) {
            if (BlastAutoPickup.canCollectFromHeap(hero, reward, BLAST_INSTANT)) {
                throw new AssertionError("Full backpack must reject ordinary progression rewards");
            }
        }
        LostBackpack lost = new LostBackpack();
        check(true, lost);
        if (!BlastAutoPickup.bypassesBackpack(lost, BLAST_INSTANT)
                || !BlastAutoPickup.canCollectFromHeap(hero, lost, BLAST_INSTANT)) {
            throw new AssertionError("Lost backpack must remain recoverable with a full inventory");
        }
        Dungeon.hero = null;
    }

    private static void testArtifactPickup() {
        for (Artifact artifact : new Artifact[]{new DriedRose(), new ChaliceOfBlood(),
                new CloakOfShadows(), new HornOfPlenty(), new TimekeepersHourglass()}) {
            check(true, artifact);
            if (BlastAutoPickup.bypassesBackpack(artifact, BLAST_INSTANT)) {
                throw new AssertionError("Artifacts must require inventory space");
            }
            artifact.cursed = true;
            check(false, artifact);
            if (BlastAutoPickup.isPickupType(artifact, item -> true)) {
                throw new AssertionError("Cursed artifact bypassed ordinary pickup selection");
            }
        }
    }

    public static void main(String[] args) {
        testArtifactPickup();
        testProgressionPickup();
        check(true, new Dewdrop());
        check(true, new Gold());
        if (!BlastAutoPickup.knownLoot(false, true)
                || !BlastAutoPickup.knownLoot(true, false)
                || BlastAutoPickup.knownLoot(false, false)) {
            throw new AssertionError("Visible loot must be eligible even if its seen flag is stale");
        }

        check(true, new EnergyCrystal());
        check(true, new DriedRose.Petal());
        check(true, new GoldenKey());
        check(true, new IronKey());
        check(true, new CrystalKey());
        check(true, new WornKey());
        check(true, new Sungrass.Seed());
        check(true, new ScrollOfIdentify());
        check(true, new PotionOfHealing());
        check(true, new Runestone.PlaceHolder());
        check(true, new BlastPhasePotion());
        check(true, new BlastBombproofScroll());
        Bomb bomb = new Bomb();
        check(true, bomb);
        check(true, new Bomb.DoubleBomb());
        bomb.fuse = new Bomb.Fuse();
        check(false, bomb);
        check(false, new BlastDeathBomb());

        WandOfMagicMissile wand = new WandOfMagicMissile();
        wand.curCharges = 0;
        check(true, wand);
        wand.cursed = true;
        check(false, wand);
        check(true, new WandOfLivingEarth());
        check(true, new WandOfRegrowth());
        check(true, new WandOfCorruption());
        check(true, new WandOfWarding());
        check(true, new WandOfFireblast());

        // Magical Catalyst is a unique, non-stackable regular inventory item.
        TrinketCatalyst catalyst = new TrinketCatalyst();
        if (catalyst.stackable || !catalyst.unique) {
            throw new AssertionError("Magical Catalyst no longer has its native item properties");
        }
        check(true, catalyst);
        if (!BlastAutoPickup.isPickupType(catalyst, item -> false)
                || BlastAutoPickup.bypassesBackpack(catalyst, BLAST_INSTANT)) {
            throw new AssertionError("Magical Catalyst must require space in the backpack");
        }
        Heap catalystHeap = new Heap();
        DriedRose cursedRose = new DriedRose();
        cursedRose.cursed = true;
        catalystHeap.items.add(cursedRose);
        catalystHeap.items.add(catalyst);
        if (BlastAutoPickup.firstEligibleItem(catalystHeap,
                item -> BlastAutoPickup.isPickupType(item, BLAST_INSTANT)) != catalyst) {
            throw new AssertionError("Covered Magical Catalyst must remain collectible");
        }

        // These four ring classes are eligible even when cursed.
        for (Ring ring : new Ring[]{new RingOfWealth(), new RingOfSharpshooting(),
                new RingOfHaste(), new RingOfEnergy()}) {
            check(true, ring);
            ring.cursed = true;
            check(true, ring);
        }
        for (Ring ring : new Ring[]{new RingOfMight(), new RingOfForce()}) {
            check(false, ring);
            if (BlastAutoPickup.isPickupType(ring, item -> true)) {
                throw new AssertionError("Unlisted ring bypassed selection: "
                        + ring.getClass().getName());
            }
        }

        // A non-pickable item on top must not hide collectible loot below it.
        Heap heap = new Heap();
        Item covered = cursedRose;
        Item gold = new Gold();
        heap.items.add(covered);
        heap.items.add(gold);
        Item eligible = BlastAutoPickup.firstEligibleItem(heap,
                item -> BlastAutoPickup.isPickupType(item, BLAST_INSTANT));
        if (eligible != gold) {
            throw new AssertionError("Eligible loot beneath other items was skipped");
        }
        BlastAutoPickup.exposeForPickup(heap, eligible);
        if (heap.peek() != gold || heap.items.size() != 2
                || !heap.items.contains(covered)) {
            throw new AssertionError("Exposing buried loot must preserve the heap");
        }
        if (BlastAutoPickup.firstEligibleItem(heap, item -> false) != null) {
            throw new AssertionError("Ineligible heaps must remain unselected");
        }
        // Capacity restrictions can also reject an otherwise auto-pickable top item.
        heap.items.addFirst(new PotionOfHealing());
        if (BlastAutoPickup.firstEligibleItem(heap, item -> item == gold) != gold) {
            throw new AssertionError("Rejected top items must not block lower loot");
        }

        Item radius = new BlastRadiusPickup();
        Item haste = new BlastHastePickup();
        if (radius.stackable || haste.stackable) {
            throw new AssertionError("Instant Blast pickups must stay non-stackable");
        }
        check(true, radius);
        check(true, haste);

        // Keys are journal entries and remain collectible with a full backpack.
        for (Item key : new Item[]{new GoldenKey(), new IronKey(),
                new CrystalKey(), new WornKey()}) {
            if (!BlastAutoPickup.bypassesBackpack(key, BLAST_INSTANT)) {
                throw new AssertionError("Key incorrectly needs backpack space: "
                        + key.getClass().getName());
            }
        }
        if (!BlastAutoPickup.bypassesBackpack(new Gold(), BLAST_INSTANT)
                || !BlastAutoPickup.bypassesBackpack(new EnergyCrystal(), BLAST_INSTANT)
                || !BlastAutoPickup.bypassesBackpack(new DriedRose.Petal(), BLAST_INSTANT)
                || BlastAutoPickup.bypassesBackpack(new Bomb(), BLAST_INSTANT)) {
            throw new AssertionError("Incorrect backpack bypass rule");
        }

        // Petals only upgrade a rose that is present and below its native level cap.
        DriedRose rose = new DriedRose();
        if (BlastAutoPickup.canUpgradeRose(null)
                || !BlastAutoPickup.canUpgradeRose(rose)) {
            throw new AssertionError("Rose petal eligibility must require an upgradeable rose");
        }
        rose.level(10);
        if (BlastAutoPickup.canUpgradeRose(rose)) {
            throw new AssertionError("A max-level rose must not attract auto-pickup");
        }

        // Portable auto-pickup with no Blast policy excludes both non-stackables.
        Predicate<Item> noInstantPickups = item -> false;
        if (BlastAutoPickup.isPickupType(radius, noInstantPickups)
                || BlastAutoPickup.isPickupType(haste, noInstantPickups)) {
            throw new AssertionError("Blast instant pickups leaked into generic selection");
        }
        if (BlastAutoPickupPolicy.isInstantPickup(new Bomb())
                || BlastAutoPickupPolicy.isInstantPickup(new Gold())) {
            throw new AssertionError("Only BlastPickup items bypass inventory capacity");
        }
        testFullBackpack();
        testBombPickupPriority();
        System.out.println("BlastAutoPickupTest passed");
    }
}
