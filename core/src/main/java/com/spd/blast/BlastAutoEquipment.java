package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Light;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.BrokenSeal;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.KindOfWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.Torch;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClassArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.ui.AttackIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Chilling;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Grim;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Lucky;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Projecting;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Vampiric;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Venomous;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Vorpal;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.AntiMagic;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Brimstone;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Camouflage;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Obfuscation;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Swiftness;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Thorns;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTradeItem;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.Bundle;
import com.watabou.utils.Random;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

/** Idle equipment maintenance. */
final class BlastAutoEquipment {

    private static final ThreadLocal<Boolean> automaticItemUse = new ThreadLocal<>();
    private static final double SALE_ADVANTAGE = 1.25;
    private static boolean pendingStrengthCleanup;

    private BlastAutoEquipment() {}

    static void reset() {
        pendingStrengthCleanup = false;
    }

    static boolean isUsingAutomatically() {
        return Boolean.TRUE.equals(automaticItemUse.get());
    }

    private static boolean isCursed(Item item) {
        if (item.cursed) return true;
        if (item instanceof MeleeWeapon) {
            return ((MeleeWeapon) item).hasCurseEnchant();
        }
        return item instanceof Armor && ((Armor) item).hasCurseGlyph();
    }

    private static Alchemize availableAlchemize(Hero hero) {
        if (hero.buff(MagicImmune.class) != null) return null;
        Alchemize spell = hero.belongings.getItem(Alchemize.class);
        return spell != null && spell.quantity() > 0 ? spell : null;
    }

    private enum Pickup { SKIP, KEEP, SELL }

    static boolean canPickup(Hero hero, Item item) {
        return pickup(hero, item) != Pickup.SKIP;
    }

    /** Save the last backpack slot unless the gear can be equipped, sold, or is valuable. */
    static boolean useLastSlot(Hero hero, Item item) {
        if (BlastSettings.autoClear() && item instanceof com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe)
            return true;
        if (!(item instanceof MeleeWeapon || item instanceof Armor)) return true;
        if (pickup(hero, item) == Pickup.SELL || isProtectedEquipment(item)
                || keepForCleansing(hero, item)) return true;
        return isUpgrade(hero, item) || roseSpare(hero, item);
    }

    private static boolean isUpgrade(Hero hero, Item item) {
        if (battlemageResale(hero, item)) return false;
        if (item instanceof MeleeWeapon) {
            MeleeWeapon candidate = (MeleeWeapon) item;
            KindOfWeapon current = hero.belongings.weapon();
            RingOfForce ring = equippedForce(hero);
            if (ring != null && ring.combinedBonus(hero) > 0 && current instanceof MeleeWeapon
                    && !isCursed(current) && canEquip(hero, candidate)) {
                int strength = hero.STR();
                int force = ring.combinedBonus(hero);
                MeleeWeapon worn = (MeleeWeapon) current;
                return forceWeaponScore(candidate, strength, force, false)
                        > forceWeaponScore(worn, strength, force, false)
                        || (hero.heroClass == HeroClass.DUELIST
                        && forceWeaponScore(candidate, strength, force, true)
                        > forceWeaponScore(worn, strength, force, true));
            }
            return betterWeapon(hero, candidate, current);
        }
        return item instanceof Armor && betterArmor(hero, (Armor) item, hero.belongings.armor());
    }

    static boolean canMakeRoom(Hero hero, Item item) {
        if (!isEquipment(item) || hero.belongings.lostInventory()
                || availableAlchemize(hero) == null) return false;
        return spareForPickup(hero, item, pickup(hero, item)) != null;
    }

    private static boolean isEquipment(Item item) {
        return item instanceof MeleeWeapon || item instanceof Armor;
    }

    /** Battlemages keep the chosen weapon, but other saleable melee weapons are loot. */
    private static boolean battlemageResale(Hero hero, Item item) {
        return hero.subClass == HeroSubClass.BATTLEMAGE
                && item instanceof MeleeWeapon
                && !(item instanceof MagesStaff) && !(item instanceof Pickaxe)
                && !item.unique && !item.isEquipped(hero)
                && Shopkeeper.canSell(item);
    }

    /** Find a spare to remove from the main backpack before pickup. */
    private static Item spareForPickup(Hero hero, Item item, Pickup decision) {
        Bag backpack = hero.belongings.backpack;
        if (backpack.items.size() != backpack.capacity()) return null;
        Item upgrade = decision == Pickup.KEEP
                && (isUpgrade(hero, item) || keepForCleansing(hero, item)) ? item : null;
        if (upgrade == null && decision != Pickup.SELL) return null;

        for (Item spare : backpack.items) {
            if (canSellSpare(hero, spare, upgrade)) return spare;
        }
        return null;
    }

    /** Reserve space only during native pickup, so failed pickups leave the inventory intact. */
    static boolean pickUp(Hero hero, Item item) {
        if (!isEquipment(item) || hero.belongings.lostInventory()) return item.doPickUp(hero);
        Alchemize spell = availableAlchemize(hero);
        if (spell == null) return item.doPickUp(hero);

        Pickup decision = pickup(hero, item);
        Bag backpack = hero.belongings.backpack;
        Item spare = spareForPickup(hero, item, decision);
        int slot = -1;
        if (spare != null) {
            slot = Dungeon.quickslot.getSlot(spare);
            spare.detachAll(backpack);
        }
        if (!item.doPickUp(hero)) {
            if (spare != null) {
                if (!spare.collect(backpack)) {
                    throw new IllegalStateException("Could not restore spare after failed pickup");
                }
                if (slot >= 0) Dungeon.quickslot.setSlot(slot, spare);
            }
            return false;
        }

        // Accumulate ordinary resale loot while there is room. Cursed gear is sold immediately.
        if (spare != null || (decision == Pickup.SELL && isCursed(item))) {
            Item upgrade = decision == Pickup.KEEP ? item : null;
            ArrayList<Item> batch = saleBatch(hero, upgrade);
            if (decision == Pickup.SELL && !batch.contains(item)) batch.add(item);
            sellBatch(hero, spell, batch, spare);
        }
        return true;
    }

    private static Pickup pickup(Hero hero, Item item) {
        if (!(item instanceof MeleeWeapon || item instanceof Armor)) return Pickup.SKIP;
        boolean canSell = !hero.belongings.lostInventory() && availableAlchemize(hero) != null
                && Shopkeeper.canSell(item);
        if (battlemageResale(hero, item)) return canSell ? Pickup.SELL : Pickup.SKIP;
        if (isCursed(item)) {
            if (keepForCleansing(hero, item)) return Pickup.KEEP;
            return canSell ? Pickup.SELL : Pickup.SKIP;
        }
        if (roseSpare(hero, item)) return Pickup.KEEP;
        if (item instanceof MeleeWeapon && equippedForce(hero) != null && isUpgrade(hero, item))
            return Pickup.KEEP;
        if (canSell && isPlainDowngrade(hero, item)) return Pickup.SELL;
        if (worthPickingWithoutAlchemize(
                item, hero.belongings, hero.belongings.armor(), hero.STR())) return Pickup.KEEP;
        return canSell && isSaleCandidate(hero, item) ? Pickup.SELL : Pickup.SKIP;
    }

    static boolean blocksCursedPickup(Hero hero, Item item) {
        return (item instanceof MeleeWeapon || item instanceof Armor) && isCursed(item)
                && pickup(hero, item) == Pickup.SKIP;
    }

    private static boolean keepForCleansing(Hero hero, Item item) {
        return BlastSettings.autoClear() && canCleanseUpgrade(hero, item);
    }

    static boolean canCleanseUpgrade(Hero hero, Item item) {
        if (!item.cursed || item.isEquipped(hero) || battlemageResale(hero, item)) return false;
        if (item instanceof MeleeWeapon) {
            MeleeWeapon weapon = (MeleeWeapon) item;
            return weapon.enchantment != null && !weapon.hasCurseEnchant()
                    && betterWeapon(hero, weapon, hero.belongings.weapon(), true);
        }
        if (item instanceof Armor) {
            Armor armor = (Armor) item;
            return armor.glyph != null && !armor.hasCurseGlyph()
                    && betterArmor(hero, armor, hero.belongings.armor(), true);
        }
        return false;
    }

    /** Outside auto-clear, cursed gear is collected only for resale. */
    static boolean canPickup(Item item, boolean alchemizeAvailable) {
        if (!(item instanceof MeleeWeapon || item instanceof Armor)) return false;
        return !isCursed(item) || (alchemizeAvailable && Shopkeeper.canSell(item));
    }

    /**
     * Without Alchemize, only collect valuable effects or equipment that adds a
     * real option beyond the gear already worn or carried. A currently wearable
     * candidate is not blocked by an unusably heavy item in the backpack.
     */
    static boolean worthPickingWithoutAlchemize(Item candidate, Iterable<Item> owned,
                                                 Armor equippedArmor, int strength) {
        if (isCursed(candidate)) return false;
        if (isProtectedEquipment(candidate)) return true;
        if (candidate instanceof MeleeWeapon) {
            MeleeWeapon weapon = (MeleeWeapon) candidate;
            boolean wearable = weapon.STRReq(weapon.trueLevel()) <= strength;
            double score = weaponScore(weapon, strength);
            for (Item item : owned) {
                if (!(item instanceof MeleeWeapon) || isCursed(item)) continue;
                MeleeWeapon other = (MeleeWeapon) item;
                if (wearable && other.STRReq(other.trueLevel()) > strength) continue;
                if (weaponAtLeastAsGood(other, weapon, strength)
                        || weaponScore(other, strength) >= SALE_ADVANTAGE * score) return false;
            }
            return true;
        }
        if (candidate instanceof Armor) {
            Armor armor = (Armor) candidate;
            BrokenSeal seal = equippedArmor == null ? null : equippedArmor.checkSeal();
            boolean wearable = canWearArmor(armor, strength, seal);
            int rating = armorRatingWithSeal(armor, seal);
            for (Item item : owned) {
                if (!(item instanceof Armor) || isCursed(item)) continue;
                Armor other = (Armor) item;
                BrokenSeal otherSeal = other == equippedArmor || other.checkSeal() != null
                        ? null : seal;
                if (wearable && !canWearArmor(other, strength, otherSeal)) continue;
                int otherRating = other == equippedArmor
                        ? armorRating(other) : armorRatingWithSeal(other, otherSeal);
                if (otherRating >= rating) return false;
            }
            return true;
        }
        return false;
    }

    static boolean isSaleCandidate(Hero hero, Item item) {
        if (hero.subClass == HeroSubClass.BATTLEMAGE && item instanceof MeleeWeapon)
            return battlemageResale(hero, item);
        if (item instanceof Armor) {
            Armor worn = hero.belongings.armor();
            return isRedundant(item, worn, hero.STR())
                    || hasStrongerArmorWithSameGlyph(hero, (Armor) item, worn);
        }
        return item instanceof MeleeWeapon
                && !(equippedForce(hero) != null && isUpgrade(hero, item))
                && (isRedundant(item, hero.belongings.weapon(), hero.STR())
                    || isPlainDowngrade(hero, item));
    }

    /** Plain spares can be sold after the same comparison used for equipping. */
    private static boolean isPlainDowngrade(Hero hero, Item item) {
        if (!(item instanceof MeleeWeapon)) return false;
        MeleeWeapon spare = (MeleeWeapon) item;
        KindOfWeapon equipped = hero.belongings.weapon();
        if (!(equipped instanceof MeleeWeapon) || spare.trueLevel() != 0 || spare.unique
                || spare.enchantment != null || spare.augment != Weapon.Augment.NONE
                || spare.masteryPotionBonus) return false;
        MeleeWeapon worn = (MeleeWeapon) equipped;
        return spare.tier <= worn.tier
                && (spare.tier == 1 || (weaponReach(spare) <= weaponReach(worn)
                    && weaponDelay(spare) >= weaponDelay(worn)))
                && betterWeapon(hero, worn, spare);
    }

    /** Explain the two failed routes for floor gear already rejected by pickup(). */
    static String pickupRejection(Hero hero, Item item) {
        if (!(item instanceof MeleeWeapon || item instanceof Armor)) return null;
        String sale;
        if (hero.belongings.lostInventory()) sale = "lost-inventory";
        else if (availableAlchemize(hero) == null) sale = "no-usable-alchemize";
        else if (!Shopkeeper.canSell(item)) sale = "cannot-sell";
        else sale = "not-redundant-vs-equipped";
        String reason = "keep=" + (isCursed(item) ? "cursed" : "owned-equal-or-better")
                + " sell=" + sale;
        if (item instanceof Armor) {
            Armor worn = hero.belongings.armor();
            BrokenSeal seal = worn == null ? null : worn.checkSeal();
            reason += " defense=" + armorRatingWithSeal((Armor) item, seal)
                    + " equipped-defense=" + (worn == null ? "-" : armorRating(worn));
        }
        return reason;
    }

    /** Estimate the damage dealt over three representative melee engagements. */
    static double weaponScore(MeleeWeapon weapon, int strength) {
        return engagementScore(weaponDamage(weapon, strength), weaponDelay(weapon),
                weapon.ACC, weaponReach(weapon));
    }

    static double engagementScore(double damage, double delay, double accuracy, int reach) {
        // SPD rolls accuracy and evasion independently. Set reference evasion to
        // the hero's unmodified accuracy, so a weapon at 1x accuracy hits 50%.
        double hit = accuracy <= 1 ? accuracy / 2 : 1 - 0.5 / accuracy;
        // Adjacent short fight (50%), two-cell short fight (30%), and
        // three-cell sustained fight (20%). The reference enemy closes one cell per turn.
        int nearOpening = Math.min(reach, 2) - 1;
        int farOpening = Math.min(reach, 3) - 1;
        double turns = 0.5 * 3 + 0.3 * (3 + nearOpening) + 0.2 * (6 + farOpening);
        return damage * hit * turns / delay;
    }

    private static double weaponDamage(MeleeWeapon weapon, int strength) {
        int level = weapon.trueLevel();
        double min = weapon.augment.damageFactor(weapon.min(level));
        double max = weapon.augment.damageFactor(weapon.max(level));
        double excessStrength = Math.max(0, strength - weapon.STRReq(level)) * 0.5;
        return (min + max) * 0.5 + excessStrength;
    }

    private static double weaponDelay(MeleeWeapon weapon) {
        return weapon.augment.delayFactor(weapon.DLY);
    }

    private static int weaponReach(MeleeWeapon weapon) {
        return Math.max(1, weapon.RCH) + (weapon.enchantment instanceof Projecting ? 1 : 0);
    }

    static int armorRating(Armor armor) {
        return armorRatingAtLevel(armor, armor.trueLevel());
    }

    /** Keep only selected high-value magical effects and augmented equipment. */
    static boolean isProtectedEquipment(Item item) {
        if (item instanceof MeleeWeapon) {
            MeleeWeapon weapon = (MeleeWeapon) item;
            return weapon.augment != Weapon.Augment.NONE
                    || weapon.enchantment instanceof Grim
                    || weapon.enchantment instanceof Chilling
                    || weapon.enchantment instanceof Venomous
                    || weapon.enchantment instanceof Vorpal
                    || weapon.enchantment instanceof Vampiric
                    || weapon.enchantment instanceof Projecting
                    || weapon.enchantment instanceof Lucky;
        }
        if (item instanceof Armor) {
            Armor armor = (Armor) item;
            return armor instanceof ClassArmor || armor.checkSeal() != null
                    || armor.augment != Armor.Augment.NONE || isProtectedGlyph(armor.glyph);
        }
        return false;
    }

    private static boolean isProtectedGlyph(Armor.Glyph glyph) {
        return glyph instanceof Swiftness || glyph instanceof Camouflage
                || glyph instanceof Obfuscation || glyph instanceof Brimstone
                || glyph instanceof AntiMagic || glyph instanceof Thorns;
    }

    /** Automatic transfer must not discard a selected valuable inscription. */
    static boolean wouldLoseProtectedClassGlyph(ClassArmor source, Armor replacement) {
        if (!isProtectedGlyph(source.glyph)) return false;
        if (replacement.glyph != null
                && source.glyph.getClass() == replacement.glyph.getClass()) return false;
        return replacement.glyph != null || source.checkSeal() == null
                || !source.checkSeal().canTransferGlyph();
    }

    static boolean hasGlyphConflict(Armor current, Armor replacement) {
        return current != null && current.glyph != null && replacement.glyph != null
                && current.glyph.getClass() != replacement.glyph.getClass();
    }

    /** Recognize duplicates and equipment with no advantage worth a backpack slot. */
    private static boolean weaponAtLeastAsGood(MeleeWeapon superior, MeleeWeapon inferior, int strength) {
        return weaponDamage(superior, strength) >= weaponDamage(inferior, strength)
                && weaponDelay(superior) <= weaponDelay(inferior)
                && superior.ACC >= inferior.ACC && weaponReach(superior) >= weaponReach(inferior);
    }

    /** Keep protected gear; ordinary spare armor can be sold even at equal defense. */
    static boolean isRedundant(Item candidate, Item equipped, int strength) {
        if (isProtectedEquipment(candidate)) return false;
        if (candidate instanceof MeleeWeapon && equipped instanceof MeleeWeapon) {
            MeleeWeapon worn = (MeleeWeapon) equipped;
            MeleeWeapon spare = (MeleeWeapon) candidate;
            if (isCursed(worn) || (worn.STRReq(worn.trueLevel()) > strength
                    && spare.STRReq(spare.trueLevel()) <= strength)) return false;
            return weaponScore(worn, strength) >= SALE_ADVANTAGE * weaponScore(spare, strength)
                    || (worn.getClass() == spare.getClass() && spare.enchantment == null
                        && weaponAtLeastAsGood(worn, spare, strength));
        }
        if (candidate instanceof Armor && equipped instanceof Armor) {
            return armorRating((Armor) equipped) >= armorRating((Armor) candidate);
        }
        return false;
    }

    private static int armorRatingAtLevel(Armor armor, int level) {
        return armor.DRMin(level) + armor.DRMax(level);
    }

    /** A transferred upgraded warrior seal adds one real level to the new armor. */
    private static int armorLevelWithSeal(Armor armor, BrokenSeal seal) {
        return armor.trueLevel() + (seal != null && seal.level() > 0 ? 1 : 0);
    }

    static int armorRatingWithSeal(Armor armor, BrokenSeal seal) {
        return armorRatingAtLevel(armor, armorLevelWithSeal(armor, seal));
    }

    private static boolean canEquip(Hero hero, MeleeWeapon weapon) {
        // Hero.STR() includes equipped Ring of Might and all active strength bonuses.
        return !isCursed(weapon) && weapon.STRReq(weapon.trueLevel()) <= hero.STR();
    }

    static boolean canWearArmor(Armor armor, int strength, BrokenSeal seal) {
        return !isCursed(armor) && armor.STRReq(armorLevelWithSeal(armor, seal)) <= strength;
    }

    /** After all strength potions, sell only unusable unprotected equipment. */
    static boolean isUnwearableForSale(Item item, int strength) {
        if (isProtectedEquipment(item)) return false;
        if (item instanceof MeleeWeapon) {
            MeleeWeapon weapon = (MeleeWeapon) item;
            return weapon.STRReq(weapon.trueLevel()) > strength;
        }
        if (item instanceof Armor) {
            Armor armor = (Armor) item;
            return armor.STRReq(armor.trueLevel()) > strength;
        }
        return false;
    }

    private static boolean canSellSpare(Hero hero, Item spare, Item upgrade) {
        if (hero.subClass == HeroSubClass.BATTLEMAGE && spare instanceof MeleeWeapon)
            return battlemageResale(hero, spare);
        return isEquipment(spare) && !spare.isEquipped(hero) && !keepForCleansing(hero, spare)
                && !(spare instanceof MeleeWeapon && equippedForce(hero) != null && isUpgrade(hero, spare))
                && !roseWeapon(hero, spare)
                && (isSaleCandidate(hero, spare) || isRedundant(spare, upgrade, hero.STR()))
                && Shopkeeper.canSell(spare);
    }

    private static ArrayList<Item> saleBatch(Hero hero, Item upgrade) {
        ArrayList<Item> batch = new ArrayList<>();
        for (Item spare : hero.belongings.backpack.items) {
            if (spare == upgrade) continue;
            if (canSellSpare(hero, spare, upgrade)) batch.add(spare);
        }
        return batch;
    }

    /** Existing strength bonuses are already reflected in Hero.STR(). */
    private static boolean increasesStrength(Item item) {
        return item.quantity() > 0 && (item instanceof PotionOfStrength
                || (item instanceof RingOfMight && !item.cursed && item.trueLevel() >= 0));
    }

    private static boolean hasStrengthSource(Hero hero) {
        for (Item item : hero.belongings) {
            if (!item.isEquipped(hero) && increasesStrength(item)) return true;
        }
        // Include unopened heaps and shop stock: a strength source need not be visible yet.
        for (Heap heap : Dungeon.level.heaps.valueList()) {
            for (Item item : heap.items) {
                if (increasesStrength(item)) return true;
            }
        }
        return false;
    }

    static Item spareForChasm(Hero hero) {
        Armor wornArmor = hero.belongings.armor();
        BrokenSeal seal = wornArmor == null ? null : wornArmor.checkSeal();
        Item accessory = null;
        Item ringToDefer = null;
        Item cursedGearToDefer = null;
        Item equipmentToDefer = null;
        Bag backpack = hero.belongings.backpack;
        boolean autoClear = BlastSettings.autoClear();
        boolean canDefer = autoClear && backpack.items.size() >= backpack.capacity()
                && !BlastAutoClear.returning(hero);
        boolean canDeferCursedGear = canDefer && BlastAutoClearGear.removeCurseScroll(hero) == null;
        Boolean strengthSource = null;
        int strength = hero.STR();
        for (Item item : backpack.items) {
            if (item.quantity() != 1 || item.isEquipped(hero) || item.unique
                    || Dungeon.quickslot.contains(item)) continue;
            // Protected effects restrict sales, but need not prevent a reversible next-floor
            // transfer when auto-clear has no space. Keep upgrades and imminent cleansing.
            if (canDefer && equipmentToDefer == null && canDeferEquipment(hero, item))
                equipmentToDefer = item;
            if (autoClear && BlastAutoClearGear.deferRing(item)) {
                if (canDefer && (!item.cursed || canDeferCursedGear) && ringToDefer == null) ringToDefer = item;
                continue;
            }
            if (autoClear && isCursed(item)) {
                if (canDeferCursedGear && cursedGearToDefer == null
                        && BlastAutoClearGear.valuableCursedGear(hero, item)) {
                    cursedGearToDefer = item;
                }
                continue;
            }
            if (!(isEquipment(item) || item instanceof Ring)) continue;
            if (roseWeapon(hero, item)) continue;
            if (isSaleCandidate(hero, item)) return item;
            if (isProtectedEquipment(item)) continue;
            if (isEquipment(item)) {
                if (isCursed(item)) return item;
                // Ordinary gear too heavy for this floor can be recovered below.
                // Upgrade level does not matter: the native throw preserves it.
                boolean tooHeavy = item instanceof MeleeWeapon
                        ? ((MeleeWeapon) item).STRReq(item.trueLevel()) > strength
                        : wornArmor != null && !canWearArmor((Armor) item, strength, seal);
                if (tooHeavy) {
                    if (strengthSource == null) strengthSource = hasStrengthSource(hero);
                    if (!strengthSource) return item;
                }
                // Keep usable upgrades and strength-blocked gear when a strength source exists.
                if (!tooHeavy && !isUpgrade(hero, item)) return item;
            } else if (!autoClear) {
                if (accessory == null && !increasesStrength(item)) accessory = item;
            } else if (accessory == null
                    || BlastAutoClearGear.ringPriority(item) < BlastAutoClearGear.ringPriority(accessory)) {
                accessory = item;
            }
        }
        if (equipmentToDefer != null) return equipmentToDefer;
        if (ringToDefer != null) return ringToDefer;
        return accessory != null ? accessory : cursedGearToDefer;
    }

    /** Last-resort equipment candidate. Called only for eligible, unequipped main-pack items. */
    private static boolean canDeferEquipment(Hero hero, Item item) {
        if (!isEquipment(item) || item instanceof ClassArmor
                || (item instanceof Armor && ((Armor) item).checkSeal() != null)
                || roseSpare(hero, item) || isUpgrade(hero, item)) return false;
        return !keepForCleansing(hero, item) || BlastAutoClearGear.removeCurseScroll(hero) == null;
    }

    private static boolean hasStrongerArmorWithSameGlyph(Hero hero, Armor spare, Armor worn) {
        return worn != null
                && !(spare instanceof ClassArmor) && spare.checkSeal() == null
                && spare.augment == worn.augment
                && spare.glyph != null && worn.glyph != null
                && spare.glyph.getClass() == worn.glyph.getClass()
                && canWearArmor(worn, hero.STR(), null)
                && armorRatingWithSeal(spare, worn.checkSeal()) < armorRating(worn);
    }

    private static void sellBatch(Hero hero, Alchemize spell, ArrayList<Item> batch, Item detached) {
        int gold = detached == null ? 0 : detached.value();
        for (Item item : batch) {
            gold += item.value();
            item.detachAll(hero.belongings.backpack);
        }
        // Match native trade timing and pay out the batch as a single gold pickup.
        hero.spend(-hero.cooldown());
        new Gold(gold).doPickUp(hero);
        spell.detach(hero.belongings.backpack);
        Sample.INSTANCE.play(Assets.Sounds.TELEPORT);
        Catalog.countUse(Alchemize.class);
        int count = batch.size() + (detached == null ? 0 : 1);
        BlastLog.debug("auto-gear action=sell count=" + count + " gold=" + gold);
        // Match Alchemize's native one-in-eight scroll talent chance.
        if (Random.Float() < 1f / 8f) {
            Talent.onScrollUsed(hero, hero.pos, 1f, Alchemize.class);
        }
    }

    static void useAutomatically(Hero hero, Item item, String action) {
        useAutomatically(() -> {
            item.execute(hero, action);
            return true;
        });
    }

    static boolean useAutomatically(BooleanSupplier action) {
        automaticItemUse.set(true);
        try {
            return action.getAsBoolean();
        } finally {
            automaticItemUse.remove();
        }
    }

    static boolean lightTorch(Hero hero, boolean safeHere) {
        if (!safeHere || Dungeon.level.viewDistance >= Light.DISTANCE
                || hero.viewDistance >= Light.DISTANCE || hero.buff(Light.class) != null
                || BlastAutoPlay.hasVisibleEnemy(hero)) return false;
        Torch torch = hero.belongings.getItem(Torch.class);
        if (torch == null || torch.quantity() <= 0) return false;

        useAutomatically(hero, torch, Torch.AC_LIGHT);
        BlastLog.debug("auto-torch action=light");
        return true;
    }

    private static boolean drinkStrength(Hero hero) {
        PotionOfStrength potion = hero.belongings.getItem(PotionOfStrength.class);
        if (potion == null || potion.quantity() <= 0) return false;
        int previousStrength = hero.STR();
        useAutomatically(hero, potion, Potion.AC_DRINK);
        if (hero.STR() <= previousStrength) {
            throw new IllegalStateException("Automatic strength potion did not raise strength");
        }
        pendingStrengthCleanup = true;
        return true;
    }

    static Potion potionForSpace(Hero hero) {
        Bag backpack = hero.belongings.backpack;
        if (backpack.items.size() < backpack.capacity()) return null;
        Potion best = null;
        for (Item item : backpack.items) {
            if (!(item instanceof Potion) || item instanceof PotionOfStrength || item instanceof PotionOfLevitation
                    || item.quantity() <= 0 || Dungeon.quickslot.contains(item)) continue;
            if (best == null || item.quantity() < best.quantity()) best = (Potion) item;
        }
        return best;
    }

    static boolean sellSpares(Hero hero, Shopkeeper shop) {
        return sellSpares(hero, shop, null);
    }

    /** Preview exactly the same sale candidates without consuming the cleanup flag. */
    static boolean hasSellableSpares(Hero hero) {
        return !hero.belongings.lostInventory() && !saleBatchForCleanup(hero, null).isEmpty();
    }

    private static ArrayList<Item> saleBatchForCleanup(Hero hero, Item chasmSpare) {
        ArrayList<Item> batch = saleBatch(hero, null);
        if (BlastSettings.autoClear()) {
            boolean hasScroll = BlastAutoClearGear.removeCurseScroll(hero) != null;
            for (Item item : hero.belongings.backpack.items) {
                if (item != chasmSpare && item instanceof Ring
                        && BlastAutoClearGear.redundantRing(hero, (Ring) item)
                        && Shopkeeper.canSell(item)) batch.add(item);
            }
            for (Item item : hero.belongings) {
                if (item == chasmSpare || item.isEquipped(hero) || Dungeon.quickslot.contains(item)
                        || !isCursed(item) || batch.contains(item)) continue;
                boolean saleCandidate = isEquipment(item) || (item instanceof Wand && !hasScroll)
                        || (item instanceof Ring && !BlastAutoClearGear.deferRing(item));
                if (saleCandidate && !BlastAutoClearGear.valuableCursedGear(hero, item)
                        && Shopkeeper.canSell(item)) batch.add(item);
            }
        }
        if (pendingStrengthCleanup) {
            int strength = hero.STR();
            for (Item item : hero.belongings.backpack.items) {
                if (item != chasmSpare && !item.isEquipped(hero) && !keepForCleansing(hero, item)
                        && !roseWeapon(hero, item)
                        && isUnwearableForSale(item, strength)
                        && Shopkeeper.canSell(item) && !batch.contains(item)) batch.add(item);
            }
        }
        if (BlastSettings.autoClear() && batch.stream().noneMatch(hero.belongings.backpack.items::contains)) {
            Potion potion = potionForSpace(hero);
            if (potion != null && Shopkeeper.canSell(potion)) batch.add(potion);
        }
        return batch;
    }

    /** Preserve the selected chasm spare from the post-strength clearance sale. */
    static boolean sellSpares(Hero hero, Shopkeeper shop, Item chasmSpare) {
        if (hero.belongings.lostInventory()) return false;
        Alchemize spell = shop == null ? availableAlchemize(hero) : null;
        if (shop == null && spell == null) return false;
        ArrayList<Item> batch = saleBatchForCleanup(hero, chasmSpare);
        pendingStrengthCleanup = false;
        if (batch.isEmpty()) return false;
        if (shop != null) {
            int gold = Dungeon.gold;
            for (Item item : batch) WndTradeItem.sell(item, shop);
            if (BlastSettings.debugLog()) {
                Bundle data = new Bundle();
                data.put("action", "sell");
                data.put("count", batch.size());
                data.put("gold_received", Dungeon.gold - gold);
                BlastLog.debug("auto-shop", data);
            }
        } else {
            sellBatch(hero, spell, batch, null);
        }
        return true;
    }

    private static boolean betterWeapon(Hero hero, MeleeWeapon candidate, KindOfWeapon current) {
        return betterWeapon(hero, candidate, current, false);
    }

    private static boolean betterWeapon(Hero hero, MeleeWeapon candidate, KindOfWeapon current,
                                        boolean afterCleansing) {
        if ((!afterCleansing && isCursed(candidate))
                || candidate.STRReq(candidate.trueLevel()) > hero.STR()) return false;
        if (current == null) return true;
        if (!(current instanceof MeleeWeapon) || isCursed(current)) return false;
        MeleeWeapon worn = (MeleeWeapon) current;
        int strength = hero.STR();
        return weaponScore(candidate, strength) > weaponScore(worn, strength);
    }

    /** Same scoring scale for a weapon, bare fists, and a weapon held in Brawler's Stance. */
    static double forceWeaponScore(MeleeWeapon weapon, int strength, int force, boolean stance) {
        if (weapon == null || stance) {
            float damage = BlastAutoCombat.forceUnarmedAverageDamage(strength, force, stance);
            float delay = 1f;
            int reach = 1;
            if (weapon != null) {
                damage = weapon.augment.damageFactor(damage);
                delay = weapon.augment.delayFactor(delay);
                if (weapon.enchantment instanceof Projecting) reach++;
            }
            return engagementScore(damage, delay, 1, reach);
        }
        float bonus = BlastAutoCombat.forceAverageDamage(force, weapon.tier);
        return engagementScore(weaponDamage(weapon, strength) + weapon.augment.damageFactor(bonus),
                weaponDelay(weapon), weapon.ACC, weaponReach(weapon));
    }

    /** The stance has a 50-turn recharge penalty; require a meaningful advantage to switch. */
    static boolean preferBrawlerStance(boolean active, double armed, double stance) {
        return active ? armed <= stance * 1.05 : stance > armed * 1.05;
    }

    private static RingOfForce equippedForce(Hero hero) {
        if (hero.belongings.ring() instanceof RingOfForce) return (RingOfForce) hero.belongings.ring();
        if (hero.belongings.misc() instanceof RingOfForce) return (RingOfForce) hero.belongings.misc();
        return null;
    }

    private static void setBrawlerStance(Hero hero, boolean enabled) {
        RingOfForce.BrawlersStance stance = hero.buff(RingOfForce.BrawlersStance.class);
        // Native ability is free: preserve its reset and minimum penalty, omit only the animation.
        if (enabled) {
            Buff.affect(hero, RingOfForce.BrawlersStance.class).reset();
        } else {
            if (stance == null || !stance.active) throw new IllegalStateException("Inactive brawler stance");
            stance.active = false;
        }
        BuffIndicator.refreshHero();
        AttackIndicator.updateState();
        BlastLog.debug("auto-gear action=brawler-stance active=" + enabled);
    }

    private static boolean equipForceWeapon(Hero hero, RingOfForce ring) {
        // Do not change a permanent loadout because of temporary magic suppression.
        if (hero.buff(MagicImmune.class) != null) return false;
        KindOfWeapon worn = hero.belongings.weapon();
        if (worn != null && (!(worn instanceof MeleeWeapon) || isCursed(worn))) return false;
        MeleeWeapon current = (MeleeWeapon) worn;
        int strength = hero.STR();
        int force = ring.combinedBonus(hero);
        if (force <= 0) return false;

        boolean duelist = hero.heroClass == HeroClass.DUELIST;
        MeleeWeapon armed = current;
        double armedScore = current == null ? 0 : forceWeaponScore(current, strength, force, false);
        MeleeWeapon stanceWeapon = current;
        double stanceScore = forceWeaponScore(current, strength, force, true);
        for (MeleeWeapon candidate : hero.belongings.getAllItems(MeleeWeapon.class)) {
            if (candidate.isEquipped(hero) || !canEquip(hero, candidate)) continue;
            double score = forceWeaponScore(candidate, strength, force, false);
            if (score > armedScore) {
                armed = candidate;
                armedScore = score;
            }
            if (duelist) {
                score = forceWeaponScore(candidate, strength, force, true);
                if (score > stanceScore) {
                    stanceWeapon = candidate;
                    stanceScore = score;
                }
            }
        }

        if (duelist) {
            // Keep a weapon available for its ability and its stance enchantment/augment.
            // When empty-handed, prefer the best ordinary weapon on equal stance scores.
            if (stanceWeapon == null && armed != null
                    && forceWeaponScore(armed, strength, force, true) >= stanceScore) {
                stanceWeapon = armed;
            }
            RingOfForce.BrawlersStance stance = hero.buff(RingOfForce.BrawlersStance.class);
            boolean active = stance != null && stance.active;
            boolean useStance = preferBrawlerStance(active, armedScore, stanceScore);
            MeleeWeapon best = useStance ? stanceWeapon : armed;
            if (best != null && best != current) return equipWeapon(hero, best);
            if (useStance != active) setBrawlerStance(hero, useStance);
            // No actor time was spent by the toggle; continue normal idle processing.
            return false;
        }

        double unarmed = forceWeaponScore(null, strength, force, false);
        if (current == null && unarmed >= armedScore) return false;
        if (current != null && unarmed > armedScore
                && hero.belongings.backpack.canHold(current)) {
            if (!current.doUnequip(hero, true)) {
                throw new IllegalStateException("Eligible force-ring weapon failed to unequip");
            }
            BlastLog.debug("auto-gear action=unequip-for-force item=" + current.getClass().getSimpleName());
            return true;
        }
        return armed != null && armed != current && equipWeapon(hero, armed);
    }

    private static boolean equipBetterWeapon(Hero hero) {
        if (hero.subClass == HeroSubClass.BATTLEMAGE) {
            // Ordinary auto-play preserves manual choices; auto-clear uses only the staff.
            KindOfWeapon current = hero.belongings.weapon();
            if (!BlastSettings.autoClear() || current instanceof MagesStaff
                    || (current != null && isCursed(current))) return false;
            for (MagesStaff staff : hero.belongings.getAllItems(MagesStaff.class)) {
                if (canEquip(hero, staff)) return equipWeapon(hero, staff);
            }
            return false;
        }
        RingOfForce force = equippedForce(hero);
        if (force != null && force.combinedBonus(hero) > 0) return equipForceWeapon(hero, force);
        KindOfWeapon current = hero.belongings.weapon();
        MeleeWeapon best = null;
        for (MeleeWeapon candidate : hero.belongings.getAllItems(MeleeWeapon.class)) {
            if (candidate.isEquipped(hero)
                    || !betterWeapon(hero, candidate, best != null ? best : current)) continue;
            best = candidate;
        }
        return best != null && equipWeapon(hero, best);
    }

    private static boolean equipWeapon(Hero hero, MeleeWeapon best) {
        if (!best.doEquip(hero)) {
            throw new IllegalStateException("Eligible weapon upgrade failed to equip");
        }
        BlastLog.debug("auto-gear action=equip item=" + best.getClass().getSimpleName());
        return true;
    }

    /** Transfer the seal before equipping to avoid the native yes/no dialog. */
    private static boolean equipArmorWithSeal(Hero hero, Armor current, Armor next) {
        BrokenSeal seal = current == null ? null : current.checkSeal();
        if (seal == null) return next.doEquip(hero);
        if (next.checkSeal() != null) {
            throw new IllegalStateException("Cannot transfer warrior seal onto sealed armor");
        }

        Armor.Glyph originalSealGlyph = seal.getGlyph();
        Armor.Glyph originalOldGlyph = current.glyph;
        Armor.Glyph originalNextGlyph = next.glyph;
        boolean preserveOldGlyph = hasGlyphConflict(current, next);

        // Detaching a seal may erase its old armor's inscription when runic
        // transference is unlocked. Clear the seal's glyph FIRST on conflict.
        if (preserveOldGlyph) seal.setGlyph(null);
        if (current.detachSeal() != seal) {
            throw new IllegalStateException("Warrior seal detached unexpectedly");
        }

        next.affixSeal(seal);
        if (preserveOldGlyph) {
            // Keep the destination glyph and record it on the transferred seal.
            next.inscribe(originalNextGlyph);
            if (current.glyph != originalOldGlyph || next.glyph != originalNextGlyph) {
                throw new IllegalStateException("Conflicting armor glyph was overwritten");
            }
        }
        if (next.doEquip(hero)) return true;

        // A failed equip must restore both pieces of armor and the original seal glyph.
        if (next.detachSeal() != seal) {
            throw new IllegalStateException("Could not restore seal after failed equip");
        }
        next.inscribe(originalNextGlyph);
        seal.setGlyph(originalSealGlyph);
        current.affixSeal(seal);
        return false;
    }

    private static boolean betterArmor(Hero hero, Armor candidate, Armor current) {
        return betterArmor(hero, candidate, current, false);
    }

    private static boolean betterArmor(Hero hero, Armor candidate, Armor current,
                                       boolean afterCleansing) {
        BrokenSeal seal = current == null ? null : current.checkSeal();
        return !(candidate instanceof ClassArmor)
                && (afterCleansing || !isCursed(candidate))
                && candidate.STRReq(armorLevelWithSeal(candidate, seal)) <= hero.STR()
                && (current == null || !isCursed(current))
                && (seal == null || candidate.checkSeal() == null)
                && (!(current instanceof ClassArmor)
                    || !wouldLoseProtectedClassGlyph((ClassArmor) current, candidate))
                && (current == null || armorRatingWithSeal(candidate, seal) > armorRating(current));
    }

    private static boolean equipBetterArmor(Hero hero) {
        Armor current = hero.belongings.armor();
        if (current != null && isCursed(current)) return false;
        BrokenSeal seal = current == null ? null : current.checkSeal();

        // A crown-upgraded ClassArmor carries the hero's active armor ability.
        // Recover existing saves where auto-play previously replaced it with
        // ordinary armor, then transfer the ordinary armor's stats next turn.
        if (!(current instanceof ClassArmor)) {
            ClassArmor classArmor = hero.belongings.getItem(ClassArmor.class);
            if (classArmor != null && classArmor != current
                    && canWearArmor(classArmor, hero.STR(), seal)
                    && (seal == null || classArmor.checkSeal() == null)) {
                if (!equipArmorWithSeal(hero, current, classArmor)) {
                    throw new IllegalStateException("Could not restore hero ability armor");
                }
                return true;
            }
        }

        int currentRating = current == null ? Integer.MIN_VALUE : armorRating(current);
        Armor best = null;
        int bestRating = currentRating;
        for (Armor candidate : hero.belongings.getAllItems(Armor.class)) {
            if (candidate.isEquipped(hero) || !betterArmor(hero, candidate, current)) continue;
            int rating = armorRatingWithSeal(candidate, seal);
            if (rating > bestRating) {
                best = candidate;
                bestRating = rating;
            }
        }
        if (best == null) return false;
        if (current instanceof ClassArmor) {
            ClassArmor classArmor = (ClassArmor) current;
            float charge = classArmor.charge;
            com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.ArmorAbility ability =
                    hero.armorAbility;
            classArmor.transferStatsFrom(hero, best);
            if (hero.belongings.armor() != classArmor || classArmor.charge != charge
                    || hero.armorAbility != ability || hero.belongings.contains(best)) {
                throw new IllegalStateException("Hero armor ability transfer was incomplete");
            }
            BlastLog.debug("auto-gear action=transfer-armor item=" + best.getClass().getSimpleName());
            hero.spendAndNext(com.shatteredpixel.shatteredpixeldungeon.actors.Actor.TICK);
            return true;
        }
        if (!equipArmorWithSeal(hero, current, best)) {
            throw new IllegalStateException("Eligible armor upgrade failed to equip");
        }
        BlastLog.debug("auto-gear action=equip item=" + best.getClass().getSimpleName());
        if (seal != null && best.checkSeal() != seal) {
            throw new IllegalStateException("Warrior seal was not attached to replacement armor");
        }
        return true;
    }

    private static boolean roseWeapon(Hero hero, Item item) {
        return item instanceof MeleeWeapon && roseSpare(hero, item);
    }

    /** Keep the hero's upgrades and fill only empty ghost slots. */
    private static boolean roseSpare(Hero hero, Item item) {
        if (battlemageResale(hero, item)) return false;
        DriedRose rose = hero.belongings.getItem(DriedRose.class);
        if (rose == null || !rose.blastCanOutfit(hero, item)) return false;
        if (hero.belongings.lostInventory() || isCursed(item) || isProtectedEquipment(item)
                || Dungeon.quickslot.contains(item) || isUpgrade(hero, item)) return false;
        if (item instanceof Armor) {
            Armor worn = hero.belongings.armor();
            if (worn == null || !canWearArmor(worn, hero.STR(), null)
                    || !isSaleCandidate(hero, item)) return false;
        } else if (item instanceof MeleeWeapon) {
            KindOfWeapon worn = hero.belongings.weapon();
            int strength = hero.STR();
            if (!(worn instanceof MeleeWeapon) || !canEquip(hero, (MeleeWeapon) worn)
                    || weaponScore((MeleeWeapon) item, strength)
                        > weaponScore((MeleeWeapon) worn, strength)) return false;
        } else return false;
        return true;
    }

    static void outfitRoseWeapon(Hero hero, DriedRose rose) {
        if (!rose.isEquipped(hero) || rose.ghostWeapon() != null) return;
        MeleeWeapon weapon = null;
        int strength = rose.ghostStrength();
        for (Item item : hero.belongings.backpack.items) {
            if (!roseWeapon(hero, item)) continue;
            MeleeWeapon candidate = (MeleeWeapon) item;
            if (weapon == null || weaponScore(candidate, strength) > weaponScore(weapon, strength)) {
                weapon = candidate;
            }
        }
        if (weapon != null) assignRoseGear(hero, rose, weapon);
    }

    private static void outfitRose(Hero hero) {
        DriedRose rose = hero.belongings.getItem(DriedRose.class);
        if (rose == null || !rose.isEquipped(hero)) return;
        outfitRoseWeapon(hero, rose);
        Armor armor = null;
        for (Item item : hero.belongings.backpack.items) {
            if (!(item instanceof Armor) || !roseSpare(hero, item)) continue;
            Armor candidate = (Armor) item;
            if (armor == null || armorRating(candidate) > armorRating(armor)) armor = candidate;
        }
        if (armor != null) assignRoseGear(hero, rose, armor);
    }

    private static void assignRoseGear(Hero hero, DriedRose rose, Item item) {
        if (!rose.blastOutfit(hero, item)) throw new IllegalStateException("Eligible ghost gear failed to equip");
        BlastLog.debug("auto-gear action=outfit-ghost item=" + item.getClass().getSimpleName());
    }

    /** One native item action at a time. */
    static boolean manage(Hero hero) {
        if (hero.belongings.lostInventory()) return false;
        // Finish all strength potions before making irreversible sale decisions.
        if (drinkStrength(hero)) return true;
        if (equipBetterWeapon(hero) || equipBetterArmor(hero)) return true;
        // Native ghost outfit assignment does not spend a turn.
        outfitRose(hero);
        return false;
    }
}
