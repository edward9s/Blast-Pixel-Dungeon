#!/usr/bin/env python3
"""Expose native quest actions without opening dialogue or confirmation windows."""
from pathlib import Path
from textwrap import dedent, indent
import sys


def replace(s, old, new):
    if s.count(old) != 1:
        raise ValueError("expected exactly one quest anchor: " + old[:150])
    return s.replace(old, new, 1)


def insert(s, anchor, code):
    return replace(s, anchor, code + "\n" + anchor)


def span(s, first, last):
    if s.count(first) != 1 or s.count(last) != 1:
        raise ValueError("expected unique quest effect boundaries")
    start = s.index(first)
    end = s.index(last, start) + len(last)
    return s[start:end]


def patch_reward(s, npc, quest_item=False):
    start = "\tprivate void selectReward( Item reward ) {"
    end = "\tprivate class RewardWindow"
    if s.count(start) != 1 or s.count(end) != 1:
        raise ValueError("expected native reward confirmation")
    old = s[s.index(start):s.index(end)]
    effect = old[old.index("{")+1:old.rindex("}")]
    effect = replace(effect, "\t\thide();", "")
    # The existing native effect consumes the quest item, identifies the reward,
    # handles a full backpack, removes the NPC and completes its quest.
    if quest_item:
        effect = replace(effect, "\t\tif (reward == null){\n\t\t\treturn;\n\t\t}", "\t\tif (reward == null) return false;")
    else:
        effect = replace(effect, "\t\tif (reward == null) return;", "\t\tif (reward == null) return false;")
    effect = replace(effect, "if (reward.doPickUp( Dungeon.hero )) {",
                     "boolean picked = reward.doPickUp( Dungeon.hero );\n\t\tif (picked) {")
    effect = replace(effect, 'Messages.get(this, "farewell"', 'Messages.get(Wnd' + ("Wandmaker" if quest_item else "SadGhost") + '.class, "farewell"')
    cls = "Wandmaker" if quest_item else "Ghost"
    args = cls + " " + npc + (", Item questItem" if quest_item else "") + ", Item reward"
    call = npc + (", questItem" if quest_item else "") + ", reward"
    new = ("\tprivate void selectReward( Item reward ) {\n\t\thide();\n\t\tgrantReward(" + call + ");\n\t}\n\n"
           + "\tpublic static void blastClaim(" + args + ") {\n"
           + "\t\tif (!grantReward(" + call + ")) Dungeon.hero.spendAndNext(1f);\n\t}\n\n"
           + "\tprivate static boolean grantReward(" + args + ") {" + effect.rstrip()
           + "\n\t\treturn picked;\n\t}\n\n")
    return replace(s, old, new)


def patch_ghost(s):
    anchor = "\t@Override\n\tpublic boolean interact(Char c) {"
    s = replace(s, anchor, r"""
    public boolean blastQuestPending() {
        return Quest.weapon != null && Quest.armor != null;
    }

    public boolean blastQuestReady() {
        return blastQuestPending() && (!Quest.given || Quest.processed);
    }

    public boolean blastQuest(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero hero) {
        if (!blastQuestReady() || !canInteract(hero)) return false;
        if (Quest.given) {
            com.shatteredpixel.shatteredpixeldungeon.items.Item reward =
                    Quest.weapon.trueLevel() > Quest.armor.trueLevel() ? Quest.weapon : Quest.armor;
            WndSadGhost.blastClaim(this, reward);
        } else {
            interactQuest(hero, true);
            hero.spendAndNext(1f);
        }
        return true;
    }
""" + anchor + "\n\t\treturn interactQuest(c, false);\n\t}\n\n\tprivate boolean interactQuest(Char c, boolean automatic) {")
    return replace(s, "\t\t\t\tQuest.given = true;\n\t\t\t\tGame.runOnRenderThread",
                   "\t\t\t\tQuest.given = true;\n\t\t\t\tif (!automatic) Game.runOnRenderThread")


def patch_wandmaker(s):
    # Quest item matching is the same for manual and automatic claiming.
    first = "\t\t\tItem item;\n\t\t\tswitch (Quest.type) {"
    last = "\t\t\t}\n\t\t\t\n\t\t\tif (item != null) {"
    # Whitespace around this block is deliberately taken from the exact switch.
    if s.count(first) != 1:
        raise ValueError("expected wandmaker quest item switch")
    start = s.index(first)
    end = s.index("\n\t\t\tif (item != null) {", start)
    switch = s[start:end]
    if "CorpseDust.class" not in switch or "Embers.class" not in switch or "Rotberry.Seed.class" not in switch:
        raise ValueError("wandmaker quest item switch changed")
    helper = ("\tprivate Item questItem() {\n" + indent(dedent(switch).rstrip(), "\t\t")
              + "\n\t\treturn item;\n\t}\n\n")
    s = replace(s, switch, "\t\t\tItem item = questItem();\n")
    anchor = "\t@Override\n\tpublic boolean interact(Char c) {"
    return insert(s, anchor, helper + r"""
    public boolean blastQuestPending() {
        return Quest.wand1 != null && Quest.wand2 != null;
    }

    public boolean blastQuestReady() {
        return blastQuestPending() && (!Quest.given || questItem() != null);
    }

    public boolean blastQuest(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero hero) {
        if (!blastQuestReady() || !canInteract(hero)) return false;
        if (!Quest.given) {
            Quest.given = true;
            hero.spendAndNext(1f);
        } else {
            WndWandmaker.blastClaim(this, questItem(),
                    com.spd.blast.BlastAutoQuests.wandReward(Quest.wand1, Quest.wand2));
        }
        return true;
    }
""")


def patch_blacksmith(s):
    first = "\t\t\t\t\t\t\tQuest.given = true;"
    last = "\t\t\t\t\t\t\tQuest.pickaxe = null;"
    effect = span(s, first, last)
    body = dedent(effect).replace("if (pick.doPickUp( Dungeon.hero )) {",
                                  "boolean picked = pick.doPickUp( Dungeon.hero );\nif (picked) {")
    s = replace(s, effect, "\t\t\t\t\t\t\tacceptQuest();")
    anchor = "\tprivate void tell( String text ) {"
    return insert(s, anchor, "\tprivate boolean acceptQuest() {\n" + indent(body, "\t\t") + "\n\t\treturn picked;\n\t}\n" + r"""
    public boolean blastQuestReady() {
        return !Quest.given;
    }

    public boolean blastQuest(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero hero) {
        if (!blastQuestReady() || !canInteract(hero)) return false;
        if (!acceptQuest()) hero.spendAndNext(1f);
        return true;
    }
""")


def patch_imp(s):
    anchor = "\tprivate void tell( String text ) {"
    return insert(s, anchor, r"""
    public boolean blastQuestReady() {
        return !Quest.isOld() && !Quest.given();
    }

    public boolean blastQuest(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero hero) {
        if (!blastQuestReady() || !canInteract(hero)) return false;
        Quest.given = true;
        Quest.completed = false;
        hero.spendAndNext(1f);
        return true;
    }
""")


def patch_caves(s):
    a = "\t\t\t\tfinal Pickaxe pick = hero.belongings.getItem(Pickaxe.class);"
    return replace(s, a, a + r"""
                if (pick != null && com.spd.blast.BlastAutoQuests.automaticTransition(hero)) {
                    Blacksmith.Quest.start();
                    return super.activateTransition(hero, transition);
                }""")


def patch_mining(s):
    a = "\t\t\tString warnText;"
    return replace(s, a, r"""
            if (com.spd.blast.BlastAutoQuests.automaticTransition(hero)
                    && com.spd.blast.BlastAutoQuests.miningFinished(hero)) {
                Blacksmith.Quest.complete();
                return super.activateTransition(hero, transition);
            }

""" + a)


def patch_city(s):
    first = "\t\t\t\t\t\t\t\tDungeon.hero.live(); //clears all non-persist buffs, resets hunger/regen"
    last = "\t\t\t\t\t\t\t\tCityLevel.super.activateTransition(hero, transition);"
    old = span(s, first, last)
    body = dedent(old).replace("CityLevel.super.activateTransition(hero, transition);",
                              "return super.activateTransition(hero, transition);")
    s = replace(s, old, "\t\t\t\t\t\t\t\tenterVault(hero, transition);")
    anchor = "\t@Override\n\tpublic boolean activateTransition(Hero hero, LevelTransition transition) {"
    s = insert(s, anchor, "\tprivate boolean enterVault(Hero hero, LevelTransition transition) {\n"
               + indent(body, "\t\t") + "\n\t}\n")
    first = "\t\t\tGame.runOnRenderThread(new Callback() {"
    return replace(s, first, r"""
            if (com.spd.blast.BlastAutoQuests.automaticTransition(hero)) {
                return enterVault(hero, transition);
            }

""" + first)


def patch_bundle(s):
    return insert(s, "\tprivate Bundlable get() {", r"""
    public Class<?> blastStoredType() {
        return isNull() ? null : getClass(CLASS_NAME);
    }
""")


def patch_bag(s):
    return insert(s, "\t//temp variable so that bags can load contents even with lost inventory debuff", r"""
    public static void blastAddStoredItemTypes(Bundle bundle, java.util.Set<Class<?>> types) {
        if (!bundle.contains(ITEMS)) return;
        for (Bundle item : bundle.getBundleArray(ITEMS)) {
            Class<?> type = item.blastStoredType();
            if (type == null) continue;
            types.add(type);
            if (Bag.class.isAssignableFrom(type)) blastAddStoredItemTypes(item, types);
        }
    }
""")


def patch_belongings(s):
    return insert(s, "\tpublic static boolean bundleRestoring = false;", r"""
    public static java.util.Set<Class<?>> blastStoredItemTypes(Bundle bundle) {
        java.util.Set<Class<?>> types = new java.util.HashSet<>();
        Bag.blastAddStoredItemTypes(bundle, types);
        for (String slot : new String[]{WEAPON, ARMOR, ARTIFACT, MISC, RING, SECOND_WEP}) {
            Class<?> type = bundle.getBundle(slot).blastStoredType();
            if (type != null) types.add(type);
        }
        return types;
    }
""")


def patch_escape(s):
    first = "\t\t\t\tint score = 0;"
    last = "\t\t\t\t//at least 50 score needed to leave (leaving entrance, basically)"
    if s.count(first) != 1 or s.count(last) != 1:
        raise ValueError("expected native vault score block")
    old = s[s.index(first):s.index(last)]
    s = replace(s, old, "\t\t\t\tint score = vaultScore(hero);\n\n")
    first = "\t\t\t\t\t\t\t\t\t\tpublic boolean itemSelectable(Item item) {"
    last = "\t\t\t\t\t\t\t\t\t\t@Override\n\t\t\t\t\t\t\t\t\t\tpublic void onSelect(Item item) {"
    if s.count(first) != 1 or s.count(last) != 1:
        raise ValueError("expected native vault reward selector")
    selector = s[s.index(first):s.index(last)]
    body = selector[selector.index("{")+1:selector.rindex("}")]
    s = replace(s, selector, first + "\n\t\t\t\t\t\t\t\t\t\t\treturn canPreserve(item, finalScore);\n\t\t\t\t\t\t\t\t\t\t}\n\n")
    anchor = "\tprivate void leaveVault( Item preserve, int score ){"
    methods = ("\tprivate static int vaultScore(Hero hero) {\n"
               + indent(dedent(old).rstrip(), "\t\t") + "\n\t\treturn score;\n\t}\n\n"
               + "\tprivate static boolean canPreserve(Item item, int finalScore) {"
               + indent(dedent(body), "\t\t").rstrip() + "\n\t}\n\n")
    methods += r"""
    public boolean blastCanPreserve(Item item) {
        return item != null && canPreserve(item, 4000);
    }

    public java.util.Set<Class<?>> blastOriginalItemTypes() {
        if (storedItems == null || !storedItems.contains(BELONGINGS)) return java.util.Collections.emptySet();
        // Reading the saved types does not restore or activate the hero's original equipment.
        return com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings
                .blastStoredItemTypes(storedItems.getBundle(BELONGINGS));
    }

    public boolean blastEscape(Hero hero, Item reward) {
        if (!(Dungeon.level instanceof VaultLevel) || Imp.Quest.isOld()
                || !hero.belongings.contains(this) || storedItems == null
                || !storedItems.contains(BELONGINGS)) return false;
        int score = vaultScore(hero);
        // Never trade away the 20F shop for an early exit.
        if (score != 4000 || (reward != null && (!hero.belongings.contains(reward)
                || !canPreserve(reward, score)))) return false;
        if (reward != null && reward.quantity() > 0 && !(reward instanceof EquipableItem)) {
            reward = reward.duplicate().quantity(1);
        }
        leaveVault(reward, score);
        return true;
    }
"""
    return insert(s, anchor, methods)


def patch_vault_final(s):
    # Keep native warning, summoning and sealing state; skip the modal only
    # while automatic quest progression owns the hero.
    anchor = "\t\t\t\tShatteredPixelDungeon.runOnRenderThread(new Callback() {"
    return replace(s, anchor,
                   "\t\t\t\tif (!com.spd.blast.BlastAutoQuests.automaticTransition(hero))\n"
                   + anchor)


def patch(root, bundle):
    files = {
        "actors/mobs/npcs/Ghost.java": patch_ghost,
        "actors/mobs/npcs/Wandmaker.java": patch_wandmaker,
        "actors/mobs/npcs/Blacksmith.java": patch_blacksmith,
        "actors/mobs/npcs/Imp.java": patch_imp,
        "actors/hero/Belongings.java": patch_belongings,
        "items/bags/Bag.java": patch_bag,
        "windows/WndSadGhost.java": lambda s: patch_reward(s, "ghost"),
        "windows/WndWandmaker.java": lambda s: patch_reward(s, "wandmaker", True),
        "levels/CavesLevel.java": patch_caves,
        "levels/MiningLevel.java": patch_mining,
        "levels/CityLevel.java": patch_city,
        "items/quest/EscapeCrystal.java": patch_escape,
        "levels/rooms/quest/vault/VaultFinalRoom.java": patch_vault_final,
    }
    updates = {root / p: fn((root / p).read_text(encoding="utf-8")) for p, fn in files.items()}
    updates[bundle] = patch_bundle(bundle.read_text(encoding="utf-8"))
    for p, s in updates.items():
        p.write_text(s, encoding="utf-8")


if __name__ == "__main__":
    patch(Path(sys.argv[1]), Path(sys.argv[2]))
