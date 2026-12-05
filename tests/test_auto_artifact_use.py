#!/usr/bin/env python3
"""Keep functional artifact use independent of upgrade level."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_artifacts import patch_hourglass, patch_rose

ROOT = Path(__file__).resolve().parents[1]
AUTO = ROOT / "core/src/main/java/com/spd/blast/BlastAutoArtifacts.java"
FIXTURE = """class TimekeepersHourglass {
    void manualSelection() {
									//This might be really good...
									for (Mob mob : Dungeon.level.mobs.toArray( new Mob[0] )) {
										if (Dungeon.level.heroFOV[mob.pos]) {
											artifactProc(mob, visiblyUpgraded(), 1);
										}
									}

									GLog.i( Messages.get(TimekeepersHourglass.class, "onfreeze") );
									GameScene.flash(0x80FFFFFF);
									Sample.INSTANCE.play(Assets.Sounds.TELEPORT);

									Invisibility.dispel(Dungeon.hero);
									activeBuff = new timeFreeze();
									Talent.onArtifactUsed(Dungeon.hero);
									activeBuff.attachTo(Dungeon.hero);
									charge--;
									((timeFreeze)activeBuff).processTime(0f);
    }
	@Override
	public void activate(Char ch) {}
}
"""


class AutoArtifactUseTests(unittest.TestCase):
    def test_native_freeze_is_shared_and_automatic_activation_resumes(self):
        source = patch_hourglass(FIXTURE)
        combat = source.split("public boolean blastFreeze(Hero hero) {", 1)[1].split("}", 1)[0]
        escape = source.split("public boolean blastFreezeForEscape(Hero hero, int steps) {", 1)[1].split("}", 1)[0]
        auto = source.split("private boolean startBlastFreeze(Hero hero) {", 1)[1].split("}", 1)[0]
        self.assertIn("charge < chargeCap", combat)
        self.assertIn("steps / hero.speed() > 2f * charge", escape)
        self.assertIn("return startBlastFreeze(hero);", combat)
        self.assertIn("return startBlastFreeze(hero);", escape)
        self.assertIn("activeBuff != null", auto)
        self.assertIn("actions(hero).contains(AC_ACTIVATE)", auto)
        self.assertIn("freezeTime();", auto)
        self.assertIn("hero.next();", auto)
        self.assertNotIn("WndOptions", auto)
        self.assertEqual(source.count("freezeTime();"), 2)
        self.assertEqual(source.count("activeBuff = new timeFreeze();"), 1)
        self.assertEqual(source.count("charge--;"), 1)

    def test_functional_artifacts_do_not_require_upgrade_headroom(self):
        source = AUTO.read_text(encoding="utf-8")
        for artifact in ("CloakOfShadows", "TalismanOfForesight", "HolyTome",
                         "MasterThievesArmband", "SkeletonKey"):
            self.assertIn(f"usable(hero, {artifact}.class)", source)
            self.assertNotIn(f"trainable(hero, {artifact}.class)", source)
        self.assertIn("!key.blastCanGainLevels()", source)
        self.assertIn("trainable(hero, ChaliceOfBlood.class)", source)
        self.assertIn("trainable(hero, HornOfPlenty.class)", source)
        self.assertIn("trainable(hero, TimekeepersHourglass.class)", source)
        self.assertIn("usable(hero, TimekeepersHourglass.class)", source)
        self.assertIn("!targets.isEmpty() && hero.invisible == 0 && safe[hero.pos]", source)
        self.assertIn("hourglass.blastFreeze(hero)", source)

    def test_mobility_preserves_native_landing_and_retreat_rules(self):
        mobility = AUTO.with_name("BlastAutoMobility.java").read_text(encoding="utf-8")
        play = AUTO.with_name("BlastAutoPlay.java").read_text(encoding="utf-8")
        patch = (ROOT / "integration/shattered/patches/patch_auto_artifacts.py").read_text(encoding="utf-8")
        self.assertIn("safe[cell] && connected[cell] != Integer.MAX_VALUE", mobility)
        self.assertIn("chains.blastCanPull(hero, cell)", mobility)
        self.assertIn("use + RESERVE > chains.blastPullRange(hero)", mobility)
        self.assertIn("distances[goal] - remaining[cell] - use", mobility)
        self.assertIn("!hero.rooted && !hero.flying", mobility)
        self.assertIn("level.visited[cell] || level.mapped[cell]", patch)
        self.assertIn("level.solid[cell] || !level.passable[cell] || level.pit[cell]", patch)
        self.assertIn("Actor.findChar(cell) != null", patch)
        self.assertIn("level.solid[cell + offset]", patch)
        self.assertIn("chainLocation(chain, hero);", patch)
        self.assertIn("BlastAutoMobility.escapeHazard(hero, safe)", play)
        self.assertIn("BlastAutoMobility.freezeEscape(hero, PathFinder.distance[exit])", play)
        self.assertIn("BlastAutoMobility.escapeThreat(hero, lastAttacker.pos, step, safe)", play)
        self.assertIn("BlastAutoMobility.shortcut(hero, roaming.destination(), idleSafe, idleDistances)", play)

    def test_rose_shares_manual_summon_and_filters_spawn_cells(self):
        fixture = (
            "class DriedRose {\n"
            "\t\t\t\tif (spawnPoints.size() > 0) {\n"
            "\t\t\t\t\tghost = new GhostHero( this );\n"
            "\t\t\t\t\tcharge = 0;\n"
            "\t\t\t\t} else\n"
            '\t\t\t\t\tGLog.i( Messages.get(this, "no_space") );\n'
            "\tprivate void findGhost(){\n"
            "\t\t@Override\n\t\tpublic boolean interact(Char c) {\n"
        )
        result = patch_rose(fixture)
        self.assertEqual(result.count("ghost = new GhostHero( this );"), 1)
        self.assertEqual(result.count("summon(hero, spawnPoints);"), 2)
        self.assertIn("actions(hero).contains(AC_SUMMON)", result)
        self.assertIn("safe[cell]", result)
        self.assertIn("!Dungeon.level.pit[cell]", result)
        self.assertIn("Dungeon.level.traps.get(cell) == null", result)
        self.assertIn("Dungeon.level.plants.get(cell) == null", result)
        self.assertIn("if (spawnPoints.isEmpty()) return false;", result)
        self.assertIn("super.interact(hero);", result)
        with self.assertRaises(ValueError):
            patch_rose(fixture.replace("new GhostHero( this )", "new GhostHero()"))

    def test_ghost_outfit_preserves_hero_equipment_and_checks_curses(self):
        patch = (ROOT / "integration/shattered/patches/patch_auto_artifacts.py").read_text(encoding="utf-8")
        gear = AUTO.with_name("BlastAutoEquipment.java").read_text(encoding="utf-8")
        self.assertIn("actions(hero).contains(AC_OUTFIT)", patch)
        self.assertIn("|| item.unique || item.cursed", patch)
        self.assertIn("!next.hasCurseEnchant()", patch)
        self.assertIn("item.cursedKnown && next.checkSeal() == null", patch)
        self.assertIn("item instanceof MeleeWeapon && weapon == null", patch)
        self.assertIn("item instanceof Armor && armor == null", patch)
        self.assertIn("next.STRReq() <= ghostStrength()", patch)
        self.assertIn("next.checkSeal() == null", patch)
        self.assertIn("hero.belongings.backpack.items.contains(item)", patch)
        self.assertIn("if (roseSpare(hero, item)) return Pickup.KEEP;", gear)
        self.assertIn("return isUpgrade(hero, item) || roseSpare(hero, item);", gear)
        self.assertIn("Dungeon.quickslot.contains(item) || isUpgrade(hero, item)", gear)
        self.assertIn("|| !isSaleCandidate(hero, item)", gear)
        self.assertIn("rose.blastOutfit(hero, item)", gear)
        manage = gear.split("static boolean manage(Hero hero)", 1)[1]
        self.assertLess(manage.index("equipBetterWeapon(hero) || equipBetterArmor(hero)"),
                        manage.index("outfitRose(hero)"))

    def test_sandals_only_use_contextual_effects(self):
        source = AUTO.read_text(encoding="utf-8")
        patch = (ROOT / "integration/shattered/patches/patch_auto_artifacts.py").read_text(encoding="utf-8")
        self.assertIn("rose.blastSummon(hero, safe)", source)
        self.assertIn("usable(hero, DriedRose.class)", source)
        self.assertIn("usable(hero, SandalsOfNature.class)", source)
        self.assertIn("hero.subClass != HeroSubClass.WARDEN", source)
        self.assertIn("hero.buff(Healing.class) != null", source)
        self.assertIn("target.isImmune(Poison.class)", source)
        self.assertIn("target.isImmune(Blindness.class)", source)
        self.assertIn("target.isImmune(Vertigo.class)", source)
        self.assertIn("sandals.blastActivate(hero, cell)", source)
        self.assertIn("actions(hero).contains(AC_ROOT)", patch)
        self.assertIn("Dungeon.level.distance(hero.pos, cell) > 3", patch)
        self.assertIn("cellSelector.onSelect(cell)", patch)

    def test_native_anchor_changes_fail_fast(self):
        with self.assertRaises(ValueError):
            patch_hourglass(FIXTURE.replace("processTime(0f)", "processTime(1f)"))


if __name__ == "__main__":
    unittest.main()
