package com.boran.signbuilder.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

public final class GlassSignMount {
    private GlassSignMount() {}

    public static boolean isPane(BlockState state) {
        return state.is(Blocks.GLASS_PANE) || state.getBlock() instanceof StainedGlassPaneBlock;
    }

    public static boolean acceptsFace(BlockState glass, Direction face) {
        if (!isPane(glass)) return true;
        return face.getAxis().isHorizontal() && !glass.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face));
    }

    public static boolean isMounted(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(LetterBlock.FACE) != AttachFace.WALL) return false;
        BlockState backing = level.getBlockState(pos.relative(state.getValue(LetterBlock.FACING).getOpposite()));
        return backing.is(Blocks.GLASS) || backing.is(Blocks.TINTED_GLASS)
                || backing.getBlock() instanceof StainedGlassBlock || isPane(backing);
    }

    public static boolean isPaneMount(BlockGetter level, BlockPos pos, BlockState state) {
        return state.hasProperty(LetterBlock.FACE) && state.getValue(LetterBlock.FACE) == AttachFace.WALL
                && isPane(level.getBlockState(pos.relative(state.getValue(LetterBlock.FACING).getOpposite())));
    }

    public static double offset(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(LetterBlock.FACE) != AttachFace.WALL) return 0;
        Direction facing = state.getValue(LetterBlock.FACING);
        BlockState backing = level.getBlockState(pos.relative(facing.getOpposite()));
        // Leave a small separation between the glass face and the back of the glyph.
        return isPane(backing) ? -7.0 / 16.0 + 1.0 / 1024.0 : 0;
    }
}
