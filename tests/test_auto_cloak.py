#!/usr/bin/env python3
"""Regression guard for batching automatic cloak training."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
PATCH = ROOT / "integration/shattered/patches/patch_auto_artifacts.py"
AUTO = ROOT / "core/src/main/java/com/spd/blast/BlastAutoArtifacts.java"


class AutoCloakTests(unittest.TestCase):
    def test_automatic_stealth_requires_full_charge(self):
        source = PATCH.read_text(encoding="utf-8")
        method = source.split("public boolean blastStartStealth(Hero hero) {", 1)[1].split("}", 1)[0]
        self.assertIn("charge < chargeCap || activeBuff != null", method)
        self.assertIn("!actions(hero).contains(AC_STEALTH)", method)
        self.assertIn("execute(hero, AC_STEALTH);", method)
        self.assertLess(method.index("charge < chargeCap"), method.index("execute(hero, AC_STEALTH);"))

    def test_automatic_stealth_checks_invisibility_without_level_limit(self):
        source = AUTO.read_text(encoding="utf-8")
        self.assertIn("usable(hero, CloakOfShadows.class)", source)
        self.assertNotIn("trainable(hero, CloakOfShadows.class)", source)
        self.assertIn("hero.invisible == 0 && cloak != null && cloak.blastStartStealth(hero)", source)
        self.assertIn("artifact.blastCanGainLevels()", source)


if __name__ == "__main__":
    unittest.main()
