package dev.biomepreserves;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/** The colours of the tiny landscape in a jar. Only meaningful on the client. */
public final class JarColors {
    public static final int GROUND = 0;
    public static final int FOLIAGE = 1;
    public static final int WATER = 2;

    private JarColors() {}

    public static int get(@Nullable RegistryAccess registries, @Nullable ResourceKey<Biome> key, int layer) {
        if (registries == null || key == null) {
            return -1;
        }
        Holder<Biome> holder = registries.registryOrThrow(Registries.BIOME).getHolder(key).orElse(null);
        if (holder == null) {
            return 0xFF808080;
        }
        Biome biome = holder.value();
        int color = switch (layer) {
            case GROUND -> {
                BiomeSurface surface = holder.getData(BiomePreserves.SURFACES);
                if (biome.coldEnoughToSnow(net.minecraft.core.BlockPos.ZERO.atY(64))) {
                    yield 0xF4FAFF;
                }
                yield surface == null || surface.top() == Blocks.GRASS_BLOCK
                        ? biome.getGrassColor(0, 0) : surface.top().defaultMapColor().col;
            }
            case FOLIAGE -> biome.getFoliageColor();
            case WATER -> biome.getWaterColor();
            default -> 0xFFFFFF;
        };
        return 0xFF000000 | color;
    }
}
