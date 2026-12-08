package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Brimstone;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.EtherealChains;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SandalsOfNature;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfExperience;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfAccuracy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfArcana;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfElements;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEvasion;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfFuror;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfTenacity;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfRegrowth;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.curses.Friendly;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Chilling;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;

import java.util.LinkedHashMap;

public final class BlastAutoClearGearTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Hero hero() {
        Dungeon.hero = new Hero();
        Dungeon.hero.STR = 14;
        Dungeon.level = new SewerLevel();
        Dungeon.quickslot.reset();
        return Dungeon.hero;
    }

    private static void checkPickupAndCleansing() {
        Hero hero = hero();
        hero.belongings.weapon = new Dagger();
        hero.belongings.armor = new LeatherArmor();
        Dagger upgrade = new Dagger();
        upgrade.level(2);
        upgrade.enchant(new Chilling());
        upgrade.cursed = true;
        LeatherArmor armor = new LeatherArmor();
        armor.level(2);
        armor.inscribe(new Brimstone());
        armor.cursed = true;
        Dagger badEnchant = new Dagger();
        badEnchant.level(3);
        badEnchant.enchant(new Friendly());
        badEnchant.cursed = true;
        RingOfMight ring = new RingOfMight();
        WandOfMagicMissile wand = new WandOfMagicMissile();
        HornOfPlenty horn = new HornOfPlenty();
        ring.cursed = wand.cursed = horn.cursed = true;

        BlastSettings.setAutoClear(false);
        for (Item item : new Item[]{ring, wand, horn}) {
            check(!BlastAutoPickup.isPickupType(item, i -> false), "Keep ordinary auto-play pickup rules");
        }
        check(!BlastAutoEquipment.canPickup(hero, upgrade), "Ordinary auto-play requires Alchemize");

        BlastSettings.setAutoClear(true);
        for (Item item : new Item[]{ring, wand, horn}) {
            check(BlastAutoPickup.isPickupType(item, i -> false)
                            && BlastAutoPickup.canCollectFromHeap(hero, item, i -> false),
                    "Auto-clear collects cursed accessories and wands");
            check(BlastAutoClearGear.cleansePriority(hero, item) > 0,
                    "A spare ring can use a scroll when the ring slot is open");
        }
        check(BlastAutoEquipment.canPickup(hero, upgrade) && BlastAutoEquipment.useLastSlot(hero, upgrade)
                        && BlastAutoClearGear.cleansePriority(hero, upgrade) > 0
                        && BlastAutoClearGear.cleansePriority(hero, armor) > 0,
                "Retain cursed upgrades that can keep their positive effects");
        check(BlastAutoClearGear.cleansePriority(hero, badEnchant) == 0,
                "Do not cleanse an upgrade if Remove Curse would strip its enchantment");
        upgrade.level(0);
        check(BlastAutoClearGear.cleansePriority(hero, upgrade) == 0,
                "Do not cleanse gear that does not improve the existing loadout");
    }

    // Exercise native target selection and consumption while skipping the headless UI.
    private static final class TestScroll extends ScrollOfRemoveCurse {
        int reads;
        Item target;

        boolean known = true;

        @Override public boolean isKnown() { return known; }

        // Avoid the real scroll-label registry for this test-only subclass.
        @Override public Item identify(boolean byHero) {
            known = true;
            return this;
        }

        @Override public void execute(Hero hero, String action) {
            curUser = hero;
            curItem = this;
            doRead();
        }

        @Override protected void onItemSelected(Item item) {
            target = item;
            item.cursed = false;
            item.cursedKnown = true;
        }

        @Override public void readAnimation() {
            reads++;
        }
    }

    private static void checkScrollTargetsOneItem() {
        Hero hero = hero();
        TestScroll scroll = new TestScroll();
        WandOfMagicMissile wand = new WandOfMagicMissile();
        RingOfWealth ring = new RingOfWealth();
        wand.cursed = ring.cursed = true;
        hero.belongings.backpack.items.add(scroll);
        hero.belongings.backpack.items.add(wand);
        hero.belongings.backpack.items.add(ring);
        check(BlastAutoClearGear.cleanse(hero) && scroll.target == ring
                        && scroll.reads == 1 && !hero.belongings.contains(scroll),
                "One scroll cleanses one preferred ring ahead of a spare wand");

        WandOfRegrowth utility = new WandOfRegrowth();
        utility.cursed = true;
        utility.level(0);
        check(BlastAutoClearGear.valuableCursedGear(hero, utility),
                "Keep cursed utility wands even without upgrades or a scroll");
        check(BlastAutoClearGear.cleansePriority(hero, utility)
                        == BlastAutoClearGear.cleansePriority(hero, wand),
                "All unequipped cursed wands share a cleansing priority");
        scroll = new TestScroll();
        hero.belongings.backpack.items.clear();
        hero.belongings.backpack.items.add(scroll);
        hero.belongings.backpack.items.add(utility);
        check(BlastAutoClearGear.cleanse(hero) && scroll.target == utility && !utility.cursed,
                "Cleanse a zero-level utility wand");

        RingOfMight might = new RingOfMight();
        RingOfArcana arcana = new RingOfArcana();
        might.cursed = arcana.cursed = true;
        scroll = new TestScroll();
        hero.belongings.backpack.items.clear();
        hero.belongings.backpack.items.add(scroll);
        hero.belongings.backpack.items.add(might);
        hero.belongings.backpack.items.add(arcana);
        check(BlastAutoClearGear.cleanse(hero) && scroll.target == arcana
                        && scroll.reads == 1 && !arcana.cursed && might.cursed,
                "Use a single available scroll on the higher tier first");
    }

    private static void checkUnknownScrollArtifactCleansing() {
        for (boolean autoClear : new boolean[]{false, true}) {
            Hero hero = hero();
            TestScroll scroll = new TestScroll();
            scroll.known = false;
            HornOfPlenty horn = new HornOfPlenty();
            horn.cursed = true;
            hero.belongings.backpack.items.add(scroll);
            hero.belongings.backpack.items.add(horn);
            BlastSettings.setAutoClear(autoClear);
            check(!scroll.isKnown() && BlastAutoClearGear.removeCurseScroll(hero) == scroll,
                    "Find an unidentified Remove Curse scroll by its actual class");
            check((autoClear ? BlastAutoClearGear.cleanse(hero) : BlastAutoClearGear.cleanseArtifacts(hero))
                            && !horn.cursed && scroll.target == horn && scroll.reads == 1
                            && !hero.belongings.contains(scroll),
                    "Both modes can cleanse an artifact with an initially unidentified scroll");
        }
    }

    private static void checkRingCleansingTiers() {
        Hero hero = hero();
        Ring[][] tiers = {
                {new RingOfAccuracy(), new RingOfElements(), new RingOfEvasion(),
                        new RingOfFuror(), new RingOfMight(), new RingOfTenacity()},
                {new RingOfArcana(), new RingOfForce()},
                {new RingOfWealth(), new RingOfSharpshooting(), new RingOfHaste(), new RingOfEnergy()}
        };
        Ring[] equipped = {new RingOfMight(), new RingOfForce(), new RingOfWealth()};
        for (int tier = 0; tier < tiers.length; tier++) {
            for (Ring spare : tiers[tier]) {
                spare.cursed = true;
                hero.belongings.artifact = new TimekeepersHourglass();
                hero.belongings.misc = null;
                hero.belongings.ring = equipped[2];
                check(BlastAutoClearGear.cleansePriority(hero, spare) > 0
                                && BlastAutoClearGear.valuableCursedGear(hero, spare),
                        "Any cursed ring may fill an open shared slot");

                hero.belongings.misc = new HornOfPlenty();
                for (int current = 0; current < equipped.length; current++) {
                    hero.belongings.ring = equipped[current];
                    check((BlastAutoClearGear.cleansePriority(hero, spare) > 0) == (tier >= current),
                            "Compare the ring tier rather than level or preference within the tier");
                }
            }
        }
        hero.belongings.ring = equipped[2];
        hero.belongings.misc = equipped[1];
        check(BlastAutoClearGear.cleansePriority(hero, tiers[1][0]) > 0
                        && BlastAutoClearGear.cleansePriority(hero, tiers[0][0]) == 0,
                "When two rings are worn, compare with the lower of their tiers");
    }

    private static void checkArtifactPriority() {
        Hero hero = hero();
        AlchemistsToolkit toolkit = new AlchemistsToolkit();
        EtherealChains chains = new EtherealChains();
        HornOfPlenty horn = new HornOfPlenty();
        int toolkitPriority = BlastAutoClearGear.artifactPriority(hero, toolkit);
        check(toolkitPriority > BlastAutoClearGear.artifactPriority(hero, chains)
                        && BlastAutoClearGear.artifactPriority(hero, chains) > BlastAutoClearGear.artifactPriority(hero, horn),
                "Prefer toolkit, chains, then horn when all can gain levels");
        toolkit.transferUpgrade(10);
        check(BlastAutoClearGear.artifactPriority(hero, toolkit) == toolkitPriority,
                "The toolkit retains its priority after reaching max level");
        CloakOfShadows cloak = new CloakOfShadows();
        HolyTome tome = new HolyTome();
        check(!BlastAutoClearGear.canReplaceArtifact(hero, cloak)
                        && !BlastAutoClearGear.canReplaceArtifact(hero, tome),
                "Keep starting artifacts until they can charge in the backpack");
        LinkedHashMap<Talent, Integer> talents = new LinkedHashMap<>();
        hero.talents.add(talents);
        talents.put(Talent.LIGHT_CLOAK, 1);
        talents.put(Talent.LIGHT_READING, 1);
        check(BlastAutoClearGear.canReplaceArtifact(hero, cloak)
                        && BlastAutoClearGear.canReplaceArtifact(hero, tome),
                "The relevant talents allow replacement");
    }

    private static void checkMaxedToolkitFillsVacantSlots() {
        Hero hero = hero();
        AlchemistsToolkit toolkit = maxedToolkit();
        hero.belongings.backpack.items.add(toolkit);
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.artifact() == toolkit,
                "Fill the dedicated artifact slot with the maxed toolkit");
        check(!BlastAutoClearGear.equipAccessories(hero) && toolkit.isEquipped(hero),
                "Keep the maxed toolkit equipped without a replacement");

        hero = hero();
        toolkit = maxedToolkit();
        EtherealChains chains = new EtherealChains();
        hero.belongings.artifact = chains;
        hero.belongings.ring = new RingOfWealth();
        hero.belongings.backpack.items.add(toolkit);
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.misc() == toolkit,
                "Fill the shared slot with the maxed toolkit");
        check(!BlastAutoClearGear.equipAccessories(hero) && hero.belongings.misc() == toolkit,
                "Keep the shared slot occupied while the toolkit is idle");

        RingOfEnergy energy = new RingOfEnergy();
        hero.belongings.backpack.items.add(energy);
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.misc() == energy
                        && hero.belongings.artifact() == toolkit && hero.belongings.backpack.items.contains(chains),
                "Give the preferred ring the shared slot and keep the toolkit in the artifact slot");
        check(!BlastAutoClearGear.equipAccessories(hero), "Keep the resulting loadout stable");
    }

    private static void checkMaxedToolkitCharges() {
        Hero hero = hero();
        RingOfEnergy energy = new RingOfEnergy();
        RingOfWealth wealth = new RingOfWealth();
        hero.belongings.ring = energy;
        hero.belongings.misc = wealth;
        hero.belongings.artifact = new HornOfPlenty();
        AlchemistsToolkit toolkit = maxedToolkit();
        SandalsOfNature sandals = new SandalsOfNature();
        DriedRose rose = new DriedRose();
        rose.transferUpgrade(10);
        rose.identify();
        hero.belongings.backpack.items.add(toolkit);
        hero.belongings.backpack.items.add(sandals);
        hero.belongings.backpack.items.add(rose);

        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.artifact() == toolkit
                        && hero.belongings.ring() == energy && hero.belongings.misc() == wealth,
                "Equip the maxed toolkit ahead of other artifacts with both preferred rings worn");
        check(!BlastAutoClearGear.equipAccessories(hero) && toolkit.isEquipped(hero),
                "Keep the maxed toolkit equipped while idle");
        int stored = toolkit.availableEnergy();
        hero.earnExp(hero.maxExp() / 4, PotionOfExperience.class);
        check(toolkit.availableEnergy() > stored, "The equipped maxed toolkit generates energy from hero experience");
    }

    private static AlchemistsToolkit maxedToolkit() {
        AlchemistsToolkit toolkit = new AlchemistsToolkit() {
            @Override public void execute(Hero owner, String action) { doEquip(owner); }
        };
        toolkit.transferUpgrade(10);
        return toolkit;
    }

    private static void checkHourglassIdentification() {
        for (boolean cursed : new boolean[]{false, true}) {
            Hero hero = hero();
            AlchemistsToolkit toolkit = new AlchemistsToolkit();
            EtherealChains chains = new EtherealChains();
            hero.belongings.artifact = toolkit;
            hero.belongings.misc = chains;
            hero.belongings.ring = new RingOfHaste();

            TimekeepersHourglass hourglass = new TimekeepersHourglass();
            hourglass.cursed = cursed;
            hero.belongings.backpack.items.add(hourglass);
            if (cursed) {
                HornOfPlenty horn = new HornOfPlenty();
                horn.cursed = true;
                hero.belongings.backpack.items.add(0, horn);
                check(!BlastAutoClearGear.equipAccessories(hero) && !hourglass.isIdentified(),
                        "Do not equip a cursed hourglass before cleansing");
                TestScroll scroll = new TestScroll();
                hero.belongings.backpack.items.add(scroll);
                check(BlastAutoClearGear.cleanse(hero) && scroll.target == hourglass
                                && !hourglass.cursed && !hourglass.isIdentified(),
                        "Cleanse the hourglass before spare artifacts and leave identification to native equip");
            }
            check(BlastAutoClearGear.equipAccessories(hero) && hourglass.isIdentified()
                            && !hourglass.isEquipped(hero) && hero.belongings.backpack.items.contains(hourglass)
                            && hero.belongings.artifact == toolkit && hero.belongings.misc == chains,
                    "Identify the hourglass and restore both originally equipped artifacts in one action");
            check(!BlastAutoClearGear.equipAccessories(hero), "Do not repeatedly equip the identified hourglass");
        }
    }

    private static void checkOtherAccessoryChoices() {
        Hero hero = hero();
        DriedRose rose = new DriedRose() {
            @Override public void execute(Hero owner, String action) { doEquip(owner); }
        };
        rose.identify();
        hero.belongings.backpack.items.add(rose);
        check(BlastAutoClearGear.equipAccessories(hero) && rose.isEquipped(hero),
                "Equip the identified rose into an open accessory slot");

        hero = hero();
        rose = new DriedRose();
        rose.identify();
        hero.belongings.backpack.items.add(rose);
        hero.belongings.artifact = new TimekeepersHourglass();
        hero.belongings.misc = new RingOfAccuracy();
        hero.belongings.ring = new RingOfHaste();
        check(BlastAutoClearGear.equipAccessories(hero) && rose.isEquipped(hero),
                "Use ordinary replacement priority to equip the rose");

        HornOfPlenty horn = new HornOfPlenty();
        hero.belongings.backpack.items.add(horn);
        check(BlastAutoClearGear.equipAccessories(hero) && horn.isEquipped(hero),
                "Other artifacts can still replace an accessory");

        hero = hero();
        CloakOfShadows cloak = new CloakOfShadows();
        HolyTome tome = new HolyTome();
        hero.belongings.artifact = cloak;
        hero.belongings.misc = tome;
        hero.belongings.ring = new RingOfHaste();
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        hero.belongings.backpack.items.add(hourglass);
        check(!BlastAutoClearGear.equipAccessories(hero) && !hourglass.isIdentified()
                        && hero.belongings.artifact == cloak && hero.belongings.misc == tome,
                "Do not temporarily remove either starting artifact before its talent is learned");
        LinkedHashMap<Talent, Integer> talents = new LinkedHashMap<>();
        hero.talents.add(talents);
        talents.put(Talent.LIGHT_READING, 1);
        check(BlastAutoClearGear.equipAccessories(hero) && hourglass.isIdentified()
                        && hero.belongings.artifact == cloak && hero.belongings.misc == tome,
                "Identify through the tome once its talent permits backpack use");
    }

    private static void checkRoseIdentification() {
        Ghost.Quest.reset();
        Hero hero = hero();
        DriedRose rose = new DriedRose();
        hero.belongings.backpack.items.add(rose);
        check(!BlastAutoClearGear.equipAccessories(hero) && !rose.isIdentified(),
                "Wait for the Sad Ghost quest before identifying the rose");

        Bundle quests = new Bundle();
        Bundle ghost = new Bundle();
        ghost.put("spawned", true);
        ghost.put("given", true);
        ghost.put("processed", true);
        quests.put("sadGhost", ghost);
        Ghost.Quest.restoreFromBundle(quests);
        try {
            check(BlastAutoClearGear.equipAccessories(hero) && rose.isIdentified()
                            && !rose.isEquipped(hero) && hero.belongings.backpack.items.contains(rose),
                    "Identify the rose with an open slot and return it to the backpack");

            hero = hero();
            rose = new DriedRose();
            rose.cursed = true;
            CloakOfShadows cloak = new CloakOfShadows();
            cloak.cursed = true;
            RingOfHaste haste = new RingOfHaste();
            RingOfMight might = new RingOfMight();
            might.cursed = true;
            hero.belongings.artifact = cloak;
            hero.belongings.misc = might;
            hero.belongings.ring = haste;
            hero.belongings.backpack.items.add(rose);
            Dungeon.quickslot.setSlot(0, haste);
            Dungeon.quickslot.setSlot(1, rose);
            check(!BlastAutoClearGear.equipAccessories(hero), "Do not equip a cursed rose");
            TestScroll scroll = new TestScroll();
            hero.belongings.backpack.items.add(scroll);
            check(BlastAutoClearGear.cleanse(hero) && scroll.target == cloak,
                    "Cleanse equipped gear ahead of the rose");
            might.cursed = false;
            hero.belongings.backpack.items.add(new TestScroll());
            check(BlastAutoClearGear.cleanse(hero) && !rose.cursed && !rose.isIdentified(),
                    "Use Remove Curse on the prepared rose before identifying it");
            cloak.cursed = true;
            might.cursed = true;
            while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
                hero.belongings.backpack.items.add(new Item());
            }
            check(BlastAutoClearGear.equipAccessories(hero) && rose.isIdentified()
                            && !rose.isEquipped(hero) && hero.belongings.backpack.items.contains(rose)
                            && hero.belongings.artifact == cloak && hero.belongings.misc == might
                            && hero.belongings.ring == haste && Dungeon.quickslot.getItem(0) == haste
                            && Dungeon.quickslot.getItem(1) == rose,
                    "Identify the rose with a full pack through the ring slot and restore the loadout and quickslots");
            check(!BlastAutoClearGear.equipAccessories(hero), "Keep the two cursed accessory slots intact");
        } finally {
            Ghost.Quest.reset();
        }
    }

    private static void checkFullBackpackSwap() {
        Hero hero = hero();
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        hourglass.identify();
        EtherealChains chains = new EtherealChains();
        RingOfHaste haste = new RingOfHaste();
        hero.belongings.artifact = hourglass;
        hero.belongings.misc = chains;
        hero.belongings.ring = haste;
        RingOfWealth wealth = new RingOfWealth();
        hero.belongings.backpack.items.add(wealth);
        while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
            hero.belongings.backpack.items.add(new Item());
        }
        Dungeon.quickslot.setSlot(0, wealth);
        check(BlastAutoClearGear.equipAccessories(hero)
                        && hero.belongings.ring() == haste
                        && hero.belongings.misc() == wealth
                        && hero.belongings.artifact() == chains
                        && hero.belongings.backpack.items.contains(hourglass)
                        && Dungeon.quickslot.getItem(0) == wealth,
                "A preferred ring displaces the weaker of two artifacts even with the backpack full");
        check(!BlastAutoClearGear.equipAccessories(hero), "Keep the resulting accessory loadout stable");
    }

    private static void checkSharedSlotPriority() {
        Hero hero = hero();
        hero.belongings.artifact = new AlchemistsToolkit();
        hero.belongings.ring = new RingOfWealth();
        EtherealChains chains = new EtherealChains();
        RingOfEnergy energy = new RingOfEnergy() {
            @Override public void execute(Hero owner, String action) { doEquip(owner); }
        };
        hero.belongings.backpack.items.add(chains);
        hero.belongings.backpack.items.add(energy);
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.misc() == energy,
                "An open shared slot goes to a preferred ring ahead of a preferred artifact");
        check(!BlastAutoClearGear.equipAccessories(hero), "The artifact cannot take the slot back");

        hero = hero();
        hero.belongings.artifact = new AlchemistsToolkit();
        RingOfHaste haste = new RingOfHaste();
        RingOfAccuracy accuracy = new RingOfAccuracy();
        accuracy.level(5);
        hero.belongings.misc = haste;
        hero.belongings.ring = accuracy;
        HornOfPlenty horn = new HornOfPlenty();
        hero.belongings.backpack.items.add(horn);
        check(BlastAutoClearGear.equipAccessories(hero)
                        && hero.belongings.misc() == horn && hero.belongings.ring() == haste
                        && hero.belongings.backpack.items.contains(accuracy),
                "An artifact takes the weaker eligible ring slot while keeping the preferred ring");

        RingOfArcana arcana = new RingOfArcana();
        hero.belongings.backpack.items.add(arcana);
        check(!BlastAutoClearGear.equipAccessories(hero),
                "A preferred artifact that can gain levels outranks a middle-tier ring");
        horn.transferUpgrade(10);
        horn.cursed = true;
        check(!BlastAutoClearGear.equipAccessories(hero),
                "Preserve the cursed artifact even when the ring scores higher");
        horn.cursed = false;
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.misc() == arcana,
                "The middle-tier ring can reclaim the shared slot once the artifact is maxed");
        check(!BlastAutoClearGear.equipAccessories(hero), "Keep the new loadout stable");
    }

    private static void checkRingFallbacks() {
        Hero hero = hero();
        hero.belongings.artifact = new AlchemistsToolkit();
        hero.belongings.misc = new EtherealChains();

        RingOfArcana arcana = new RingOfArcana() {
            @Override public void execute(Hero owner, String action) { doEquip(owner); }
        };
        RingOfAccuracy accuracy = new RingOfAccuracy() {
            @Override public void execute(Hero owner, String action) { doEquip(owner); }
        };
        accuracy.level(3);
        hero.belongings.backpack.items.add(accuracy);
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.ring() == accuracy,
                "An ordinary uncursed ring can fill an empty slot");

        hero.belongings.backpack.items.add(arcana);
        check(!BlastAutoClearGear.equipAccessories(hero), "A second-tier ring does not replace a filler");
        check(accuracy.doUnequip(hero, true, false), "Free the ring slot");
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.ring() == arcana,
                "Arcana takes an empty slot ahead of a higher-level ordinary ring");

        RingOfForce force = new RingOfForce();
        RingOfMight might = new RingOfMight();
        force.cursed = might.cursed = arcana.cursed = true;
        might.level(3);
        check(BlastAutoClearGear.cleansePriority(hero, arcana)
                        > BlastAutoClearGear.cleansePriority(hero, force)
                        && BlastAutoClearGear.cleansePriority(hero, force) > 0
                        && BlastAutoClearGear.cleansePriority(hero, might) == 0,
                "Cleanse the equipped Arcana and accept same-tier Force over lower-tier Might");

        arcana.cursed = false;
        RingOfWealth wealth = new RingOfWealth();
        hero.belongings.backpack.items.add(wealth);
        check(BlastAutoClearGear.equipAccessories(hero) && hero.belongings.ring() == wealth,
                "A preferred ring can replace a second-tier ring");
    }

    public static void main(String[] args) {
        new Game(GameScene.class, null);
        try {
            checkPickupAndCleansing();
            checkScrollTargetsOneItem();
            checkUnknownScrollArtifactCleansing();
            checkRingCleansingTiers();
            checkMaxedToolkitCharges();
            checkArtifactPriority();
            checkMaxedToolkitFillsVacantSlots();
            checkHourglassIdentification();
            checkOtherAccessoryChoices();
            checkRoseIdentification();
            checkFullBackpackSwap();
            checkSharedSlotPriority();
            checkRingFallbacks();
        } finally {
            BlastSettings.setAutoClear(false);
        }
        System.out.println("BlastAutoClearGearTest passed");
    }
}
