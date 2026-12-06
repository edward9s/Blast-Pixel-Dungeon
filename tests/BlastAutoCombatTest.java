package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Charm;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM300;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Pylon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Skeleton;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DemonSpawner;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Thief;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Bandit;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Warlock;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLightning;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfTransfusion;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.CavesBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.noosa.Game;
import com.watabou.utils.SparseArray;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

/** Regression checks for combat eligibility and bounded LOS memory. */
public final class BlastAutoCombatTest {

    private static void check(boolean expected, boolean actual, String label) {
        if (expected != actual) throw new AssertionError(label);
    }


    private static void rank(int expected, int actual, String label) {
        if (expected != actual) throw new AssertionError(label + ": " + actual);
    }

    private static void autoAimGeometry() {
        java.util.Random random = new java.util.Random(287);
        for (int run = 0; run < 500; run++) {
            int width = 5 + random.nextInt(60), height = 5 + random.nextInt(60);
            int target = random.nextInt(width * height);
            com.watabou.utils.PathFinder.setMapSize(width, height);
            boolean[] all = new boolean[width * height];
            Arrays.fill(all, true);
            com.watabou.utils.PathFinder.buildDistanceMap(target, all, 2);
            java.util.ArrayList<Integer> expected = new java.util.ArrayList<>();
            expected.add(target);
            for (int cell = 0; cell < all.length; cell++)
                if (com.watabou.utils.PathFinder.distance[cell] < Integer.MAX_VALUE) expected.add(cell);
            java.util.ArrayList<Integer> actual = new java.util.ArrayList<>();
            rank(-1, BlastAutoAim.findCell(width, height, target, cell -> {
                actual.add(cell);
                return -1;
            }), "no possible aim");
            check(true, expected.equals(actual), "native candidate order at map edge");
            int success = expected.get(random.nextInt(expected.size()));
            rank(success, BlastAutoAim.findCell(width, height, target,
                    cell -> cell == success ? target : -1), "native first valid aim");
        }
    }

    private static void closeCombatWands() {
        Actor.clear();
        Level floor = Dungeon.level = new SewerLevel();
        floor.setSize(7, 7);
        floor.mobs = new HashSet<>();
        Arrays.fill(floor.passable, true);
        Arrays.fill(floor.heroFOV, true);

        Hero hero = Dungeon.hero = new Hero();
        hero.heroClass = HeroClass.MAGE;
        hero.subClass = HeroSubClass.BATTLEMAGE;
        hero.pos = 24;
        hero.fieldOfView = floor.heroFOV;
        Dagger weapon = new Dagger();
        weapon.level(10);
        hero.belongings.weapon = weapon;
        Actor.add(hero);

        Skeleton target = new Skeleton();
        target.pos = hero.pos + 1;
        target.state = target.WANDERING;
        floor.mobs.add(target);
        Actor.add(target);

        // Record the selected cast without needing the render or audio backend.
        WandOfMagicMissile magic = new WandOfMagicMissile() {
            @Override public boolean blastAutoZap(Hero user, int aim) { return aim == target.pos; }
        };
        magic.level(20);
        hero.belongings.backpack.items.add(magic);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED,
                "higher-damage wand should cast against an adjacent enemy");
        magic.level(0);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.QUEUED,
                "stronger melee damage should win against the same enemy");
        hero.belongings.backpack.items.remove(magic);

        WandOfLightning lightning = new WandOfLightning() {
            @Override public boolean blastAutoZap(Hero user, int aim) { return aim == target.pos; }
        };
        lightning.level(20);
        hero.belongings.backpack.items.add(lightning);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.QUEUED,
                "uncharged battlemage should avoid self-shock");
        WandOfLightning.LightningCharge charge = new WandOfLightning.LightningCharge();
        check(true, charge.attachTo(hero), "lightning charge should attach");
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED,
                "lightning charge should allow a stronger adjacent zap");

        Shopkeeper protectedMob = new Shopkeeper();
        protectedMob.pos = hero.pos - 2;
        Actor.add(protectedMob);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.QUEUED,
                "lightning may arc through the charged hero to a protected NPC");
        Actor.remove(protectedMob);
        charge.detach();
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.QUEUED,
                "self-shock restriction returns when lightning charge ends");
        hero.belongings.backpack.items.remove(lightning);

        WandOfTransfusion transfusion = new WandOfTransfusion() {
            @Override public boolean blastAutoZap(Hero user, int aim) { return aim == target.pos; }
        };
        transfusion.level(20);
        hero.belongings.backpack.items.add(transfusion);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED,
                "transfusion should damage an eligible undead enemy");
        Charm charm = new Charm();
        charm.object = hero.id();
        check(true, charm.attachTo(target), "the undead enemy should accept charm");
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.QUEUED,
                "transfusion should not be selected to heal a charmed undead enemy");
        charm.detach();
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED,
                "transfusion should be selected again after charm ends");
    }

    private static void outsideVisionAttacks() {
        Actor.clear();
        Level floor = Dungeon.level = new SewerLevel();
        floor.setSize(23, 23);
        floor.mobs = new HashSet<>();
        floor.heaps = new SparseArray<>();
        floor.traps = new SparseArray<>();
        Arrays.fill(floor.passable, true);
        Arrays.fill(floor.map, Terrain.EMPTY);

        Hero hero = Dungeon.hero = new Hero();
        hero.pos = 11 * floor.width() + 6;
        hero.fieldOfView = floor.heroFOV;
        Actor.add(hero);

        Rat target = new Rat();
        target.pos = hero.pos + 4;
        target.state = target.WANDERING;
        floor.mobs.add(target);
        Actor.add(target);

        WandOfMagicMissile missile = new WandOfMagicMissile() {
            @Override public boolean blastAutoZap(Hero user, int aim) { return aim == target.pos; }
        };
        hero.belongings.backpack.items.add(missile);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED,
                "a clear wand shot should hit beyond current vision");
        target.invisible = 1;
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.NONE,
                "an invisible enemy must be ignored");
        target.invisible = 0;

        for (int cell = hero.pos % floor.width() + 1; cell < floor.length(); cell += floor.width()) {
            floor.solid[cell] = true;
            floor.passable[cell] = false;
        }
        check(true, BlastAutoCombat.chooseAction(hero, floor.passable, new int[floor.length()])
                        == BlastAutoCombat.Action.NONE,
                "a blocked shot must not start pursuit of an unseen enemy");
        hero.belongings.backpack.items.remove(missile);

        int[] thrownAt = {-1};
        Dart dart = new Dart() {
            @Override public void cast(Hero user, int aim) { thrownAt[0] = aim; }
        };
        hero.belongings.backpack.items.add(dart);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.NONE && thrownAt[0] == -1,
                "a wall must block a throw at an unseen enemy");
        Arrays.fill(floor.solid, false);
        Arrays.fill(floor.passable, true);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED
                        && thrownAt[0] == target.pos,
                "a clear throw should hit beyond current vision");
        hero.belongings.backpack.items.remove(dart);

        WandOfFireblast fire = new WandOfFireblast() {
            @Override public boolean blastAutoZap(Hero user, int aim) { return aim == target.pos; }
        };
        hero.belongings.backpack.items.add(fire);
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.STARTED,
                "a safe fire cone may extend beyond current vision");
        floor.heaps.put(target.pos, new Heap());
        check(true, BlastAutoCombat.attackIfPossible(hero) == BlastAutoCombat.Action.NONE,
                "unseen loot in the cone must still block fire");
    }

    private static void cavesBossPhases() {
        Actor.clear();
        Notes.reset();
        Dungeon.depth = 15;
        Dungeon.branch = 0;
        Level floor = Dungeon.level = new CavesBossLevel();
        floor.setSize(33, 42);
        floor.mobs = new HashSet<>();
        floor.heaps = new SparseArray<>();
        floor.plants = new SparseArray<>();
        floor.traps = new SparseArray<>();
        floor.blobs = new HashMap<>();
        floor.locked = true;

        int width = floor.width();
        int start = 3 + 20 * width;
        int wire = start + 1;
        int water = start + 1 - width;
        int detour = start + width;
        Hero hero = Dungeon.hero = new Hero();
        hero.pos = start;
        hero.fieldOfView = floor.heroFOV;
        Actor.add(hero);

        DM300 boss = new DM300() {
            @Override public boolean isInvulnerable(Class effect) {
                // The headless test skips the native one-time warning.
                return isSupercharged() || super.isInvulnerable(effect);
            }
        };
        boss.pos = start - 1;
        boss.state = boss.HUNTING;
        Pylon first = new Pylon();
        first.pos = start + 8;
        Pylon second = new Pylon();
        second.pos = start - width;
        for (Mob mob : Arrays.asList(boss, first, second)) {
            floor.mobs.add(mob);
            Actor.add(mob);
        }
        floor.passable[boss.pos] = floor.passable[second.pos] = true;
        Arrays.fill(floor.passable, start, first.pos + 1, true);
        for (int cell : new int[] {water, detour, detour + width + 1,
                detour + width + 2, detour + 3}) {
            floor.passable[cell] = true;
        }
        for (int cell = 0; cell < floor.length(); cell++) {
            if (floor.passable[cell]) floor.map[cell] = Terrain.EMPTY;
        }
        floor.map[wire] = Terrain.INACTIVE_TRAP;
        floor.map[water] = Terrain.WATER;
        hero.fieldOfView[boss.pos] = hero.fieldOfView[second.pos] = true;
        check(true, !BlastAutoPlay.chooseAction(hero)
                        && hero.curAction instanceof HeroAction.Attack
                        && ((HeroAction.Attack) hero.curAction).target == boss,
                "DM-300 is the target before supercharging");

        boss.supercharged = true;
        first.alignment = Char.Alignment.ENEMY;
        first.state = first.HUNTING;
        CavesBossLevel.PylonEnergy energy = new CavesBossLevel.PylonEnergy();
        energy.cur = new int[floor.length()];
        energy.cur[wire] = energy.volume = 1;
        floor.water[water] = true;
        floor.blobs.put(CavesBossLevel.PylonEnergy.class, energy);
        check(true, !BlastAutoPlay.chooseAction(hero)
                        && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == detour,
                "an unseen active pylon takes priority over retreat via a dry route");
        for (int turns = 0; !floor.adjacent(hero.pos, first.pos) && turns < 12; turns++) {
            check(true, hero.curAction instanceof HeroAction.Move
                            && hero.curAction.dst != wire && hero.curAction.dst != water,
                    "pylon pursuit stays off live wires and water");
            hero.pos = hero.curAction.dst;
            BlastAutoPlay.chooseAction(hero);
        }
        check(true, floor.adjacent(hero.pos, first.pos), "the dry detour reaches attack range");
        hero.fieldOfView[first.pos] = true;
        check(true, !BlastAutoPlay.chooseAction(hero)
                        && hero.curAction instanceof HeroAction.Attack
                        && ((HeroAction.Attack) hero.curAction).target == first,
                "attack the active pylon from dry ground");

        Actor.remove(first);
        floor.mobs.remove(first);
        boss.supercharged = false;
        Arrays.fill(hero.fieldOfView, false);
        check(true, BlastAutoCombat.cavesBossTarget(hero) == boss
                        && !BlastAutoPlay.chooseAction(hero)
                        && hero.curAction instanceof HeroAction.Move,
                "resume pursuit of DM-300 when the first pylon falls");
        boss.supercharged = true;
        second.alignment = Char.Alignment.ENEMY;
        second.state = second.HUNTING;
        check(true, BlastAutoCombat.cavesBossTarget(hero) == second,
                "read the newly active pylon on the next charge");
    }

    public static void main(String[] args) {
        autoAimGeometry();
        Game.version = "test";
        Level floor = new SewerLevel();
        floor.setSize(7, 7);
        int center = 3 + 3 * floor.width();
        int diagonal = center + 1 + floor.width();
        check(true, BlastAutoWands.dryFireCell(floor, center), "dry floor can contain a cast");
        for (int grass : new int[] {Terrain.GRASS, Terrain.HIGH_GRASS, Terrain.FURROWED_GRASS}) {
            floor.flamable[diagonal] = (Terrain.flags[grass] & Terrain.FLAMABLE) != 0;
            check(false, BlastAutoWands.dryFireCell(floor, center), "nearby grass can spread fire");
            floor.flamable[diagonal] = false;
        }
        floor.flamable[center] = true;
        check(false, BlastAutoWands.dryFireCell(floor, center), "flammable impact tile");
        check(true, BlastAutoWands.fireSensitive(new ScrollOfIdentify()), "loose scroll");
        check(true, BlastAutoWands.fireSensitive(new BlastHastePickup()), "Speed Boots");
        check(true, BlastAutoWands.fireSensitive(new BlastRadiusPickup()), "blast-radius pickup");
        check(true, BlastAutoWands.fireSensitive(new Bomb()), "fire can chain a loose bomb");

        Rat rat = new Rat();
        Hero hero = new Hero();
        check(true, BlastAutoCombat.canFight(hero, rat), "sleeping enemies can be targeted");
        check(true, BlastAutoPlay.canSummonAttack(rat), "summoned allies can target sleeping enemies");
        rat.state = rat.WANDERING;
        check(true, BlastAutoCombat.canFight(hero, rat), "wandering enemies can be targeted");
        rat.state = rat.HUNTING;
        check(true, BlastAutoCombat.canFight(hero, rat), "hunting enemies can be targeted");

        check(true, BlastAutoPlay.canPursue(1, 3, true), "brief LOS loss");
        check(true, BlastAutoPlay.canPursue(8, 2, true), "last memory turn");
        check(false, BlastAutoPlay.canPursue(9, 2, true), "bounded memory");
        check(false, BlastAutoPlay.canPursue(1, 1, true), "already beside last seen cell");
        check(false, BlastAutoPlay.canPursue(1, 3, false), "unreachable location");

        // An attacking melee opponent takes precedence over a thief or spellcaster.
        rank(0, BlastAutoPlay.combatPriority(new Rat(), true),
                "immediate melee danger");
        rank(1, BlastAutoPlay.combatPriority(new Thief(), false),
                "thief priority");
        rank(1, BlastAutoPlay.combatPriority(new Bandit(), false),
                "bandit inherits thief priority");
        rank(1, BlastAutoPlay.combatPriority(new Warlock(), false),
                "ranged priority");
        rank(2, BlastAutoPlay.combatPriority(new Rat(), false),
                "non-threatening melee opponent");

        // A nearer regular melee enemy cannot override a distant thief or caster.
        check(true, BlastAutoPlay.betterTarget(1, 5, 6, 2, 0, 1),
                "special priority before regular melee");
        check(true, BlastAutoPlay.betterTarget(0, 1, 1, 1, 2, 2),
                "immediate danger before special priority");
        check(true, BlastAutoPlay.betterTarget(1, 2, 5, 1, 4, 2),
                "shorter safe path among equal-priority targets");
        check(false, BlastAutoPlay.betterTarget(1, 4, 2, 1, 2, 5),
                "longer safe path loses equal-priority tie");

        // Both enemy types use the same damage comparison, even at point blank.
        check(true, BlastAutoCombat.preferRemote(3f, 0f), "remote attack before movement");
        check(true, BlastAutoCombat.preferRemote(6f, 5f), "stronger remote attack");
        check(true, BlastAutoCombat.preferRemote(5f, 5f), "remote wins damage tie");
        check(false, BlastAutoCombat.preferRemote(3f, 5f), "stronger melee attack");
        check(false, BlastAutoCombat.preferRemote(0f, 0f), "no damaging remote attack");
        check(false, BlastAutoCombat.corrosionDistanceSafe(3), "nearby corrosion");
        check(true, BlastAutoCombat.corrosionDistanceSafe(4), "minimum corrosion distance");

        check(false, BlastAutoPlay.highEvasion(false, 19, 10),
                "ordinary evasion");
        check(true, BlastAutoPlay.highEvasion(false, 20, 10),
                "exactly twice hero accuracy");
        check(true, BlastAutoPlay.highEvasion(true, 1, 100),
                "wraith special case");

        check(true, BlastAutoPlay.avoidEvasiveNeutral(Char.Alignment.NEUTRAL, true),
                "high-evasion neutral is ignored");
        check(false, BlastAutoPlay.avoidEvasiveNeutral(Char.Alignment.ENEMY, true),
                "high-evasion enemy is eligible for wands");
        check(false, BlastAutoPlay.avoidEvasiveNeutral(Char.Alignment.NEUTRAL, false),
                "ordinary neutral behavior is unchanged");

        check(true, BlastAutoPlay.isAutoAttackExcluded(new Shopkeeper()),
                "shopkeeper must not be auto-attacked");
        check(true, BlastAutoPlay.isAutoAttackExcluded(new Ghost()),
                "ghost quest giver must not be auto-attacked");
        check(true, BlastAutoPlay.isAutoAttackExcluded(new Wandmaker()),
                "wandmaker must not be auto-attacked");
        check(true, BlastAutoPlay.isAutoAttackExcluded(new Blacksmith()),
                "blacksmith must not be auto-attacked");
        check(true, BlastAutoPlay.isAutoAttackExcluded(new Imp()),
                "imp must not be auto-attacked");
        check(false, BlastAutoPlay.isAutoAttackExcluded(new Rat()),
                "ordinary enemies remain eligible");
        check(true, BlastAutoPlay.isAutoAttackExcluded(new DemonSpawner()),
                "demon spawners must not be auto-attacked");

        // The impact cell and all eight adjacent cells are dangerous.
        rank(0, BlastAutoCombat.blastWaveOutsideRadius(24, 24, 7) ? 1 : 0,
                "self blast is unsafe");
        rank(0, BlastAutoCombat.blastWaveOutsideRadius(24, 25, 7) ? 1 : 0,
                "adjacent blast is unsafe");
        rank(0, BlastAutoCombat.blastWaveOutsideRadius(24, 32, 7) ? 1 : 0,
                "diagonal blast is unsafe");
        rank(1, BlastAutoCombat.blastWaveOutsideRadius(24, 26, 7) ? 1 : 0,
                "two horizontal cells are safe");
        rank(1, BlastAutoCombat.blastWaveOutsideRadius(24, 38, 7) ? 1 : 0,
                "two vertical cells are safe");
        rank(1, BlastAutoCombat.blastWaveOutsideRadius(20, 21, 7) ? 1 : 0,
                "row wrapping is not adjacency");

        // SPD 4.0.3 Force bonus scales with weapon tier; estimates never roll RNG.
        check(true, BlastAutoCombat.forceAverageDamage(0, 5) == 0f, "no Force bonus");
        check(true, BlastAutoCombat.forceAverageDamage(3, 1) == 3f, "tier one Force");
        check(true, BlastAutoCombat.forceAverageDamage(3, 2) == 3.5f, "integer maximum");
        check(true, BlastAutoCombat.forceAverageDamage(3, 5) == 6f, "tier five Force");
        check(true, BlastAutoCombat.forceAverageDamage(-3, 2) == -3.5f, "cursed Force");
        check(true, BlastAutoCombat.forceAverageDamage(-3, 5) == -6f, "cursed tier five Force");

        closeCombatWands();
        outsideVisionAttacks();
        cavesBossPhases();
        System.out.println("BlastAutoCombatTest passed");
    }
}
