"""Regression checks for scoped native aiming and the two-column setting row."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
CORE = ROOT / "core/src/main/java/com/spd/blast"

class AutoAimPerformanceTests(unittest.TestCase):
    def test_collision_cache_is_scoped_to_native_prediction(self):
        source = (CORE / "BlastAutoAim.java").read_text(encoding="utf-8")
        self.assertIn("item.targetingPos(hero, cell)", source)
        self.assertIn("ACTIVE.remove();", source)
        self.assertIn("new Ballistica(from, to, params, true)", source)
        self.assertIn("if (aim == null) return new Ballistica(from, to, params).collisionPos;", source)
        self.assertNotIn("PathFinder.", source)
        self.assertIn("targetingPos.applyAsInt(target)", source)
        combat = (CORE / "BlastAutoCombat.java").read_text(encoding="utf-8")
        self.assertNotIn("QuickSlotButton.autoAim(", combat)
        self.assertIn("new BlastAutoAim(hero, target)", combat)
        self.assertIn("aimSearch.clear();", combat)
        self.assertIn("upperBound <= best.damage", combat)

    def test_checkbox_row(self):
        tab = (CORE / "BlastSettingsTab.java").read_text(encoding="utf-8")
        self.assertIn("debugLog.setRect(0, diagnosticTop, columnWidth, diagnosticHeight);", tab)
        self.assertIn("performanceProfile.setRect(columnWidth + GAP, diagnosticTop, columnWidth, diagnosticHeight);", tab)
        self.assertIn("Math.max(debugLog.reqHeight(), performanceProfile.reqHeight())", tab)

if __name__ == "__main__":
    unittest.main()
