#!/usr/bin/env python3
"""Expose the original scroll selection and accessory replacement to auto-clear."""
from pathlib import Path
import sys
from textwrap import dedent, indent


def replace(source: str, before: str, after: str) -> str:
    if source.count(before) != 1:
        raise ValueError(f"expected exactly one anchor: {before.strip()[:120]}")
    return source.replace(before, after, 1)


def java(source: str) -> str:
    return indent(dedent(source).strip("\n"), "\t")


def patch_inventory_scroll(source: str) -> str:
    source = replace(source, "\tpublic void doRead() {", java("""
        public void doRead() {
        \treadOnItem(null);
        }

        protected final void readOnItem(Item item) {
    """))
    return replace(source,
        "\t\tGameScene.selectItem( itemSelector );\n\t}",
        "\t\tif (item == null) GameScene.selectItem( itemSelector );\n"
        "\t\telse itemSelector.onSelect(item);\n\t}")


def patch_remove_curse(source: str) -> str:
    return replace(source, "\t@Override\n\tpublic void doRead() {", java("""
        private Item blastTarget;

        public boolean blastReadOn(Hero hero, Item target) {
        \tif (!hero.belongings.contains(this) || quantity() <= 0
        \t\t\t|| !hero.belongings.contains(target) || !usableOnItem(target)) {
        \t\tthrow new IllegalArgumentException("Invalid automatic Remove Curse target");
        \t}
        \tblastTarget = target;
        \ttry {
        \t\texecute(hero, AC_READ);
        \t\treturn blastTarget == null;
        \t} finally {
        \t\tblastTarget = null;
        \t}
        }

        @Override
        public void doRead() {
        \tif (blastTarget != null) {
        \t\tItem target = blastTarget;
        \t\tblastTarget = null;
        \t\treadOnItem(target);
        \t\treturn;
        \t}
    """))


def patch_misc(source: str) -> str:
    start = "\t\t\t\t\t\t\tKindofMisc equipped = miscs[index];"
    end = "\n\t\t\t\t\t\t}\n\n\t\t\t\t\t\t@Override"
    if source.count(start) != 1:
        raise ValueError("expected the native accessory swap")
    first = source.index(start)
    last = source.index(end, first)
    original = source[first:last]
    replacement = "\t\t\t\t\t\t\tblastEquipReplacing(hero, miscs[index]);"
    source = replace(source, original, replacement)
    anchor = "\t@Override\n\tpublic boolean doUnequip"
    return replace(source, anchor, java("""
        /** Apply the same swap as selecting an equipped item in the replacement dialog. */
        public boolean blastEquipReplacing(Hero hero, KindofMisc equipped) {
        \tboolean shiftArtifact = equipped == hero.belongings.artifact && this instanceof Ring;
        \tboolean shiftRing = equipped == hero.belongings.ring && this instanceof Artifact;

        \t// Temporarily reserve space for the old gear while keeping the new item's quickslot.
        \tint slot = Dungeon.quickslot.getSlot(this);
        \tslotOfUnequipped = -1;
        \thero.belongings.backpack.items.remove(this);
        \tboolean success = equipped.doUnequip(hero, true, false);
        \tif (success) {
        \t\tif (shiftArtifact) {
        \t\t\thero.belongings.artifact = (Artifact) hero.belongings.misc;
        \t\t\thero.belongings.misc = null;
        \t\t} else if (shiftRing) {
        \t\t\thero.belongings.ring = (Ring) hero.belongings.misc;
        \t\t\thero.belongings.misc = null;
        \t\t}
        \t}
        \thero.belongings.backpack.items.add(this);
        \tif (success) success = doEquip(hero);

        \tif (slot != -1) {
        \t\tDungeon.quickslot.setSlot(slot, this);
        \t} else if (slotOfUnequipped != -1 && defaultAction() != null) {
        \t\tDungeon.quickslot.setSlot(slotOfUnequipped, this);
        \t}
        \tupdateQuickslot();
        \treturn success;
        }
    """) + "\n\n" + anchor)


if __name__ == "__main__":
    for filename, patch in zip(sys.argv[1:], (patch_inventory_scroll, patch_remove_curse, patch_misc), strict=True):
        path = Path(filename)
        path.write_text(patch(path.read_text(encoding="utf-8")), encoding="utf-8")
