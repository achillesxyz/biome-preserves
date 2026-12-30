package dev.biomepreserves;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PreserveJarBlock extends BaseEntityBlock {
    public static final MapCodec<PreserveJarBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            propertiesCodec(),
            com.mojang.serialization.Codec.BOOL.fieldOf("large").forGetter(b -> b.large)
    ).apply(i, PreserveJarBlock::new));

    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private static final VoxelShape SMALL_SHAPE = Block.box(4, 0, 4, 12, 11, 12);
    private static final VoxelShape LARGE_SHAPE = Block.box(2, 0, 2, 14, 15, 14);

    private final boolean large;

    public PreserveJarBlock(Properties properties, boolean large) {
        super(properties);
        this.large = large;
        registerDefaultState(stateDefinition.any()
                .setValue(FILLED, false).setValue(OPEN, false).setValue(POWERED, false));
    }

    public int radius() {
        return large ? JarConfig.LARGE_RADIUS.get() : JarConfig.SMALL_RADIUS.get();
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILLED, OPEN, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FILLED, context.getItemInHand().has(BiomePreserves.BIOME.get()))
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return large ? LARGE_SHAPE : SMALL_SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PreserveJarBlockEntity jar) {
            jar.open(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A fresh redstone signal opens the jar, just like a click. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean moved) {
        if (level.isClientSide) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
            if (powered && level.getBlockEntity(pos) instanceof PreserveJarBlockEntity jar) {
                jar.open(null);
            }
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (level.getBlockEntity(pos) instanceof PreserveJarBlockEntity jar && jar.contents() != null) {
            stack.set(BiomePreserves.BIOME.get(), jar.contents());
        }
        return stack;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PreserveJarBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!state.getValue(OPEN)) {
            return null;
        }
        return createTickerHelper(type, BiomePreserves.JAR_ENTITY.get(),
                level.isClientSide ? PreserveJarBlockEntity::clientTick : PreserveJarBlockEntity::serverTick);
    }
}
