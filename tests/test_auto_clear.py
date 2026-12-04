#!/usr/bin/env python3
"""Regression checks for main-dungeon automatic progression."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_clear import patch

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "core/src/main/java/com/spd/blast"
AUTO = (JAVA / "BlastAutoPlay.java").read_text(encoding="utf-8")
CLEAR = (JAVA / "BlastAutoClear.java").read_text(encoding="utf-8")
TAB = (JAVA / "BlastSettingsTab.java").read_text(encoding="utf-8")
SETTINGS = (JAVA / "BlastSettings.java").read_text(encoding="utf-8")
ASCENT = """\t\tif (transition.type == LevelTransition.Type.REGULAR_ENTRANCE
\t\t\t\t&& hero.belongings.getItem(Amulet.class) != null
\t\t\t\t&& hero.buff(AscensionChallenge.class) == null) {
\t\t\t\t\t\t\tif (index == 0){
\t\t\t\t\t\t\t\tBuff.affect(hero, AscensionChallenge.class);
\t\t\t\t\t\t\t\tStatistics.highestAscent = 25;
\t\t\t\t\t\t\t\tHallsBossLevel.super.activateTransition(hero, transition);
\t\t\t\t\t\t\t}
\t\t}
"""


class AutoClearTests(unittest.TestCase):
    def test_hidden_persistent_default_off(self):
        self.assertIn("getBoolean(AUTO_CLEAR, false)", SETTINGS)
        self.assertIn("GameSettings.put(AUTO_CLEAR, value)", SETTINGS)
        self.assertIn("BlastSettings.setAutoClear(checked())", TAB)
        self.assertIn("BlastSettings.setAutoClear(false);", TAB)
        options = TAB.split("testOptions = new CheckBox[]{", 1)[1].split("};", 1)[0]
        self.assertTrue(options.strip().endswith("autoPlay, autoClear"))
        self.assertIn("infiniteBlacksmithFavor, autoFarming", options)

    def test_actual_exploration_and_task_priority(self):
        self.assertIn("level.map[cell] == Terrain.SECRET_DOOR", CLEAR)
        self.assertIn("level.passable[cell] || level.avoid[cell]", CLEAR)
        self.assertIn("!level.visited[cell] && !visible[cell]", CLEAR)
        self.assertNotIn("level.mapped[cell]", CLEAR)
        self.assertIn("!returning && !explored(level, hero.fieldOfView)", CLEAR)
        self.assertIn("!BlastAutoClear.returning(hero) ? level.visited : level.mapped", AUTO)
        self.assertLess(AUTO.index("BlastAutoBarricade.chooseAction(hero"),
                        AUTO.index("BlastAutoClear.chooseAction(hero"))
        self.assertLess(AUTO.index("BlastAutoClear.chooseAction(hero"),
                        AUTO.index("BlastAutoFarming.chooseAction(hero"))
        self.assertIn("!(BlastSettings.autoClear() && Dungeon.branch == 0)", AUTO)

    def test_direction_and_native_safe_transition(self):
        self.assertIn("hero.belongings.getItem(Amulet.class) != null", CLEAR)
        self.assertIn("hero.buff(AscensionChallenge.class) != null", CLEAR)
        self.assertIn("transition.destBranch != 0", CLEAR)
        self.assertIn("transition.destDepth == depth + 1", CLEAR)
        self.assertIn("transition.destDepth == depth - 1", CLEAR)
        self.assertIn("transition.type == LevelTransition.Type.SURFACE", CLEAR)
        self.assertIn("Dungeon.branch != 0 || level.locked || hero.rooted || hero.flying", CLEAR)
        self.assertIn("!level.passable[cell] || !safe[cell]", CLEAR)
        self.assertIn("distances[cell] >= shortest", CLEAR)
        self.assertIn("new HeroAction.LvlTransition(goal)", CLEAR)
        self.assertIn("BlastAutoPlay.firstStep(goal, safe, distances)", CLEAR)
        self.assertNotIn("Dungeon.depth =", CLEAR)

    def test_ascension_confirmation_pauses_and_resumes_only_on_accept(self):
        result = patch(ASCENT)
        self.assertIn("if (autoClear) com.spd.blast.BlastAutoPlay.restorePause(hero, true);", result)
        self.assertIn("!com.spd.blast.BlastAutoPlay.manualActionActive(hero)", result)
        self.assertLess(result.index("if (index == 0)"),
                        result.index("restorePause(hero, false)"))
        self.assertLess(result.index("restorePause(hero, false)"),
                        result.index("HallsBossLevel.super.activateTransition"))
        with self.assertRaises(ValueError):
            patch(ASCENT.replace("Statistics.highestAscent = 25;", "")
                  .replace("HallsBossLevel.super.activateTransition(hero, transition);", "other();"))


if __name__ == "__main__":
    unittest.main()
