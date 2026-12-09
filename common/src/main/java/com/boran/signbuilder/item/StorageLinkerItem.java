package com.boran.signbuilder.item;

import com.boran.signbuilder.block.LcdScreenBlock;
import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import com.boran.signbuilder.util.StorageAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class StorageLinkerItem extends Item {

    public static final int MAX_TARGETS = LcdScreenBlockEntity.MAX_LINKED_STORAGES;
    public static final double MAX_RANGE = LcdScreenBlockEntity.MAX_LINK_DISTANCE;

    public StorageLinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasLinkedStorage(stack) || super.isFoil(stack);
    }

    public static boolean hasLinkedStorage(ItemStack stack) {
        return !getLinkedPositions(stack).isEmpty();
    }

    public static List<BlockPos> getLinkedPositions(ItemStack stack) {
        List<BlockPos> result = new ArrayList<>();
        CompoundTag tag = stack.getTag();
        if (tag == null) return result;
        if (tag.contains("StoragePositions", Tag.TAG_LONG_ARRAY)) {
            long[] arr = tag.getLongArray("StoragePositions");
            for (long val : arr) {
                result.add(BlockPos.of(val));
            }
        } else if (tag.contains("StoragePos")) {
            long val = tag.getLong("StoragePos");
            if (val != 0L) {
                result.add(BlockPos.of(val));
            }
        }
        return result;
    }

    public static String getLinkedType(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("StorageType")) {
            return tag.getString("StorageType");
        }
        return "";
    }

    public static String getLinkedBlockId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("StorageBlockId")) {
            return tag.getString("StorageBlockId");
        }
        return "";
    }

    public static void saveLinkedPositions(ItemStack stack, List<BlockPos> positions, String type) {
        saveLinkedPositions(stack, positions, type, null);
    }

    public static void saveLinkedPositions(ItemStack stack, List<BlockPos> positions, String type, String blockId) {
        CompoundTag tag = stack.getOrCreateTag();
        if (positions == null || positions.isEmpty()) {
            tag.remove("StoragePositions");
            tag.remove("StoragePos");
            tag.remove("StorageType");
            tag.remove("StorageBlockId");
            return;
        }
        long[] arr = new long[positions.size()];
        for (int i = 0; i < positions.size(); i++) {
            arr[i] = positions.get(i).asLong();
        }
        tag.putLongArray("StoragePositions", arr);
        tag.putLong("StoragePos", arr[0]);
        if (type != null && !type.isEmpty()) {
            tag.putString("StorageType", type);
        } else {
            tag.remove("StorageType");
        }
        if (blockId != null && !blockId.isEmpty()) {
            tag.putString("StorageBlockId", blockId);
        } else {
            tag.remove("StorageBlockId");
        }
    }

    private static Component resolveStorageDisplayName(Level level, BlockPos pos, BlockState state) {
        if (level != null && pos != null) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Nameable nameable && nameable.hasCustomName()) {
                Component customName = nameable.getCustomName();
                if (customName != null) {
                    return customName;
                }
            }
        }
        return resolveBlockDisplayName(state.getBlock());
    }

    private static Component resolveBlockDisplayName(Block block) {
        if (block == null) return Component.translatable("tooltip.signbuilder.storage_linker.storage");
        Item blockItem = block.asItem();
        if (blockItem != null && blockItem != Items.AIR) {
            Component itemName = blockItem.getName(new ItemStack(blockItem));
            if (itemName != null) {
                return itemName;
            }
        }
        return block.getName();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof LcdScreenBlock) {
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            List<BlockPos> selected = getLinkedPositions(stack);
            if (selected.isEmpty()) {
                if (player != null) {
                    player.displayClientMessage(
                            Component.translatable("message.signbuilder.storage_linker.no_storage")
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                    level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1.0f, 1.0f);
                }
                return InteractionResult.FAIL;
            }

            BlockPos masterPos = LcdScreenBlock.getMasterPos(level, pos, state);
            double maxDistSq = MAX_RANGE * MAX_RANGE;
            List<BlockPos> inRange = new ArrayList<>();
            for (BlockPos sp : selected) {
                if (masterPos.distSqr(sp) <= maxDistSq) {
                    inRange.add(sp);
                }
            }

            if (inRange.isEmpty()) {
                if (player != null) {
                    player.displayClientMessage(
                            Component.translatable("message.signbuilder.storage_linker.out_of_range", (int) MAX_RANGE)
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                    level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1.0f, 1.0f);
                }
                return InteractionResult.FAIL;
            }

            BlockEntity be = level.getBlockEntity(masterPos);
            if (be instanceof LcdScreenBlockEntity lcdBe) {
                if (!lcdBe.canInteract(player)) {
                    if (player != null) {
                        player.displayClientMessage(lcdBe.getLockedDeniedMessage().copy().withStyle(ChatFormatting.RED), true);
                        level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.7f, 1.0f);
                    }
                    return InteractionResult.FAIL;
                }
                lcdBe.setLinkedStoragePositions(inRange);
                lcdBe.setVisualAnim(0);
                lcdBe.setStorageMonitorMode(1);
                lcdBe.refreshStorageStats(level);
                lcdBe.setChanged();
                lcdBe.sync();

                Direction facing = state.getValue(LcdScreenBlock.FACING);
                AttachFace face = state.getValue(LcdScreenBlock.FACE);
                Direction[] dirs = {
                        LcdScreenBlock.getScreenUpDir(facing, face),
                        LcdScreenBlock.getScreenDownDir(facing, face),
                        LcdScreenBlock.getScreenLeftDir(facing, face),
                        LcdScreenBlock.getScreenRightDir(facing, face)
                };
                Set<BlockPos> visited = new HashSet<>();
                Queue<BlockPos> queue = new ArrayDeque<>();
                queue.add(masterPos);
                visited.add(masterPos);
                while (!queue.isEmpty() && visited.size() <= 128) {
                    BlockPos cur = queue.poll();
                    if (!cur.equals(masterPos) && level.getBlockEntity(cur) instanceof LcdScreenBlockEntity childBe) {
                        childBe.copyFrom(lcdBe);
                        childBe.setChanged();
                        childBe.sync();
                    }
                    for (Direction d : dirs) {
                        if (LcdScreenBlock.isConnectedNeighbor(level, cur, d, facing, face)) {
                            BlockPos next = cur.relative(d);
                            if (visited.add(next)) {
                                queue.add(next);
                            }
                        }
                    }
                }

                if (player != null) {
                    if (inRange.size() == 1) {
                        BlockPos first = inRange.get(0);
                        player.displayClientMessage(
                                Component.translatable("message.signbuilder.storage_linker.linked_lcd",
                                        first.getX(), first.getY(), first.getZ())
                                        .withStyle(ChatFormatting.GREEN),
                                true
                        );
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.signbuilder.storage_linker.linked_lcd_multi", inRange.size())
                                        .withStyle(ChatFormatting.GREEN),
                                true
                        );
                    }
                    level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.4f);
                }
                return InteractionResult.SUCCESS;
            }
        }

        boolean isContainer = false;
        BlockPos partnerPos = null;
        if (state.getBlock() instanceof ChestBlock) {
            isContainer = true;
            if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                partnerPos = pos.relative(ChestBlock.getConnectedDirection(state));
            }
        } else {
            isContainer = StorageAccess.isStorageBlock(level, pos, state, context.getClickedFace());
        }

        if (isContainer) {
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            Component containerNameComp = resolveStorageDisplayName(level, pos, state);
            ResourceLocation blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            String blockIdStr = blockKey != null ? blockKey.toString() : "";
            String customTypeStr = "";
            BlockEntity targetBe = level.getBlockEntity(pos);
            if (targetBe instanceof Nameable nameable && nameable.hasCustomName() && nameable.getCustomName() != null) {
                customTypeStr = nameable.getCustomName().getString();
            }

            List<BlockPos> current = new ArrayList<>(getLinkedPositions(stack));
            boolean removing = current.contains(pos) || (partnerPos != null && current.contains(partnerPos));
            if (!removing) {
                BlockPos clickedController = StorageAccess.getMultiblockControllerPos(level, pos);
                if (clickedController != null) {
                    for (BlockPos existingPos : current) {
                        if (existingPos.equals(clickedController)) {
                            removing = true;
                            current.remove(existingPos);
                            break;
                        }
                        if (level.isLoaded(existingPos)) {
                            BlockPos existingController = StorageAccess.getMultiblockControllerPos(level, existingPos);
                            if (clickedController.equals(existingController)) {
                                removing = true;
                                current.remove(existingPos);
                                break;
                            }
                        }
                    }
                }
            }

            if (removing) {
                current.remove(pos);
                if (partnerPos != null) current.remove(partnerPos);
                saveLinkedPositions(stack, current, customTypeStr, blockIdStr);
                if (player != null) {
                    player.displayClientMessage(
                            Component.translatable("message.signbuilder.storage_linker.removed_storage",
                                    current.size(), MAX_TARGETS, containerNameComp, pos.getX(), pos.getY(), pos.getZ())
                                    .withStyle(ChatFormatting.YELLOW),
                            true
                    );
                    level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.PLAYERS, 1.0f, 1.2f);
                }
                return InteractionResult.SUCCESS;
            }

            int toAdd = (partnerPos != null) ? 2 : 1;
            if (current.size() + toAdd > MAX_TARGETS) {
                if (player != null) {
                    player.displayClientMessage(
                            Component.translatable("message.signbuilder.storage_linker.max_reached", MAX_TARGETS)
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                    level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1.0f, 1.0f);
                }
                return InteractionResult.FAIL;
            }

            if (!current.contains(pos)) current.add(pos);
            if (partnerPos != null && !current.contains(partnerPos)) current.add(partnerPos);
            saveLinkedPositions(stack, current, customTypeStr, blockIdStr);

            if (player != null) {
                if (current.size() == 1) {
                    player.displayClientMessage(
                            Component.translatable("message.signbuilder.storage_linker.linked_storage",
                                    containerNameComp, pos.getX(), pos.getY(), pos.getZ())
                                    .withStyle(ChatFormatting.AQUA),
                            true
                    );
                } else {
                    player.displayClientMessage(
                            Component.translatable("message.signbuilder.storage_linker.added_storage",
                                    current.size(), MAX_TARGETS, containerNameComp, pos.getX(), pos.getY(), pos.getZ())
                                    .withStyle(ChatFormatting.AQUA),
                            true
                    );
                }
                float pitch = 1.0f + (current.size() / (float) MAX_TARGETS) * 0.5f;
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.0f, pitch);
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && hasLinkedStorage(stack)) {
            if (level.isClientSide()) {
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }
            saveLinkedPositions(stack, null, null);
            player.displayClientMessage(
                    Component.translatable("message.signbuilder.storage_linker.reset")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1.0f, 1.0f);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        List<BlockPos> positions = getLinkedPositions(stack);
        if (!positions.isEmpty()) {
            if (positions.size() == 1) {
                BlockPos pos = positions.get(0);
                String type = getLinkedType(stack);
                Component displayType;
                if (!type.isEmpty()) {
                    displayType = Component.literal(type);
                } else {
                    String blockId = getLinkedBlockId(stack);
                    ResourceLocation rl = blockId.isEmpty() ? null : ResourceLocation.tryParse(blockId);
                    Block block = (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) ? BuiltInRegistries.BLOCK.get(rl) : null;
                    displayType = block != null ? resolveBlockDisplayName(block) : Component.translatable("tooltip.signbuilder.storage_linker.storage");
                }
                tooltip.add(Component.translatable("tooltip.signbuilder.storage_linker.target",
                                displayType, pos.getX(), pos.getY(), pos.getZ())
                        .withStyle(ChatFormatting.AQUA));
            } else {
                tooltip.add(Component.translatable("tooltip.signbuilder.storage_linker.multi_count",
                                positions.size(), MAX_TARGETS)
                        .withStyle(ChatFormatting.AQUA));
            }
            tooltip.add(Component.translatable("tooltip.signbuilder.storage_linker.instruction_link_lcd")
                    .withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.translatable("tooltip.signbuilder.storage_linker.instruction_reset")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.signbuilder.storage_linker.empty")
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.signbuilder.storage_linker.instruction_select")
                    .withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
