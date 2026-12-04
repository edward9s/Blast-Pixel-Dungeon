#!/usr/bin/env python3
"""Regression checks for unlimited blacksmith favor."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_blacksmith_favor import patch_quest, patch_window

ROOT = Path(__file__).resolve().parents[1]
QUEST = """\t\tpublic static boolean rewardsAvailable(){
\t\t\treturn favor > 0
\t\t\t\t\t|| (Quest.smithRewards != null && Quest.smiths > 0)
\t\t\t\t\t|| (pickaxe != null && freePickaxe);
\t\t}
"""
WINDOW = """		RenderedTextBlock message = PixelScene.renderTextBlock( Messages.get(this, "prompt", Blacksmith.Quest.favor), 6 );
							Blacksmith.Quest.favor -= pickaxeCost;
		pickaxe.enable(Blacksmith.Quest.pickaxe != null && Blacksmith.Quest.favor >= pickaxeCost);
		reforge.enable(Blacksmith.Quest.favor >= reforgecost);
		harden.enable(Blacksmith.Quest.favor >= hardenCost);
		upgrade.enable(Blacksmith.Quest.favor >= upgradeCost);
							Blacksmith.Quest.favor -= 2000;
		smith.enable(Blacksmith.Quest.favor >= 2000);
							new Gold(Blacksmith.Quest.favor).doPickUp(Dungeon.hero, Dungeon.hero.pos);
							Blacksmith.Quest.favor = 0;
		cashOut.enable(Blacksmith.Quest.favor > 0);
					Blacksmith.Quest.favor -= 500 + 1000*Blacksmith.Quest.reforges;
				Blacksmith.Quest.favor -= 500 + 1000*Blacksmith.Quest.hardens;
				Blacksmith.Quest.favor -= upgradeCost;
"""


class BlacksmithFavorTests(unittest.TestCase):
    def test_native_rewards_and_saved_balance(self):
        patched = patch_quest(QUEST)
        self.assertIn("return com.spd.blast.BlastSettings.infiniteBlacksmithFavor() || favor >= cost;", patched)
        self.assertIn("if (!com.spd.blast.BlastSettings.infiniteBlacksmithFavor()) favor -= cost;", patched)
        self.assertIn("return (completed && com.spd.blast.BlastSettings.infiniteBlacksmithFavor()) || favor > 0", patched)
        self.assertIn("pickaxe != null && freePickaxe", patched)

    def test_all_five_services_and_real_cashout(self):
        patched = patch_window(WINDOW)
        self.assertEqual(patched.count("Blacksmith.Quest.canSpendFavor("), 5)
        self.assertEqual(patched.count("Blacksmith.Quest.spendFavor("), 5)
        self.assertNotIn("Blacksmith.Quest.favor -=", patched)
        self.assertIn('BlastMessages.get("blacksmith.infinite_favor")', patched)
        self.assertIn("new Gold(Blacksmith.Quest.favor)", patched)
        self.assertIn("Blacksmith.Quest.favor = 0;", patched)
        self.assertIn("cashOut.enable(Blacksmith.Quest.favor > 0)", patched)
        with self.assertRaises(ValueError):
            patch_window(patched)

    def test_setting_visible_independently_of_debug(self):
        settings = (ROOT / "core/src/main/java/com/spd/blast/BlastSettings.java").read_text(encoding="utf-8")
        tab = (ROOT / "core/src/main/java/com/spd/blast/BlastSettingsTab.java").read_text(encoding="utf-8")
        self.assertIn("getBoolean(INFINITE_BLACKSMITH_FAVOR, false)", settings)
        self.assertIn("GameSettings.put(INFINITE_BLACKSMITH_FAVOR, value)", settings)
        self.assertIn("BlastSettings.setInfiniteBlacksmithFavor(checked())", tab)
        self.assertIn("infiniteBlacksmithFavor.setRect(0, debugLog.bottom() + GAP", tab)
        self.assertIn("float bottom = infiniteBlacksmithFavor.bottom();", tab)
        options = tab.split("testOptions = new CheckBox[]{", 1)[1].split("};", 1)[0]
        self.assertNotIn("infiniteBlacksmithFavor", options)


if __name__ == "__main__":
    unittest.main()
