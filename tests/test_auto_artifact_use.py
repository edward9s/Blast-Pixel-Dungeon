#!/usr/bin/env python3
"""Keep functional artifact use independent of upgrade level."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_artifacts import patch_hourglass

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
        auto = source.split("public boolean blastFreeze(Hero hero) {", 1)[1].split("}", 1)[0]
        self.assertIn("charge < chargeCap || activeBuff != null", auto)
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

    def test_native_anchor_changes_fail_fast(self):
        with self.assertRaises(ValueError):
            patch_hourglass(FIXTURE.replace("processTime(0f)", "processTime(1f)"))


if __name__ == "__main__":
    unittest.main()
