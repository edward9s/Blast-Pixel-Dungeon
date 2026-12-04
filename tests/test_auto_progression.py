"""Check shared native shuffle behavior and guarded regional story skipping."""
from pathlib import Path
import runpy
import unittest

ROOT = Path(__file__).resolve().parents[1]
PATCH = runpy.run_path(str(ROOT / "integration/shattered/patches/patch_auto_progression.py"))
JAVA = ROOT / "core/src/main/java/com/spd/blast"


class AutoProgressionTests(unittest.TestCase):
    def test_mask_and_crown_use_same_random_methods_as_native_buttons(self):
        mask = PATCH["patch_mask"]("\tpublic void choose( HeroSubClass way ) {")
        subclass = PATCH["patch_subclass_window"](
            "HeroSubClass cls = Random.oneOf(hero.heroClass.subClasses());\n"
            "\t\t\t\t\t\t\ttome.choose(cls);")
        crown = PATCH["patch_crown"](
            "\tpublic void upgradeArmor(Hero hero, Armor armor, ArmorAbility ability) {")
        ability = PATCH["patch_ability_window"](
            "ArmorAbility abil = Random.oneOf(hero.heroClass.armorAbilities());\n"
            "\t\t\t\t\t\t\tcrown.upgradeArmor(hero, armor, abil);")
        self.assertIn("Random.oneOf(hero.heroClass.subClasses())", mask)
        self.assertIn("choose(cls);", mask)
        self.assertIn("tome.chooseRandom(hero)", subclass)
        self.assertIn("Random.oneOf(hero.heroClass.armorAbilities())", crown)
        self.assertIn("upgradeArmor(hero, armor, abil);", crown)
        self.assertIn("crown.upgradeRandomArmor(hero, armor)", ability)
        self.assertNotIn("Random.oneOf", subclass)
        self.assertNotIn("Random.oneOf", ability)

    def test_talent_all_and_single_buttons_share_allocation(self):
        native_loop = (
            "\t" * 10 + "while (Dungeon.hero.talentPointsAvailable(tier) > 0){\n"
            + "\t" * 11 + "TalentButton button = Random.element(buttons);\n"
            + "\t" * 11 + "if (Dungeon.hero.pointsInTalent(button.talent) < button.talent.maxPoints()){\n"
            + "\t" * 12 + "button.upgradeTalent();\n"
            + "\t" * 12 + "if (index == 1){\n"
            + "\t" * 13 + "break;\n"
            + "\t" * 12 + "}\n"
            + "\t" * 11 + "}\n"
            + "\t" * 10 + "};")
        ui = PATCH["patch_talent_pane"](native_loop)
        hero = PATCH["patch_hero"]("\tpublic void upgradeTalent( Talent talent ){")
        self.assertIn("Dungeon.hero.randomizeTalents(tier, index == 1,", ui)
        self.assertIn("button.upgradeTalent();", ui)
        self.assertNotIn("Random.element(buttons)", ui)
        self.assertIn("Random.element(choices)", hero)
        self.assertIn("pointsInTalent(talent) < talent.maxPoints()", hero)
        self.assertIn("upgrade.accept(talent)", hero)
        self.assertIn("if (single) break;", hero)
        self.assertIn("talentPointsAvailable(tier) >= before", hero)

    def test_region_story_is_skipped_only_during_running_auto_clear(self):
        result = PATCH["patch_interlevel"](
            "\t\t//flush the texture cache whenever moving between regions, helps reduce memory load\n"
            "\t\t\tif (Dungeon.hero == null || (loadingDepth > Statistics.deepestFloor && loadingDepth % 5 == 1)){")
        self.assertIn("mode == Mode.DESCEND && Dungeon.hero != null", result)
        self.assertIn("Dungeon.branch == 0 && loadingDepth > 1 && loadingDepth % 5 == 1", result)
        self.assertIn("BlastSettings.testAutoPlay()", result)
        self.assertIn("BlastSettings.autoClear()", result)
        self.assertIn("!com.spd.blast.BlastAutoPlay.isPaused()", result)
        self.assertIn("if (skipRegionStory) fadeTime = 0f;", result)
        self.assertIn("Document.INTROS.readPage(region);", result)
        self.assertIn("else if (Dungeon.hero == null ||", result)

    def test_automatic_progression_uses_shared_methods(self):
        auto = (JAVA / "BlastAutoProgression.java").read_text(encoding="utf-8")
        play = (JAVA / "BlastAutoPlay.java").read_text(encoding="utf-8")
        self.assertIn("hero.subClass == HeroSubClass.NONE", auto)
        self.assertIn("mask.chooseRandom(hero);", auto)
        self.assertIn("armor != null && hero.armorAbility == null", auto)
        self.assertIn("crown.upgradeRandomArmor(hero, armor);", auto)
        self.assertIn("hero.randomizeTalents(tier, false, hero::upgradeTalent);", auto)
        self.assertIn("hero.talentPointsAvailable(tier) > 0", auto)
        self.assertNotIn("Random.", auto)
        self.assertIn("if (safeToUseItem && BlastSettings.autoClear())", play)
        self.assertIn("if (BlastAutoProgression.chooseAction(hero)) return true;", play)
        self.assertIn('patch_auto_progression.py" "$root"',
                      (ROOT / "integration/shattered/apply.sh").read_text(encoding="utf-8"))

    def test_patch_rejects_changed_native_anchor(self):
        with self.assertRaises(ValueError):
            PATCH["patch_subclass_window"]("different native selection")


if __name__ == "__main__":
    unittest.main()
