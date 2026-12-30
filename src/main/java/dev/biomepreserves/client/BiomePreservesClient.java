package dev.biomepreserves.client;

import dev.biomepreserves.BiomePreserves;
import dev.biomepreserves.JarColors;
import dev.biomepreserves.PreserveJarBlockEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = BiomePreserves.MOD_ID, dist = Dist.CLIENT)
public class BiomePreservesClient {
    public BiomePreservesClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener(this::blockColors);
        bus.addListener(this::itemColors);
    }

    private void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> {
            if (level == null || pos == null || Minecraft.getInstance().level == null
                    || !(level.getBlockEntity(pos) instanceof PreserveJarBlockEntity jar)) {
                return -1;
            }
            return JarColors.get(Minecraft.getInstance().level.registryAccess(), jar.contents(), layer);
        }, BiomePreserves.JAR.get(), BiomePreserves.LARGE_JAR.get());
    }

    private void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> Minecraft.getInstance().level == null ? -1
                        : JarColors.get(Minecraft.getInstance().level.registryAccess(), stack.get(BiomePreserves.BIOME.get()), layer),
                BiomePreserves.JAR_ITEM.get(), BiomePreserves.LARGE_JAR_ITEM.get());
        net.minecraft.client.renderer.item.ItemProperties.registerGeneric(BiomePreserves.id("filled"),
                (stack, level, entity, seed) -> stack.has(BiomePreserves.BIOME.get()) ? 1 : 0);
    }
}
