package com.boran.signbuilder.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SignpostBlock extends Block {
    public static final EnumProperty<SignStructure> STRUCTURE = EnumProperty.create("structure", SignStructure.class);
    private static final VoxelShape SHAPE = box(6, 0, 6, 10, 16, 10);

    public SignpostBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(STRUCTURE, SignStructure.WOOD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STRUCTURE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.mayBuild()
                || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        SignStructure style = state.getValue(STRUCTURE).next();
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(STRUCTURE, style), UPDATE_ALL);
            restyle(level, pos, Direction.UP, style);
            restyle(level, pos, Direction.DOWN, style);
            player.displayClientMessage(Component.translatable(style.labelKey()), true);
        }
        return InteractionResult.SUCCESS;
    }

    private void restyle(Level level, BlockPos start, Direction direction, SignStructure structure) {
        BlockPos.MutableBlockPos current = start.mutable().move(direction);
        while (!level.isOutsideBuildHeight(current)) {
            BlockState state = level.getBlockState(current);
            if (!state.is(this)) break;
            level.setBlock(current, state.setValue(STRUCTURE, structure), UPDATE_ALL);
            current.move(direction);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.signbuilder.signpost.structure").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide() && !next.is(this)) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos target = pos.relative(direction).relative(direction.getClockWise());
                BlockState arm = level.getBlockState(target);
                if (arm.getBlock() instanceof SignpostArmBlock && SignpostArmBlock.isDiagonal(arm)
                        && SignpostArmBlock.support(arm, target).equals(pos)) level.destroyBlock(target, !moving);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
