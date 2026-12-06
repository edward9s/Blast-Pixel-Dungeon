"""Regression anchors for the independent, bounded performance recorder."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
CORE = ROOT / "core/src/main/java/com/spd/blast"

class PerformanceProfileTest(unittest.TestCase):
    def test_independent_setting_and_export(self):
        settings = (CORE / "BlastSettings.java").read_text(encoding="utf-8")
        self.assertIn("GameSettings.getBoolean(PERFORMANCE_PROFILE, false)", settings)
        self.assertIn("BlastPerformance.setEnabled(value)", settings)
        tab = (CORE / "BlastSettingsTab.java").read_text(encoding="utf-8")
        self.assertIn('BlastMessages.get("settings.performance_profile")', tab)
        transfer = (CORE / "BlastSaveTransfer.java").read_text(encoding="utf-8")
        self.assertEqual(transfer.count("BlastPerformance.export();"), 2)
        self.assertIn("BlastPerformance.beginGame(saveSlot)", (CORE / "BlastLog.java").read_text(encoding="utf-8"))

    def test_bounded_windows_and_disabled_fast_path(self):
        profile = (CORE / "BlastPerformance.java").read_text(encoding="utf-8")
        self.assertIn("WINDOW_NS = 5_000_000_000L", profile)
        self.assertIn("windows.size() == MAX_WINDOWS", profile)
        self.assertIn("return enabled ? System.nanoTime() : 0L", profile)
        self.assertIn("if (started != 0L && enabled)", profile)
        self.assertEqual(profile.count("file.writeString("), 1)
        self.assertIn("decision.remove();", profile)

    def test_decision_and_render_measurements(self):
        auto = (CORE / "BlastAutoPlay.java").read_text(encoding="utf-8")
        self.assertIn("BlastPerformance.beginDecision()", auto)
        self.assertIn("BlastPerformance.finishDecision(profileStart)", auto)
        self.assertGreater(auto.count("BlastPerformance.phase("), 20)
        scene = (ROOT / "integration/shattered/patches/patch_game_scene.py").read_text(encoding="utf-8")
        self.assertIn("BlastPerformance.frame();", scene)
        self.assertIn("BlastPerformance.resetFrame();", scene)

if __name__ == "__main__":
    unittest.main()
