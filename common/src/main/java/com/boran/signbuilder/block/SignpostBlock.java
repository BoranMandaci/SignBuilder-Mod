package com.boran.signbuilder.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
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

    public static ItemStack withMaterial(ItemStack stack, SignStructure material) {
        if (material != SignStructure.WOOD) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(STRUCTURE, material));
        }
        return stack;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(STRUCTURE).miningProgress(state, player, level, pos);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var drops = super.getDrops(state, params);
        for (ItemStack drop : drops) {
            if (drop.is(asItem())) withMaterial(drop, state.getValue(STRUCTURE));
        }
        return drops;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return withMaterial(super.getCloneItemStack(level, pos, state, includeData), state.getValue(STRUCTURE));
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
