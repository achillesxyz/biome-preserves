package dev.biomepreserves;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

@Mod(BiomePreserves.MOD_ID)
public class BiomePreserves {
    public static final String MOD_ID = "biomepreserves";

    /** What is left of the land after its biome has been collected. */
    public static final ResourceKey<Biome> BARREN_LAND = ResourceKey.create(Registries.BIOME, id("barren_land"));

    /** Biomes that can be neither collected nor overwritten. */
    public static final TagKey<Biome> PROTECTED = TagKey.create(Registries.BIOME, id("protected"));
    /** Biomes that a jar can't hold. A jar can still spread another biome over them. */
    public static final TagKey<Biome> CANNOT_BE_JARRED = TagKey.create(Registries.BIOME, id("cannot_be_jarred"));
    /** Natural ground that a spreading biome is allowed to turn into its own ground. */
    public static final TagKey<Block> CONVERTIBLE = TagKey.create(Registries.BLOCK, id("convertible"));

    /** Extra wild plants, on top of the ones the game already groups together. They don't block a spreading biome. */
    public static final TagKey<Block> WILD_PLANTS = TagKey.create(Registries.BLOCK, id("wild_plants"));

    /** Which ground and plants each biome brings with it. Editable by datapacks. */
    public static final DataMapType<Biome, BiomeSurface> SURFACES = DataMapType
            .builder(id("surface"), Registries.BIOME, BiomeSurface.CODEC)
            .synced(BiomeSurface.CODEC, false)
            .build();

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceKey<Biome>>> BIOME =
            COMPONENTS.registerComponentType("biome", b -> b
                    .persistent(ResourceKey.codec(Registries.BIOME))
                    .networkSynchronized(ResourceKey.streamCodec(Registries.BIOME)));

    public static final DeferredBlock<PreserveJarBlock> JAR =
            BLOCKS.register("preserve_jar", () -> new PreserveJarBlock(jarProperties(), false));
    public static final DeferredBlock<PreserveJarBlock> LARGE_JAR =
            BLOCKS.register("large_preserve_jar", () -> new PreserveJarBlock(jarProperties(), true));

    public static final DeferredItem<PreserveJarItem> JAR_ITEM =
            ITEMS.register("preserve_jar", () -> new PreserveJarItem(JAR.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredItem<PreserveJarItem> LARGE_JAR_ITEM =
            ITEMS.register("large_preserve_jar", () -> new PreserveJarItem(LARGE_JAR.get(), new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PreserveJarBlockEntity>> JAR_ENTITY =
            BLOCK_ENTITIES.register("preserve_jar", () -> BlockEntityType.Builder
                    .of(PreserveJarBlockEntity::new, JAR.get(), LARGE_JAR.get()).build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.biomepreserves"))
            .icon(() -> new ItemStack(JAR_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(JAR_ITEM.get());
                out.accept(LARGE_JAR_ITEM.get());
                params.holders().lookupOrThrow(Registries.BIOME).listElements()
                        .filter(biome -> !biome.is(PROTECTED) && !biome.is(CANNOT_BE_JARRED))
                        .forEach(biome -> out.accept(PreserveJarItem.filled(JAR_ITEM.get(), biome.key())));
            })
            .build());

    public BiomePreserves(IEventBus bus, ModContainer container) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        COMPONENTS.register(bus);
        TABS.register(bus);
        bus.addListener((RegisterDataMapTypesEvent event) -> event.register(SURFACES));
        container.registerConfig(ModConfig.Type.SERVER, JarConfig.SPEC);
    }

    private static BlockBehaviour.Properties jarProperties() {
        return BlockBehaviour.Properties.of()
                .strength(0.4F)
                .sound(SoundType.GLASS)
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false)
                .pushReaction(PushReaction.BLOCK);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
