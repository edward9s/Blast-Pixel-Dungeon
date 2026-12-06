#!/usr/bin/env python3
"""Expose native artifact actions without opening player targeting windows."""
from pathlib import Path
import sys
from textwrap import dedent, indent


def replace(source: str, before: str, after: str) -> str:
    if source.count(before) != 1:
        raise ValueError(f"expected exactly one anchor: {before.strip()[:120]}")
    return source.replace(before, after, 1)


def insert(source: str, anchor: str, method: str) -> str:
    return replace(source, anchor, indent(dedent(method).strip("\n"), "\t") + "\n\n" + anchor)


def patch_talisman(source: str) -> str:
    start = "\t\t\t\t//enforces at least 2 tiles of distance\n"
    end = "\t\t\t\tfloat discoveredTiles = 0;"
    if source.count(start) != 1 or source.count(end) != 1:
        raise ValueError("expected the native scry targeting and discovery code")
    first = source.index(start)
    last = source.index(end, first)
    aim, cone = source[first:last].split("\t\t\t\t//starts at ", 1)
    aim = dedent(aim).replace("curUser.pos", "hero.pos")
    cone = dedent("\t\t\t\t//starts at " + cone).replace("curUser.pos", "hero.pos")
    cone = cone.replace("ConeAOE cone = ", "return ")
    source = source[:first] + (
        "\t\t\t\ttarget = scryTarget(curUser, target);\n"
        "\t\t\t\tfloat dist = Dungeon.level.trueDistance(curUser.pos, target);\n"
        "\t\t\t\tConeAOE cone = scryCone(curUser, target);\n\n"
    ) + source[last:]
    methods = (
        "\tprivate int scryTarget(Hero hero, int target) {\n"
        + indent(aim.rstrip(), "\t\t") + "\n\t\treturn target;\n\t}\n\n"
        "\tprivate ConeAOE scryCone(Hero hero, int target) {\n"
        "\t\tfloat dist = Dungeon.level.trueDistance(hero.pos, target);\n"
        + indent(cone.rstrip(), "\t\t") + "\n\t}\n\n"
    )
    # Distance is recalculated by the caller after normalizing the target.
    methods = methods.replace("\n\t\t\tdist = Dungeon.level.trueDistance(hero.pos, target);", "")
    source = insert(source, "\tpublic CellSelector.Listener scry", r"""
        public boolean blastCanScry(Hero hero) {
            return charge >= 5 && actions(hero).contains(AC_SCRY);
        }

        public boolean blastScryFullCharge() {
            return charge >= chargeCap;
        }

        public float blastScryRange() {
            return maxDist();
        }

        public ConeAOE blastScryPreview(Hero hero, int target) {
            int aim = scryTarget(hero, target);
            return aim == hero.pos ? null : scryCone(hero, aim);
        }

        public void blastScry(Hero hero, int target) {
            super.execute(hero, AC_SCRY);
            scry.onSelect(target);
        }
    """)
    return replace(source, "\tpublic boolean blastCanScry", methods + "\tpublic boolean blastCanScry")


def patch_key_wall(source: str) -> str:
    first = "\t\t\t\t\t\tplaceWall(curUser.pos+PathFinder.CIRCLE8[finalClosestIdx], knockBackDir);\n"
    last = "\n\t\t\t\t\t\tcharge -= 2;"
    if source.count(first) != 1:
        raise ValueError("expected the native Skeleton Key wall footprint")
    start = source.index(first)
    end = source.index(last, start)
    source = replace(source, source[start:end],
                     "\t\t\t\t\t\tfor (int cell : blastWallCells(curUser.pos, finalClosestIdx)) {\n"
                     "\t\t\t\t\t\t\tplaceWall(cell, knockBackDir);\n"
                     "\t\t\t\t\t\t}\n")
    return insert(source, "\tpublic CellSelector.Listener targeter", r"""
        public boolean blastCanRaiseWall(Hero hero) {
            return charge >= 2 && actions(hero).contains(AC_INSERT);
        }

        public boolean blastRaiseWall(Hero hero, int target) {
            if (!blastCanRaiseWall(hero)
                    || !Dungeon.level.adjacent(hero.pos, target)
                    || Dungeon.level.solid[target]
                    || !blastWallGround(Dungeon.level.map[target])
                    || !(Dungeon.level.visited[target] || Dungeon.level.mapped[target])) return false;
            super.execute(hero, AC_INSERT);
            targeter.onSelect(target);
            return true;
        }

        public static boolean blastWallGround(int terrain) {
            return terrain == Terrain.EMPTY || terrain == Terrain.EMPTY_DECO
                    || terrain == Terrain.GRASS || terrain == Terrain.EMBERS;
        }

        public static int[] blastWallCells(int origin, int direction) {
            int forward = PathFinder.CIRCLE8[direction];
            int left = PathFinder.CIRCLE8[(direction + 7) % 8];
            int right = PathFinder.CIRCLE8[(direction + 1) % 8];
            if (direction % 2 == 0) {
                return new int[]{origin + forward, origin + left, origin + right,
                        origin + 2 * left, origin + 2 * right};
            }
            return new int[]{origin + forward, origin + left, origin + right};
        }
    """)


def patch_rose(source: str) -> str:
    # Extract the native summon effect; manual spawning keeps its original candidates.
    first = "\t\t\t\tif (spawnPoints.size() > 0) {\n\t\t\t\t\tghost = new GhostHero( this );\n"
    last = '\t\t\t\t\tGLog.i( Messages.get(this, "no_space") );'
    if source.count(first) != 1 or source.count(last) != 1:
        raise ValueError("expected the native rose summon block")
    start = source.index(first)
    end = source.index(last, start) + len(last)
    effect = dedent(source[start:end])
    source = replace(source, source[start:end], "\t\t\t\tsummon(hero, spawnPoints);")
    anchor = "\tprivate void findGhost(){"
    method = (
        "\tprivate void summon(Hero hero, ArrayList<Integer> spawnPoints) {\n"
        + indent(effect, "\t\t") + "\n\t}\n\n"
    )
    source = insert(source, anchor, r"""
        /** Automatic assignments use empty slots and check for curses before transfer. */
        public boolean blastCanOutfit(Hero hero, Item item) {
            if (!isEquipped(hero) || !actions(hero).contains(AC_OUTFIT)
                    || item.unique || item.cursed
                    || item.quantity() != 1 || item.isEquipped(hero)) return false;
            if (item instanceof MeleeWeapon && weapon == null) {
                MeleeWeapon next = (MeleeWeapon) item;
                return !next.hasCurseEnchant()
                        && (next.levelKnown || next.STRReq(0) <= ghostStrength())
                        && next.STRReq() <= ghostStrength();
            }
            if (item instanceof Armor && armor == null) {
                Armor next = (Armor) item;
                return item.cursedKnown && next.checkSeal() == null
                        && (next.levelKnown || next.STRReq(0) <= ghostStrength())
                        && next.STRReq() <= ghostStrength();
            }
            return false;
        }

        public boolean blastOutfit(Hero hero, Item item) {
            if (!blastCanOutfit(hero, item)
                    || !hero.belongings.backpack.items.contains(item)) return false;
            item.detach(hero.belongings.backpack);
            if (item instanceof MeleeWeapon) weapon = (MeleeWeapon) item;
            else armor = (Armor) item;
            updateQuickslot();
            return true;
        }

        public boolean blastSummon(Hero hero, boolean[] safe) {
            if (!actions(hero).contains(AC_SUMMON) || ghost != null) return false;
            ArrayList<Integer> spawnPoints = new ArrayList<>();
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = hero.pos + offset;
                if (Dungeon.level.insideMap(cell) && safe[cell]
                        && Dungeon.level.passable[cell] && !Dungeon.level.solid[cell]
                        && !Dungeon.level.pit[cell] && Actor.findChar(cell) == null
                        && Dungeon.level.traps.get(cell) == null
                        && Dungeon.level.plants.get(cell) == null) spawnPoints.add(cell);
            }
            if (spawnPoints.isEmpty()) return false;
            super.execute(hero, AC_SUMMON);
            summon(hero, spawnPoints);
            return true;
        }
    """)
    source = replace(source, anchor, method + anchor)
    interaction = "\t\t@Override\n\t\tpublic boolean interact(Char c) {"
    swap = dedent(r"""
        public boolean blastSwap(Hero hero) {
            if (!Dungeon.level.adjacent(hero.pos, pos)) return false;
            int destination = pos;
            super.interact(hero);
            return hero.pos == destination;
        }
    """).strip("\n")
    return replace(source, interaction, indent(swap, "\t\t") + "\n\n" + interaction)


def patch_hourglass(source: str) -> str:
    # Share the native freeze action, without opening the manual choice window.
    first = "\t\t\t\t\t\t\t\t\t//This might be really good...\n"
    last = "\t\t\t\t\t\t\t\t\t((timeFreeze)activeBuff).processTime(0f);\n"
    if source.count(first) != 1 or source.count(last) != 1:
        raise ValueError("expected the native hourglass freeze effect")
    start = source.index(first)
    end = source.index(last, start) + len(last)
    effect = dedent(source[start:end])
    source = replace(source, source[start:end], "\t\t\t\t\t\t\t\t\tfreezeTime();\n")
    methods = (
        "\tprivate void freezeTime() {\n"
        + indent(effect.rstrip(), "\t\t") + "\n\t}\n\n"
    )
    anchor = "\t@Override\n\tpublic void activate(Char ch)"
    source = insert(source, anchor, r"""
        public boolean blastFreeze(Hero hero) {
            if (charge < chargeCap) return false;
            return startBlastFreeze(hero);
        }

        public boolean blastFreezeForEscape(Hero hero, int steps) {
            // Each charge gives two turns of movement at normal speed.
            if (steps <= 0 || charge <= 0 || steps / hero.speed() > 2f * charge) return false;
            return startBlastFreeze(hero);
        }

        private boolean startBlastFreeze(Hero hero) {
            if (activeBuff != null
                    || !actions(hero).contains(AC_ACTIVATE)) return false;
            super.execute(hero, AC_ACTIVATE);
            freezeTime();
            // Native activation costs no time. Resume the actor loop explicitly.
            hero.next();
            return true;
        }
    """)
    return replace(source, anchor, methods + anchor)


def patch_spellbook(source: str) -> str:
    # Reuse the native feeding effect. Only the automatic entry bypasses identification.
    first = "\t\t\t\t\t\thero.sprite.operate( hero.pos );\n"
    last = "\t\t\t\t\t\treturn;\n"
    if source.count(first) != 1:
        raise ValueError("expected the native spellbook feeding effect")
    start = source.index(first)
    end = source.index(last, start)
    effect = dedent(source[start:end])
    source = replace(source, source[start:end],
                     "\t\t\t\t\t\tfeedScroll(hero, (Scroll) item, i);\n")
    effect = replace(effect, "scrolls.remove(i);", "scrolls.remove(index);")
    effect = replace(effect, "item.detach(hero.belongings.backpack);",
                     "scroll.detach(hero.belongings.backpack);")
    method = (
        "\tprivate void feedScroll(Hero hero, Scroll scroll, int index) {\n"
        + indent(effect.rstrip(), "\t\t") + "\n\t}\n\n"
    )
    anchor = "\tprotected WndBag.ItemSelector itemSelector"
    source = insert(source, anchor, r"""
        public boolean blastFeed(Hero hero, Scroll scroll) {
            int index = scrolls.indexOf(scroll.getClass());
            if (!actions(hero).contains(AC_ADD) || scroll.quantity() <= 0
                    || index < 0 || index > 1) return false;
            super.execute(hero, AC_ADD);
            feedScroll(hero, scroll, index);
            return true;
        }
    """)
    return replace(source, anchor, method + anchor)


def patch(root: Path) -> None:
    artifacts = root / "items/artifacts"
    spells = root / "actors/hero/spells"
    methods = [
        (artifacts / "Artifact.java", "\t//transfers upgrades", r"""
            public boolean blastCanGainLevels() {
                return level() < levelCap && exp >= 0;
            }
        """),
        (artifacts / "CloakOfShadows.java", "\t@Override\n\tpublic void activate", r"""
            public boolean blastStartStealth(Hero hero) {
                // Batch automatic training into full-charge sessions instead of
                // restarting stealth each time a single charge regenerates.
                if (charge < chargeCap || activeBuff != null
                        || !actions(hero).contains(AC_STEALTH)) return false;
                execute(hero, AC_STEALTH);
                return true;
            }
        """),
        (artifacts / "EtherealChains.java", "\tpublic CellSelector.Listener caster", r"""
            public int blastPullRange(Hero hero) {
                return isEquipped(hero) && !cursed && !hero.rooted
                        && hero.buff(MagicImmune.class) == null ? Math.max(0, charge) : 0;
            }

            public boolean blastCanPull(Hero hero, int cell) {
                com.shatteredpixel.shatteredpixeldungeon.levels.Level level = Dungeon.level;
                if (cell == hero.pos || !level.insideMap(cell)
                        || !(level.visited[cell] || level.mapped[cell])
                        || level.solid[cell] || !level.passable[cell] || level.pit[cell]
                        || Actor.findChar(cell) != null
                        || level.distance(hero.pos, cell) > blastPullRange(hero)) return false;
                for (int offset : PathFinder.NEIGHBOURS8) {
                    if (level.solid[cell + offset]) return true;
                }
                return false;
            }

            public boolean blastPull(Hero hero, int cell) {
                if (!blastCanPull(hero, cell)) return false;
                // Same topology and trajectory as the native targeting listener.
                PathFinder.buildDistanceMap(cell, BArray.or(Dungeon.level.passable, Dungeon.level.avoid, null));
                if (!(Dungeon.level instanceof MiningLevel)
                        && PathFinder.distance[hero.pos] == Integer.MAX_VALUE) return false;
                Ballistica chain = new Ballistica(hero.pos, cell, Ballistica.STOP_TARGET);
                if (chain.collisionPos != cell) return false;
                super.execute(hero, AC_CAST);
                chainLocation(chain, hero);
                return true;
            }
        """),
        (artifacts / "MasterThievesArmband.java", "\tpublic CellSelector.Listener targeter", r"""
            public boolean blastSteal(Hero hero, Mob target) {
                if (!actions(hero).contains(AC_STEAL)
                        || !Dungeon.level.adjacent(hero.pos, target.pos)
                        || Actor.findChar(target.pos) != target
                        || target.buff(StolenTracker.class) != null
                        || target.buff(Blindness.class) != null) return false;
                super.execute(hero, AC_STEAL);
                targeter.onSelect(target.pos);
                return true;
            }
        """),
        (artifacts / "SkeletonKey.java", "\tpublic CellSelector.Listener targeter", r"""
            public boolean blastCanOpen(Hero hero, int cell) {
                if (!actions(hero).contains(AC_INSERT)
                        || !Dungeon.level.visited[cell] && !Dungeon.level.mapped[cell]) return false;
                switch (Dungeon.level.map[cell]) {
                    case Terrain.LOCKED_DOOR:
                        return !Dungeon.level.locked && Dungeon.branch == 0 && charge >= 1;
                    case Terrain.CRYSTAL_DOOR:
                        return charge >= 5;
                    case Terrain.DOOR:
                    case Terrain.OPEN_DOOR:
                    case Terrain.HERO_LKD_DR:
                    case Terrain.LOCKED_EXIT:
                        return false;
                    default:
                        Heap heap = Dungeon.level.heaps.get(cell);
                        return heap != null && (heap.type == Heap.Type.LOCKED_CHEST && charge >= 2
                                || heap.type == Heap.Type.CRYSTAL_CHEST && charge >= 5);
                }
            }

            public boolean blastOpen(Hero hero, int cell) {
                if (!Dungeon.level.adjacent(hero.pos, cell) || !blastCanOpen(hero, cell)) return false;
                super.execute(hero, AC_INSERT);
                targeter.onSelect(cell);
                return true;
            }
        """),
        (artifacts / "ChaliceOfBlood.java", "\tprivate int minPrickDmg", r"""
            public boolean blastPrick(Hero hero) {
                if (!actions(hero).contains(AC_PRICK)) return false;
                // The test-mode death handler restores HP instead of ending the run.
                if (!com.spd.blast.BlastSettings.testAutoPlay()) {
                    if (hero.buff(Doom.class) != null) return false;
                    double multiplier = Math.max(1, RingOfTenacity.effectiveDamageMultiplier(hero));
                    int maxLoss = Math.max(1, (int)Math.ceil(maxPrickDmg() * multiplier) - hero.shielding());
                    if (hero.HP - maxLoss < (hero.HT + 1) / 2) return false;
                }
                prick(hero);
                return true;
            }
        """),
        (artifacts / "HornOfPlenty.java", "\tpublic void doEatEffect", r"""
            public boolean blastFeed(Hero hero, Food food) {
                if (!actions(hero).contains(AC_STORE)) return false;
                super.execute(hero, AC_STORE);
                itemSelector.onSelect(food);
                return true;
            }
        """),
        (artifacts / "SandalsOfNature.java", "\tprotected WndBag.ItemSelector itemSelector", r"""
            public boolean blastActivate(Hero hero, int cell) {
                if (!actions(hero).contains(AC_ROOT) || !Dungeon.level.insideMap(cell)
                        || !Dungeon.level.heroFOV[cell]
                        || Dungeon.level.distance(hero.pos, cell) > 3
                        || Actor.findChar(cell) == null) return false;
                super.execute(hero, AC_ROOT);
                cellSelector.onSelect(cell);
                return true;
            }

            public boolean blastFeed(Hero hero, Plant.Seed seed) {
                if (!actions(hero).contains(AC_FEED) || !canUseSeed(seed)) return false;
                super.execute(hero, AC_FEED);
                itemSelector.onSelect(seed);
                return true;
            }
        """),
        (artifacts / "HolyTome.java", "\tpublic void setQuickSpell", r"""
            public ClericSpell blastQuickSpell() {
                return quickSpell;
            }

            public void blastDefaultSpell(Hero hero) {
                ClericSpell spell;
                switch (hero.subClass) {
                    case PRIEST:
                        spell = com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.Radiance.INSTANCE;
                        break;
                    case PALADIN:
                        spell = com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.Smite.INSTANCE;
                        break;
                    default:
                        spell = GuidingLight.INSTANCE;
                }
                if (quickSpell != spell) setQuickSpell(spell);
            }
        """),
        (spells / "TargetedClericSpell.java", "\tprotected abstract void onTargetSelected", r"""
            public void blastCastAt(HolyTome tome, Hero hero, int cell) {
                onTargetSelected(tome, hero, cell);
            }
        """),
        (spells / "InventoryClericSpell.java", "\tprotected abstract void onItemSelected", r"""
            public boolean blastCastOn(HolyTome tome, Hero hero, Item item) {
                if (!usableOnItem(item)) return false;
                onItemSelected(tome, hero, item);
                return true;
            }
        """),
    ]
    updates = {}
    for path, anchor, method in methods:
        updates[path] = insert(path.read_text(encoding="utf-8"), anchor, method)
    chalice = artifacts / "ChaliceOfBlood.java"
    updates[chalice] = replace(updates[chalice],
                              "import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;",
                              "import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Doom;\n"
                              "import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;")
    updates[chalice] = replace(updates[chalice],
                              "import com.shatteredpixel.shatteredpixeldungeon.items.Item;",
                              "import com.shatteredpixel.shatteredpixeldungeon.items.Item;\n"
                              "import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfTenacity;")
    talisman = artifacts / "TalismanOfForesight.java"
    updates[talisman] = patch_talisman(talisman.read_text(encoding="utf-8"))
    key = artifacts / "SkeletonKey.java"
    updates[key] = patch_key_wall(updates[key])
    spellbook = artifacts / "UnstableSpellbook.java"
    updates[spellbook] = patch_spellbook(spellbook.read_text(encoding="utf-8"))
    rose = artifacts / "DriedRose.java"
    updates[rose] = patch_rose(rose.read_text(encoding="utf-8"))
    hourglass = artifacts / "TimekeepersHourglass.java"
    updates[hourglass] = patch_hourglass(hourglass.read_text(encoding="utf-8"))
    hero_class = root / "actors/hero/HeroClass.java"
    updates[hero_class] = replace(hero_class.read_text(encoding="utf-8"),
                                  "\t\tHolyTome tome = new HolyTome();\n",
                                  "\t\tHolyTome tome = new HolyTome();\n"
                                  "\t\ttome.blastDefaultSpell(hero);\n")
    mask = root / "items/TengusMask.java"
    mask_source = replace(mask.read_text(encoding="utf-8"),
                          "import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;\n",
                          "import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;\n"
                          "import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;\n")
    updates[mask] = replace(mask_source, "\t\tTalent.initSubclassTalents(curUser);\n",
                            "\t\tTalent.initSubclassTalents(curUser);\n"
                            "\t\tif (way == HeroSubClass.PRIEST || way == HeroSubClass.PALADIN) {\n"
                            "\t\t\tHolyTome tome = curUser.belongings.getItem(HolyTome.class);\n"
                            "\t\t\tif (tome != null) tome.blastDefaultSpell(curUser);\n"
                            "\t\t}\n")
    for path, source in updates.items():
        path.write_text(source, encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_auto_artifacts.py <spd-java-root>")
    patch(Path(sys.argv[1]))
