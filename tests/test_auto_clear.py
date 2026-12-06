#!/usr/bin/env python3
"""Regression checks for main-dungeon automatic progression."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_clear import patch

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "core/src/main/java/com/spd/blast"
AUTO = (JAVA / "BlastAutoPlay.java").read_text(encoding="utf-8")
CLEAR = (JAVA / "BlastAutoClear.java").read_text(encoding="utf-8")
TOXIC = (JAVA / "BlastAutoToxicRoom.java").read_text(encoding="utf-8")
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
        self.assertIn("!returning && !exhausted && !explored(level, hero.fieldOfView,", CLEAR)
        self.assertIn("BlastAutoToxicRoom.explorationExemptions(hero, level)", CLEAR)
        self.assertIn("!BlastAutoClear.returning(hero) ? level.visited : level.mapped", AUTO)
        self.assertLess(AUTO.index("BlastAutoBarricade.chooseAction(hero"),
                        AUTO.index("BlastAutoClear.chooseAction(hero"))
        self.assertLess(AUTO.index("BlastAutoClear.chooseAction(hero"),
                        AUTO.index("BlastAutoFarming.chooseAction(hero"))
        self.assertIn("BlastSettings.autoFarming() && !BlastSettings.autoClear()", AUTO)

    def test_looted_permanent_gas_exemption_is_scoped(self):
        helper = TOXIC.split("static boolean[] explorationExemptions(", 1)[1].split(
            "private static boolean[] lootRoute(", 1
        )[0]
        self.assertIn("room = knownRoom(level)", helper)
        self.assertIn("room == null || !anySource(level, room) || hasRoomLoot(hero, level, room)", helper)
        self.assertIn("gas == null || gas.volume <= 0", helper)
        self.assertIn("y = room.top + 1; y < room.bottom", helper)
        self.assertIn("x = room.left + 1; x < room.right", helper)
        self.assertIn("exempt[cell] = gas.cur[cell] > 0;", helper)
        self.assertIn("(exempt == null || !exempt[cell])", CLEAR)
        self.assertLess(CLEAR.index("if (level.map[cell] == Terrain.SECRET_DOOR) return false;"),
                        CLEAR.index("(exempt == null || !exempt[cell])"))
        self.assertNotIn("level.visited[cell] =", helper)

    def test_trapped_gold_room_exemption_is_scoped(self):
        helper = CLEAR.split("private static boolean[] explorationExemptions(", 1)[1].split(
            "static boolean matches(", 1
        )[0]
        self.assertIn("room(SecretHoardRoom.class)", helper)
        self.assertIn("knownEntrance(level, hero, room)", helper)
        self.assertIn("room.inside(level.cellToPoint(hero.pos))", helper)
        self.assertIn("distances[door] == Integer.MAX_VALUE", helper)
        self.assertIn("BlastAutoTrapClearer.canDouse", helper)
        self.assertIn("distances[cell] != Integer.MAX_VALUE", helper)
        self.assertIn("if (approachable) continue;", helper)
        self.assertIn("exempt[cell] = true", helper)
        self.assertNotIn("level.visited[cell] =", helper)

    def test_looted_trap_room_exemption_is_scoped(self):
        helper = CLEAR.split("private static boolean[] lootedTrapExemptions(", 1)[1].split(
            "private static boolean[] explorationExemptions(", 1
        )[0]
        self.assertIn("room(TrapsRoom.class)", helper)
        self.assertIn("knownEntrance(level, hero, room)", helper)
        self.assertIn("room.inside(level.cellToPoint(hero.pos))", helper)
        self.assertIn("for (Heap heap : level.heaps.valueList())", helper)
        self.assertIn("if (room.inside(level.cellToPoint(heap.pos))) return exempt;", helper)
        self.assertIn("y = room.top + 1; y < room.bottom", helper)
        self.assertIn("x = room.left + 1; x < room.right", helper)
        self.assertIn("trap == null || !BlastAutoTrapClearer.canDouse(trap, level.map[cell])", helper)
        self.assertIn("exempt[cell] = true;", helper)
        self.assertNotIn("level.visited[cell] =", helper)
        self.assertIn("exempt = lootedTrapExemptions(hero, level, exempt);", CLEAR)
        self.assertIn("auto-clear blocked reason=unexplored cell=", CLEAR)

    def test_well_room_has_priority_over_stairs(self):
        self.assertIn("((RegularLevel) level).room(WeakFloorRoom.class)", CLEAR)
        self.assertNotIn("WeakFloorRoom.WellID.class", CLEAR)
        self.assertNotIn("knownWellRoom(", CLEAR)
        approach = CLEAR.split("private static Action approachWell(", 1)[1].split(
            "static Action chooseAction(", 1)[0]
        self.assertNotIn("level.visited[cell]", approach)
        self.assertNotIn("level.mapped[cell]", approach)
        self.assertNotIn("hero.fieldOfView[cell]", approach)
        self.assertIn("if (action != Action.NONE || !exhausted) return action;", CLEAR)
        self.assertIn("if (stand < 0)", approach)
        self.assertIn("return Action.NONE;", approach)
        self.assertIn("room(cell) instanceof WeakFloorRoom", CLEAR)
        self.assertIn("level.map[cell] != Terrain.CHASM", CLEAR)
        self.assertIn("!level.passable[next] || level.pit[next]", CLEAR)
        self.assertIn("!safe[next] || distances[next] >= shortest", CLEAR)
        self.assertIn("next != door && ((RegularLevel) level).room(next) != room", CLEAR)
        self.assertIn("Chasm.heroFall(pit);", CLEAR)
        self.assertIn("if (!returning && keyTarget < 0 && Dungeon.depth < 25", CLEAR)
        self.assertIn("!Dungeon.levelHasBeenGenerated(Dungeon.depth + 1, 0)", CLEAR)
        self.assertLess(CLEAR.index("!returning && !exhausted && !explored"),
                        CLEAR.index("Action action = approachWell(hero"))
        self.assertLess(CLEAR.index("Action action = approachWell(hero"),
                        CLEAR.index("for (LevelTransition transition : level.transitions)"))
        self.assertIn("return clearAction == BlastAutoClear.Action.FALL;", AUTO)

    def test_final_shopping_before_any_main_floor_descent(self):
        shop = (JAVA / "BlastAutoShop.java").read_text(encoding="utf-8")
        gear = (JAVA / "BlastAutoEquipment.java").read_text(encoding="utf-8")
        self.assertIn("BlastAutoShop.finishShopping(hero, safe, distances)", CLEAR)
        self.assertIn("if (shopping == BlastAutoShop.Result.BLOCKED) return Action.SHOP_BLOCKED;", CLEAR)
        self.assertLess(CLEAR.index("!returning && !exhausted && !explored"),
                        CLEAR.index("BlastAutoShop.finishShopping(hero"))
        self.assertLess(CLEAR.index("BlastAutoShop.finishShopping(hero"),
                        CLEAR.index("Action action = approachWell(hero"))
        self.assertLess(CLEAR.index("BlastAutoShop.finishShopping(hero"),
                        CLEAR.index("for (LevelTransition transition : level.transitions)"))
        self.assertIn("return chooseAction(hero, safe, distances, false, autoDescent) == Result.ACTION;", shop)
        self.assertIn("return chooseAction(hero, safe, distances, true, true);", shop)
        self.assertIn("if (!inside && !revisit)", shop)
        self.assertIn("inside && BlastAutoEquipment.sellSpares(hero, shop)", shop)
        self.assertIn("!inside && (surplus != null || BlastAutoEquipment.hasSellableSpares(hero))", shop)
        self.assertIn("!saleBatchForCleanup(hero, null).isEmpty()", gear)
        self.assertIn("ArrayList<Item> batch = saleBatchForCleanup(hero, chasmSpare);", gear)
        self.assertLess(AUTO.index("BlastAutoEquipment.hasSellableSpares(hero)"),
                        AUTO.index("chasmDisposal.chooseAction(hero"))
        self.assertIn("if (clearAction == BlastAutoClear.Action.SHOP)", AUTO)

    def test_blocked_shop_preserves_the_patrol_route(self):
        actionable = "if (clearAction != BlastAutoClear.Action.NONE && clearAction != BlastAutoClear.Action.SHOP_BLOCKED)"
        self.assertIn(actionable + " {\n                roaming.clearDestination();", AUTO)
        self.assertNotIn("if (clearAction == BlastAutoClear.Action.SHOP_BLOCKED)", AUTO)
        self.assertGreater(AUTO.index("step = roamStep(hero, idleSafe, idleDistances);"), AUTO.index(actionable))

    def test_pending_keys_block_all_automatic_descents(self):
        self.assertIn("item instanceof Key && item.quantity() > 0", CLEAR)
        self.assertIn("Notes.getRecords(Notes.KeyRecord.class)", CLEAR)
        self.assertIn("record.depth() == depth && record.quantity() > 0", CLEAR)
        self.assertIn("if (pendingKeys(level, Dungeon.depth)) return Action.NONE;", CLEAR)
        descent = CLEAR.split("boolean exhausted) {", 1)[1]
        self.assertLess(descent.index("pendingKeys(level, Dungeon.depth)"),
                        descent.index("approachWell(hero"))
        self.assertLess(descent.index("pendingKeys(level, Dungeon.depth)"),
                        descent.index("new HeroAction.LvlTransition"))
        interact = (JAVA / "BlastAutoInteract.java").read_text(encoding="utf-8")
        self.assertEqual(interact.count("!(BlastSettings.autoClear() && nativeKey)"), 2)

    def test_cross_floor_key_revisit_uses_native_stairs(self):
        self.assertIn("static int keyTargetDepth(int depth)", CLEAR)
        self.assertIn("record.quantity() <= 0 || other == depth", CLEAR)
        self.assertIn("Math.abs(other - depth)", CLEAR)
        self.assertIn("distance == nearest && other < target", CLEAR)
        self.assertIn("keyTarget = keyTargetDepth(Dungeon.depth);", CLEAR)
        self.assertIn("boolean ascending = returning || (keyTarget > 0 && keyTarget < Dungeon.depth);", CLEAR)
        self.assertIn("matches(transition, Dungeon.depth, ascending)", CLEAR)
        self.assertLess(CLEAR.index("if (pendingKeys(level, Dungeon.depth)) return Action.NONE;"),
                        CLEAR.index("keyTarget = keyTargetDepth(Dungeon.depth);"))
        self.assertIn("if (!returning && keyTarget < 0 && Dungeon.depth < 25", CLEAR)

    def test_exhausted_frontier_fallback_preserves_required_tasks(self):
        self.assertIn("roaming.chooseFrontier(hero.pos, level.width(), idleSafe, idleDistances", AUTO)
        self.assertIn("roaming.chooseFrontier(hero.pos, level.width(), safe, distances", AUTO)
        self.assertIn("rawFrontier < 0 && !activeHazard", AUTO)
        self.assertIn("travelSafe, travelDistances, true", AUTO)
        self.assertIn("if (!returning && BlastAutoQuests.pending(hero)) return Action.NONE;", CLEAR)
        self.assertIn("if (shopping == BlastAutoShop.Result.BLOCKED) return Action.SHOP_BLOCKED;", CLEAR)
        self.assertIn("if (action != Action.NONE || !exhausted) return action;", CLEAR)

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
