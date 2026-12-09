package com.boran.signbuilder.block;

import com.boran.signbuilder.block.entity.FloorPlanEntity;
import com.boran.signbuilder.client.ClientHooks;
import com.mojang.serialization.MapCodec;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class FloorPlanBlock extends FacilityDirectoryBlock {
    private static final MapCodec<FacilityDirectoryBlock> CODEC = simpleCodec(FloorPlanBlock::new);

    public FloorPlanBlock(Properties props) { super(props, Part.MAP_BOTTOM_LEFT); }

    public void expandExisting(Level level, BlockPos pos, Player player) {
        if (level.getBlockState(pos).getValue(PART) == Part.LOWER_LEFT) {
            setBoardPart(level, pos, player, Part.MAP_BOTTOM_LEFT);
        }
    }

    @Override protected MapCodec<FacilityDirectoryBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART).anchor() ? new FloorPlanEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = anchor(pos, state);
        if (!player.mayBuild() || !level.mayInteract(player, pos) || !level.mayInteract(player, root)
                || !(level.getBlockEntity(root) instanceof FloorPlanEntity map)) return InteractionResult.PASS;
        if (level.isClientSide()) EnvExecutor.runInEnv(Env.CLIENT, () -> () -> ClientHooks.openFloorPlan(map));
        return InteractionResult.SUCCESS;
    }
}
