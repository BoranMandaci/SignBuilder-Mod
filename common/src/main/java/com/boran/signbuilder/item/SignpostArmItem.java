package com.boran.signbuilder.item;

import com.boran.signbuilder.block.SignpostArmBlock;
import com.boran.signbuilder.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import java.util.List;
import java.util.Map;

public final class SignpostArmItem extends BlockItem {
    private final boolean legacyItem;

    public SignpostArmItem(Block block, Properties properties, boolean legacyItem) {
        super(block, properties);
        this.legacyItem = legacyItem;
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockItems, Item item) {
        if (!legacyItem) super.registerBlocks(blockItems, item);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.signbuilder.signpost.diagonal").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Direction face = context.getClickedFace();
        BlockPos post = context.getClickedPos();
        if (face.getAxis().isVertical() || !context.getLevel().getBlockState(post).is(ModBlocks.SIGNPOST.get())) {
            return InteractionResult.PASS;
        }
        Direction diagonal = SignpostArmBlock.diagonalSide(context);
        if (diagonal == null) return super.useOn(context);
        BlockPos target = post.relative(face).relative(diagonal);
        if (!context.getLevel().getWorldBorder().isWithinBounds(target) ||
                (context.getPlayer() != null && !context.getLevel().mayInteract(context.getPlayer(), target))) return InteractionResult.FAIL;
        return place(new BlockPlaceContext(context) {
            @Override
            public BlockPos getClickedPos() {
                return target;
            }
        });
    }

}
