package com.boran.signbuilder.item;

import com.boran.signbuilder.block.ArchPanelBlock;
import com.boran.signbuilder.block.entity.ArchPanelEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

public final class ArchPanelItem extends BlockItem {
    public ArchPanelItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level,
                                java.util.List<net.minecraft.network.chat.Component> lines,
                                net.minecraft.world.item.TooltipFlag flag) {
        ((ArchPanelBlock) getBlock()).appendHoverText(stack, level, lines, flag);
    }

    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        var level = context.getLevel();
        BlockPos target = context.getClickedPos();
        if (ArchPanelBlock.repairAt(level, target, context.getItemInHand()) != null) return context;
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical() ||
                !(level.getBlockEntity(target.relative(face.getOpposite())) instanceof ArchPanelEntity)) return null;

        for (int dy : new int[] {1, -1}) {
            BlockPos shifted = target.above(dy);
            if (level.isOutsideBuildHeight(shifted) || !level.getWorldBorder().isWithinBounds(shifted)
                    || (context.getPlayer() != null && !level.mayInteract(context.getPlayer(), shifted))) continue;
            if (ArchPanelBlock.repairAt(level, shifted, context.getItemInHand()) == null) continue;
            BlockPlaceContext adjusted = BlockPlaceContext.at(context, shifted, face);
            if (adjusted.getClickedPos().equals(shifted) && adjusted.canPlace()) return adjusted;
        }
        return null;
    }
}
