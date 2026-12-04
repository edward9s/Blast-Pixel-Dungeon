#!/usr/bin/env python3
"""Share original random choices with auto-clear; skip only post-boss region stories."""
from pathlib import Path
import sys


def replace(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f"expected exactly one native progression anchor: {old!r}")
    return source.replace(old, new, 1)


def patch_mask(source):
    anchor = "\tpublic void choose( HeroSubClass way ) {"
    return replace(source, anchor, """\tpublic HeroSubClass chooseRandom(Hero hero) {
\t\tcurUser = hero;
\t\tHeroSubClass cls = com.watabou.utils.Random.oneOf(hero.heroClass.subClasses());
\t\tchoose(cls);
\t\treturn cls;
\t}

""" + anchor)


def patch_subclass_window(source):
    return replace(source,
                   "HeroSubClass cls = Random.oneOf(hero.heroClass.subClasses());\n"
                   "\t\t\t\t\t\t\ttome.choose(cls);",
                   "HeroSubClass cls = tome.chooseRandom(hero);")


def patch_crown(source):
    anchor = "\tpublic void upgradeArmor(Hero hero, Armor armor, ArmorAbility ability) {"
    return replace(source, anchor, """\tpublic ArmorAbility upgradeRandomArmor(Hero hero, Armor armor) {
\t\tArmorAbility abil = com.watabou.utils.Random.oneOf(hero.heroClass.armorAbilities());
\t\tupgradeArmor(hero, armor, abil);
\t\treturn abil;
\t}

""" + anchor)


def patch_ability_window(source):
    return replace(source,
                   "ArmorAbility abil = Random.oneOf(hero.heroClass.armorAbilities());\n"
                   "\t\t\t\t\t\t\tcrown.upgradeArmor(hero, armor, abil);",
                   "ArmorAbility abil = crown.upgradeRandomArmor(hero, armor);")


def patch_hero(source):
    anchor = "\tpublic void upgradeTalent( Talent talent ){"
    return replace(source, anchor, """\t/** Shared shuffle-button allocation, retaining the native random draw and upgrade effects. */
\tpublic void randomizeTalents(int tier, boolean single, java.util.function.Consumer<Talent> upgrade) {
\t\tArrayList<Talent> choices = new ArrayList<>(talents.get(tier - 1).keySet());
\t\twhile (talentPointsAvailable(tier) > 0) {
\t\t\tif (choices.stream().noneMatch(t -> pointsInTalent(t) < t.maxPoints())) {
\t\t\t\tthrow new IllegalStateException("Available talent points without upgradeable talent");
\t\t\t}
\t\t\tTalent talent = Random.element(choices);
\t\t\tif (pointsInTalent(talent) < talent.maxPoints()) {
\t\t\t\tint before = talentPointsAvailable(tier);
\t\t\t\tupgrade.accept(talent);
\t\t\t\tif (talentPointsAvailable(tier) >= before) {
\t\t\t\t\tthrow new IllegalStateException("Random talent upgrade did not spend a point");
\t\t\t\t}
\t\t\t\tif (single) break;
\t\t\t}
\t\t}
\t}

""" + anchor)


def patch_talent_pane(source):
    start = "\t" * 10 + "while (Dungeon.hero.talentPointsAvailable(tier) > 0){"
    end = "\t" * 10 + "};"
    if source.count(start) != 1:
        raise ValueError("native talent shuffle loop changed")
    first = source.index(start)
    last = source.index(end, first) + len(end)
    old = source[first:last]
    if "Random.element(buttons)" not in old or "button.upgradeTalent();" not in old:
        raise ValueError("native talent shuffle behavior changed")
    new = """\t\t\t\t\t\t\t\t\t\tDungeon.hero.randomizeTalents(tier, index == 1, talent -> {
\t\t\t\t\t\t\t\t\t\t\tfor (TalentButton button : buttons) {
\t\t\t\t\t\t\t\t\t\t\t\tif (button.talent == talent) {
\t\t\t\t\t\t\t\t\t\t\t\t\tbutton.upgradeTalent();
\t\t\t\t\t\t\t\t\t\t\t\t\treturn;
\t\t\t\t\t\t\t\t\t\t\t\t}
\t\t\t\t\t\t\t\t\t\t\t}
\t\t\t\t\t\t\t\t\t\t\tthrow new IllegalStateException("Missing shuffled talent button");
\t\t\t\t\t\t\t\t\t\t});"""
    return replace(source, old, new)


def patch_interlevel(source):
    anchor = "\t\t//flush the texture cache whenever moving between regions, helps reduce memory load"
    source = replace(source, anchor, """\t\tboolean skipRegionStory = mode == Mode.DESCEND && Dungeon.hero != null
\t\t\t\t&& Dungeon.branch == 0 && loadingDepth > 1 && loadingDepth % 5 == 1
\t\t\t\t&& com.spd.blast.BlastSettings.testAutoPlay()
\t\t\t\t&& com.spd.blast.BlastSettings.autoClear()
\t\t\t\t&& !com.spd.blast.BlastAutoPlay.isPaused();
\t\tif (skipRegionStory) fadeTime = 0f;

""" + anchor)
    return replace(source,
                   "\t\t\tif (Dungeon.hero == null || (loadingDepth > Statistics.deepestFloor && loadingDepth % 5 == 1)){",
                   "\t\t\tif (skipRegionStory) {\n"
                   "\t\t\t\tif (loadingDepth > Statistics.deepestFloor) Document.INTROS.readPage(region);\n"
                   "\t\t\t} else if (Dungeon.hero == null || (loadingDepth > Statistics.deepestFloor && loadingDepth % 5 == 1)){")


def patch(root):
    edits = {
        "items/TengusMask.java": patch_mask,
        "windows/WndChooseSubclass.java": patch_subclass_window,
        "items/KingsCrown.java": patch_crown,
        "windows/WndChooseAbility.java": patch_ability_window,
        "actors/hero/Hero.java": patch_hero,
        "ui/TalentsPane.java": patch_talent_pane,
        "scenes/InterlevelScene.java": patch_interlevel,
    }
    updates = {root / path: fn((root / path).read_text(encoding="utf-8"))
               for path, fn in edits.items()}
    for path, source in updates.items():
        path.write_text(source, encoding="utf-8")


if __name__ == "__main__":
    patch(Path(sys.argv[1]))
