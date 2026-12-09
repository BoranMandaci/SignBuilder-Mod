package com.boran.signbuilder.block;

import com.boran.signbuilder.block.entity.SignpostArmEntity;
import com.boran.signbuilder.client.ClientHooks;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import java.util.List;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import java.util.HashMap;
import java.util.Map;

public final class SignpostArmBlock extends Block implements EntityBlock {
    public static final BooleanProperty TIP = BooleanProperty.create("tip");
    private static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");
    public static final float HALF_HEIGHT = 0.16F;
    public static final float HALF_DEPTH = 0.059F;
    public static final float TIP_LENGTH = 0.18F;
    private static final float ARM_LENGTH = 1F;
    private static final float DIAGONAL_MOUNT = (float) (-0.875 * Math.sqrt(2)) - HALF_DEPTH - 0.004F;
    private final Map<BlockState, VoxelShape> outlines = new HashMap<>();
    private final boolean longArm;

    public SignpostArmBlock(Properties properties, boolean longArm) {
        super(properties);
        this.longArm = longArm;
        registerDefaultState(defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST)
                .setValue(TIP, false).setValue(DIAGONAL, false));
    }

    public boolean isLongArm() {
        return longArm;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING, TIP, DIAGONAL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction direction = context.getClickedFace();
        if (direction.getAxis().isVertical()) return null;
        Direction side = diagonalSide(context);
        if (side != null && side != direction.getClockWise()) direction = side;
        BlockState state = defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, direction).setValue(DIAGONAL, side != null);
        return context.getLevel().getBlockState(support(state, context.getClickedPos())).is(ModBlocks.SIGNPOST.get()) ? state : null;
    }

    public static Direction diagonalSide(UseOnContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical() || context.getPlayer() == null || !context.getPlayer().isShiftKeyDown()) return null;
        var hit = context.getClickLocation();
        double coordinate = face.getAxis() == Direction.Axis.X ? hit.z : hit.x;
        boolean positive = coordinate - Math.floor(coordinate) >= 0.5;
        return face.getAxis() == Direction.Axis.X
                ? (positive ? Direction.SOUTH : Direction.NORTH)
                : (positive ? Direction.EAST : Direction.WEST);
    }

    public static boolean isDiagonal(BlockState state) {
        return state.getValue(DIAGONAL);
    }

    public static BlockPos support(BlockState state, BlockPos pos) {
        Direction outward = state.getValue(HorizontalDirectionalBlock.FACING);
        BlockPos nearest = pos.relative(outward.getOpposite());
        return isDiagonal(state) ? nearest.relative(outward.getClockWise().getOpposite()) : nearest;
    }

    public static float innerEdge(BlockState state) {
        return isDiagonal(state) ? DIAGONAL_MOUNT : -0.88F;
    }

    public static float outerEdge(BlockState state) {
        return ((SignpostArmBlock) state.getBlock()).isLongArm() ? 1.5F : innerEdge(state) + ARM_LENGTH;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction side, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        Direction outward = state.getValue(HorizontalDirectionalBlock.FACING);
        if (side == outward.getOpposite() && !isDiagonal(state)) {
            boolean supported = state.getValue(TIP)
                    ? neighbor.is(this) && !neighbor.getValue(TIP) && neighbor.getValue(HorizontalDirectionalBlock.FACING) == outward
                    : neighbor.is(ModBlocks.SIGNPOST.get());
            if (!supported) return Blocks.AIR.defaultBlockState();
        }
        if (longArm && !state.getValue(TIP) && side == outward &&
                (!neighbor.is(this) || !neighbor.getValue(TIP) || neighbor.getValue(HorizontalDirectionalBlock.FACING) != outward)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        synchronized (outlines) {
            return outlines.computeIfAbsent(state, this::outline);
        }
    }

    private VoxelShape outline(BlockState state) {
        Direction direction = state.getValue(HorizontalDirectionalBlock.FACING);
        float start = state.getValue(TIP) ? -0.5F : innerEdge(state);
        float end = longArm ? 0.5F : outerEdge(state);
        Direction tangent = direction.getClockWise();
        boolean diagonal = isDiagonal(state);
        double x = diagonal ? (direction.getStepX() + tangent.getStepX()) / Math.sqrt(2) : direction.getStepX();
        double z = diagonal ? (direction.getStepZ() + tangent.getStepZ()) / Math.sqrt(2) : direction.getStepZ();
        VoxelShape shape = Shapes.empty();
        int steps = diagonal ? 14 : 8;
        for (int i = 0; i < steps; i++) {
            double a = start + (end - start) * i / steps;
            double b = start + (end - start) * (i + 1) / steps;
            double crossX = Math.abs(z) * HALF_DEPTH;
            double crossZ = Math.abs(x) * HALF_DEPTH;
            double height = longArm ? HALF_HEIGHT : HALF_HEIGHT * Math.min(1, (end - a) / TIP_LENGTH);
            shape = Shapes.or(shape, Shapes.box(0.5 + Math.min(a * x, b * x) - crossX,
                    0.5 - height, 0.5 + Math.min(a * z, b * z) - crossZ,
                    0.5 + Math.max(a * x, b * x) + crossX, 0.5 + height,
                    0.5 + Math.max(a * z, b * z) + crossZ));
        }
        return shape;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(TIP) ? null : new SignpostArmEntity(pos, state);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockPos root = state.getValue(TIP) ? pos.relative(state.getValue(HorizontalDirectionalBlock.FACING).getOpposite()) : pos;
        var structure = level.getBlockEntity(root) instanceof SignpostArmEntity arm ? arm.structure() : SignStructure.WOOD;
        return structure.miningProgress(state, player, level, pos);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof SignpostArmEntity arm) {
            for (ItemStack drop : drops) {
                if (drop.is(ModBlocks.SIGNPOST_ARM_ITEM.get())) arm.structure().setDropAppearance(drop, "signpost_arm");
            }
        }
        return drops;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SignpostArmEntity arm) {
            var structure = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(SignpostBlock.STRUCTURE);
            if (structure != null) arm.edit(arm.text(), arm.mark(), arm.arrow(), arm.textColor(), arm.boardColor(), arm.markAtTip(), structure);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(TIP)) {
            BlockPos root = pos.relative(state.getValue(HorizontalDirectionalBlock.FACING).getOpposite());
            BlockState rootState = level.getBlockState(root);
            if (rootState.is(this) && !rootState.getValue(TIP)) {
                level.destroyBlock(root, !player.isCreative(), player);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = state.getValue(TIP) ? pos.relative(state.getValue(HorizontalDirectionalBlock.FACING).getOpposite()) : pos;
        if (!player.mayBuild() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!(level.getBlockEntity(root) instanceof SignpostArmEntity arm)) return InteractionResult.PASS;
        if (level.isClientSide()) EnvExecutor.runInEnv(Env.CLIENT, () -> () -> ClientHooks.openSignpostArm(arm));
        return InteractionResult.SUCCESS;
    }
}
