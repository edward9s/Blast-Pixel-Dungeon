#!/usr/bin/env python3
"""Regression checks for discovery-driven talisman use."""
from pathlib import Path
import unittest

from integration.shattered.patches.patch_auto_artifacts import patch_talisman

ROOT = Path(__file__).resolve().parents[1]
AUTO = (ROOT / "core/src/main/java/com/spd/blast/BlastAutoArtifacts.java").read_text(encoding="utf-8")
FIXTURE = """	public CellSelector.Listener scry = new CellSelector.Listener(){

		@Override
		public void onSelect(Integer target) {
			if (target != null && target != curUser.pos){

				//enforces at least 2 tiles of distance
				if (Dungeon.level.adjacent(target, curUser.pos)){
					target += (target - curUser.pos);
				}

				float dist = Dungeon.level.trueDistance(curUser.pos, target);

				if (dist > maxDist()){
					Ballistica trajectory = new Ballistica(curUser.pos, target, Ballistica.STOP_TARGET);
					int i = 0;
					while (i < trajectory.path.size()
							&& Dungeon.level.trueDistance(curUser.pos, trajectory.path.get(i)) <= maxDist()){
						target = trajectory.path.get(i);
						i++;
					}
					dist = Dungeon.level.trueDistance(curUser.pos, target);

				} else if (dist < 5){
					Ballistica trajectory = new Ballistica(curUser.pos, target, Ballistica.WONT_STOP);
					int i = 0;
					while (i < trajectory.path.size()
							&& Dungeon.level.trueDistance(curUser.pos, trajectory.path.get(i)) <= 5){
						target = trajectory.path.get(i);
						i++;
					}
					dist = Dungeon.level.trueDistance(curUser.pos, target);
				}

				//starts at 160 degrees, loses 5% per tile of distance
				// roughly 123/96/74/57/44 degrees at 5/10/15/20/25 tiles
				float angle = Math.round(160*(float)Math.pow(0.95, dist));
				ConeAOE cone = new ConeAOE(new Ballistica(curUser.pos, target, Ballistica.STOP_TARGET), angle);

				float discoveredTiles = 0;
			}
		}
	};
"""


class AutoTalismanTests(unittest.TestCase):
    def test_native_preview_shares_targeting(self):
        source = patch_talisman(FIXTURE)
        self.assertIn("target = scryTarget(curUser, target);", source)
        self.assertIn("int aim = scryTarget(hero, target);", source)
        self.assertIn("return aim == hero.pos ? null : scryCone(hero, aim);", source)
        self.assertIn("float discoveredTiles = 0;", source)
        self.assertIn("return charge >= chargeCap;", source)
        self.assertIn("return maxDist();", source)
        with self.assertRaises(ValueError):
            patch_talisman(FIXTURE.replace("float discoveredTiles = 0;", "float other = 0;"))

    def test_secrets_receive_native_experience_weights(self):
        self.assertIn("terrain == Terrain.SECRET_DOOR) return 100;", AUTO)
        self.assertIn("terrain == Terrain.SECRET_TRAP) return tenguTrap ? 2 : 5;", AUTO)
        self.assertIn("level.secret[cell] && secretExperience(level.map[cell], false) > 0", AUTO)
        self.assertIn("secretExp > bestSecretExp", AUTO)
        self.assertIn("secretExp == bestSecretExp && exp > bestExp", AUTO)

    def test_charge_is_spent_only_on_discoveries(self):
        self.assertIn("return secretExp > 0 || awarenessExp > 0 || (fullCharge && mapExp > 0);", AUTO)
        self.assertIn("if (!worthwhileScry(secretExp, awarenessExp, mapExp, fullCharge)) continue;", AUTO)
        self.assertIn("!hero.fieldOfView[cell]", AUTO)
        self.assertIn("heap != null && !heap.seen", AUTO)
        self.assertIn("character.buff(TalismanOfForesight.CharDetectTracker.class) == null) awarenessExp += 20;", AUTO)
        self.assertIn("level.traps.get(cell) instanceof TenguDartTrap", AUTO)
        self.assertIn("mapExp = Math.min(mapExp, (int)(2 * level.trueDistance(hero.pos, cone.coreRay.collisionPos)));", AUTO)
        self.assertLess(AUTO.index("if (level.secret[cell]) secretExp +="),
                        AUTO.index("if (scanned.get(cell)) continue;"))
        self.assertIn("if (bestCone == null) return false;", AUTO)
        self.assertIn("usable(hero, TalismanOfForesight.class)", AUTO)


if __name__ == "__main__":
    unittest.main()
