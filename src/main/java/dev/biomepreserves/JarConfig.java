package dev.biomepreserves;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class JarConfig {
    public static final ModConfigSpec.IntValue SMALL_RADIUS;
    public static final ModConfigSpec.IntValue LARGE_RADIUS;
    public static final ModConfigSpec.IntValue TICKS_PER_BLOCK;
    public static final ModConfigSpec.IntValue COLLECT_TICKS;
    public static final ModConfigSpec.BooleanValue BARREN_LAND;
    public static final ModConfigSpec.IntValue BLOCKS_BELOW;
    public static final ModConfigSpec.IntValue BLOCKS_ABOVE;
    public static final ModConfigSpec.BooleanValue CHANGE_GROUND;
    public static final ModConfigSpec.DoubleValue PLANT_CHANCE;
    public static final ModConfigSpec.BooleanValue KEEP_OLD_BIOME;
    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        SMALL_RADIUS = b.comment("How far a Preserve Jar spreads its biome, in blocks.")
                .defineInRange("smallRadius", 8, 4, 64);
        LARGE_RADIUS = b.comment("How far a Large Preserve Jar spreads its biome, in blocks.")
                .defineInRange("largeRadius", 20, 4, 64);
        TICKS_PER_BLOCK = b.comment("Ticks the spreading biome takes to move out by one block. 20 ticks is one second.")
                .defineInRange("ticksPerBlock", 8, 1, 1200);
        BARREN_LAND = b.comment("Collecting a biome drains the land, leaving it barren. If false, the land is not harmed.")
                .define("barrenLand", true);
        COLLECT_TICKS = b.comment("Ticks an empty jar takes to collect a biome. Only used when barrenLand is false.")
                .defineInRange("collectTicks", 60, 1, 12000);
        BLOCKS_BELOW = b.comment("How far below the jar the biome changes. Cave biomes always use 16 above and below.")
                .defineInRange("blocksBelow", 16, 0, 384);
        BLOCKS_ABOVE = b.comment("How far above the jar the biome changes.")
                .defineInRange("blocksAbove", 64, 0, 384);
        CHANGE_GROUND = b.comment("Also change natural ground blocks and snow, not just the biome itself.")
                .define("changeGround", true);
        PLANT_CHANCE = b.comment("Chance for each changed ground block to sprout a plant from the new biome.")
                .defineInRange("plantChance", 0.12, 0.0, 1.0);
        KEEP_OLD_BIOME = b.comment("Refill the jar with the biome it replaced. If false, the jar is empty afterwards.")
                .define("keepOldBiome", true);
        SPEC = b.build();
    }

    private JarConfig() {}
}
