package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Regrowth;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Necromancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.NPC;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.FlashBangBomb;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.RegrowthBomb;

/** Blast-only bomb tactics, isolated from the portable auto-play controller. */
public final class BlastAutoBombAI {
    private BlastAutoBombAI() {}

    /** Hit ranged enemies immediately, including enemies outside the hero's vision. */
    public static boolean actAgainstRanged(Hero hero) {
        return act(hero, true);
    }

    /** Hit non-ranged enemies if the current bomb can reach them. */
    public static boolean actAgainstOtherEnemies(Hero hero) {
        return act(hero, false);
    }

    /**
     * Prefer a bomb when a visible enemy is already marked in the sacrificial
     * flame. An explosion that could hit an unmarked enemy is not safe to use
     * while luring enemies to the altar.
     */
    public static boolean actAgainstSacrifice(Hero hero, int[] flames) {
        if (!autoBombAvailable(hero)) return false;
        if (flames.length != Dungeon.level.length()) {
            throw new IllegalArgumentException("Invalid sacrificial flame cells");
        }

        BlastBombManiac maniac = BlastBombManiac.current();
        if (maniac == null || maniac.remaining() == 0) return false;

        Bomb bomb = maniac.selectedBomb();
        // Regrowth does not kill a marked enemy and must not stall the sacrifice.
        if (bomb instanceof RegrowthBomb) return false;

        boolean remoteThrow = BlastSettings.testRemoteThrow();
        boolean[] blastAtHero = null;
        Mob chosen = null;
        int closest = Integer.MAX_VALUE;

        for (Mob mob : Dungeon.level.mobs) {
            if (!mob.isAlive() || mob.alignment != Char.Alignment.ENEMY
                    || !hero.fieldOfView[mob.pos] || mob.invisible > 0
                    || hero.isCharmedBy(mob) || mob.isInvulnerable(Hero.class)
                    || BlastAutoPlay.isAutoAttackExcluded(mob)
                    || BlastAutoWandmaker.deferWraith(hero, mob)
                    || !BlastAutoSacrifice.readyToSacrifice(
                            BlastAutoSacrifice.nearFlame(
                                    flames, Dungeon.level.width(), mob.pos),
                            mob.buff(SacrificialFire.Marked.class) != null)) continue;

            int center = remoteThrow
                    ? BlastBombTrajectory.throwPos(hero.pos, mob.pos) : hero.pos;
            if (!Dungeon.level.insideMap(center)) continue;
            if (!remoteThrow && blastAtHero == null) {
                blastAtHero = bomb.blastWarningCells(hero.pos);
            }
            boolean[] blast = remoteThrow ? bomb.blastWarningCells(center) : blastAtHero;
            if (!blastReachesTarget(blast, mob.pos)
                    || containsExcludedMob(blast)
                    || containsUnreadySacrificeMob(blast, flames)) continue;

            int distance = Dungeon.level.distance(hero.pos, mob.pos);
            if (chosen == null || distance < closest) {
                chosen = mob;
                closest = distance;
            }
        }
        return chosen != null && detonate(hero, maniac, remoteThrow, chosen);
    }

    static boolean attackCrystalMimic(Hero hero, CrystalMimic target) {
        if (!autoBombAvailable(hero)) return false;
        BlastBombManiac maniac = BlastBombManiac.current();
        if (maniac == null || maniac.remaining() == 0) return false;
        int flashbang = maniac.typeIndex(FlashBangBomb.class);
        // Damage can end paralysis early. A flashbang deals its damage first,
        // then reapplies paralysis before the mimic can act again.
        if (flashbang >= 0 && tryCrystalMimicBomb(hero, target, maniac, flashbang)) return true;
        int selected = maniac.selectedIndex();
        return selected != flashbang && tryCrystalMimicBomb(hero, target, maniac, selected);
    }

    private static boolean tryCrystalMimicBomb(Hero hero, CrystalMimic target,
                                                BlastBombManiac maniac, int bombIndex) {
        Bomb bomb = maniac.bombAt(bombIndex);
        if (bomb instanceof RegrowthBomb) return false;

        boolean remoteThrow = BlastSettings.testRemoteThrow();
        int center = remoteThrow ? BlastBombTrajectory.throwPos(hero.pos, target.pos) : hero.pos;
        if (!Dungeon.level.insideMap(center) || Dungeon.level.pit[center]) return false;
        boolean[] blast = bomb.blastWarningCells(center);
        if (!BlastAutoBarricade.canDetonate(blast, target.pos, hero.pos, true)) return false;
        if (bomb.explodesDestructively()) {
            for (Heap heap : Dungeon.level.heaps.valueList()) {
                if (blast[heap.pos] && BlastAutoBarricade.risksLoot(heap, BlastSettings.testDemolition())) {
                    return false;
                }
            }
        }
        if (!detonate(hero, maniac, remoteThrow, target, bombIndex)) return false;
        BlastLog.debug("auto-crystal-mimic action=bomb type=" + bomb.getClass().getSimpleName()
                + " target=" + target.pos);
        return true;
    }

    static boolean attackBossTarget(Hero hero, Mob target) {
        if (!autoBombAvailable(hero)) return false;
        BlastBombManiac maniac = BlastBombManiac.current();
        if (maniac == null || maniac.remaining() == 0) return false;
        Bomb bomb = maniac.selectedBomb();
        if (bomb instanceof RegrowthBomb) return false;

        boolean remoteThrow = BlastSettings.testRemoteThrow();
        int center = remoteThrow ? BlastBombTrajectory.throwPos(hero.pos, target.pos) : hero.pos;
        if (!Dungeon.level.insideMap(center) || Dungeon.level.pit[center]) return false;
        boolean[] blast = bomb.blastWarningCells(center);
        return blastReachesTarget(blast, target.pos) && !containsExcludedMob(blast)
                && detonate(hero, maniac, remoteThrow, target);
    }

    /** Returns true only when an automated bomb has started or spent a turn. */
    private static boolean act(Hero hero, boolean rangedTargets) {
        if (!autoBombAvailable(hero)) return false;

        BlastBombManiac maniac = BlastBombManiac.current();
        if (maniac == null || maniac.remaining() == 0) return false;

        Bomb bomb = maniac.selectedBomb();

        boolean regrowth = bomb instanceof RegrowthBomb;
        boolean remoteThrow = BlastSettings.testRemoteThrow();
        Mob target = findTarget(hero, bomb, remoteThrow, regrowth, rangedTargets);
        return target != null && detonate(hero, maniac, remoteThrow, target);
    }

    private static boolean autoBombAvailable(Hero hero) {
        return BlastSettings.testAutoPlay()
                && !BlastRemoteBomb.isTimedMode()
                && hero.buff(BlastRemoteBomb.class) != null
                && (hero.buff(BlastIndestructible.class) != null
                    || hero.buff(BlastTestBuffs.Indestructible.class) != null);
    }

    private static boolean detonate(Hero hero, BlastBombManiac maniac,
                                    boolean remoteThrow, Mob target) {
        return detonate(hero, maniac, remoteThrow, target, maniac.selectedIndex());
    }

    private static boolean detonate(Hero hero, BlastBombManiac maniac,
                                    boolean remoteThrow, Mob target, int bombIndex) {
        if (remoteThrow) return maniac.blastAutoThrowAndDetonate(target.pos, bombIndex);

        if (maniac.blastAutoPlaceAndDetonate(bombIndex)) {
            // Automatic attacks must advance time even when remote placement is free.
            hero.spendAndNext(1f);
            return true;
        }
        return false;
    }

    static boolean blastReachesTarget(boolean[] blast, int targetCell) {
        if (targetCell < 0 || targetCell >= blast.length) {
            throw new IllegalArgumentException("Invalid bomb target: " + targetCell);
        }
        return blast[targetCell];
    }

    /** An existing Regrowth cloud or root already covers the target. */
    static boolean regrowthReady(boolean rooted, boolean regrowthAtTarget) {
        return !rooted && !regrowthAtTarget;
    }

    private static boolean regrowthAt(int cell) {
        return Blob.volumeAt(cell, BombRegrowth.class) > 0
                || Blob.volumeAt(cell, Regrowth.class) > 0;
    }

    static Mob findTarget(Hero hero, Bomb bomb,
                          boolean remoteThrow, boolean regrowth, boolean rangedTargets) {
        boolean[] blastAtHero = null;
        Mob chosen = null;
        int closest = Integer.MAX_VALUE;
        for (Mob mob : Dungeon.level.mobs) {
            boolean ranged = BlastAutoSacrifice.isRangedEnemy(mob.getClass());
            if (ranged != rangedTargets) continue;
            if (!mob.isAlive() || mob.alignment != Char.Alignment.ENEMY
                    || mob.invisible > 0
                    || hero.isCharmedBy(mob) || mob.isInvulnerable(Hero.class)
                    || BlastAutoPlay.isAutoAttackExcluded(mob)
                    || BlastAutoWandmaker.deferWraith(hero, mob)) continue;
            boolean visible = hero.fieldOfView[mob.pos];
            boolean chosenVisible = chosen != null && hero.fieldOfView[chosen.pos];
            if (!rangedTargets && chosenVisible && !visible) continue;
            if (regrowth && !regrowthReady(mob.rooted, regrowthAt(mob.pos))) continue;
            if (alreadyStunnedMimic(bomb, mob)) continue;

            int distance = Dungeon.level.distance(hero.pos, mob.pos);
            // A lower-priority candidate cannot replace a valid choice; skip its
            // trajectory, blast projection and collateral scan.
            if (chosen != null
                    && !(!rangedTargets && visible && !chosenVisible)
                    && !(mob instanceof Necromancer && !(chosen instanceof Necromancer))
                    && !((mob instanceof Necromancer) == (chosen instanceof Necromancer)
                        && distance < closest)) continue;

            int center = remoteThrow
                    ? BlastBombTrajectory.throwPos(hero.pos, mob.pos) : hero.pos;
            if (!Dungeon.level.insideMap(center)) continue;
            if (!remoteThrow && blastAtHero == null) {
                blastAtHero = bomb.blastWarningCells(hero.pos);
            }
            boolean[] blast = remoteThrow ? bomb.blastWarningCells(center) : blastAtHero;
            // A blocked first choice must not hide a second, safe ranged target.
            if (!blastReachesTarget(blast, mob.pos) || containsExcludedMob(blast)) continue;

            chosen = mob;
            closest = distance;
        }
        return chosen;
    }

    /**
     * Find the nearest reachable cell where placing the selected bomb would
     * hit the target. Both melee and ranged enemies use this approach rule.
     */
    static int bombApproachCell(Hero hero, Mob target, boolean[] safe, int[] distances) {
        if (!autoBombAvailable(hero) || BlastSettings.testRemoteThrow()
                || !target.isAlive() || target.alignment != Char.Alignment.ENEMY
                || target.invisible > 0 || !hero.fieldOfView[target.pos]
                || hero.isCharmedBy(target)
                || target.isInvulnerable(Hero.class)
                || BlastAutoPlay.isAutoAttackExcluded(target)) return -1;

        int length = Dungeon.level.length();
        if (safe.length != length || distances.length != length) {
            throw new IllegalArgumentException("Invalid bomb approach map");
        }

        BlastBombManiac maniac = BlastBombManiac.current();
        if (maniac == null || maniac.remaining() == 0) return -1;

        Bomb bomb = maniac.selectedBomb();
        if (alreadyStunnedMimic(bomb, target)
                || (bomb instanceof RegrowthBomb
                    && !regrowthReady(target.rooted, regrowthAt(target.pos)))) return -1;

        // One projection filters candidate cells before checking their exact
        // blast coverage and collateral safety.
        boolean[] reachable = bomb.blastWarningCells(target.pos);
        int best = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < length; cell++) {
            int steps = distances[cell];
            if (!reachable[cell] || !safe[cell] || steps <= 0 || steps >= shortest) continue;

            boolean[] blast = bomb.blastWarningCells(cell);
            if (!blastReachesTarget(blast, target.pos)
                    || containsExcludedMob(blast)) continue;
            best = cell;
            shortest = steps;
        }
        return best;
    }

    private static boolean alreadyStunnedMimic(Bomb bomb, Mob target) {
        return bomb instanceof FlashBangBomb && target instanceof CrystalMimic && target.paralysed > 0;
    }

    private static boolean containsUnreadySacrificeMob(boolean[] blast, int[] flames) {
        for (Mob mob : Dungeon.level.mobs) {
            if (!mob.isAlive() || !blast[mob.pos] || ignoresBombCollateral(mob)) continue;
            if (mob.alignment != Char.Alignment.ENEMY
                    || !BlastAutoSacrifice.readyToSacrifice(
                            BlastAutoSacrifice.nearFlame(
                                    flames, Dungeon.level.width(), mob.pos),
                            mob.buff(SacrificialFire.Marked.class) != null)) {
                return true;
            }
        }
        return false;
    }

    /**
     * In SPD v4.0.2, neutral non-shop NPCs ignore damage and harmful buffs
     * (or are explicitly invulnerable). Shopkeepers instead react to harm,
     * so they must still be protected even though they cannot be killed.
     * Bombproof also protects allied bodies in the blast.
     */
    static boolean ignoresBombCollateral(Mob mob) {
        return BlastBombSafety.protects(mob)
                || (mob instanceof NPC && mob.alignment == Char.Alignment.NEUTRAL
                    && !(mob instanceof Shopkeeper));
    }

    // Rare enemies are valid targets, but service NPCs and spawners remain protected.
    private static boolean containsExcludedMob(boolean[] blast) {
        for (Mob mob : Dungeon.level.mobs) {
            if (mob.isAlive() && blast[mob.pos]
                    && BlastAutoPlay.isAutoAttackExcluded(mob)
                    && !ignoresBombCollateral(mob)) return true;
        }
        return false;
    }
}
