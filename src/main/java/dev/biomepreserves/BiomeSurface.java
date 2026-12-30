package dev.biomepreserves;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Optional;

/**
 * The ground a biome brings with it.
 *
 * @param top    block used for the surface
 * @param under  block used for the layers just below it
 * @param patch  block that replaces the top in natural-looking patches, if any
 * @param plants small plants that may sprout on the new ground
 */
public record BiomeSurface(Block top, Block under, Optional<Block> patch, List<Block> plants) {
    private static final Codec<Block> BLOCK = BuiltInRegistries.BLOCK.byNameCodec();

    public static final Codec<BiomeSurface> CODEC = RecordCodecBuilder.create(i -> i.group(
            BLOCK.fieldOf("top").forGetter(BiomeSurface::top),
            BLOCK.fieldOf("under").forGetter(BiomeSurface::under),
            BLOCK.optionalFieldOf("patch").forGetter(BiomeSurface::patch),
            BLOCK.listOf().optionalFieldOf("plants", List.of()).forGetter(BiomeSurface::plants)
    ).apply(i, BiomeSurface::new));
}
