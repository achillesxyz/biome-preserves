package dev.biomepreserves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Coloured motes: drawn into the jar while collecting, riding the edge of the biome while spreading. */
final class JarParticles {
    private JarParticles() {}

    static void tick(Level level, BlockPos pos, @Nullable ResourceKey<Biome> contents, @Nullable ResourceKey<Biome> replaced, int ticks, int maxRadius) {
        RandomSource random = level.random;
        boolean collecting = contents == null;
        ResourceKey<Biome> biome = collecting ? replaced : contents;
        for (int i = 0; i < 6; i++) {
            int rgb = JarColors.get(level.registryAccess(), biome, random.nextInt(3));
            DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(rgb & 0xFFFFFF).toVector3f(), 1.0F);
            double angle = random.nextDouble() * Math.PI * 2;
            if (collecting && i < 3) {
                double distance = 0.3 + (20 - ticks % 20) / 20.0 * 2.2;
                level.addParticle(dust, pos.getX() + 0.5 + Math.cos(angle) * distance,
                        pos.getY() + 0.9 + distance * 0.25, pos.getZ() + 0.5 + Math.sin(angle) * distance, 0, 0, 0);
            } else if (!collecting || JarConfig.BARREN_LAND.get()) {
                double distance = Math.min(maxRadius, ticks / (double) JarConfig.TICKS_PER_BLOCK.get());
                double x = pos.getX() + 0.5 + Math.cos(angle) * distance;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * distance;
                int ground = level.dimensionType().hasCeiling() ? pos.getY()
                        : level.getHeight(Heightmap.Types.MOTION_BLOCKING, floor(x), floor(z));
                level.addParticle(dust, x, ground + 0.2 + random.nextDouble() * 0.8, z, 0, 0.05, 0);
            }
        }
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
