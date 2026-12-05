package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;

/** Deterministic checks for the permanent toxic-room vent and doorway policy. */
public final class BlastAutoToxicRoomTest {
    private static void check(boolean value, String description) {
        if (!value) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        check(BlastAutoToxicRoom.sourceTerrain(Terrain.INACTIVE_TRAP, true, true),
                "seeded inactive toxic vent must be floodable");
        check(!BlastAutoToxicRoom.sourceTerrain(Terrain.TRAP, true, true),
                "active ordinary traps must not count as permanent gas vents");
        check(!BlastAutoToxicRoom.sourceTerrain(Terrain.INACTIVE_TRAP, true, false),
                "flooded or exhausted vents are not active");
        check(!BlastAutoToxicRoom.sourceTerrain(Terrain.INACTIVE_TRAP, false, true),
                "decorative inactive traps are not toxic vents");
        check(BlastAutoAqua.waterableTerrain(Terrain.INACTIVE_TRAP),
                "native Aqua Brew can flood inactive trap terrain");

        check(BlastAutoToxicRoom.holdDoor(true, true, true),
                "keep the doorway open while working on active vents");
        check(!BlastAutoToxicRoom.holdDoor(true, false, true),
                "do not expose corridors to permanent gas without Aqua Brew");
        check(BlastAutoToxicRoom.holdDoor(false, false, true),
                "keep the doorway open for remaining gas to dissipate");
        check(!BlastAutoToxicRoom.holdDoor(false, false, false),
                "recover the door wedge after the gas dissipates");
        check(BlastAutoToxicRoom.shouldDemolishDoor(false, true),
                "destroy doorway permanently while residual gas remains");
        check(!BlastAutoToxicRoom.shouldDemolishDoor(true, true),
                "do not permanently vent a room with active gas sources");
        check(!BlastAutoToxicRoom.shouldDemolishDoor(false, false),
                "do not waste a charge after gas has dissipated");
        check(BlastAutoToxicRoom.breakableDoor(Terrain.DOOR),
                "ordinary wooden doors can be bombed");
        check(BlastAutoToxicRoom.breakableDoor(Terrain.OPEN_DOOR),
                "already open wooden doors can be bombed");
        check(!BlastAutoToxicRoom.breakableDoor(Terrain.LOCKED_DOOR),
                "do not apply this rule to locked doors");
        check((Terrain.flags[Terrain.DOOR] & Terrain.FLAMABLE) != 0,
                "native bombs destroy closed flammable doors");
        check((Terrain.flags[Terrain.OPEN_DOOR] & Terrain.FLAMABLE) != 0,
                "native bombs destroy open flammable doors");
        // All unopened room caches need opening, even without collectible
        // contents; opened heaps are visited only when loot can be picked up.
        check(BlastAutoToxicRoom.pendingContainer(Heap.Type.CHEST, false),
                "A closed chest should trigger toxic-room looting");
        check(BlastAutoToxicRoom.pendingContainer(Heap.Type.SKELETON, false),
                "A skeleton pile should trigger toxic-room looting");
        check(BlastAutoToxicRoom.pendingContainer(Heap.Type.REMAINS, false),
                "Remains should be handled like a skeleton pile");
        check(BlastAutoToxicRoom.pendingContainer(Heap.Type.HEAP, true),
                "Collectible items left on the floor should trigger looting");
        check(!BlastAutoToxicRoom.pendingContainer(Heap.Type.HEAP, false),
                "Rejected items must not trigger endless toxic-room visits");
        check(!BlastAutoToxicRoom.pendingContainer(Heap.Type.LOCKED_CHEST, true),
                "Locked treasure is outside this ordinary chest policy");

        // A closed door can be safe before entry, then release gas on opening.
        // Patrol must exclude the finished room even in that temporary safe state.
        boolean[] safe = new boolean[100];
        java.util.Arrays.fill(safe, true);
        int door = 42, outside = 41, interior = 43;
        boolean[] route = BlastAutoToxicRoom.excludePatrolRoom(
                safe, outside, door, 10, 2, 2, 6, 6);
        check(!route[door] && !route[interior] && route[outside],
                "completed toxic room cannot be a patrol goal or route");
        check(route[46] && safe[door] && safe[interior],
                "unrelated cells and shared navigation are unchanged");
        check(BlastAutoToxicRoom.excludePatrolRoom(
                safe, interior, door, 10, 2, 2, 6, 6) == safe,
                "a hero inside the room retains an exit route");
        check(BlastAutoToxicRoom.excludePatrolRoom(
                safe, door, door, 10, 2, 2, 6, 6) == safe,
                "a hero at the door retains an exit route");

        System.out.println("BlastAutoToxicRoomTest passed");
    }
}
