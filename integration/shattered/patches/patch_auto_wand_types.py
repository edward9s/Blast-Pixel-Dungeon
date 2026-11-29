#!/usr/bin/env python3
"""Share native wand mechanics with Blast auto-play."""
from pathlib import Path
import sys


def patch(path, replacements):
    source = path.read_text(encoding="utf-8")
    for anchor, replacement in replacements:
        if source.count(anchor) != 1:
            raise SystemExit(f"{path}: expected exactly one {anchor.splitlines()[0]!r}")
        source = source.replace(anchor, replacement, 1)
    path.write_text(source, encoding="utf-8")


def main(root):
    patch(root / "WandOfCorruption.java", (
        (
            "\t\t\tfloat corruptingPower = 3 + buffedLvl()/3f;",
            "\t\t\tfloat corruptingPower = corruptionPower();",
        ),
        (
            "\t\t\t//base enemy resistance is usually based on their exp, but in special cases it is based on other criteria\n"
            "\t\t\tfloat enemyResist;\n"
            "\t\t\tif (ch instanceof Mimic || ch instanceof Statue){\n"
            "\t\t\t\tenemyResist = 1 + Dungeon.depth;\n"
            "\t\t\t} else if (ch instanceof Piranha || ch instanceof Bee) {\n"
            "\t\t\t\tenemyResist = 1 + Dungeon.depth/2f;\n"
            "\t\t\t} else if (ch instanceof Wraith) {\n"
            "\t\t\t\t//divide by 5 as wraiths are always at full HP and are therefore ~5x harder to corrupt\n"
            "\t\t\t\tenemyResist = (1f + Dungeon.scalingDepth()/4f) / 5f;\n"
            "\t\t\t} else if (ch instanceof Swarm){\n"
            "\t\t\t\t//child swarms don't give exp, so we force this here.\n"
            "\t\t\t\tenemyResist = 1 + AscensionChallenge.AscensionCorruptResist(enemy);\n"
            "\t\t\t\tif (enemyResist == 1) enemyResist = 1 + 3;\n"
            "\t\t\t} else {\n"
            "\t\t\t\tenemyResist = 1 + AscensionChallenge.AscensionCorruptResist(enemy);\n"
            "\t\t\t}\n"
            "\t\t\t\n"
            "\t\t\t//100% health: 5x resist   75%: 3.25x resist   50%: 2x resist   25%: 1.25x resist\n"
            "\t\t\tenemyResist *= 1 + 4*Math.pow(enemy.HP/(float)enemy.HT, 2);\n"
            "\t\t\t\n"
            "\t\t\t//debuffs placed on the enemy reduce their resistance\n"
            "\t\t\tfor (Buff buff : enemy.buffs()){\n"
            "\t\t\t\tif (MAJOR_DEBUFFS.containsKey(buff.getClass()))         enemyResist *= (1f-MAJOR_DEBUFF_WEAKEN);\n"
            "\t\t\t\telse if (MINOR_DEBUFFS.containsKey(buff.getClass()))    enemyResist *= (1f-MINOR_DEBUFF_WEAKEN);\n"
            "\t\t\t\telse if (buff.type == Buff.buffType.NEGATIVE)           enemyResist *= (1f-MINOR_DEBUFF_WEAKEN);\n"
            "\t\t\t}",
            "\t\t\tfloat enemyResist = corruptionResistance(enemy);",
        ),
        (
            "\t@Override\n"
            "\tpublic void onZap(Ballistica bolt) {",
            "\t/** Shared with manual casting so auto-play can identify a guaranteed conversion. */\n"
            "\tpublic boolean blastAutoCanConvert(Mob enemy) {\n"
            "\t\treturn !enemy.isImmune(Corruption.class) && enemy.buff(Corruption.class) == null\n"
            "\t\t\t\t&& enemy.buff(Doom.class) == null && corruptionPower() > corruptionResistance(enemy);\n"
            "\t}\n"
            "\n"
            "\tprivate float corruptionPower() {\n"
            "\t\treturn 3 + buffedLvl()/3f;\n"
            "\t}\n"
            "\n"
            "\tprivate static float corruptionResistance(Mob enemy) {\n"
            "\t\t//base enemy resistance is usually based on their exp, but in special cases it is based on other criteria\n"
            "\t\tfloat enemyResist;\n"
            "\t\tif (enemy instanceof Mimic || enemy instanceof Statue){\n"
            "\t\t\tenemyResist = 1 + Dungeon.depth;\n"
            "\t\t} else if (enemy instanceof Piranha || enemy instanceof Bee) {\n"
            "\t\t\tenemyResist = 1 + Dungeon.depth/2f;\n"
            "\t\t} else if (enemy instanceof Wraith) {\n"
            "\t\t\t//divide by 5 as wraiths are always at full HP and are therefore ~5x harder to corrupt\n"
            "\t\t\tenemyResist = (1f + Dungeon.scalingDepth()/4f) / 5f;\n"
            "\t\t} else if (enemy instanceof Swarm){\n"
            "\t\t\t//child swarms don't give exp, so we force this here.\n"
            "\t\t\tenemyResist = 1 + AscensionChallenge.AscensionCorruptResist(enemy);\n"
            "\t\t\tif (enemyResist == 1) enemyResist = 1 + 3;\n"
            "\t\t} else {\n"
            "\t\t\tenemyResist = 1 + AscensionChallenge.AscensionCorruptResist(enemy);\n"
            "\t\t}\n"
            "\t\t\n"
            "\t\t//100% health: 5x resist   75%: 3.25x resist   50%: 2x resist   25%: 1.25x resist\n"
            "\t\tenemyResist *= 1 + 4*Math.pow(enemy.HP/(float)enemy.HT, 2);\n"
            "\t\t\n"
            "\t\t//debuffs placed on the enemy reduce their resistance\n"
            "\t\tfor (Buff buff : enemy.buffs()){\n"
            "\t\t\tif (MAJOR_DEBUFFS.containsKey(buff.getClass()))         enemyResist *= (1f-MAJOR_DEBUFF_WEAKEN);\n"
            "\t\t\telse if (MINOR_DEBUFFS.containsKey(buff.getClass()))    enemyResist *= (1f-MINOR_DEBUFF_WEAKEN);\n"
            "\t\t\telse if (buff.type == Buff.buffType.NEGATIVE)           enemyResist *= (1f-MINOR_DEBUFF_WEAKEN);\n"
            "\t\t}\n"
            "\t\treturn enemyResist;\n"
            "\t}\n"
            "\n"
            "\t@Override\n"
            "\tpublic void onZap(Ballistica bolt) {",
        ),
    ))

    patch(root / "WandOfFireblast.java", (
        (
            "\t\t// 5/7/9 distance\n"
            "\t\tint maxDist = 3 + 2*chargesPerCast();\n"
            "\n"
            "\t\tcone = new ConeAOE( bolt,\n"
            "\t\t\t\tmaxDist,\n"
            "\t\t\t\t30 + 20*chargesPerCast(),\n"
            "\t\t\t\tBallistica.STOP_TARGET | Ballistica.STOP_SOLID | Ballistica.IGNORE_SOFT_SOLID);",
            "\t\tcone = blastAutoCone(bolt);",
        ),
        (
            "\t@Override\n"
            "\tpublic void fx(Ballistica bolt, Callback callback) {",
            "\t/** Preview the exact footprint used by a native cast. */\n"
            "\tpublic ConeAOE blastAutoCone(Ballistica bolt) {\n"
            "\t\treturn new ConeAOE(bolt, 3 + 2*chargesPerCast(), 30 + 20*chargesPerCast(),\n"
            "\t\t\t\tBallistica.STOP_TARGET | Ballistica.STOP_SOLID | Ballistica.IGNORE_SOFT_SOLID);\n"
            "\t}\n"
            "\n"
            "\t@Override\n"
            "\tpublic void fx(Ballistica bolt, Callback callback) {",
        ),
    ))

    patch(root / "WandOfRegrowth.java", (
        (
            "\t\t// 4/6/8 distance\n"
            "\t\tint maxDist = 2 + 2*chargesPerCast();\n"
            "\n"
            "\t\tcone = new ConeAOE( bolt,\n"
            "\t\t\t\tmaxDist,\n"
            "\t\t\t\t20 + 10*chargesPerCast(),\n"
            "\t\t\t\tBallistica.STOP_SOLID | Ballistica.STOP_TARGET);",
            "\t\tcone = blastAutoCone(bolt);",
        ),
        (
            "\tpublic void fx(Ballistica bolt, Callback callback) {",
            "\t/** Preview the exact footprint used by a native cast. */\n"
            "\tpublic ConeAOE blastAutoCone(Ballistica bolt) {\n"
            "\t\treturn new ConeAOE(bolt, 2 + 2*chargesPerCast(), 20 + 10*chargesPerCast(),\n"
            "\t\t\t\tBallistica.STOP_SOLID | Ballistica.STOP_TARGET);\n"
            "\t}\n"
            "\n"
            "\tpublic boolean blastAutoCanGrow(Hero hero) {\n"
            "\t\treturn blastAutoCanZap(hero)\n"
            "\t\t\t\t&& (totChrgUsed < chargeLimit(hero.lvl) || chargesOverLimit < 4);\n"
            "\t}\n"
            "\n"
            "\tpublic void fx(Ballistica bolt, Callback callback) {",
        ),
    ))

    patch(root / "WandOfWarding.java", (
        (
            "\t\tint currentWardEnergy = 0;\n"
            "\t\tfor (Char ch : Actor.chars()){\n"
            "\t\t\tif (ch instanceof Ward){\n"
            "\t\t\t\tcurrentWardEnergy += ((Ward) ch).tier;\n"
            "\t\t\t}\n"
            "\t\t}\n"
            "\n"
            "\t\tif (Stasis.getStasisAlly() instanceof Ward){\n"
            "\t\t\tcurrentWardEnergy += ((Ward) Stasis.getStasisAlly()).tier;\n"
            "\t\t}\n"
            "\t\t\n"
            "\t\tint maxWardEnergy = 0;\n"
            "\t\tfor (Buff buff : curUser.buffs()){\n"
            "\t\t\tif (buff instanceof Wand.Charger){\n"
            "\t\t\t\tif (((Charger) buff).wand() instanceof WandOfWarding){\n"
            "\t\t\t\t\tmaxWardEnergy += 2 + ((Charger) buff).wand().level();\n"
            "\t\t\t\t}\n"
            "\t\t\t}\n"
            "\t\t}\n"
            "\t\t\n"
            "\t\twardAvailable = (currentWardEnergy < maxWardEnergy);",
            "\t\twardAvailable = availableWardEnergy(owner) > 0;",
        ),
        (
            "if ((currentWardEnergy + 1) > maxWardEnergy){",
            "if (!wardAvailable){",
        ),
        (
            "\tprivate boolean wardAvailable = true;",
            "\tprivate boolean wardAvailable = true;\n"
            "\n"
            "\tprivate static int availableWardEnergy(Hero owner) {\n"
            "\t\tint currentWardEnergy = 0;\n"
            "\t\tfor (Char ch : Actor.chars()){\n"
            "\t\t\tif (ch instanceof Ward){\n"
            "\t\t\t\tcurrentWardEnergy += ((Ward) ch).tier;\n"
            "\t\t\t}\n"
            "\t\t}\n"
            "\n"
            "\t\tif (Stasis.getStasisAlly() instanceof Ward){\n"
            "\t\t\tcurrentWardEnergy += ((Ward) Stasis.getStasisAlly()).tier;\n"
            "\t\t}\n"
            "\t\t\n"
            "\t\tint maxWardEnergy = 0;\n"
            "\t\tfor (Buff buff : owner.buffs()){\n"
            "\t\t\tif (buff instanceof Wand.Charger){\n"
            "\t\t\t\tif (((Charger) buff).wand() instanceof WandOfWarding){\n"
            "\t\t\t\t\tmaxWardEnergy += 2 + ((Charger) buff).wand().level();\n"
            "\t\t\t\t}\n"
            "\t\t\t}\n"
            "\t\t}\n"
            "\t\treturn maxWardEnergy - currentWardEnergy;\n"
            "\t}\n"
            "\n"
            "\tpublic boolean blastAutoCanWard(Hero hero, int cell) {\n"
            "\t\tif (!blastAutoCanZap(hero)) return false;\n"
            "\t\tChar occupant = Actor.findChar(cell);\n"
            "\t\tint energy = availableWardEnergy(hero);\n"
            "\t\tif (occupant == null) return energy > 0 && Dungeon.level.passable[cell];\n"
            "\t\tif (!(occupant instanceof Ward)) return false;\n"
            "\t\tWard ward = (Ward) occupant;\n"
            "\t\tif (ward.tier < 6 && energy > 0) return true;\n"
            "\t\treturn ward.tier >= 4 && 2 * ward.HP <= ward.HT;\n"
            "\t}",
        ),
        (
            "\t\t\tWard ward = new Ward();",
            "\t\t\tWard ward = new Ward();\n"
            "\t\t\tward.blastAutomatic = blastAutomatic;",
        ),
        (
            "\t\tpublic int tier = 1;",
            "\t\tprivate boolean blastAutomatic;\n"
            "\t\tpublic int tier = 1;",
        ),
        (
            "\t\tprotected boolean canAttack( Char enemy ) {",
            "\t\tprotected boolean canAttack( Char enemy ) {\n"
            "\t\t\tif (blastAutomatic && !com.spd.blast.BlastAutoPlay.canSummonAttack(enemy)) return false;",
        ),
        (
            "\t\t\tbundle.put(TIER, tier);",
            "\t\t\tbundle.put(\"blast_automatic\", blastAutomatic);\n"
            "\t\t\tbundle.put(TIER, tier);",
        ),
        (
            "\t\t\ttier = bundle.getInt(TIER);",
            "\t\t\tblastAutomatic = bundle.getBoolean(\"blast_automatic\");\n"
            "\t\t\ttier = bundle.getInt(TIER);",
        ),
    ))

    patch(root / "WandOfLivingEarth.java", (
        (
            "\t\t\tguardian = new EarthGuardian();",
            "\t\t\tguardian = new EarthGuardian();\n"
            "\t\t\tguardian.blastAutomatic = blastAutomatic;",
        ),
        (
            "\tpublic static class EarthGuardian extends NPC {",
            "\tpublic static class EarthGuardian extends NPC {\n"
            "\t\tprivate boolean blastAutomatic;\n"
            "\n"
            "\t\t@Override\n"
            "\t\tprotected boolean canAttack(Char enemy) {\n"
            "\t\t\treturn (!blastAutomatic || com.spd.blast.BlastAutoPlay.canSummonAttack(enemy))\n"
            "\t\t\t\t\t&& super.canAttack(enemy);\n"
            "\t\t}",
        ),
        (
            "\t\t\tbundle.put(DEFENSE, defenseSkill);",
            "\t\t\tbundle.put(\"blast_automatic\", blastAutomatic);\n"
            "\t\t\tbundle.put(DEFENSE, defenseSkill);",
        ),
        (
            "\t\t\tdefenseSkill = bundle.getInt(DEFENSE);",
            "\t\t\tblastAutomatic = bundle.getBoolean(\"blast_automatic\");\n"
            "\t\t\tdefenseSkill = bundle.getInt(DEFENSE);",
        ),
    ))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_auto_wand_types.py <wand directory>")
    main(Path(sys.argv[1]))
