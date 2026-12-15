from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_quests import patch_reward, patch_mining, patch_caves, patch_vault_final

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "core/src/main/java/com/spd/blast"
QUESTS = (JAVA / "BlastAutoQuests.java").read_text(encoding="utf-8")
PLAY = (JAVA / "BlastAutoPlay.java").read_text(encoding="utf-8")
CLEAR = (JAVA / "BlastAutoClear.java").read_text(encoding="utf-8")
PICKUP = (JAVA / "BlastAutoPickup.java").read_text(encoding="utf-8")
PATCH = (ROOT / "integration/shattered/patches/patch_auto_quests.py").read_text(encoding="utf-8")


class AutoQuestTests(unittest.TestCase):
    def test_scope_and_priority(self):
        self.assertIn("BlastSettings.testAutoPlay() && BlastSettings.autoClear()", QUESTS)
        self.assertIn("!BlastAutoPlay.manualActionActive(hero)", QUESTS)
        self.assertIn("!returning && BlastAutoQuests.pending(hero)", CLEAR)
        self.assertLess(PLAY.index("BlastAutoQuests.chooseTravel(hero, travelSafe, travelDistances)"),
                        PLAY.index("BlastAutoClear.chooseAction(hero"))
        self.assertIn("if (safeToUseItem && BlastSettings.autoClear())", PLAY)

    def test_quest_reward_order(self):
        self.assertIn("Quest.weapon.trueLevel() > Quest.armor.trueLevel() ? Quest.weapon : Quest.armor", PATCH)
        self.assertIn("WandOfLightning", QUESTS)
        self.assertIn("WandOfDisintegration", QUESTS)
        self.assertIn("WandOfFireblast", QUESTS)
        self.assertIn("first.trueLevel() >= second.trueLevel()", QUESTS)
        self.assertIn("grantReward(", PATCH)
        self.assertIn("reward.doPickUp( Dungeon.hero )", PATCH)

    def test_magic_missile_last_among_attack_wands(self):
        priority = QUESTS.split("static int wandPriority(Wand wand)", 1)[1].split(
            "public static Wand wandReward", 1)[0]
        self.assertIn("wand instanceof WandOfCorrosion) return 4;", priority)
        self.assertIn("wand instanceof WandOfBlastWave || wand instanceof WandOfPrismaticLight\n"
                      "                || wand instanceof WandOfLivingEarth || wand instanceof WandOfWarding) return 3;", priority)
        self.assertIn("if (wand instanceof WandOfMagicMissile) return 2;", priority)
        self.assertEqual(1, priority.count("WandOfMagicMissile"))
        self.assertIn("return BlastAutoCombat.supportsWand(wand) ? 1 : 0;", priority)
        self.assertLess(QUESTS.index("if (a != b) return a > b ? first : second;"),
                        QUESTS.index("return first.trueLevel() >= second.trueLevel() ? first : second;"))

    def test_mining_uses_native_completion(self):
        mining = (JAVA / "BlastAutoBlacksmith.java").read_text(encoding="utf-8")
        finish = QUESTS.split("public static boolean miningFinished(Hero hero)", 1)[1].split(
            "static boolean miningReturnTransition", 1)[0]
        self.assertIn("Blacksmith.Quest.bossBeaten()", finish)
        self.assertIn("BlastAutoBlacksmith.goldGoalMet(hero)", finish)
        self.assertIn("hero.belongings.getItem(Pickaxe.class) != null", finish)
        self.assertIn("GOLD_FOR_FULL_REWARD = 40", mining)
        self.assertIn("gold.quantity() >= GOLD_FOR_FULL_REWARD", mining)
        self.assertIn("BlastSettings.autoClear() && fullReward(hero)", mining)
        self.assertLess(PLAY.index('debugDecision = "auto-mining-return"'),
                        PLAY.index("BlastAutoPickup.chooseAction(hero"))
        self.assertLess(PLAY.index('debugDecision = "auto-mining-return"'),
                        PLAY.index("BlastAutoBlacksmith.mine(hero"))
        flight = (JAVA / "BlastAutoFlight.java").read_text(encoding="utf-8")
        self.assertIn("BlastAutoQuests.miningFinished(hero)", flight)
        self.assertIn("BlastAutoQuests.miningReturnTransition(transition)", flight)
        self.assertIn("BlastAutoFlight.miningExit(hero, tacticalSafe, tacticalDistances", PLAY)
        result = patch_mining("\t\t\tString warnText;")
        self.assertIn("BlastAutoQuests.miningFinished(hero)", result)
        self.assertIn("Blacksmith.Quest.complete();", result)
        result = patch_caves("\t\t\t\tfinal Pickaxe pick = hero.belongings.getItem(Pickaxe.class);")
        self.assertIn("Blacksmith.Quest.start();", result)
        self.assertIn("return super.activateTransition(hero, transition);", result)

    def test_vault_requires_native_full_score(self):
        finish = QUESTS.split("private static Action finishVault(", 1)[1]
        self.assertIn("hero.belongings.getItem(ImpStatue.class) == null", finish)
        self.assertIn("!room.elementalWasSummoned()", finish)
        self.assertIn("mob.isAlive() && mob instanceof VaultBossElemental", finish)
        self.assertNotIn("VaultTokenDoor", finish)
        self.assertIn("score != 4000", PATCH)
        self.assertIn("canPreserve(reward, score)", PATCH)
        self.assertIn("leaveVault(reward, score);", PATCH)
        self.assertIn("Set<Class<?>> owned = crystal.blastOriginalItemTypes();", finish)
        self.assertIn("!owned.contains(item.getClass())", QUESTS)
        self.assertIn("BlastAutoQuests.reserveVaultSpace(hero, item)", PICKUP)
        self.assertIn("item instanceof ImpStatue) return 8", PICKUP)
        self.assertIn("item instanceof DwarfToken) return 7", PICKUP)

    def test_vault_progress_has_explicit_objectives(self):
        interact = (JAVA / "BlastAutoInteract.java").read_text(encoding="utf-8")
        self.assertIn("level.visited[mob.pos] || level.mapped[mob.pos]", interact)
        self.assertIn("planDoorEntry(hero, mob.pos)", interact)
        objective = QUESTS.split("static VaultObjective vaultObjective(Hero hero)", 1)[1].split(
            "static int rewardPriority", 1)[0]
        self.assertIn("tokens.quantity() >= 10", objective)
        self.assertLess(objective.index("getItem(ImpStatue.class) != null"),
                        objective.index("mob instanceof VaultTokenDoor"))
        self.assertIn("mob instanceof VaultMirror", objective)
        self.assertIn("level.pointToCell(room.lockedDoor), 3", objective)
        self.assertIn("if (level.locked) return null", objective)
        self.assertIn("item instanceof ImpStatue", objective)
        self.assertLess(PLAY.index("BlastAutoInteract.chooseAction(hero"),
                        PLAY.index("chooseVaultProgress(hero, safe, distances, specialBarriers)"))
        self.assertLess(PLAY.index("chooseVaultProgress(hero, safe, distances, specialBarriers)"),
                        PLAY.index("chooseTimedVaultAction(hero)"))
        self.assertIn("routes.toward(hero.pos, goal, planned)", PLAY)

    def test_vault_warning_only_blocks_manual_play(self):
        anchor = "\t\t\t\tShatteredPixelDungeon.runOnRenderThread(new Callback() {"
        result = patch_vault_final(anchor)
        self.assertIn("!com.spd.blast.BlastAutoQuests.automaticTransition(hero)", result)
        self.assertIn(anchor, result)
        with self.assertRaises(ValueError):
            patch_vault_final("class VaultFinalRoom {}")

    def test_vault_npc_actions_are_defined_by_overlays(self):
        npcs = ROOT / "core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/actors/mobs/npcs"
        for filename, method in (("VaultTokenDoor.java", "autoUnlock"), ("VaultMirror.java", "autoCollect")):
            with self.subTest(filename=filename):
                source = (npcs / filename).read_text(encoding="utf-8")
                self.assertEqual(1, source.count(f"boolean {method}(Hero hero)"))
                self.assertNotIn(f'"actors/mobs/npcs/{filename}"', PATCH)

    def test_missing_native_anchor_fails(self):
        with self.assertRaises(ValueError):
            patch_reward("class WndSadGhost {}", "ghost")
        with self.assertRaises(ValueError):
            patch_mining("class MiningLevel {}")


if __name__ == "__main__":
    unittest.main()
