#!/usr/bin/env python3
"""Guard the small auto-alchemy integration without changing native UI behavior."""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from integration.shattered.patches.patch_auto_alchemists_toolkit import patch as patch_toolkit
from integration.shattered.patches.patch_auto_divination import patch as patch_divination


ROOT = Path(__file__).resolve().parents[1]
ALCHEMY = (ROOT / "core/src/main/java/com/spd/blast/BlastAutoAlchemy.java")
AUTO = (ROOT / "core/src/main/java/com/spd/blast/BlastAutoPlay.java")
FOOD = (ROOT / "core/src/main/java/com/spd/blast/BlastAutoFood.java")


class AutoAlchemyTests(unittest.TestCase):
    def test_visible_visited_or_mapped_pot_without_navigation(self):
        source = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("static boolean knownPot(Level level)", source)
        self.assertIn("level.map, level.heroFOV, level.visited, level.mapped", source)
        self.assertIn("terrain[cell] == Terrain.ALCHEMY", source)
        self.assertIn("visible[cell] || visited[cell] || mapped[cell]", source)
        self.assertIn("boolean potKnown = knownPot(Dungeon.level)", source)
        self.assertNotIn("PathFinder", source)
        self.assertNotIn("HeroAction.Move", source)
        self.assertNotIn("switchScene(", source)
        self.assertNotIn("buildDistanceMap", source)

    def test_safe_idle_priority(self):
        source = AUTO.read_text(encoding="utf-8")
        self.assertEqual(source.count("BlastAutoAlchemy.brewIfPossible(hero, safe[hero.pos], allowToolkitSwap)"), 1)
        self.assertLess(source.index("BlastAutoFood.eatIfNeeded(hero)"),
                        source.index("BlastAutoAlchemy.brewIfPossible("))
        self.assertLess(source.index("BlastAutoAlchemy.brewIfPossible("),
                        source.index("BlastAutoPickup.chooseAction("))
        alchemy = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("!safeHere || BlastAutoPlay.hasVisibleEnemy(hero)", alchemy)

    def test_divination_priority_and_native_window(self):
        auto = AUTO.read_text(encoding="utf-8")
        self.assertLess(auto.index("BlastAutoAlchemy.divineIfPossible("),
                        auto.index("BlastAutoArtifacts.feed("))
        self.assertLess(auto.index("BlastAutoAlchemy.divineIfPossible("),
                        auto.index("BlastAutoAlchemy.brewIfPossible("))
        source = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("!Potion.allKnown() || !Scroll.allKnown() || !Ring.allKnown()", source)
        self.assertIn("new ExoticScroll.ScrollToExotic()", source)
        self.assertIn("item instanceof ScrollOfIdentify && hasUnknownTypes()", source)
        fixture = ("class ScrollOfDivination {\n"
                   "\t@Override\n\tpublic void doRead() {\n"
                   "\t\t} else {\n\t\t\tGameScene.show(new WndDivination(IDed));\n"
                   "\t}\n}\n")
        with TemporaryDirectory() as temp:
            path = Path(temp) / "ScrollOfDivination.java"
            path.write_text(fixture, encoding="utf-8")
            patch_divination(path)
            patched = path.read_text(encoding="utf-8")
            self.assertIn("execute(hero, AC_READ);", patched)
            self.assertIn("else if (!blastAutomaticRead)", patched)
            self.assertIn("finally {", patched)
            self.assertIn("blastAutomaticRead = false;", patched)
            with self.assertRaises(SystemExit):
                patch_divination(path)

    def test_recipe_and_inventory_integrity(self):
        source = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("new MeatPie.Recipe()", source)
        self.assertIn("recipe.testIngredients(ingredients)", source)
        self.assertIn("availableToolkit(hero, allowToolkitSwap)", source)
        self.assertIn("toolkit.canBrewNow(hero)", source)
        self.assertIn("shouldUseToolkit(potKnown, plannedEnergy, portable, cost)", source)
        self.assertLess(source.index("if (useToolkit && prepareToolkit(hero, toolkit))"),
                        source.index("recipe.brew(ingredients)"))
        self.assertIn("spendEnergy(cost, useToolkit ? toolkit : null)", source)
        self.assertLess(source.index("if (plannedEnergy + portable < cost) {"),
                        source.index("recipe.brew(ingredients)"))
        self.assertIn("ingredient.detachAll(hero.belongings.backpack)", source)
        self.assertIn("if (!result.collect()) {", source)
        self.assertIn("Dungeon.level.drop(result, hero.pos)", source)
        self.assertIn("Dungeon.energy -= cost", source)
        self.assertIn("Catalog.countUses(EnergyCrystal.class, cost)", source)
        self.assertIn("Statistics.itemsCrafted +=", source)
        self.assertIn("Badges.validateItemsCrafted()", source)
        self.assertIn("Item.updateQuickslot()", source)
        self.assertIn("hero.spendAndNext(Actor.TICK)", source)

    def test_potion_fuel_is_planned_and_preserves_levitation(self):
        source = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("plannedEnergy + portable < cost && (potKnown || toolkit != null)", source)
        self.assertIn("!(potion instanceof PotionOfLevitation)", source)
        self.assertIn("Collections.frequency(ingredients, potion)", source)
        self.assertLess(source.index("if (plannedEnergy + portable < cost) {"),
                        source.index("recipe.brew(ingredients)"))
        self.assertLess(source.index("portion.energize(hero)"),
                        source.index("spendEnergy(cost, useToolkit ? toolkit : null)"))

    def test_pharmacophobia_healing_stacks_are_energized(self):
        source = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("Dungeon.isChallenged(Challenges.NO_HEALING)", source)
        self.assertIn("&& energizeBlockedHealing(hero)", source)
        helper = source.split("private static boolean energizeBlockedHealing(", 1)[1].split(
            "private static boolean energize(", 1)[0]
        self.assertIn("hero.belongings.getAllItems(Potion.class)", helper)
        self.assertIn("pharmacophobiaPotion(potion)", helper)
        self.assertIn("return energize(hero, potion)", helper)
        self.assertNotIn("isIdentified", helper)
        self.assertNotIn("RESERVE", helper)
        self.assertIn("item.detachAll(hero.belongings.backpack)", source)
        self.assertIn("type == PotionOfHealing.class", source)

    def test_native_toolkit_warmup_gate_patch(self):
        fixture = ("class AlchemistsToolkit {\n"
                   "\t\t\t\t\t\t\tDungeon.energy -= 6;\n"
                   "\t\t\t\t\t\t\tSample.INSTANCE.play(Assets.Sounds.DRINK);\n"
                   "\t\t\t\t\t\t\tSample.INSTANCE.playDelayed(Assets.Sounds.PUFF, 0.5f);\n"
                   "\t\t\t\t\t\t\tDungeon.hero.sprite.operate(Dungeon.hero.pos);\n"
                   "\t\t\t\t\t\t\tupgrade();\n"
                   "\t\t\t\t\t\t\tCatalog.countUse(AlchemistsToolkit.class);\n"
                   "\tpublic int availableEnergy(){\n"
                   "\t\treturn charge;\n"
                   "\t}\n"
                   "}\n")
        with TemporaryDirectory() as temp:
            path = Path(temp) / "AlchemistsToolkit.java"
            path.write_text(fixture, encoding="utf-8")
            patch_toolkit(path)
            patched = path.read_text(encoding="utf-8")
            self.assertIn("public boolean blastIsMaxLevel()", patched)
            self.assertIn("return level() >= levelCap;", patched)
            self.assertIn("public boolean canBrewNow(Hero hero)", patched)
            self.assertIn("isEquipped(hero) && !cursed", patched)
            self.assertIn("hero.buff(MagicImmune.class) == null", patched)
            self.assertIn("warmUpDelay <= 0", patched)
            self.assertIn("public boolean blastEnergize(Hero hero)", patched)
            self.assertIn("energizeOnce(Dungeon.hero);", patched)
            self.assertEqual(1, patched.count("Dungeon.energy -= 6;"))
            with self.assertRaises(SystemExit):
                patch_toolkit(path)
            path.write_text("class AlchemistsToolkit {}\n", encoding="utf-8")
            with self.assertRaises(SystemExit):
                patch_toolkit(path)

    def test_ingredient_classification_is_shared(self):
        source = ALCHEMY.read_text(encoding="utf-8")
        self.assertIn("food instanceof Pasty", source)
        self.assertIn("food.getClass() == Food.class", source)
        self.assertIn("BlastAutoFood.pieMeat(food)", source)
        self.assertIn("if (food.quantity() <= 0) continue", source)
        food = FOOD.read_text(encoding="utf-8")
        self.assertIn("static boolean pieMeat(Food food)", food)


if __name__ == "__main__":
    unittest.main()
