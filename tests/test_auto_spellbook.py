#!/usr/bin/env python3
"""Keep native manual feeding intact while relaxing automatic feeding only."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_artifacts import patch_spellbook

ROOT = Path(__file__).resolve().parents[1]
ARTIFACTS = ROOT / "core/src/main/java/com/spd/blast/BlastAutoArtifacts.java"
FIXTURE = """class UnstableSpellbook {
	protected WndBag.ItemSelector itemSelector = new WndBag.ItemSelector() {

		@Override
		public String textPrompt() {
			return Messages.get(UnstableSpellbook.class, "prompt");
		}

		@Override
		public Class<?extends Bag> preferredBag(){
			return ScrollHolder.class;
		}

		@Override
		public boolean itemSelectable(Item item) {
			return item instanceof Scroll && item.isIdentified() && scrolls.contains(item.getClass());
		}

		@Override
		public void onSelect(Item item) {
			if (item != null && item instanceof Scroll && item.isIdentified()){
				Hero hero = Dungeon.hero;
				for (int i = 0; ( i <= 1 && i < scrolls.size() ); i++){
					if (scrolls.get(i).equals(item.getClass())){
						hero.sprite.operate( hero.pos );
						hero.busy();
						hero.spend( 2f );
						Sample.INSTANCE.play(Assets.Sounds.BURNING);
						hero.sprite.emitter().burst( ElmoParticle.FACTORY, 12 );

						scrolls.remove(i);
						item.detach(hero.belongings.backpack);

						upgrade();
						Catalog.countUse(UnstableSpellbook.class);
						GLog.i( Messages.get(UnstableSpellbook.class, "infuse_scroll") );
						return;
					}
				}
				GLog.w( Messages.get(UnstableSpellbook.class, "unable_scroll") );
			} else if (item instanceof Scroll && !item.isIdentified()) {
				GLog.w( Messages.get(UnstableSpellbook.class, "unknown_scroll") );
			}
		}
	};
}
"""


class AutoSpellbookTests(unittest.TestCase):
    def test_automatic_feeding_allows_unknown_scrolls(self):
        source = patch_spellbook(FIXTURE)
        automatic = source.split("public boolean blastFeed(", 1)[1].split("private void feedScroll(", 1)[0]
        self.assertNotIn("isIdentified()", automatic)
        self.assertIn("actions(hero).contains(AC_ADD)", automatic)
        self.assertIn("index < 0 || index > 1", automatic)
        self.assertIn("scroll.quantity() <= 0", automatic)
        self.assertIn("feedScroll(hero, scroll, index);", automatic)

    def test_manual_feeding_still_requires_identification(self):
        source = patch_spellbook(FIXTURE)
        selector = source.split("protected WndBag.ItemSelector itemSelector", 1)[1]
        self.assertIn("item.isIdentified()", selector)
        self.assertIn("feedScroll(hero, (Scroll) item, i);", selector)
        self.assertIn("unknown_scroll", selector)
        self.assertEqual(source.count("scroll.detach(hero.belongings.backpack);"), 1)
        self.assertEqual(source.count("upgrade();"), 1)
        self.assertEqual(source.count("hero.spend( 2f );"), 1)

    def test_remove_curse_stock_is_not_reserved_for_spellbook(self):
        source = ARTIFACTS.read_text(encoding="utf-8").split("UnstableSpellbook spellbook =", 1)[1].split("return false;", 1)[0]
        self.assertNotIn("REMOVE_CURSE_STOCK", source)
        self.assertNotIn("ScrollOfRemoveCurse", source)
        self.assertIn("scroll instanceof ScrollOfUpgrade", source)
        self.assertIn("spellbook.blastFeed(hero, scroll)", source)

    def test_fail_fast_if_native_effect_changes(self):
        with self.assertRaises(ValueError):
            patch_spellbook(FIXTURE.replace("item.detach(hero.belongings.backpack);", "item.detach(otherBag);"))


if __name__ == "__main__":
    unittest.main()
