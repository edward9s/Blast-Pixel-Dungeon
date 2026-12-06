package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Blindness;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KindofMisc;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.EtherealChains;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfAccuracy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfArcana;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfElements;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEvasion;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;

/** Cleansing and accessory choices made during safe auto-clear turns. */
final class BlastAutoClearGear {
    private BlastAutoClearGear() {}

    static boolean equipAccessories(Hero hero) {
        Belongings gear = hero.belongings;
        if (gear.lostInventory()) return false;
        if (identifyArtifact(hero)) return true;

        Artifact artifact = bestArtifact(hero);
        if (artifact != null && gear.artifact() == null) return equip(hero, artifact, null);
        Ring ring = bestRing(gear);
        if (ring != null && gear.ring() == null) return equip(hero, ring, null);

        Artifact openArtifact = openArtifactSlot(hero) ? artifact : null;
        Ring openRing = openRingSlot(gear) ? ring : null;
        if (openRing != null && (openArtifact == null
                || sharedPriority(hero, openRing) > sharedPriority(hero, openArtifact))) {
            return equip(hero, openRing, null);
        }
        if (openArtifact != null) return equip(hero, openArtifact, null);

        Artifact oldArtifact = weakestArtifact(hero);
        Ring oldRing = weakestRing(hero);
        // Only the type occupying two slots can give one up to the other type.
        if (artifact != null) {
            KindofMisc replace = gear.misc() instanceof Ring
                    ? weakerAccessory(hero, oldArtifact, oldRing) : oldArtifact;
            if (replace != null && sharedPriority(hero, artifact) > sharedPriority(hero, replace)) {
                return equip(hero, artifact, replace);
            }
        }
        if (ring != null) {
            KindofMisc replace = oldRing != null && ringPriority(ring) > 0 && betterRing(ring, oldRing)
                    ? oldRing : null;
            if (gear.misc() instanceof Artifact && oldArtifact != null
                    && sharedPriority(hero, ring) > sharedPriority(hero, oldArtifact)) {
                replace = weakerAccessory(hero, replace, oldArtifact);
            }
            if (replace != null) return equip(hero, ring, replace);
        }
        return stowToolkit(hero);
    }

    static int ringPriority(Item item) {
        if (item instanceof RingOfWealth) return 4;
        if (item instanceof RingOfSharpshooting) return 3;
        if (item instanceof RingOfHaste) return 2;
        if (item instanceof RingOfEnergy) return 1;
        return 0;
    }

    static boolean deferRing(Item item) {
        return item instanceof RingOfForce || item instanceof RingOfArcana;
    }

    private static boolean keepRing(Item item) {
        return ringPriority(item) > 0 || deferRing(item)
                || item instanceof RingOfAccuracy || item instanceof RingOfEvasion || item instanceof RingOfElements;
    }

    /** Keep filler rings until both ring positions hold higher-tier rings. */
    static boolean redundantRing(Hero hero, Ring ring) {
        Belongings gear = hero.belongings;
        if (ring.cursed || ring instanceof RingOfMight || ringPriority(ring) > 0
                || ring.isEquipped(hero) || ring.unique || Dungeon.quickslot.contains(ring)) return false;
        return gear.ring() != null && !gear.ring().cursed && gear.misc() instanceof Ring
                && !gear.misc().cursed
                && ringTier(gear.ring()) > ringTier(ring)
                && ringTier((Ring) gear.misc()) > ringTier(ring);
    }

    private static boolean canCleanseRing(Hero hero, Ring ring) {
        Belongings gear = hero.belongings;
        if (openRingSlot(gear)) return true;
        int tier = ringTier(ring);
        return tier >= ringTier(gear.ring())
                || (gear.misc() instanceof Ring && tier >= ringTier((Ring) gear.misc()));
    }

    static int cleansePriority(Hero hero, Item item) {
        if (!item.cursed || (item instanceof Ring && !canCleanseRing(hero, (Ring) item))) return 0;
        if (item instanceof Artifact || item instanceof Ring || item instanceof Wand) {
            if (item.isEquipped(hero)) return 5;
            if (item instanceof Ring && ringPriority(item) == 0) return 2;
            if (needsIdentification(item)) return 4;
            if (item instanceof Artifact || item instanceof Ring) return 3;
            return 2; // All cursed wands are eligible, including unupgraded utility wands.
        }
        return BlastAutoEquipment.canCleanseUpgrade(hero, item) ? 2 : 0;
    }

    static ScrollOfRemoveCurse removeCurseScroll(Hero hero) {
        // The real item class is sufficient; identification is not required.
        ScrollOfRemoveCurse scroll = hero.belongings.getItem(ScrollOfRemoveCurse.class);
        return scroll != null && scroll.quantity() > 0 ? scroll : null;
    }

    static boolean valuableCursedGear(Hero hero, Item item) {
        return item instanceof Artifact
                || (item instanceof Ring && (keepRing(item) || canCleanseRing(hero, (Ring) item)))
                || item instanceof Wand
                || BlastAutoEquipment.canCleanseUpgrade(hero, item);
    }

    static boolean cleanse(Hero hero) {
        return cleanse(hero, false);
    }

    static boolean cleanseArtifacts(Hero hero) {
        return cleanse(hero, true);
    }

    private static boolean cleanse(Hero hero, boolean artifactsOnly) {
        if (hero.belongings.lostInventory() || hero.buff(Blindness.class) != null
                || hero.buff(MagicImmune.class) != null) return false;
        ScrollOfRemoveCurse scroll = removeCurseScroll(hero);
        if (scroll == null) return false;

        Item target = null;
        int bestPriority = 0;
        for (Item item : hero.belongings) {
            if (artifactsOnly && !(item instanceof Artifact)) continue;
            int priority = cleansePriority(hero, item);
            if (priority > bestPriority || (priority > 0 && priority == bestPriority
                    && item instanceof Ring && target instanceof Ring
                    && ringTier((Ring) item) > ringTier((Ring) target))) {
                target = item;
                bestPriority = priority;
            }
        }
        if (target == null) return false;
        Item selected = target;
        if (!BlastAutoEquipment.useAutomatically(() -> scroll.blastReadOn(hero, selected))) {
            return false;
        }
        BlastLog.debug("auto-gear action=cleanse item=" + selected.getClass().getSimpleName());
        return true;
    }

    static int artifactTypePriority(Artifact artifact) {
        if (artifact instanceof AlchemistsToolkit) return 4;
        if (artifact instanceof EtherealChains) return 3;
        if (artifact instanceof HornOfPlenty) return 2;
        return 1;
    }

    static int artifactPriority(Hero hero, Artifact artifact) {
        if (chargesInBackpack(hero, artifact)) return 0;
        if (artifact instanceof AlchemistsToolkit
                && ((AlchemistsToolkit) artifact).blastIsMaxLevel()) return -1;
        int priority = artifactTypePriority(artifact);
        if (!(artifact instanceof TimekeepersHourglass) && artifact.blastCanGainLevels()) priority += 4;
        return priority;
    }

    private static KindofMisc weakerAccessory(Hero hero, KindofMisc first, KindofMisc second) {
        if (first == null) return second;
        if (second == null) return first;
        return sharedPriority(hero, second) < sharedPriority(hero, first) ? second : first;
    }

    private static int sharedPriority(Hero hero, KindofMisc item) {
        if (item instanceof Artifact) return 2 * artifactPriority(hero, (Artifact) item);
        // Use odd scores to place the ring tiers between the existing artifact scores.
        switch (ringTier((Ring) item)) {
            case 2: return 17; // Above all artifacts (maximum 16).
            case 1: return 11; // Below preferred artifacts that can still gain levels (12–16).
            default: return 1; // Above artifacts that already charge in the backpack (0).
        }
    }

    private static boolean chargesInBackpack(Hero hero, Artifact artifact) {
        return (artifact instanceof CloakOfShadows && hero.hasTalent(Talent.LIGHT_CLOAK))
                || (artifact instanceof HolyTome && hero.hasTalent(Talent.LIGHT_READING));
    }

    static boolean canReplaceArtifact(Hero hero, Artifact artifact) {
        return !artifact.cursed && (!(artifact instanceof CloakOfShadows || artifact instanceof HolyTome)
                || chargesInBackpack(hero, artifact));
    }

    static AlchemistsToolkit equippedToolkit(Hero hero) {
        if (hero.belongings.artifact() instanceof AlchemistsToolkit) {
            return (AlchemistsToolkit) hero.belongings.artifact();
        }
        if (hero.belongings.misc() instanceof AlchemistsToolkit) {
            return (AlchemistsToolkit) hero.belongings.misc();
        }
        return null;
    }

    private static boolean openArtifactSlot(Hero hero) {
        KindofMisc misc = hero.belongings.misc();
        return hero.belongings.artifact() == null || misc == null
                || (misc instanceof Ring && hero.belongings.ring() == null);
    }

    private static KindofMisc artifactReplacement(Hero hero) {
        KindofMisc misc = hero.belongings.misc();
        if (misc instanceof Ring && canReplaceRing(hero, (Ring) misc)) return misc;
        return weakestArtifact(hero);
    }

    private static Artifact weakestArtifact(Hero hero) {
        Artifact equipped = hero.belongings.artifact();
        KindofMisc misc = hero.belongings.misc();
        Artifact replace = equipped != null && canReplaceArtifact(hero, equipped) ? equipped : null;
        if (misc instanceof Artifact && canReplaceArtifact(hero, (Artifact) misc)) {
            Artifact second = (Artifact) misc;
            if (replace == null || artifactPriority(hero, second) < artifactPriority(hero, replace)) {
                return second;
            }
        }
        return replace;
    }

    static boolean canEquipToolkit(Hero hero) {
        return openArtifactSlot(hero) || artifactReplacement(hero) != null;
    }

    static boolean equipToolkit(Hero hero, AlchemistsToolkit toolkit) {
        KindofMisc replace = openArtifactSlot(hero) ? null : artifactReplacement(hero);
        return equip(hero, toolkit, replace);
    }

    private static AlchemistsToolkit restingToolkit(Hero hero) {
        AlchemistsToolkit toolkit = equippedToolkit(hero);
        return toolkit != null && !toolkit.cursed && toolkit.blastIsMaxLevel() ? toolkit : null;
    }

    private static boolean stowToolkit(Hero hero) {
        AlchemistsToolkit toolkit = restingToolkit(hero);
        return toolkit != null && hero.belongings.backpack.canHold(toolkit)
                && toolkit.doUnequip(hero, true);
    }

    private static boolean needsIdentification(Item item) {
        return (item instanceof TimekeepersHourglass || (item instanceof DriedRose && Ghost.Quest.completed()))
                && !item.isIdentified();
    }

    private static boolean identifyArtifact(Hero hero) {
        Belongings gear = hero.belongings;
        if (Dungeon.level instanceof VaultLevel || gear.backpack.items.size() > gear.backpack.capacity()) {
            return false;
        }

        for (Item item : gear.backpack.items) {
            if (item.cursed || !needsIdentification(item)
                    || sameType(item, gear.artifact()) || sameType(item, gear.misc())) continue;
            boolean open = openArtifactSlot(hero);
            KindofMisc replace = open ? null : identificationReplacement(hero);
            if (!open && replace == null) return false;
            identifyByEquipping(hero, (Artifact) item, replace);
            return true;
        }
        return false;
    }

    private static boolean sameType(Item item, Item equipped) {
        return equipped != null && item.getClass() == equipped.getClass();
    }

    private static KindofMisc identificationReplacement(Hero hero) {
        KindofMisc replace = artifactReplacement(hero);
        if (canTemporarilyUnequip(hero, replace)) return replace;

        KindofMisc misc = hero.belongings.misc();
        if (canTemporarilyUnequip(hero, misc)) return misc;
        Artifact artifact = hero.belongings.artifact();
        if (canTemporarilyUnequip(hero, artifact)) return artifact;

        // The native dialog can also replace the dedicated ring if the misc slot holds a ring.
        Ring ring = hero.belongings.ring();
        return misc instanceof Ring && canTemporarilyUnequip(hero, ring) ? ring : null;
    }

    private static boolean canTemporarilyUnequip(Hero hero, KindofMisc item) {
        if (item == null || item.cursed) return false;
        if (item instanceof Ring) return canReplaceRing(hero, (Ring) item);
        if (item instanceof CloakOfShadows) {
            return canReplaceArtifact(hero, (Artifact) item)
                    && hero.buff(CloakOfShadows.cloakStealth.class) == null;
        }
        if (item instanceof HolyTome) return canReplaceArtifact(hero, (Artifact) item);
        if (item instanceof TimekeepersHourglass) {
            return hero.buff(TimekeepersHourglass.timeFreeze.class) == null
                    && hero.buff(TimekeepersHourglass.timeStasis.class) == null;
        }
        return true;
    }

    private static void identifyByEquipping(Hero hero, Artifact item, KindofMisc replace) {
        Belongings gear = hero.belongings;
        Artifact artifact = gear.artifact();
        KindofMisc misc = gear.misc();
        Ring ring = gear.ring();
        int itemSlot = Dungeon.quickslot.getSlot(item);
        int replaceSlot = replace == null ? -1 : Dungeon.quickslot.getSlot(replace);

        // Complete both native actions together so the restored loadout is used on the next turn.
        if (replace == null) {
            if (!item.doEquip(hero) || !item.doUnequip(hero, true)) {
                throw new IllegalStateException("Could not finish temporary artifact equip");
            }
        } else {
            equip(hero, item, replace);
            equip(hero, replace, item);
        }

        if (!item.isIdentified() || item.isEquipped(hero) || !gear.backpack.items.contains(item)) {
            throw new IllegalStateException("Temporary artifact equip did not finish in the backpack");
        }

        // The native swaps can move a ring between the dedicated slot and the shared slot.
        gear.artifact = artifact;
        gear.misc = misc;
        gear.ring = ring;
        Dungeon.quickslot.clearItem(item);
        if (itemSlot >= 0) Dungeon.quickslot.setSlot(itemSlot, item);
        if (replaceSlot >= 0) Dungeon.quickslot.setSlot(replaceSlot, replace);
        Item.updateQuickslot();
        BlastLog.debug("auto-gear action=identify item=" + item.getClass().getSimpleName());
    }

    private static Artifact bestArtifact(Hero hero) {
        Artifact equipped = hero.belongings.artifact();
        KindofMisc misc = hero.belongings.misc();
        Artifact best = null;
        int threshold = -1;
        for (Item item : hero.belongings.backpack.items) {
            if (!(item instanceof Artifact) || item.cursed || needsIdentification(item)
                    || (item instanceof DriedRose && !item.isIdentified())
                    || (Dungeon.level instanceof VaultLevel && !item.unique)
                    || sameType(item, equipped) || sameType(item, misc)) continue;
            Artifact candidate = (Artifact) item;
            int priority = artifactPriority(hero, candidate);
            if (priority > threshold) {
                best = candidate;
                threshold = priority;
            }
        }
        return best;
    }

    private static int ringEquipPriority(Ring ring) {
        int priority = ringPriority(ring);
        if (priority > 0) return priority + 1;
        return deferRing(ring) ? 1 : 0;
    }

    /** Collapse the four preferred types into one tier for scroll eligibility. */
    private static int ringTier(Ring ring) {
        return Math.min(2, ringEquipPriority(ring));
    }

    private static boolean betterRing(Ring candidate, Ring current) {
        int a = ringEquipPriority(candidate);
        int b = ringEquipPriority(current);
        return a > b || (a == b && candidate.trueLevel() > current.trueLevel());
    }

    private static boolean canReplaceRing(Hero hero, Ring ring) {
        if (ring.cursed) return false;
        if (!(ring instanceof RingOfMight) || hero.buff(RingOfMight.Might.class) == null) return true;
        int strength = hero.STR();
        int withoutRing = strength - RingOfMight.strengthBonus(ring.soloBonus());
        if (hero.belongings.weapon() instanceof Weapon) {
            Weapon weapon = (Weapon) hero.belongings.weapon();
            int required = weapon.STRReq(weapon.trueLevel());
            if (required <= strength && required > withoutRing) return false;
        }
        Armor armor = hero.belongings.armor();
        if (armor == null) return true;
        int required = armor.STRReq(armor.trueLevel());
        return required > strength || required <= withoutRing;
    }

    private static boolean openRingSlot(Belongings gear) {
        KindofMisc misc = gear.misc();
        return gear.ring() == null || misc == null
                || (misc instanceof Artifact && gear.artifact() == null);
    }

    private static Ring weakestRing(Hero hero) {
        Ring equipped = hero.belongings.ring();
        KindofMisc misc = hero.belongings.misc();
        Ring replace = equipped != null && canReplaceRing(hero, equipped) ? equipped : null;
        if (misc instanceof Ring && canReplaceRing(hero, (Ring) misc)
                && (replace == null || betterRing(replace, (Ring) misc))) {
            return (Ring) misc;
        }
        return replace;
    }

    private static Ring bestRing(Belongings gear) {
        Ring best = null;
        for (Item item : gear.backpack.items) {
            if (!(item instanceof Ring) || item.cursed) continue;
            Ring candidate = (Ring) item;
            if (best == null || betterRing(candidate, best)) best = candidate;
        }
        return best;
    }

    private static boolean equip(Hero hero, KindofMisc item, KindofMisc replace) {
        if (replace == null) {
            BlastAutoEquipment.useAutomatically(hero, item, EquipableItem.AC_EQUIP);
        } else {
            item.blastEquipReplacing(hero, replace);
        }
        if (!item.isEquipped(hero)) {
            throw new IllegalStateException("Eligible accessory failed to equip");
        }
        BlastLog.debug("auto-gear action=equip item=" + item.getClass().getSimpleName());
        return true;
    }
}
