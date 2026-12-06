package com.spd.blast;

import com.watabou.utils.GameSettings;

/** Persistent Blast settings. Invalid stored values fail immediately. */
public final class BlastSettings {
    /** Controls the Blast tab in both the title-screen and in-game settings. */
    public static final boolean SHOW_BLAST_TAB = true;

    /** Show the original Shattered title/victory support buttons and first Worn Key prompt. */
    public static final boolean SHOW_SHATTERED_SUPPORT = false;

    /** Enable freezing to extinguish armed bomb fuses. */
    public static final boolean ENABLE_BOMB_FUSE_EXTINGUISHING = false;

    public static final int MIN_SPAWN_MULTIPLIER = 1;
    public static final int MAX_SPAWN_MULTIPLIER = 100;
    public static final int DEFAULT_SPAWN_MULTIPLIER = 1;

    private static final String SPAWN_MULTIPLIER = "blast_spawn_multiplier";
    private static final String DEBUG_LOG = "blast_debug_log";
    private static final String PERFORMANCE_PROFILE = "blast_performance_profile";
    private static final String INFINITE_BLACKSMITH_FAVOR = "blast_infinite_blacksmith_favor";
    private static final String INFINITE_BOMB = "blast_test_infinite_bomb";
    private static final String SHOW_TESTS = "blast_show_tests";
    private static final String INDESTRUCTIBLE = "blast_test_indestructible";
    private static final String FREE_MOVEMENT = "blast_test_free_movement";
    private static final String REMOTE_THROW = "blast_test_remote_throw";
    private static final String DEMOLITION = "blast_test_demolition";
    private static final String AUTO_PLAY = "blast_test_auto_play";
    private static final String AUTO_CLEAR = "blast_test_auto_clear";
    private static final String AUTO_FARMING = "blast_auto_farming";
    private static final String WEAK_MOB_DROPS = "blast_weak_mob_drops";
    private static final String WEAK_MOB_EXP_EFFECTS = "blast_weak_mob_exp_effects";
    private static final String ENCHANTMENT_STONE_REVERSE_ALCHEMY = "blast_test_enchantment_stone_reverse_alchemy";

    private BlastSettings() {}

    public static int spawnMultiplier() {
        int value = GameSettings.getInt(SPAWN_MULTIPLIER, DEFAULT_SPAWN_MULTIPLIER);
        validateMultiplier(value);
        return value;
    }

    public static void setSpawnMultiplier(int value) {
        validateMultiplier(value);
        GameSettings.put(SPAWN_MULTIPLIER, value);
    }

    public static boolean debugLog() {
        return GameSettings.getBoolean(DEBUG_LOG, false);
    }

    public static void setDebugLog(boolean value) {
        GameSettings.put(DEBUG_LOG, value);
        if (value) BlastLog.debug("logging-enabled");
        else BlastLog.stop();
    }

    public static boolean performanceProfile() {
        return GameSettings.getBoolean(PERFORMANCE_PROFILE, false);
    }

    public static void setPerformanceProfile(boolean value) {
        GameSettings.put(PERFORMANCE_PROFILE, value);
        BlastPerformance.setEnabled(value);
    }

    public static boolean infiniteBlacksmithFavor() {
        return GameSettings.getBoolean(INFINITE_BLACKSMITH_FAVOR, false);
    }

    public static void setInfiniteBlacksmithFavor(boolean value) {
        GameSettings.put(INFINITE_BLACKSMITH_FAVOR, value);
    }

    public static boolean testInfiniteBomb() {
        return GameSettings.getBoolean(INFINITE_BOMB, false);
    }

    public static void setTestInfiniteBomb(boolean value) {
        GameSettings.put(INFINITE_BOMB, value);
    }

    public static boolean showTests() {
        return GameSettings.getBoolean(SHOW_TESTS, false);
    }

    public static void toggleTests() {
        GameSettings.put(SHOW_TESTS, !showTests());
    }

    public static boolean testIndestructible() {
        return GameSettings.getBoolean(INDESTRUCTIBLE, false);
    }

    public static void setTestIndestructible(boolean value) {
        GameSettings.put(INDESTRUCTIBLE, value);
    }

    public static boolean testFreeMovement() {
        return GameSettings.getBoolean(FREE_MOVEMENT, false);
    }

    public static void setTestFreeMovement(boolean value) {
        GameSettings.put(FREE_MOVEMENT, value);
    }

    public static boolean testRemoteThrow() {
        return GameSettings.getBoolean(REMOTE_THROW, false);
    }

    public static void setTestRemoteThrow(boolean value) {
        GameSettings.put(REMOTE_THROW, value);
    }

    public static boolean testDemolition() {
        return GameSettings.getBoolean(DEMOLITION, false);
    }

    public static void setTestDemolition(boolean value) {
        GameSettings.put(DEMOLITION, value);
    }

    public static boolean testAutoPlay() {
        return GameSettings.getBoolean(AUTO_PLAY, false);
    }

    public static void setTestAutoPlay(boolean value) {
        GameSettings.put(AUTO_PLAY, value);
    }

    public static boolean autoClear() {
        return GameSettings.getBoolean(AUTO_CLEAR, false);
    }

    public static void setAutoClear(boolean value) {
        GameSettings.put(AUTO_CLEAR, value);
    }

    public static boolean autoFarming() {
        return GameSettings.getBoolean(AUTO_FARMING, false);
    }

    public static void setAutoFarming(boolean value) {
        GameSettings.put(AUTO_FARMING, value);
    }

    public static boolean weakMobDrops() {
        return GameSettings.getBoolean(WEAK_MOB_DROPS, false);
    }

    public static void setWeakMobDrops(boolean value) {
        GameSettings.put(WEAK_MOB_DROPS, value);
    }

    public static boolean weakMobExpEffects() {
        return GameSettings.getBoolean(WEAK_MOB_EXP_EFFECTS, false);
    }

    public static void setWeakMobExpEffects(boolean value) {
        GameSettings.put(WEAK_MOB_EXP_EFFECTS, value);
    }

    public static boolean enchantmentStoneReverseAlchemy() {
        return GameSettings.getBoolean(ENCHANTMENT_STONE_REVERSE_ALCHEMY, false);
    }

    public static void setEnchantmentStoneReverseAlchemy(boolean value) {
        GameSettings.put(ENCHANTMENT_STONE_REVERSE_ALCHEMY, value);
    }

    private static void validateMultiplier(int value) {
        if (value < MIN_SPAWN_MULTIPLIER || value > MAX_SPAWN_MULTIPLIER) {
            throw new IllegalArgumentException("Blast spawn multiplier must be 1..100: " + value);
        }
    }
}
