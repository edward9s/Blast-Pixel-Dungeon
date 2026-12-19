#!/usr/bin/env python3
"""Regression checks for automatic MysteryMeat eating with native immunity."""
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
PATCH = ROOT / "integration/shattered/patches/patch_auto_mystery_meat.py"
APPLY = ROOT / "integration/shattered/apply.sh"
FOOD = ROOT / "core/src/main/java/com/spd/blast/BlastAutoFood.java"

class AutomaticMysteryMeatTests(unittest.TestCase):

    def test_native_meat_is_not_patched(self):
        self.assertFalse(PATCH.exists())
        apply = APPLY.read_text(encoding="utf-8")
        self.assertNotIn("patch_auto_mystery_meat", apply)
        self.assertNotIn("MysteryMeat.java", apply)

    def test_raw_meat_gets_native_immunity_before_eating(self):
        food = FOOD.read_text(encoding="utf-8")
        method = food.split("private static void eatAutomatically(", 1)[1]
        method = method.split("static boolean eatIfNeeded(", 1)[0]
        condition = "if (item instanceof MysteryMeat && Food.AC_EAT.equals(action)) {"
        immunity = ("Buff.prolong(hero, PotionOfCleansing.Cleanse.class, "
                    "PotionOfCleansing.Cleanse.DURATION);")
        self.assertIn(condition, method)
        self.assertIn(immunity, method)
        self.assertLess(method.index(condition), method.index(immunity))
        self.assertLess(method.index(immunity), method.index("item.execute(hero, action);"))
        self.assertIn("hero.buff(PotionOfCleansing.Cleanse.class) == null", method)
        self.assertLess(method.index("throw new IllegalStateException("),
                        method.index("item.execute(hero, action);"))
        self.assertNotIn("PotionOfCleansing.cleanse(", method)
        self.assertNotIn("Potion.AC_DRINK", method)

    def test_auto_food_scope_and_selection(self):
        food = FOOD.read_text(encoding="utf-8")
        self.assertIn("public final class BlastAutoFood", food)
        self.assertIn("public static boolean isEatingAutomatically()", food)
        self.assertIn("automaticConsumption.set(true);", food)
        self.assertIn("item.execute(hero, action);", food)
        self.assertIn("automaticConsumption.remove();", food)
        self.assertIn("finally {", food)
        self.assertIn("food instanceof MysteryMeat", food)
        self.assertIn("food instanceof Blandfruit", food)
        self.assertIn("if (!hunger.isStarving()) return false;", food)
        self.assertIn("feedingHero = hero;", food)
        self.assertIn("food.energy * foodMultiplier > remainingHunger", food)
        self.assertIn("preferSatiety && food instanceof MeatPie", food)
        self.assertIn("remainingHunger < Hunger.STARVING || wellFed", food)
        self.assertIn("hero.buff(WellFed.class) != null", food)
        self.assertIn("pieAtStarving(foods, remainingHunger", food)
        self.assertIn("eatAutomatically(hero, pie, Food.AC_EAT)", food)
        self.assertNotIn("food == null && hunger.isStarving()", food)
        self.assertIn("food.energy > mostSatiety", food)

    def test_horn_eating_precedes_inventory_food(self):
        food = FOOD.read_text(encoding="utf-8")
        method = food.split("static boolean eatIfNeeded(Hero hero) {", 1)[1]
        self.assertIn("if (!hunger.isStarving()) return false;", method)
        self.assertIn("hero.belongings.getAllItems(HornOfPlenty.class)", method)
        self.assertIn("horn.actions(hero).contains(HornOfPlenty.AC_EAT)", method)
        self.assertIn("eatAutomatically(hero, horn, HornOfPlenty.AC_EAT)", method)
        self.assertLess(method.index("eatAutomatically(hero, horn"),
                        method.index("Food pie = pieAtStarving("))
        self.assertLess(method.index("Food pie = pieAtStarving("),
                        method.index("Food food = bestFitWithin("))
        self.assertIn("eatAutomatically(hero, food, Food.AC_EAT)", method)
        self.assertIn("if (remainingHunger >= satietyPerCharge)", method)
        self.assertIn("stopFeeding();", method)

    def test_pasty_and_native_meat_pie_ingredients_are_reserved(self):
        food = FOOD.read_text(encoding="utf-8")
        self.assertIn("food instanceof Pasty", food)
        self.assertIn("food.getClass() == Food.class", food)
        for meat_type in ("MysteryMeat", "StewedMeat", "ChargrilledMeat",
                          "FrozenCarpaccio"):
            self.assertIn("food instanceof " + meat_type, food)
        self.assertIn("rations - pasties", food)
        self.assertIn("meats - pasties", food)
        self.assertIn("available > mostAvailable", food)

if __name__ == "__main__":
    unittest.main()
