package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.ArtifactRecharge;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Berserk;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bless;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Charm;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Daze;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Corrosion;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Frost;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Chill;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hex;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.PhysicalEmpower;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Recharging;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.WandEmpower;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM300;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Pylon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogDzewa;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogFist;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.RotHeart;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.RotLasher;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KindOfWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfAccuracy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Eldritch;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Shocking;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Unstable;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.DamageWand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLightning;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfDisintegration;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfCorrosion;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfCorruption;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLivingEarth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfRegrowth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfWarding;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfBlastWave;
import com.shatteredpixel.shatteredpixeldungeon.levels.CavesBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.HallsBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfPrismaticLight;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfTransfusion;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;

import java.util.ArrayList;
import java.util.Comparator;

/** Non-bomb combat: estimate damage without rolling an actual attack or consuming charges. */
final class BlastAutoCombat {
    enum Action { NONE, QUEUED, STARTED }

    private static final int ROT_LASHER_HEALING = 5;
    private static final int ROT_LASHER_AVERAGE_ARMOR = 4;

    private BlastAutoCombat() {}

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        long profileStart = BlastPerformance.start();
        try {
            ArrayList<Mob> targets = enemies(hero);
            if (targets.isEmpty()) return Action.NONE;

            Action attack = attackFromTargets(hero, targets);
            if (attack != Action.NONE) return attack;

            if (hero.rooted) return Action.NONE;
            for (Mob target : targets) {
                if (!hero.fieldOfView[target.pos] && !BlastAutoBlacksmith.isQuestGuardian(target)) continue;
                Action approach = approachTarget(hero, target, safe, distances);
                if (approach != Action.NONE) return approach;
            }
            return Action.NONE;
        } finally {
            BlastPerformance.end("combat-action", profileStart);
        }
    }

    static Mob cavesBossTarget(Hero hero) {
        if (!(Dungeon.level instanceof CavesBossLevel) || !Dungeon.level.locked) return null;

        for (Mob mob : Dungeon.level.mobs) {
            if (!(mob instanceof DM300) || !mob.isAlive()) continue;
            if (!((DM300) mob).isSupercharged()) return canTarget(hero, mob) ? mob : null;

            for (Mob pylon : Dungeon.level.mobs) {
                if (pylon instanceof Pylon && canTarget(hero, pylon)) return pylon;
            }
            break;
        }
        return null;
    }

    static Mob hallsBossTarget(Hero hero) {
        if (!(Dungeon.level instanceof HallsBossLevel) || !Dungeon.level.locked) return null;

        Mob nearestFist = null;
        int distance = Integer.MAX_VALUE;
        for (Mob mob : Dungeon.level.mobs) {
            if (mob instanceof YogDzewa && canFight(hero, mob)) return mob;
            if (!(mob instanceof YogFist) || !canFight(hero, mob)) continue;
            int steps = Dungeon.level.distance(hero.pos, mob.pos);
            if (steps < distance) {
                nearestFist = mob;
                distance = steps;
            }
        }
        return nearestFist;
    }

    static Action attackBossTarget(Hero hero, Mob target) {
        if (BlastAutoBombAI.attackBossTarget(hero, target)) return Action.STARTED;
        return chooseAttack(hero, target, new CombatEquipment(hero));
    }

    static Action interceptCrystalMimic(Hero hero, boolean[] safe, int[] distances) {
        CrystalMimic nearest = null;
        int distance = Integer.MAX_VALUE;
        for (Mob mob : Dungeon.level.mobs) {
            if (!(mob instanceof CrystalMimic) || !hero.fieldOfView[mob.pos]
                    || !canTarget(hero, mob)) continue;
            int steps = Dungeon.level.distance(hero.pos, mob.pos);
            if (steps < distance) {
                nearest = (CrystalMimic) mob;
                distance = steps;
            }
        }
        if (nearest == null) return Action.NONE;
        if (BlastAutoBombAI.attackCrystalMimic(hero, nearest)) return Action.STARTED;
        Action attack = chooseAttack(hero, nearest, new CombatEquipment(hero));
        if (attack == Action.NONE && !hero.rooted && nearest.state == nearest.FLEEING) {
            return approachTarget(hero, nearest, safe, distances);
        }
        return attack;
    }

    /** Attack from the current tile without moving toward an enemy. */
    static Action attackIfPossible(Hero hero) {
        return attackFromTargets(hero, enemies(hero));
    }

    private static Action attackFromTargets(Hero hero, ArrayList<Mob> targets) {
        long profileStart = BlastPerformance.start();
        try {
            if (targets.isEmpty()) return Action.NONE;
            // Reuse equipment candidates across targets; safety and damage stay target-dependent.
            CombatEquipment equipment = new CombatEquipment(hero);
            // Preserve threat priority, but try another enemy before spending a turn moving.
            for (Mob target : targets) {
                Action action = chooseAttack(hero, target, equipment);
                if (action != Action.NONE) return action;
            }
            return Action.NONE;
        } finally {
            BlastPerformance.end("combat-attack-targets", profileStart);
        }
    }

    private static Action chooseAttack(Hero hero, Mob target, CombatEquipment equipment) {
        BlastAutoAim aimSearch = new BlastAutoAim(hero, target);
        boolean visible = hero.fieldOfView[target.pos];
        if (hero.buff(MagicImmune.class) == null && !(target instanceof CrystalMimic)) {
            for (Wand wand : equipment.wands(hero)) {
                if (!(wand instanceof WandOfCorruption) || !wand.blastAutoCanZap(hero)
                        || !((WandOfCorruption) wand).blastAutoCanConvert(target)) continue;
                int aim = aimSearch.find(wand);
                if (aim >= 0) {
                    aimSearch.clear();
                    if (zap(hero, target, new Choice(null, wand, aim, 0f)) != Action.NONE) {
                        return Action.STARTED;
                    }
                }
            }
        }
        boolean regeneratingLasher = target instanceof RotLasher
                && !Dungeon.level.adjacent(hero.pos, target.pos);
        Choice wand = bestWand(hero, target, equipment, aimSearch);
        if (regeneratingLasher && wand != null && !outpacesLasherHealing(wand.damage, target.HP)) {
            wand = null;
        }
        if (BlastAutoPlay.highEvasion(hero, target) && wand != null) {
            aimSearch.clear();
            Action action = zap(hero, target, wand);
            if (action != Action.NONE) return action;
            wand = null;
        }

        Choice missile = bestMissile(hero, target, equipment, aimSearch);
        if (regeneratingLasher && missile != null
                && !outpacesLasherHealing(missile.damage - ROT_LASHER_AVERAGE_ARMOR, target.HP)) {
            BlastLog.debug("auto-combat target=RotLasher@" + target.pos
                    + " action=skip-shot reason=regeneration hp=" + target.HP);
            missile = null;
        }
        Choice remote = better(wand, missile);
        boolean canMelee = visible && hero.canAttack(target) && meleeCollateralSafe(hero, target);
        float melee = canMelee ? meleeDamage(hero, target) : 0f;
        if (visible && target instanceof CrystalMimic && target.paralysed == 0
                && !target.rooted && target.buff(Chill.class) == null
                && target.buff(Frost.class) == null && melee < target.HP
                && (remote == null || remote.damage < target.HP)
                && hero.buff(MagicImmune.class) == null) {
            for (Wand candidate : equipment.wands(hero)) {
                if (!(candidate instanceof WandOfFrost)) continue;
                Choice frost = evaluateWand(hero, target, candidate, null, aimSearch);
                if (frost != null) {
                    aimSearch.clear();
                    if (zap(hero, target, frost) != Action.NONE) {
                        BlastLog.debug("auto-crystal-mimic action=slow target=" + target.pos);
                        return Action.STARTED;
                    }
                }
            }
        }
        if (remote != null && preferRemote(remote.damage, melee)) {
            Action action = remote.wand != null
                    ? zap(hero, target, remote) : throwMissile(hero, target, remote);
            if (action != Action.NONE) return action;
        }
        if (canMelee) return attack(hero, target);
        if (visible && !(target instanceof CrystalMimic) && hero.buff(MagicImmune.class) == null) {
            for (Wand candidate : equipment.wands(hero)) {
                if (!(candidate instanceof WandOfWarding) || !candidate.blastAutoCanZap(hero)) continue;
                int cell = BlastAutoWands.wardCell(hero, target, (WandOfWarding) candidate);
                if (cell >= 0 && zap(hero, target, new Choice(null, candidate, cell, 0f)) != Action.NONE) {
                    return Action.STARTED;
                }
            }
        }
        return Action.NONE;
    }

    private static boolean outpacesLasherHealing(float damage, int hp) {
        return damage > ROT_LASHER_HEALING || damage >= hp;
    }

    static boolean preferRemote(float remote, float melee) {
        return remote > 0f && remote >= melee;
    }

    static Action approachTarget(Hero hero, Mob target, boolean[] safe, int[] distances) {
        long profileStart = BlastPerformance.start();
        try {
            Action bomb = approachBombRange(hero, target, safe, distances);
            if (bomb != Action.NONE) return bomb;
            int destination = BlastAutoPlay.nearCell(hero.pos, target.pos, safe, distances);
            if (destination < 0 || distances[destination] <= 0
                    || distances[destination] == Integer.MAX_VALUE) return Action.NONE;
            int step = BlastAutoPlay.firstStep(destination, safe, distances);
            BlastAutoPlay.rememberCombatTarget(target);
            hero.curAction = new HeroAction.Move(step);
            if (target instanceof RotLasher) {
                BlastLog.debug("auto-combat target=RotLasher@" + target.pos + " action=approach to=" + step);
            }
            return Action.QUEUED;
        } finally {
            BlastPerformance.end("combat-approach", profileStart);
        }
    }

    private static Action approachBombRange(Hero hero, Mob target,
                                            boolean[] safe, int[] distances) {
        if (hero.rooted) return Action.NONE;
        int destination = BlastAutoBombAI.bombApproachCell(
                hero, target, safe, distances);
        if (destination < 0) return Action.NONE;

        BlastAutoPlay.rememberCombatTarget(target);
        hero.curAction = new HeroAction.Move(
                BlastAutoPlay.firstStep(destination, safe, distances));
        return Action.QUEUED;
    }

    static ArrayList<Mob> enemies(Hero hero) {
        long profileStart = BlastPerformance.start();
        try {
            ArrayList<Mob> targets = new ArrayList<>();
            for (Mob mob : Dungeon.level.mobs) {
                if (canTarget(hero, mob)) targets.add(mob);
            }
            targets.sort(Comparator.comparing((Mob mob) -> !hero.fieldOfView[mob.pos])
                    .thenComparing(mob -> !(mob instanceof CrystalMimic))
                    .thenComparingInt(mob -> BlastAutoPlay.combatPriority(mob,
                            !BlastAutoSacrifice.isRangedEnemy(mob.getClass())
                            && Dungeon.level.adjacent(hero.pos, mob.pos)
                            && mob.state == mob.HUNTING && mob.isTargeting(hero)))
                    .thenComparingInt(mob -> mob instanceof RotHeart ? 0 : 1)
                    .thenComparingInt(mob -> Dungeon.level.distance(hero.pos, mob.pos)));
            return targets;
        } finally {
            BlastPerformance.end("combat-target-list", profileStart);
        }
    }

    private static boolean canTarget(Hero hero, Mob mob) {
        return canFight(hero, mob) && !BlastAutoWandmaker.deferWraith(hero, mob)
                && !BlastAutoPlay.ignored(mob);
    }

    static boolean canFight(Hero hero, Mob mob) {
        return mob.isAlive() && (mob.alignment == Char.Alignment.ENEMY
                    || (mob instanceof Mimic && hero.fieldOfView[mob.pos]))
                && mob.invisible <= 0
                && !BlastAutoPlay.isAutoAttackExcluded(mob)
                && !hero.isCharmedBy(mob) && !mob.isInvulnerable(Hero.class);
    }

    /** Candidate inventory is reused across targets, but scanned only when needed. */
    private static final class CombatEquipment {
        final SpiritBow bow;
        final SpiritBow.SpiritArrow arrow;
        private ArrayList<Wand> wands;
        private ArrayList<MissileWeapon> missiles;

        CombatEquipment(Hero hero) {
            bow = hero.belongings.lostInventory() ? null
                    : hero.belongings.getItem(SpiritBow.class);
            arrow = bow == null ? null : bow.knockArrow();
        }

        ArrayList<Wand> wands(Hero hero) {
            if (wands == null) {
                wands = BlastAutoWands.carried(hero);
            }
            return wands;
        }

        ArrayList<MissileWeapon> missiles(Hero hero) {
            if (missiles == null) {
                missiles = new ArrayList<>();
                if (!hero.belongings.lostInventory()) {
                    for (Item item : hero.belongings) {
                        if (item instanceof MissileWeapon
                                && hero.belongings.backpack.contains(item)
                                && item.quantity() > 0) {
                            missiles.add((MissileWeapon) item);
                        }
                    }
                }
            }
            return missiles;
        }
    }

    private static final class Choice {
        final MissileWeapon missile;
        final Wand wand;
        final int aim;
        final float damage;

        Choice(MissileWeapon missile, Wand wand, int aim, float damage) {
            this.missile = missile;
            this.wand = wand;
            this.aim = aim;
            this.damage = damage;
        }
    }

    private static Choice better(Choice a, Choice b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.damage >= b.damage ? a : b;
    }

    private static Choice bestMissile(Hero hero, Mob target, CombatEquipment equipment, BlastAutoAim aimSearch) {
        long profileStart = BlastPerformance.start();
        try {
            if (hero.belongings.lostInventory() || hero.pos == target.pos) return null;
            Choice best = null;
            // Spirit arrows can keep a regenerating lasher alive indefinitely.
            if (equipment.arrow != null && hero.fieldOfView[target.pos] && !(target instanceof RotLasher)) {
                float damage = weaponCollateralSafe(hero, target, equipment.arrow, true)
                        ? physicalDamage(hero, target, equipment.arrow, equipment.bow) : 0f;
                if (damage > 0f) {
                    int aim = aimSearch.find(equipment.arrow);
                    if (aim >= 0) best = new Choice(equipment.arrow, null, aim, damage);
                }
            }
            for (MissileWeapon weapon : equipment.missiles(hero)) {
                if (!hero.belongings.backpack.contains(weapon) || weapon.quantity() <= 0) continue;
                float damage = weaponCollateralSafe(hero, target, weapon, true)
                        ? physicalDamage(hero, target, weapon, weapon) : 0f;
                if (damage > 0f && (best == null || damage > best.damage)) {
                    int aim = aimSearch.find(weapon);
                    if (aim >= 0) best = new Choice(weapon, null, aim, damage);
                }
            }
            return best;
        } finally {
            BlastPerformance.end("combat-missile-scoring", profileStart);
        }
    }

    private static Choice bestWand(Hero hero, Mob target, CombatEquipment equipment, BlastAutoAim aimSearch) {
        long profileStart = BlastPerformance.start();
        try {
            if (hero.buff(MagicImmune.class) != null || hero.pos == target.pos) return null;
            Choice best = null;
            for (Wand wand : equipment.wands(hero)) {
                best = evaluateWand(hero, target, wand, best, aimSearch);
            }
            return best;
        } finally {
            BlastPerformance.end("combat-wand-scoring", profileStart);
        }
    }

    static boolean supportsWand(Wand wand) {
        return wand instanceof WandOfCorrosion || wand instanceof WandOfCorruption
                || wand instanceof WandOfWarding || wand instanceof WandOfRegrowth
                || isDamageWand(wand);
    }

    private static boolean isDamageWand(Wand wand) {
        return wand instanceof DamageWand && (wand instanceof WandOfMagicMissile
                || wand instanceof WandOfFrost || wand instanceof WandOfPrismaticLight
                || wand instanceof WandOfBlastWave || wand instanceof WandOfLightning
                || wand instanceof WandOfDisintegration || wand instanceof WandOfTransfusion
                || wand instanceof WandOfLivingEarth || wand instanceof WandOfFireblast);
    }

    private static Choice evaluateWand(Hero hero, Mob target, Wand wand, Choice best, BlastAutoAim aimSearch) {
        if (wand == null || !wand.blastAutoCanZap(hero)) return best;

        int aim;
        float damage;
        if (wand instanceof WandOfCorrosion) {
            // Conservative estimate of two damage ticks, not the whole gas lifetime.
            damage = 2f * Math.max(1, 2 + wand.buffedLvl());
            if (best != null && damage <= best.damage) return best;
            if (!corrosionSafe(hero, target)) return best;
            aim = aimSearch.find(wand);
        } else if (isDamageWand(wand)) {
            // Transfusion heals charmed targets even when they are undead.
            if (wand instanceof WandOfTransfusion && (!target.properties().contains(Char.Property.UNDEAD)
                    || target.buff(Charm.class) != null)) return best;
            DamageWand direct = (DamageWand) wand;
            damage = (direct.min() + direct.max()) / 2f;
            WandEmpower empower = hero.buff(WandEmpower.class);
            if (empower != null) damage += empower.dmgBoost;

            // No supported damage wand can increase its estimate beyond this
            // bound. Preserve the earlier candidate on equal damage.
            float upperBound = wand instanceof WandOfPrismaticLight ? damage * 1.333f : damage;
            if (best != null && upperBound <= best.damage) return best;

            if (wand instanceof WandOfDisintegration) {
                // A piercing beam does not stop at its victim.
                aim = target.pos;
                if (!disintegrationSafe(hero, target, wand)) return best;
            } else if (wand instanceof WandOfFireblast) {
                aim = target.pos;
                if (!BlastAutoWands.fireSafe(hero, target, (WandOfFireblast) wand)) return best;
            } else {
                aim = aimSearch.find(wand);
                if (aim < 0) return best;
                if (wand instanceof WandOfBlastWave
                        && !blastWaveSafe(hero, target, wand, aim)) return best;
                if (wand instanceof WandOfLightning) {
                    float multiplier = lightningMultiplier(hero, target);
                    if (multiplier <= 0f) return best;
                    damage *= multiplier;
                } else if (wand instanceof WandOfFrost) {
                    if (target.buff(Frost.class) != null) return best;
                    Chill chill = target.buff(Chill.class);
                    if (chill != null) damage *= (float) Math.pow(0.9333f,
                            Math.min(10f, chill.cooldown()));
                } else if (wand instanceof WandOfPrismaticLight
                        && (target.properties().contains(Char.Property.UNDEAD)
                            || target.properties().contains(Char.Property.DEMONIC))) {
                    damage *= 1.333f;
                }
            }
        } else {
            return best;
        }

        if (aim < 0 || aim == hero.pos || damage <= 0f) return best;
        if (best == null || damage > best.damage) return new Choice(null, wand, aim, damage);
        return best;
    }

    /** The native wave only affects the impact cell and its eight neighbours. */
    static boolean blastWaveOutsideRadius(int heroCell, int impactCell, int width) {
        if (heroCell < 0 || impactCell < 0 || width <= 0) {
            throw new IllegalArgumentException("Invalid blast-wave coordinates");
        }
        return Math.abs(heroCell % width - impactCell % width) > 1
                || Math.abs(heroCell / width - impactCell / width) > 1;
    }

    private static boolean blastWaveSafe(Hero hero, Mob target, Wand wand, int aim) {
        int width = Dungeon.level.width();
        int impact = new Ballistica(hero.pos, aim, wand.collisionProperties(aim)).collisionPos;
        if (!Dungeon.level.insideMap(impact)
                || !blastWaveOutsideRadius(hero.pos, impact, width)
                || Math.abs(target.pos % width - impact % width) > 1
                || Math.abs(target.pos / width - impact / width) > 1) return false;

        // Native Blast Wave presses every tile before pushing characters.
        // A triggered trap or displaced neutral could cause indirect harm.
        int x = impact % width;
        int y = impact / width;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (nx < 0 || nx >= width || ny < 0
                        || ny >= Dungeon.level.length() / width) continue;
                int cell = nx + ny * width;
                Trap trap = Dungeon.level.traps.get(cell);
                if (trap != null && trap.active) return false;
                Char occupant = Actor.findChar(cell);
                if (occupant != null && occupant != target
                        && (occupant.alignment != Char.Alignment.ENEMY
                            || (occupant instanceof Mob
                                && BlastAutoPlay.isAutoAttackExcluded((Mob) occupant)))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean disintegrationSafe(Hero hero, Mob target, Wand wand) {
        Ballistica beam = new Ballistica(hero.pos, target.pos, wand.collisionProperties(target.pos));
        int length = Math.min(beam.dist, 6 + 2 * wand.buffedLvl());
        boolean hits = false;
        for (int i = 1; i <= length; i++) {
            int cell = beam.path.get(i);
            if (cell == target.pos) hits = true;
            Char ch = Actor.findChar(cell);
            if (ch instanceof Mob && BlastAutoPlay.isAutoAttackExcluded((Mob) ch)) return false;
            if (ch != null && ch.alignment == Char.Alignment.ALLY) return false;
        }
        return hits;
    }

    // Overestimate the native arc graph by ignoring walls. This deliberately
    // rejects some safe shots but never needs a map-sized pathfinding array.
    private static float lightningMultiplier(Hero hero, Mob target) {
        if (target.buff(WandOfLightning.LightningCharge.class) != null) return 0f;
        java.util.Set<Char> chars = Actor.chars();
        ArrayList<Char> affected = new ArrayList<>();
        affected.add(target);
        boolean charged = hero.buff(WandOfLightning.LightningCharge.class) != null;
        for (int i = 0; i < affected.size(); i++) {
            Char source = affected.get(i);
            int radius = (Dungeon.level.water[source.pos] ? 2 : 1) + (charged ? 1 : 0);
            for (Char ch : chars) {
                if (!ch.isAlive() || affected.contains(ch)) continue;
                int distance = Dungeon.level.distance(source.pos, ch.pos);
                if (ch == hero && distance > 1) continue;
                if (distance > radius) continue;
                // A charged hero takes no damage, but can still relay an arc.
                if ((ch == hero && !charged)
                        || (ch instanceof Mob && BlastAutoPlay.isAutoAttackExcluded((Mob) ch))) {
                    return 0f;
                }
                affected.add(ch);
            }
        }
        if (Dungeon.level.water[target.pos]) return 1f;
        int count = 0;
        for (Char ch : affected) {
            if (ch.alignment != hero.alignment
                    && ch.buff(WandOfLightning.LightningCharge.class) == null) count++;
        }
        return count == 0 ? 0f : 0.4f + 0.6f / count;
    }

    static boolean corrosionDistanceSafe(int distance) {
        return distance >= 4;
    }

    private static boolean corrosionSafe(Hero hero, Mob target) {
        if (!corrosionDistanceSafe(Dungeon.level.distance(hero.pos, target.pos))
                || target.isImmune(CorrosiveGas.class) || target.isImmune(Corrosion.class)
                || target.buff(Corrosion.class) != null
                || Blob.volumeAt(target.pos, CorrosiveGas.class) > 0) return false;
        if (Blob.volumeAt(hero.pos, CorrosiveGas.class) > 0) return false;
        // Gas spreads after the cast. Protect excluded targets with a wider buffer.
        for (Mob mob : Dungeon.level.mobs) {
            if (mob.isAlive() && BlastAutoPlay.isAutoAttackExcluded(mob)
                    && Dungeon.level.distance(target.pos, mob.pos) <= 6) return false;
        }
        return true;
    }

    static boolean meleeCollateralSafe(Hero hero, Mob target) {
        return weaponCollateralSafe(hero, target, hero.belongings.attackingWeapon(), false);
    }

    /**
     * Predict the secondary effects of weapon enchantments before an automatic
     * hit. Native Shocking can chain through any nearby character, including
     * allies; ignore walls to safely overestimate its possible reach.
     */
    private static boolean weaponCollateralSafe(Hero hero, Mob target,
                                                KindOfWeapon source, boolean missile) {
        if (!(source instanceof Weapon)) return true;
        Weapon weapon = (Weapon) source;
        boolean shocking = weapon.hasEnchant(Shocking.class, hero);
        boolean eldritch = weapon.hasEnchant(Eldritch.class, hero);
        boolean unstable = weapon.hasEnchant(Unstable.class, hero);

        // Shared Enchantment can apply the Spirit Bow's enchantment to a thrown
        // weapon, even when that weapon has no enchantment of its own.
        if (missile && hero.pointsInTalent(Talent.SHARED_ENCHANTMENT) > 0) {
            SpiritBow bow = hero.belongings.getItem(SpiritBow.class);
            if (bow != null) {
                shocking |= bow.hasEnchant(Shocking.class, hero);
                eldritch |= bow.hasEnchant(Eldritch.class, hero);
                unstable |= bow.hasEnchant(Unstable.class, hero);
            }
        }
        if (!shocking && !eldritch && !unstable) return true;

        // Eldritch (including Unstable's random Eldritch proc) can inflict
        // Terror on shopkeepers when they can see the attacker or target.
        if (eldritch || unstable) {
            for (Mob mob : Dungeon.level.mobs) {
                if (mob.isAlive() && BlastAutoPlay.isAutoAttackExcluded(mob)
                        && mob.fieldOfView != null
                        && (mob.fieldOfView[hero.pos] || mob.fieldOfView[target.pos])) {
                    return false;
                }
            }
        }
        if (!shocking && !unstable) return true;

        // Native Shocking starts with a two-cell arc, then chains one cell
        // per hit (two on water). All intermediate characters conduct arcs.
        ArrayList<Char> reached = new ArrayList<>();
        reached.add(target);
        java.util.Set<Char> characters = Actor.chars();
        for (int i = 0; i < reached.size(); i++) {
            Char from = reached.get(i);
            int radius = i == 0 ? 2
                    : Dungeon.level.water[from.pos] && !from.flying ? 2 : 1;
            for (Char ch : characters) {
                if (!ch.isAlive() || ch == hero || reached.contains(ch)
                        || Dungeon.level.distance(from.pos, ch.pos) > radius) continue;
                if (ch instanceof Mob && BlastAutoPlay.isAutoAttackExcluded((Mob) ch)) {
                    return false;
                }
                reached.add(ch);
            }
        }
        return true;
    }

    private static float meleeDamage(Hero hero, Mob target) {
        KindOfWeapon weapon = hero.belongings.attackingWeapon();
        float damage;
        if (RingOfForce.fightingUnarmed(hero)) {
            // Ordinary unarmed damage is 1..STR-8; the force ring improves both
            // bounds through the same strength-tier approximation as SPD.
            int force = Ring.getBuffedBonus(hero, RingOfForce.Force.class);
            if (hero.buff(RingOfForce.Force.class) == null) {
                damage = (1f + Math.max(1, hero.STR() - 8)) / 2f;
            } else {
                RingOfForce.BrawlersStance stance = hero.buff(RingOfForce.BrawlersStance.class);
                damage = forceUnarmedAverageDamage(hero.STR(), force, stance != null && stance.active);
                if (weapon instanceof Weapon && RingOfForce.unarmedGetsWeaponAugment(hero)) {
                    damage = ((Weapon) weapon).augment.damageFactor(damage);
                }
            }
        } else if (weapon != null) {
            damage = weaponDamage(hero, weapon);
            damage += armedForceDamage(hero, weapon);
        } else {
            damage = 1f;
        }
        PhysicalEmpower empower = hero.buff(PhysicalEmpower.class);
        if (empower != null) damage += empower.dmgBoost;
        return Math.max(0f, boostedDamage(hero, damage)
                * hitChance(hero, target, weapon, false));
    }

    private static float physicalDamage(Hero hero, Mob target, MissileWeapon weapon,
                                        KindOfWeapon damageSource) {
        float damage = weaponDamage(hero, damageSource) + armedForceDamage(hero, weapon);
        PhysicalEmpower empower = hero.buff(PhysicalEmpower.class);
        if (empower != null) damage += empower.dmgBoost;
        return Math.max(0f, boostedDamage(hero, damage)
                * hitChance(hero, target, weapon, true));
    }

    /** Midpoint of SPD's unarmed Force damage, including the Duelist's stance. */
    static float forceUnarmedAverageDamage(int strength, int force, boolean stance) {
        float tier = Math.max(1f, (strength - 8) / 2f);
        if (tier > 6f) tier = 6f + (tier - 6f) / 2f;
        float damageTier = force <= 0 ? 1f : tier;
        float damage = (Math.max(0, Math.round(damageTier + force))
                + Math.max(0, Math.round(5f * (damageTier + 1f)
                        + force * (damageTier + 1f)))) / 2f;
        if (stance) damage += Math.round(3f + tier + force * (4f + 2f * tier) / 8f);
        return damage;
    }

    /** Midpoint of SPD's weapon-tier Force damage range, without consuming RNG. */
    static float forceAverageDamage(int bonus, int tier) {
        int max = (int)(bonus * (tier + 1) / 2f);
        return (bonus + max) / 2f;
    }

    private static float armedForceDamage(Hero hero, KindOfWeapon weapon) {
        int bonus = Ring.getBuffedBonus(hero, RingOfForce.Force.class);
        if (weapon instanceof MeleeWeapon) {
            MeleeWeapon melee = (MeleeWeapon) weapon;
            float damage = forceAverageDamage(bonus, melee.tier);
            return melee.augment == null ? damage : melee.augment.damageFactor(damage);
        }
        if (weapon instanceof MissileWeapon) {
            return forceAverageDamage(bonus, ((MissileWeapon) weapon).tier);
        }
        return bonus;
    }

    private static float boostedDamage(Hero hero, float damage) {
        if (hero.heroClass != HeroClass.DUELIST
                && hero.hasTalent(Talent.WEAPON_RECHARGING)
                && (hero.buff(Recharging.class) != null
                    || hero.buff(ArtifactRecharge.class) != null)) {
            damage *= 1.025f + 0.025f * hero.pointsInTalent(Talent.WEAPON_RECHARGING);
        }
        Berserk berserk = hero.buff(Berserk.class);
        return berserk == null ? damage : berserk.damageFactor(damage);
    }

    private static float weaponDamage(Hero hero, KindOfWeapon weapon) {
        float min = weapon.min(), max = weapon.max();
        if (weapon instanceof Weapon) {
            Weapon equipped = (Weapon) weapon;
            min = equipped.augment.damageFactor(min);
            max = equipped.augment.damageFactor(max);
            if (hero.STR() > equipped.STRReq()) {
                max += hero.STR() - equipped.STRReq();
            }
        }
        return (min + max) / 2f;
    }

    private static float basicAccuracy(Hero hero, boolean thrown) {
        float accuracy = (hero.lvl + 9f) * RingOfAccuracy.accuracyMultiplier(hero);
        if (hero.buff(Bless.class) != null) accuracy *= 1.25f;
        if (hero.buff(Hex.class) != null) accuracy *= 0.8f;
        if (hero.buff(Daze.class) != null) accuracy *= 0.5f;
        if (!thrown && hero.heroClass != HeroClass.DUELIST) {
            accuracy *= 1f + 0.1f * hero.pointsInTalent(Talent.PRECISE_ASSAULT);
        }
        return accuracy;
    }

    /** Probability that two independent uniform attack/defense rolls compare favorably. */
    static float estimatedHitChance(float accuracy, float evasion) {
        if (accuracy <= 0f || evasion >= Char.INFINITE_EVASION) return 0f;
        if (evasion <= 0f || accuracy >= Char.INFINITE_ACCURACY) return 1f;
        if (accuracy < evasion) return accuracy / (2f * evasion);
        return 1f - evasion / (2f * accuracy);
    }

    static float estimatedAccuracy(Hero hero, Mob target, KindOfWeapon weapon, boolean thrown) {
        float accuracy = basicAccuracy(hero, thrown);
        if (weapon != null && (thrown || !RingOfForce.fightingUnarmed(hero))) {
            accuracy *= weapon.accuracyFactor(hero, target);
        }
        // The extra shooting talent is included in the native missile accuracy factor
        // for adjacent targets, and not applied to unrelated melee strikes.
        com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Momentum momentum =
                hero.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Momentum.class);
        if (thrown && momentum != null && momentum.freerunning()
                && hero.pointsInTalent(Talent.PROJECTILE_MOMENTUM) > 0) {
            accuracy *= 1f + hero.pointsInTalent(Talent.PROJECTILE_MOMENTUM) / 2f;
        }
        return accuracy;
    }

    private static float hitChance(Hero hero, Mob target, KindOfWeapon weapon, boolean thrown) {
        float accuracy = estimatedAccuracy(hero, target, weapon, thrown);
        float evasion = target.defenseSkill(hero);
        if (target.buff(Bless.class) != null) evasion *= 1.25f;
        if (target.buff(Hex.class) != null) evasion *= 0.8f;
        if (target.buff(Daze.class) != null) evasion *= 0.5f;
        return estimatedHitChance(accuracy, evasion);
    }

    private static Action attack(Hero hero, Mob target) {
        BlastAutoPlay.rememberCombatTarget(target);
        hero.curAction = new HeroAction.Attack(target);
        return Action.QUEUED;
    }

    private static Action zap(Hero hero, Mob target, Choice choice) {
        if (!choice.wand.blastAutoZap(hero, choice.aim)) return Action.NONE;
        BlastAutoPlay.rememberCombatTarget(target);
        return Action.STARTED;
    }

    private static Action throwMissile(Hero hero, Mob target, Choice choice) {
        MissileWeapon weapon = choice.missile;
        if (!(weapon instanceof SpiritBow.SpiritArrow)
                && !hero.belongings.backpack.contains(weapon)) return Action.NONE;
        BlastAutoPlay.rememberCombatTarget(target);
        weapon.parent = null;
        weapon.setCurrent(hero);
        if (target instanceof RotLasher) {
            BlastLog.debug("auto-combat target=RotLasher@" + target.pos
                    + " action=shoot weapon=" + weapon.getClass().getSimpleName()
                    + " hp=" + target.HP);
        }
        weapon.cast(hero, choice.aim);
        return Action.STARTED;
    }
}
