package dev.biomepreserves;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class PreserveJarItem extends BlockItem {
    public PreserveJarItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static ItemStack filled(Item jar, ResourceKey<Biome> biome) {
        ItemStack stack = new ItemStack(jar);
        stack.set(BiomePreserves.BIOME.get(), biome);
        return stack;
    }

    public static MutableComponent biomeName(ResourceKey<Biome> biome) {
        return Component.translatable(Util.makeDescriptionId("biome", biome.location()));
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceKey<Biome> biome = stack.get(BiomePreserves.BIOME.get());
        return biome == null ? super.getName(stack)
                : Component.translatable(getDescriptionId() + ".filled", biomeName(biome));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        ResourceKey<Biome> biome = stack.get(BiomePreserves.BIOME.get());
        lines.add(Component.translatable(biome == null ? "tooltip.biomepreserves.empty" : "tooltip.biomepreserves.filled")
                .withStyle(ChatFormatting.GRAY));
        if (biome != null && flag.isAdvanced()) {
            lines.add(Component.literal(biome.location().toString()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
