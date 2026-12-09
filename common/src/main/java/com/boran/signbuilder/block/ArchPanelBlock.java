package com.boran.signbuilder.block;

import com.boran.signbuilder.block.entity.ArchPanelEntity;
import com.boran.signbuilder.item.ArchBlueprint;
import com.boran.signbuilder.item.ArchLighting;
import com.boran.signbuilder.block.entity.ModBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ArchPanelBlock extends Block implements EntityBlock {
    private static final String REPAIR = "ArchRepair";
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 2);

    public record Repair(Direction right, float center, float slope, float curvature, int archSpan, UUID placement, SignStructure structure) {}

    public ArchPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST).setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING, LIGHT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Repair repair = repairAt(context.getLevel(), context.getClickedPos(), context.getItemInHand());
        Player player = context.getPlayer();
        if (repair == null || player == null || !player.mayBuild() || !ArchBlueprint.canAffordRepair(player, repair.structure())) return null;
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, repair.right());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof ArchPanelEntity panel)) return;
        Repair repair = repairAt(level, pos, stack);
        if (repair != null && placer instanceof Player player) {
            boolean paid = ArchBlueprint.payForRepair(player, repair.structure());
            panel.setPanel(ItemStack.EMPTY, repair.center(), repair.slope(), repair.curvature(), repair.archSpan(), repair.placement(), repair.structure(), paid);
        }
    }

    public static Repair repairAt(Level level, BlockPos pos, ItemStack stack) {
        CompoundTag saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(REPAIR);
        if (saved.hasUUID("Placement") && saved.contains("Pos") && saved.getLong("Pos") == pos.asLong()
                && saved.getString("Dimension").equals(level.dimension().location().toString())) {
            Direction right = Direction.from2DDataValue(saved.getInt("Right"));
            float center = saved.getFloat("Center");
            float slope = saved.getFloat("Slope");
            if (Float.isFinite(center) && Float.isFinite(slope) && Math.abs(center) <= 0.5F && Math.abs(slope) <= 1F) {
                return new Repair(right, center, slope, Float.NaN, 0, saved.getUUID("Placement"), SignStructure.fromId(saved.getInt("Structure")));
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos nearby = pos.relative(side).above(dy);
                if (!(level.getBlockEntity(nearby) instanceof ArchPanelEntity near) || near.placement() == null) continue;
                Direction right = near.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
                if (right.getAxis() != side.getAxis()) continue;
                int step = side == right ? -1 : 1;
                if (Float.isFinite(near.curvature())) {
                    Repair repair = matchGap(near, right, dy, step, near.curvature());
                    if (repair != null) return repair;
                    continue;
                }
                // Older arches reconstruct curvature from the slopes of two surviving panels.
                for (int distance = 1; distance <= 3; distance++) {
                    for (Direction sample : new Direction[]{right, right.getOpposite()}) {
                        BlockPos column = nearby.relative(sample, distance);
                        for (int offset = -distance; offset <= distance; offset++) {
                            if (!(level.getBlockEntity(column.above(offset)) instanceof ArchPanelEntity other)
                                    || !near.placement().equals(other.placement())
                                    || other.getBlockState().getValue(HorizontalDirectionalBlock.FACING) != right) continue;
                            int span = sample == right ? distance : -distance;
                            float curve = (other.slope() - near.slope()) / span;
                            Repair repair = matchGap(near, right, dy, step, curve);
                            if (repair != null) return repair;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static Repair matchGap(ArchPanelEntity near, Direction right, int dy, int step, float curve) {
        float center = dy + near.center() + near.slope() * step + curve / 2;
        float slope = near.slope() + curve * step;
        if (Math.abs(center) > 0.50001F || Math.abs(slope) > 0.96001F) return null;
        int span = near.archSpan() > 0 ? near.archSpan() : com.boran.signbuilder.item.ArchTextLayout.legacySpan(slope, curve);
        return new Repair(right, Math.clamp(center, -0.5F, 0.5F), slope, curve, span, near.placement(), near.structure());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof ArchPanelEntity panel) return panel.shape();
        return state.getValue(HorizontalDirectionalBlock.FACING).getAxis() == Direction.Axis.X
                ? box(0, 1, 6, 16, 15, 10)
                : box(6, 1, 0, 10, 15, 16);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArchPanelEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.ARCH_PANEL.get()) return null;
        return (world, pos, current, panel) -> ArchLighting.tick(world, pos, current, (ArchPanelEntity) panel);
    }

    public static boolean rearSide(BlockState state, BlockPos pos, Direction clickedFace, Vec3 eye) {
        Direction front = state.getValue(HorizontalDirectionalBlock.FACING).getClockWise();
        if (clickedFace.getAxis() == front.getAxis()) return clickedFace == front.getOpposite();
        Vec3 offset = eye.subtract(Vec3.atCenterOf(pos));
        return offset.x * front.getStepX() + offset.z * front.getStepZ() < 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()
                || !player.mayBuild() || !level.mayInteract(player, pos)
                || !(level.getBlockEntity(pos) instanceof ArchPanelEntity panel)) return InteractionResult.PASS;
        boolean rear = rearSide(state, pos, hit.getDirection(), player.getEyePosition());
        ItemStack removed = panel.glyph(rear);
        if (removed.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            panel.setGlyph(rear, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, removed);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof LetterBlock
                && level.getBlockEntity(pos) instanceof ArchPanelEntity panel
                && player.mayBuild() && level.mayInteract(player, pos)) {
            boolean rear = rearSide(state, pos, hit.getDirection(), player.getEyePosition());
            if (panel.glyph(rear).isEmpty()) {
                if (!level.isClientSide()) {
                    panel.setGlyph(rear, stack.copyWithCount(1));
                    if (!player.isCreative()) stack.shrink(1);
                    var sound = item.getBlock().defaultBlockState().getSoundType();
                    level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                            (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
                }
                return net.minecraft.world.ItemInteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.signbuilder.arch_panel.usage").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.signbuilder.arch_panel.coating").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        var structure = level.getBlockEntity(pos) instanceof ArchPanelEntity panel ? panel.structure() : SignStructure.WOOD;
        return structure.miningProgress(state, player, level, pos);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty() && params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ArchPanelEntity panel) {
            ItemStack coating = panel.recoverCoating();
            if (!coating.isEmpty()) drops.add(coating);
            if (!panel.glyph().isEmpty()) drops.add(panel.glyph().copy());
            if (!panel.glyph(true).isEmpty()) drops.add(panel.glyph(true).copy());
        }
        return drops;
    }
}
