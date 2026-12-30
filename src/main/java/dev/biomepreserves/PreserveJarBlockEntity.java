package dev.biomepreserves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class PreserveJarBlockEntity extends BlockEntity {
    /** The biome in the jar, or null when it is empty. */
    @Nullable
    private ResourceKey<Biome> contents;
    /** While spreading: the biome that is being replaced. */
    @Nullable
    private ResourceKey<Biome> replaced;
    private int ticks;

    public PreserveJarBlockEntity(BlockPos pos, BlockState state) {
        super(BiomePreserves.JAR_ENTITY.get(), pos, state);
    }

    @Nullable
    public ResourceKey<Biome> contents() {
        return contents;
    }

    public boolean isWorking() {
        return getBlockState().getValue(PreserveJarBlock.OPEN);
    }

    private int radius() {
        return ((PreserveJarBlock) getBlockState().getBlock()).radius();
    }

    /** Opens the lid: an empty jar collects the biome around it, a filled one lets its biome out. */
    public void open(@Nullable Player player) {
        if (!(level instanceof ServerLevel server) || isWorking()) {
            return;
        }
        // This reads the stored cell, without the wobble the game adds along biome borders.
        Holder<Biome> here = BiomeSpreader.storedBiome(server, worldPosition);
        ResourceKey<Biome> hereKey = here.unwrapKey().orElse(null);
        if (hereKey == null || here.is(BiomePreserves.PROTECTED)) {
            fail(player, Component.translatable("message.biomepreserves.protected"));
            return;
        }
        if (contents != null) {
            Holder<Biome> inside = server.registryAccess().registryOrThrow(Registries.BIOME).getHolder(contents).orElse(null);
            if (inside == null) {
                fail(player, Component.translatable("message.biomepreserves.missing", contents.location().toString()));
                return;
            }
            if (inside.is(BiomePreserves.PROTECTED) || inside.is(BiomePreserves.CANNOT_BE_JARRED)) {
                fail(player, Component.translatable("message.biomepreserves.cannot_be_jarred"));
                return;
            }
            if (contents.equals(hereKey)) {
                fail(player, Component.translatable("message.biomepreserves.same", PreserveJarItem.biomeName(contents)));
                return;
            }
        }
        if (contents == null && here.is(BiomePreserves.CANNOT_BE_JARRED)) {
            fail(player, Component.translatable(here.is(BiomePreserves.BARREN_LAND)
                    ? "message.biomepreserves.barren" : "message.biomepreserves.cannot_be_jarred"));
            return;
        }
        replaced = hereKey;
        ticks = 0;
        update(contents != null, true);
        play(SoundEvents.BARREL_OPEN, 1.3F);
    }

    private void fail(@Nullable Player player, Component message) {
        if (player != null) {
            player.displayClientMessage(message, true);
        }
        play(SoundEvents.GLASS_HIT, 0.8F);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, PreserveJarBlockEntity jar) {
        ServerLevel server = (ServerLevel) level;
        if (jar.replaced == null) {
            jar.update(jar.contents != null, false);
            return;
        }
        boolean collecting = jar.contents == null;
        if (collecting && !JarConfig.BARREN_LAND.get()) {
            if (++jar.ticks >= JarConfig.COLLECT_TICKS.get()) {
                jar.finish(jar.replaced);
            }
            jar.setChanged();
            return;
        }

        int perBlock = JarConfig.TICKS_PER_BLOCK.get();
        if (jar.ticks % perBlock == 0) {
            int ring = jar.ticks / perBlock;
            Holder<Biome> biome = server.registryAccess().registryOrThrow(Registries.BIOME)
                    .getHolder(collecting ? BiomePreserves.BARREN_LAND : jar.contents).orElse(null);
            if (biome == null) {
                jar.finish(jar.contents);
                return;
            }
            if (!BiomeSpreader.isLoaded(server, pos, ring)) {
                return; // Wait here until the land ahead is loaded.
            }
            BiomeSpreader.spreadRing(server, pos, biome, jar.replaced, ring, collecting);
            if (ring % 3 == 0) {
                jar.play(SoundEvents.AZALEA_LEAVES_PLACE, 0.8F + server.random.nextFloat() * 0.4F);
            }
            if (ring >= jar.radius()) {
                if (collecting) {
                    jar.finish(jar.replaced);
                    return;
                }
                boolean keep = JarConfig.KEEP_OLD_BIOME.get() && server.registryAccess().registryOrThrow(Registries.BIOME)
                        .getHolder(jar.replaced).map(old -> !old.is(BiomePreserves.CANNOT_BE_JARRED)).orElse(false);
                jar.finish(keep ? jar.replaced : null);
                return;
            }
        }
        jar.ticks++;
        jar.setChanged();
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, PreserveJarBlockEntity jar) {
        jar.ticks++;
        JarParticles.tick(level, pos, jar.contents, jar.replaced, jar.ticks, jar.radius());
    }

    private void finish(@Nullable ResourceKey<Biome> newContents) {
        contents = newContents;
        replaced = null;
        ticks = 0;
        update(newContents != null, false);
        play(SoundEvents.BARREL_CLOSE, 1.4F);
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F);
    }

    private void update(boolean filled, boolean open) {
        setChanged();
        BlockState old = getBlockState();
        level.setBlock(worldPosition, old.setValue(PreserveJarBlock.FILLED, filled).setValue(PreserveJarBlock.OPEN, open), Block.UPDATE_ALL);
        level.sendBlockUpdated(worldPosition, old, getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void play(SoundEvent sound, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.8F, pitch);
    }

    // Saving and syncing

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (contents != null) tag.putString("biome", contents.location().toString());
        if (replaced != null) tag.putString("replaced", replaced.location().toString());
        tag.putInt("ticks", ticks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        contents = readBiome(tag, "biome");
        replaced = readBiome(tag, "replaced");
        ticks = tag.getInt("ticks");
    }

    @Nullable
    private static ResourceKey<Biome> readBiome(CompoundTag tag, String name) {
        ResourceLocation id = tag.contains(name) ? ResourceLocation.tryParse(tag.getString(name)) : null;
        return id == null ? null : ResourceKey.create(Registries.BIOME, id);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        contents = input.get(BiomePreserves.BIOME.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        // Breaking an open jar spills its biome. Otherwise a biome could be copied by breaking the jar halfway.
        if (contents != null && !isWorking()) {
            builder.set(BiomePreserves.BIOME.get(), contents);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("biome");
        tag.remove("replaced");
        tag.remove("ticks");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        // The tint depends on the contents, so redraw the block.
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }
}
