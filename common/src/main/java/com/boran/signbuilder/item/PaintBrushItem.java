package com.boran.signbuilder.item;

import com.boran.signbuilder.block.BackplateBlock;
import com.boran.signbuilder.block.LetterBlock;
import com.boran.signbuilder.block.SignMaterial;
import com.boran.signbuilder.block.SignRotation;
import com.boran.signbuilder.block.entity.LetterBlockEntity;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class PaintBrushItem extends Item {

    public PaintBrushItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull net.minecraft.world.item.Item.TooltipContext context, @NotNull List<Component> tooltipComponents, @NotNull TooltipFlag isAdvanced) {
        CompoundTag tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        int selectedColor = 0;
        boolean isSmartFill = false;

        if (tag != null) {
            if (tag.contains("SelectedColor")) selectedColor = tag.getInt("SelectedColor");
            if (tag.contains("IsSmartFill")) isSmartFill = tag.getBoolean("IsSmartFill");
        }

        Component label = Component.translatable("tooltip.signbuilder.selected_color");
        Component valueComponent;

        if (selectedColor == -1) {
            float hue = (System.currentTimeMillis() % 3000L) / 3000.0f;
            int dynamicColor = java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f);
            valueComponent = Component.translatable("color.signbuilder.rainbow").withStyle(Style.EMPTY.withColor(dynamicColor));
        } else if (selectedColor <= 15) {
            valueComponent = Component.translatable(getColorNameKey(selectedColor)).withStyle(Style.EMPTY.withColor(getActualHexColor(selectedColor)));
        } else {
            valueComponent = Component.literal("#" + String.format("%06X", selectedColor).toUpperCase()).withStyle(Style.EMPTY.withColor(selectedColor));
        }

        tooltipComponents.add(Component.empty().append(label).append(" ").append(valueComponent));

        if (tag != null && tag.contains("SelectedMaterial")) {
            String matKey = tag.getString("SelectedMaterial").replace("minecraft:", "");
            tooltipComponents.add(Component.translatable("tooltip.signbuilder.material").append(": ").append(Component.translatable("material.signbuilder." + matKey)).withStyle(ChatFormatting.GOLD));
        }

        tooltipComponents.add(Component.translatable("tooltip.signbuilder.brush.smart_fill").withStyle(ChatFormatting.GRAY).append(": ").append(Component.translatable(isSmartFill ? "gui.signbuilder.on" : "gui.signbuilder.off").withStyle(isSmartFill ? ChatFormatting.GREEN : ChatFormatting.RED)));
        super.appendHoverText(stack, context, tooltipComponents, isAdvanced);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                CompoundTag tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                boolean isSmartFill = tag.getBoolean("IsSmartFill");
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean("IsSmartFill", !isSmartFill));
                player.displayClientMessage(Component.translatable("message.signbuilder.brush.smart_fill_toggle").withStyle(ChatFormatting.YELLOW).append(Component.translatable(!isSmartFill ? "gui.signbuilder.on" : "gui.signbuilder.off").withStyle(!isSmartFill ? ChatFormatting.GREEN : ChatFormatting.RED)), true);
                level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, !isSmartFill ? 1.5F : 0.8F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        if (level.isClientSide()) EnvExecutor.runInEnv(Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.openPaintBrushScreen());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockState state = level.getBlockState(pos);
        BlockEntity blockEntity = level.getBlockEntity(pos);

        if (blockEntity instanceof com.boran.signbuilder.block.entity.ArchPanelEntity panel && player != null) {
            boolean rear = com.boran.signbuilder.block.ArchPanelBlock.rearSide(state, pos, context.getClickedFace(), player.getEyePosition());
            ItemStack glyph = panel.glyph(rear);
            return glyph.isEmpty() ? InteractionResult.PASS : paintArchGlyph(panel, glyph, player, stack, context);
        }

        if (state.getBlock() instanceof com.boran.signbuilder.block.GridSignBlock && blockEntity instanceof com.boran.signbuilder.block.entity.GridSignBlockEntity gridBe) {
            return handleGridSignInteraction(level, pos, state, gridBe, player, stack, context);
        }

        boolean isBackplateBlock = state.getBlock() instanceof BackplateBlock;
        boolean isLetterBlock = state.getBlock() instanceof LetterBlock;

        if (!isBackplateBlock && !isLetterBlock) {
            BlockPos abovePos = pos.above();
            if (level.getBlockState(abovePos).getBlock() instanceof com.boran.signbuilder.block.GridSignBlock && level.getBlockEntity(abovePos) instanceof com.boran.signbuilder.block.entity.GridSignBlockEntity aboveGridBe) {
                BlockState aboveState = level.getBlockState(abovePos);
                return handleGridSignInteraction(level, abovePos, aboveState, aboveGridBe, player, stack, context);
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos neighborPos = abovePos.relative(dir);
                if (level.getBlockState(neighborPos).getBlock() instanceof com.boran.signbuilder.block.GridSignBlock && level.getBlockEntity(neighborPos) instanceof com.boran.signbuilder.block.entity.GridSignBlockEntity neighborGridBe) {
                    BlockState neighborState = level.getBlockState(neighborPos);
                    return handleGridSignInteraction(level, neighborPos, neighborState, neighborGridBe, player, stack, context);
                }
            }
            return InteractionResult.PASS;
        }

        LetterBlockEntity rawEntity = (blockEntity instanceof LetterBlockEntity lbe) ? lbe : null;
        if (rawEntity == null) {
            return InteractionResult.PASS;
        }

        LetterBlockEntity letterEntity = rawEntity.getEffectiveMaster();
        BlockPos targetPos = letterEntity.getBlockPos();
        BlockState targetState = level.getBlockState(targetPos);

        Direction clickedFace = context.getClickedFace();
        boolean isBackFace = determineIfBackFace(targetState, clickedFace, player, letterEntity.getFacingRotation());
        boolean targetBackGlyph = isLetterBlock
                && letterEntity.hasBackplate()
                && isBackFace
                && (player == null || !player.isShiftKeyDown())
                && !letterEntity.getBackGlyph().isEmpty();

        boolean targetBackplate = isBackplateBlock;
        if (isLetterBlock && letterEntity.hasBackplate() && !targetBackGlyph) {
            if (player != null && player.isShiftKeyDown()) {
                targetBackplate = true;
            } else if (isBackFace) {
                targetBackplate = true;
            }
        }

        if (player != null && player.isShiftKeyDown() && !targetBackplate && isLetterBlock) {
            if (!level.isClientSide()) {
                int copiedColor = letterEntity.isRainbow() ? -1 : letterEntity.getRgbColor();
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, t -> t.putInt("SelectedColor", copiedColor));
                if (copiedColor == -1) player.displayClientMessage(Component.translatable("message.signbuilder.color_copied").append(" [").append(Component.translatable("color.signbuilder.rainbow")).append("]").withStyle(Style.EMPTY.withColor(0xFF55FF)), true);
                else player.displayClientMessage(Component.translatable("message.signbuilder.color_copied").append(" [#" + String.format("%06X", copiedColor).toUpperCase() + "]").withStyle(Style.EMPTY.withColor(copiedColor)), true);
            }
            level.playSound(null, targetPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.2F);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        CompoundTag tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        int selectedColor = tag.contains("SelectedColor") ? tag.getInt("SelectedColor") : 0;
        boolean isSmartFill = tag.getBoolean("IsSmartFill");
        boolean hasMaterial = tag.contains("SelectedMaterial");
        SignMaterial newMaterial = hasMaterial ? parseMaterial(tag.getString("SelectedMaterial")) : null;

        SignMaterial currentMat;
        if (targetBackGlyph) {
            currentMat = getBackGlyphMaterial(letterEntity.getBackGlyph());
        } else if (targetBackplate) {
            currentMat = isBackFace ? letterEntity.getBackplateBackMaterial() : letterEntity.getBackplateFrontMaterial();
        } else {
            currentMat = letterEntity.getSavedMaterial();
        }

        if (!hasMaterial && currentMat != SignMaterial.DEFAULT) {
            return InteractionResult.PASS;
        }

        if (isSmartFill) {
            applyColorToConnected(level, targetPos, player, stack, context.getHand(), selectedColor, newMaterial, hasMaterial, targetBackplate, targetBackGlyph, isBackFace);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        int size = letterEntity.getSize();
        int materialCost = (size == 3) ? 9 : (size == 2 ? 4 : 1);

        if (hasMaterial) {
            if (!level.isClientSide() && player != null && !tryConsumeMaterial(player, currentMat, newMaterial, materialCost)) {
                player.displayClientMessage(Component.translatable("message.signbuilder.missing_material").withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
        }

        BlockState newState = targetState;
        if (!targetBackplate && !targetBackGlyph && hasMaterial && targetState.hasProperty(LetterBlock.MATERIAL)) {
            newState = targetState.setValue(LetterBlock.MATERIAL, newMaterial);
        }

        BlockPos[] affectedPositions = (size == 3)
                ? LetterBlock.get3x3BlockPositions(targetPos, targetState, letterEntity.getFacingRotation())
                : (size == 2 ? LetterBlock.getBigBlockPositions(targetPos, targetState, letterEntity.getFacingRotation()) : new BlockPos[] { targetPos });

        if (!level.isClientSide()) {
            if (targetBackGlyph) {
                applyToBackGlyph(letterEntity, newMaterial, selectedColor);
                level.sendBlockUpdated(targetPos, targetState, targetState, 3);
            } else {
                for (BlockPos p : affectedPositions) {
                    if (newState != targetState) level.setBlock(p, newState, 3);
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof LetterBlockEntity lbe) {
                        applyToEntity(lbe, targetBackplate, isBackFace, newMaterial, selectedColor);
                    }
                    level.sendBlockUpdated(p, targetState, newState, 3);
                }
            }

            if (player != null) {
                level.playSound(null, targetPos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (!player.isCreative()) stack.hurtAndBreak(1, player, context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            }
        } else {
            for (BlockPos p : affectedPositions) {
                if (newState != targetState) level.setBlock(p, newState, 11);
                dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.setBlocksDirty(p));
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private InteractionResult paintArchGlyph(com.boran.signbuilder.block.entity.ArchPanelEntity panel,
                                            ItemStack glyph, Player player, ItemStack brush, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var paint = brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        var style = glyph.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        if (player != null && player.isShiftKeyDown()) {
            int sampled = style.getBoolean("IsRainbow") ? -1 : style.contains("RGBColor") ? style.getInt("RGBColor") : 0xFFFFFF;
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    brush, data -> data.putInt("SelectedColor", sampled));
            player.displayClientMessage(Component.translatable("message.signbuilder.color_copied"), true);
            return InteractionResult.SUCCESS;
        }
        int color = paint.getInt("SelectedColor");
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA,
                glyph, data -> {
                    data.putString("id", "signbuilder:letter_block_entity");
                    data.putBoolean("IsRainbow", color == -1);
                    if (color != -1) data.putInt("RGBColor", getActualHexColor(color));
                });
        panel.refresh();
        level.playSound(null, panel.getBlockPos(), SoundEvents.DYE_USE, SoundSource.BLOCKS, 1F, 1F);
        if (player != null && !player.isCreative()) {
            brush.hurtAndBreak(1, player, context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                    ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
        }
        return InteractionResult.SUCCESS;
    }

    private boolean determineIfBackFace(BlockState state, Direction clickedFace, @Nullable Player player, int rotation) {
        int frontRotation = rotation;
        if (!(state.getBlock() instanceof BackplateBlock)) {
            AttachFace face = state.hasProperty(LetterBlock.FACE) ? state.getValue(LetterBlock.FACE) : AttachFace.WALL;
            if (face != AttachFace.WALL) {
                frontRotation = Math.floorMod(rotation - 2, 8);
            }
        }
        Direction frontDirection = SignRotation.cardinalDirection(frontRotation);
        if (frontDirection != null && clickedFace == frontDirection) return false;
        if (frontDirection != null && clickedFace == frontDirection.getOpposite()) return true;
        if (player != null) {
            Vec3 look = player.getLookAngle();
            double dot = look.x * SignRotation.facingX(frontRotation) + look.z * SignRotation.facingZ(frontRotation);
            return dot >= 0;
        }
        return false;
    }

    private void applyToEntity(LetterBlockEntity entity, boolean targetBackplate, boolean isBackFace, @Nullable SignMaterial newMaterial, int selectedColor) {
        if (targetBackplate) {
            if (isBackFace) {
                if (newMaterial != null) {
                    entity.setBackplateBackMaterial(newMaterial);
                }
                if (newMaterial == null || newMaterial == SignMaterial.DEFAULT) {
                    if (selectedColor == -1) {
                        entity.setBackplateBackRainbow(true);
                    } else {
                        entity.setBackplateBackRainbow(false);
                        entity.setBackplateBackColor(getActualHexColor(selectedColor));
                    }
                }
            } else {
                if (newMaterial != null) {
                    entity.setBackplateFrontMaterial(newMaterial);
                }
                if (newMaterial == null || newMaterial == SignMaterial.DEFAULT) {
                    if (selectedColor == -1) {
                        entity.setBackplateFrontRainbow(true);
                    } else {
                        entity.setBackplateFrontRainbow(false);
                        entity.setBackplateFrontColor(getActualHexColor(selectedColor));
                    }
                }
            }
        } else {
            if (newMaterial != null) {
                entity.setSavedMaterial(newMaterial);
            }
            if (newMaterial == null || newMaterial == SignMaterial.DEFAULT) {
                if (selectedColor == -1) {
                    entity.setRainbow(true);
                } else {
                    entity.setRainbow(false);
                    entity.setRgbColor(getActualHexColor(selectedColor));
                }
            }
        }
        entity.setChanged();
        entity.sync();
    }

    private SignMaterial getBackGlyphMaterial(ItemStack glyph) {
        CompoundTag blockEntityTag = glyph.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        if (blockEntityTag.contains("SavedMaterial")) {
            return parseMaterial(blockEntityTag.getString("SavedMaterial"));
        }
        net.minecraft.world.item.component.BlockItemStateProperties stateProps = glyph.get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
        if (stateProps != null) {
            return SignMaterial.DEFAULT;
        }
        return SignMaterial.DEFAULT;
    }

    private ItemStack applyToGlyph(ItemStack glyph, @Nullable SignMaterial newMaterial, int selectedColor, boolean hasMaterial) {
        ItemStack copy = glyph.copy();
        if (copy.isEmpty()) return copy;

        if (hasMaterial && newMaterial != null) {
            CustomData.update(DataComponents.BLOCK_ENTITY_DATA, copy, t -> {
                t.putString("SavedMaterial", newMaterial.name());
                t.putString("id", "signbuilder:letter_block_entity");
            });
            if (newMaterial != SignMaterial.DEFAULT) {
                copy.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(LetterBlock.MATERIAL, newMaterial));
            } else {
                copy.remove(DataComponents.BLOCK_STATE);
            }
        }
        if (!hasMaterial || newMaterial == SignMaterial.DEFAULT) {
            if (selectedColor == -1) {
                CustomData.update(DataComponents.BLOCK_ENTITY_DATA, copy, t -> {
                    t.putBoolean("IsRainbow", true);
                    t.putString("id", "signbuilder:letter_block_entity");
                });
            } else {
                CustomData.update(DataComponents.BLOCK_ENTITY_DATA, copy, t -> {
                    t.putBoolean("IsRainbow", false);
                    t.putInt("RGBColor", getActualHexColor(selectedColor));
                    t.putString("id", "signbuilder:letter_block_entity");
                });
            }
        }
        return copy;
    }

    private void applyToBackGlyph(LetterBlockEntity entity, @Nullable SignMaterial newMaterial, int selectedColor) {
        ItemStack updated = applyToGlyph(entity.getBackGlyph(), newMaterial, selectedColor, newMaterial != null);
        entity.setBackGlyph(updated);
    }

    private void applyColorToConnected(Level level, BlockPos startPos, Player player, ItemStack stack, InteractionHand hand, int selectedColor, @Nullable SignMaterial newMaterial, boolean hasMaterial, boolean targetBackplate, boolean targetBackGlyph, boolean isBackFace) {
        List<BlockPos> targets = new ArrayList<>();
        Queue<BlockPos> queue = new LinkedList<>();
        Set<BlockPos> visited = new HashSet<>();

        queue.add(startPos);
        visited.add(startPos);

        while (!queue.isEmpty() && visited.size() <= 256) {
            BlockPos current = queue.poll();
            BlockState cs = level.getBlockState(current);
            if (cs.getBlock() instanceof LetterBlock || cs.getBlock() instanceof BackplateBlock) {
                BlockEntity be = level.getBlockEntity(current);
                if (be instanceof LetterBlockEntity lbe) {
                    BlockPos effectivePos = lbe.getEffectiveMaster().getBlockPos();
                    if (!targets.contains(effectivePos)) {
                        targets.add(effectivePos);
                    }
                }
                for (Direction dir : Direction.values()) {
                    BlockPos neighbor = current.relative(dir);
                    if (!visited.contains(neighbor)) {
                        BlockState ns = level.getBlockState(neighbor);
                        if (ns.getBlock() instanceof LetterBlock || ns.getBlock() instanceof BackplateBlock) {
                            visited.add(neighbor);
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }

        int blocksPainted = 0;
        int failedMaterial = 0;
        int failedDurability = 0;
        int currentDamage = stack.getDamageValue();
        int maxDamage = stack.getMaxDamage();

        for (BlockPos current : targets) {
            if (player != null && !player.isCreative() && (currentDamage + blocksPainted) >= maxDamage) {
                failedDurability++;
                continue;
            }

            BlockEntity cbe = level.getBlockEntity(current);
            if (!(cbe instanceof LetterBlockEntity rawLbe)) continue;
            LetterBlockEntity letterEntity = rawLbe.getEffectiveMaster();
            BlockPos effectivePos = letterEntity.getBlockPos();
            BlockState currentState = level.getBlockState(effectivePos);

            SignMaterial currentMat;
            if (targetBackGlyph) {
                if (letterEntity.getBackGlyph().isEmpty()) continue;
                currentMat = getBackGlyphMaterial(letterEntity.getBackGlyph());
            } else if (targetBackplate) {
                currentMat = isBackFace ? letterEntity.getBackplateBackMaterial() : letterEntity.getBackplateFrontMaterial();
            } else {
                currentMat = letterEntity.getSavedMaterial();
            }

            if (!hasMaterial && currentMat != SignMaterial.DEFAULT) {
                continue;
            }

            int size = letterEntity.getSize();
            int materialCost = (size == 3) ? 9 : (size == 2 ? 4 : 1);

            if (hasMaterial) {
                if (!level.isClientSide() && player != null && !tryConsumeMaterial(player, currentMat, newMaterial, materialCost)) {
                    failedMaterial++;
                    continue;
                }
            }

            BlockState newState = currentState;
            if (!targetBackplate && !targetBackGlyph && hasMaterial && currentState.hasProperty(LetterBlock.MATERIAL)) {
                newState = currentState.setValue(LetterBlock.MATERIAL, newMaterial);
            }

            BlockPos[] multiPositions = (size == 3)
                    ? LetterBlock.get3x3BlockPositions(effectivePos, currentState, letterEntity.getFacingRotation())
                    : (size == 2 ? LetterBlock.getBigBlockPositions(effectivePos, currentState, letterEntity.getFacingRotation()) : new BlockPos[] { effectivePos });

            if (!level.isClientSide()) {
                if (targetBackGlyph) {
                    applyToBackGlyph(letterEntity, newMaterial, selectedColor);
                    level.sendBlockUpdated(effectivePos, currentState, currentState, 3);
                } else {
                    for (BlockPos p : multiPositions) {
                        if (newState != currentState) level.setBlock(p, newState, 3);
                        BlockEntity be = level.getBlockEntity(p);
                        if (be instanceof LetterBlockEntity lbe) {
                            applyToEntity(lbe, targetBackplate, isBackFace, newMaterial, selectedColor);
                        }
                        level.sendBlockUpdated(p, currentState, newState, 3);
                    }
                }
                blocksPainted++;
            } else {
                for (BlockPos p : multiPositions) {
                    if (newState != currentState) level.setBlock(p, newState, 11);
                    dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.setBlocksDirty(p));
                }
            }
        }

        if (player != null && !level.isClientSide()) {
            if (blocksPainted > 0) {
                level.playSound(null, startPos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (!player.isCreative()) stack.hurtAndBreak(blocksPainted, player, hand == net.minecraft.world.InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            }
            if (failedMaterial > 0) player.displayClientMessage(Component.translatable("message.signbuilder.smart_fill.partial_material", blocksPainted, failedMaterial).withStyle(ChatFormatting.YELLOW), true);
            else if (failedDurability > 0) player.displayClientMessage(Component.translatable("message.signbuilder.smart_fill.partial_durability", blocksPainted, failedDurability).withStyle(ChatFormatting.YELLOW), true);
            else if (blocksPainted > 0) player.displayClientMessage(Component.translatable("message.signbuilder.smart_fill.success", blocksPainted).withStyle(ChatFormatting.GREEN), true);
        }
    }

    private boolean tryConsumeMaterial(Player player, SignMaterial oldMat, SignMaterial newMat, int amount) {
        if (player.isCreative() || oldMat == newMat) return true;
        if (newMat != SignMaterial.DEFAULT) {
            Item requiredItem = getItemForMaterial(newMat);
            if (countItemInInventory(player, requiredItem) < amount) return false;
            consumeItemFromInventory(player, requiredItem, amount);
        }
        if (oldMat != SignMaterial.DEFAULT) {
            ItemStack refundStack = new ItemStack(getItemForMaterial(oldMat), amount);
            if (!player.getInventory().add(refundStack)) player.drop(refundStack, false);
        }
        return true;
    }

    private Item getItemForMaterial(SignMaterial material) {
        String regName = switch (material) {
            case OAK -> "minecraft:oak_planks"; case SPRUCE -> "minecraft:spruce_planks"; case BIRCH -> "minecraft:birch_planks";
            case JUNGLE -> "minecraft:jungle_planks"; case ACACIA -> "minecraft:acacia_planks"; case DARK_OAK -> "minecraft:dark_oak_planks";
            case MANGROVE -> "minecraft:mangrove_planks"; case CHERRY -> "minecraft:cherry_planks"; case BAMBOO -> "minecraft:bamboo_planks";
            case IRON -> "minecraft:iron_ingot"; case ANDESITE -> "minecraft:polished_andesite";
            case GOLD -> "minecraft:gold_ingot"; case DIAMOND -> "minecraft:diamond"; case LAPIS -> "minecraft:lapis_lazuli";
            case SMOOTH_STONE -> "minecraft:smooth_stone"; case POLISHED_DIORITE -> "minecraft:polished_diorite";
            case BRICKS -> "minecraft:bricks"; case STONE_BRICKS -> "minecraft:stone_bricks";
            case REDSTONE_BLOCK -> "minecraft:redstone";
            case NETHERITE_BLOCK -> "minecraft:netherite_ingot";
            case QUARTZ_BLOCK -> "minecraft:quartz_block";
            case POLISHED_GRANITE -> "minecraft:polished_granite";
            case PURPUR_BLOCK -> "minecraft:purpur_block";
            case STONE -> "minecraft:stone";
            case EMERALD_BLOCK -> "minecraft:emerald";
            case SMOOTH_SANDSTONE -> "minecraft:smooth_sandstone";
            case SMOOTH_RED_SANDSTONE -> "minecraft:smooth_red_sandstone";
            case COPPER_BLOCK -> "minecraft:copper_ingot";
            case AMETHYST_BLOCK -> "minecraft:amethyst_shard";
            case COAL_BLOCK -> "minecraft:coal";
            case END_STONE_BRICKS -> "minecraft:end_stone_bricks";
            case NETHER_BRICKS -> "minecraft:nether_bricks";
            case RED_NETHER_BRICKS -> "minecraft:red_nether_bricks";
            case PRISMARINE_BRICKS -> "minecraft:prismarine_bricks";
            case MUD_BRICKS -> "minecraft:mud_bricks";
            case DEEPSLATE_BRICKS -> "minecraft:deepslate_bricks";
            case CRIMSON_PLANKS -> "minecraft:crimson_planks";
            case WARPED_PLANKS -> "minecraft:warped_planks";
            case MOSSY_STONE_BRICKS -> "minecraft:mossy_stone_bricks";
            default -> "minecraft:white_concrete";
        };
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(regName));
    }

    private int countItemInInventory(Player player, Item item) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() == item) count += s.getCount();
        }
        return count;
    }

    private void consumeItemFromInventory(Player player, Item item, int amount) {
        int amountLeft = amount;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() == item) {
                if (s.getCount() >= amountLeft) {
                    s.shrink(amountLeft);
                    break;
                } else {
                    amountLeft -= s.getCount();
                    s.setCount(0);
                }
            }
        }
    }

    private SignMaterial parseMaterial(String matString) {
        return switch (matString) {
            case "minecraft:oak_planks" -> SignMaterial.OAK; case "minecraft:spruce_planks" -> SignMaterial.SPRUCE; case "minecraft:birch_planks" -> SignMaterial.BIRCH;
            case "minecraft:jungle_planks" -> SignMaterial.JUNGLE; case "minecraft:acacia_planks" -> SignMaterial.ACACIA; case "minecraft:dark_oak_planks" -> SignMaterial.DARK_OAK;
            case "minecraft:mangrove_planks" -> SignMaterial.MANGROVE; case "minecraft:cherry_planks" -> SignMaterial.CHERRY; case "minecraft:bamboo_planks" -> SignMaterial.BAMBOO;
            case "minecraft:iron_block" -> SignMaterial.IRON; case "minecraft:polished_andesite" -> SignMaterial.ANDESITE;
            case "minecraft:gold_block" -> SignMaterial.GOLD; case "minecraft:diamond_block" -> SignMaterial.DIAMOND; case "minecraft:lapis_block" -> SignMaterial.LAPIS;
            case "minecraft:smooth_stone" -> SignMaterial.SMOOTH_STONE; case "minecraft:polished_diorite" -> SignMaterial.POLISHED_DIORITE;
            case "minecraft:bricks" -> SignMaterial.BRICKS; case "minecraft:stone_bricks" -> SignMaterial.STONE_BRICKS;
            case "minecraft:redstone_block" -> SignMaterial.REDSTONE_BLOCK;
            case "minecraft:netherite_block" -> SignMaterial.NETHERITE_BLOCK;
            case "minecraft:quartz_block" -> SignMaterial.QUARTZ_BLOCK;
            case "minecraft:polished_granite" -> SignMaterial.POLISHED_GRANITE;
            case "minecraft:purpur_block" -> SignMaterial.PURPUR_BLOCK;
            case "minecraft:stone" -> SignMaterial.STONE;
            case "minecraft:emerald_block" -> SignMaterial.EMERALD_BLOCK;
            case "minecraft:smooth_sandstone" -> SignMaterial.SMOOTH_SANDSTONE;
            case "minecraft:smooth_red_sandstone" -> SignMaterial.SMOOTH_RED_SANDSTONE;
            case "minecraft:copper_block" -> SignMaterial.COPPER_BLOCK;
            case "minecraft:amethyst_block" -> SignMaterial.AMETHYST_BLOCK;
            case "minecraft:coal_block" -> SignMaterial.COAL_BLOCK;
            case "minecraft:end_stone_bricks" -> SignMaterial.END_STONE_BRICKS;
            case "minecraft:nether_bricks" -> SignMaterial.NETHER_BRICKS;
            case "minecraft:red_nether_bricks" -> SignMaterial.RED_NETHER_BRICKS;
            case "minecraft:prismarine_bricks" -> SignMaterial.PRISMARINE_BRICKS;
            case "minecraft:mud_bricks" -> SignMaterial.MUD_BRICKS;
            case "minecraft:deepslate_bricks" -> SignMaterial.DEEPSLATE_BRICKS;
            case "minecraft:crimson_planks" -> SignMaterial.CRIMSON_PLANKS;
            case "minecraft:warped_planks" -> SignMaterial.WARPED_PLANKS;
            case "minecraft:mossy_stone_bricks" -> SignMaterial.MOSSY_STONE_BRICKS;
            default -> SignMaterial.DEFAULT;
        };
    }

    private static String getColorNameKey(int index) {
        return switch (index) {
            case 0 -> "color.signbuilder.white"; case 1 -> "color.signbuilder.orange"; case 2 -> "color.signbuilder.magenta"; case 3 -> "color.signbuilder.light_blue";
            case 4 -> "color.signbuilder.yellow"; case 5 -> "color.signbuilder.lime"; case 6 -> "color.signbuilder.pink"; case 7 -> "color.signbuilder.gray";
            case 8 -> "color.signbuilder.light_gray"; case 9 -> "color.signbuilder.cyan"; case 10 -> "color.signbuilder.purple"; case 11 -> "color.signbuilder.blue";
            case 12 -> "color.signbuilder.brown"; case 13 -> "color.signbuilder.green"; case 14 -> "color.signbuilder.red"; case 15 -> "color.signbuilder.black"; default -> "color.signbuilder.white";
        };
    }

    public static int getActualHexColor(int colorValue) {
        if (colorValue > 15 || colorValue < -1) {
            return colorValue;
        }

        return switch (colorValue) {
            case 0 -> 0xFFFFFF; case 1 -> 0xD87F33; case 2 -> 0xB24CD8; case 3 -> 0x6699D8; case 4 -> 0xE5E533; case 5 -> 0x7FCC19;
            case 6 -> 0xF27FA5; case 7 -> 0x4C4C4C; case 8 -> 0x999999; case 9 -> 0x4C7F99; case 10 -> 0x7F3FB2; case 11 -> 0x334CB2;
            case 12 -> 0x664C33; case 13 -> 0x667F33; case 14 -> 0xCF2323; case 15 -> 0x191919; default -> 0xFFFFFF;
        };
    }

    private InteractionResult handleGridSignInteraction(Level level, BlockPos pos, BlockState state, com.boran.signbuilder.block.entity.GridSignBlockEntity gridBe, Player player, ItemStack stack, UseOnContext context) {
        Direction face = context.getClickedFace();
        Vec3 loc = context.getClickLocation();
        double rx = loc.x - pos.getX();
        double ry = loc.y - pos.getY();
        double rz = loc.z - pos.getZ();

        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : face;
        int rotation = gridBe.getFacingRotation();
        AttachFace aFace = state.hasProperty(BlockStateProperties.ATTACH_FACE) ? state.getValue(BlockStateProperties.ATTACH_FACE) : AttachFace.WALL;

        boolean isBack = false;
        if (aFace == AttachFace.WALL) {
            isBack = false;
        } else {
            Direction frontDirection = SignRotation.cardinalDirection(rotation);
            if (frontDirection != null && face == frontDirection.getOpposite()) {
                isBack = true;
            } else if (frontDirection != null && face == frontDirection) {
                isBack = false;
            } else if (player != null) {
                Vec3 look = player.getLookAngle();
                double dot = look.x * SignRotation.facingX(rotation) + look.z * SignRotation.facingZ(rotation);
                if (dot > 0.05) {
                    isBack = true;
                } else if (dot < -0.05) {
                    isBack = false;
                } else {
                    double side = (player.getX() - (pos.getX() + 0.5)) * SignRotation.facingX(rotation)
                            + (player.getZ() - (pos.getZ() + 0.5)) * SignRotation.facingZ(rotation);
                    isBack = side < 0.0;
                }
            }
        }

        int rotationDegrees = SignRotation.deltaDegrees(rotation, facing);
        double radians = Math.toRadians(rotationDegrees);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double dx = rx - 0.5;
        double dz = rz - 0.5;
        double localX = dx * cos - dz * sin;
        double localZ = dx * sin + dz * cos;

        double widthFactor = (rotationDegrees != 0 && aFace != AttachFace.WALL) ? Math.sqrt(2.0) : 1.0;

        Direction effectiveFacing = isBack ? facing.getOpposite() : facing;
        double u;
        switch (effectiveFacing) {
            case NORTH -> u = 0.5 - (localX / widthFactor);
            case SOUTH -> u = 0.5 + (localX / widthFactor);
            case EAST  -> u = 0.5 - (localZ / widthFactor);
            case WEST  -> u = 0.5 + (localZ / widthFactor);
            default    -> u = 0.5;
        }
        if (ry < 0.0) ry = 0.0;
        if (ry > 1.0) ry = 1.0;
        double v = 1.0 - ry;

        if (u < 0.0) u = 0.0;
        if (u > 1.0) u = 1.0;
        if (v < 0.0) v = 0.0;
        if (v > 1.0) v = 1.0;

        com.boran.signbuilder.block.entity.GridSignBlockEntity.CellData cell = gridBe.getCellAt((float) u, (float) v, isBack);

        boolean shiftDown = player != null && player.isShiftKeyDown();

        boolean targetBackGlyph = isBack && !gridBe.getBackGlyph().isEmpty() && !shiftDown;
        boolean targetFrontGlyph = !isBack && !gridBe.getFrontGlyph().isEmpty() && !shiftDown;

        boolean targetBackplate = false;
        if (gridBe.hasBackplate()) {
            if (shiftDown) {
                targetBackplate = true;
            } else if (cell == null && !targetBackGlyph && !targetFrontGlyph) {
                targetBackplate = true;
            }
        }

        if (shiftDown && !targetBackplate) {
            if (!level.isClientSide()) {
                if (cell != null) {
                    int copiedColor = cell.rainbow ? -1 : cell.color;
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> {
                        t.putInt("SelectedColor", copiedColor);
                        if (cell.material != SignMaterial.DEFAULT) {
                            t.putString("SelectedMaterial", cell.material.name());
                        } else {
                            t.remove("SelectedMaterial");
                        }
                    });
                    if (copiedColor == -1) player.displayClientMessage(Component.translatable("message.signbuilder.color_copied").append(" [").append(Component.translatable("color.signbuilder.rainbow")).append("]").withStyle(Style.EMPTY.withColor(0xFF55FF)), true);
                    else player.displayClientMessage(Component.translatable("message.signbuilder.color_copied").append(" [#" + String.format("%06X", copiedColor).toUpperCase() + "]").withStyle(Style.EMPTY.withColor(copiedColor)), true);
                }
            }
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.2F);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        int selectedColor = tag != null && tag.contains("SelectedColor") ? tag.getInt("SelectedColor") : 0;
        boolean hasMaterial = tag != null && tag.contains("SelectedMaterial");
        SignMaterial newMaterial = hasMaterial ? parseMaterial(tag.getString("SelectedMaterial")) : null;
        boolean isSmartFill = tag != null && tag.getBoolean("IsSmartFill");

        if (targetBackGlyph || targetFrontGlyph) {
            ItemStack glyph = targetBackGlyph ? gridBe.getBackGlyph() : gridBe.getFrontGlyph();
            SignMaterial currentMat = getBackGlyphMaterial(glyph);
            if (!hasMaterial && currentMat != SignMaterial.DEFAULT) {
                return InteractionResult.PASS;
            }

            if (hasMaterial && newMaterial != currentMat) {
                if (player != null && !player.isCreative()) {
                    ItemStack costItem = BackplateBlock.getItemForMaterial(newMaterial);
                    if (!costItem.isEmpty()) {
                        if (countItemInInventory(player, costItem.getItem()) < 1) {
                            player.displayClientMessage(Component.translatable("message.signbuilder.need_material", costItem.getHoverName()).withStyle(ChatFormatting.RED), true);
                            return InteractionResult.FAIL;
                        }
                        consumeItemFromInventory(player, costItem.getItem(), 1);
                    }
                }
            }

            if (!level.isClientSide()) {
                ItemStack updatedGlyph = applyToGlyph(glyph, newMaterial, selectedColor, hasMaterial);
                if (targetBackGlyph) {
                    gridBe.setBackGlyph(updatedGlyph);
                } else {
                    gridBe.setFrontGlyph(updatedGlyph);
                }
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (player != null && !player.isCreative()) {
                    stack.hurtAndBreak(1, player, context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
                level.sendBlockUpdated(pos, state, state, 3);
            } else {
                gridBe.markRenderDirty();
                dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.setBlocksDirty(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        List<com.boran.signbuilder.block.entity.GridSignBlockEntity.CellData> faceCells = new ArrayList<>();
        for (com.boran.signbuilder.block.entity.GridSignBlockEntity.CellData c : gridBe.getCells().values()) {
            if (c.isBack == isBack) {
                faceCells.add(c);
            }
        }

        if (isSmartFill && !shiftDown && !faceCells.isEmpty()) {
            int currentDamage = stack.getDamageValue();
            int maxDamage = stack.getMaxDamage();
            int cellsPainted = 0;
            int failedMaterial = 0;
            int failedDurability = 0;

            ItemStack costItem = (hasMaterial && newMaterial != SignMaterial.DEFAULT) ? BackplateBlock.getItemForMaterial(newMaterial) : ItemStack.EMPTY;

            for (com.boran.signbuilder.block.entity.GridSignBlockEntity.CellData c : faceCells) {
                if (player != null && !player.isCreative() && (currentDamage + cellsPainted) >= maxDamage) {
                    failedDurability++;
                    continue;
                }

                if (hasMaterial && newMaterial != c.material) {
                    if (player != null && !player.isCreative() && !costItem.isEmpty()) {
                        if (countItemInInventory(player, costItem.getItem()) < 1) {
                            failedMaterial++;
                            continue;
                        }
                        consumeItemFromInventory(player, costItem.getItem(), 1);
                    }
                }

                if (!level.isClientSide()) {
                    SignMaterial mat = hasMaterial ? newMaterial : c.material;
                    boolean rainbow = (selectedColor == -1);
                    int color = rainbow ? 0xFFFFFF : getActualHexColor(selectedColor);
                    gridBe.setCell(c.col, c.row, c.gridSize, c.isBack, c.character, mat, color, rainbow, c.lightMode, c.glowInked);
                }
                cellsPainted++;
            }

            if (!level.isClientSide()) {
                if (cellsPainted > 0) {
                    gridBe.markRenderDirty();
                    gridBe.setChanged();
                    gridBe.sync();
                    level.sendBlockUpdated(pos, state, state, 3);
                    level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    if (player != null && !player.isCreative()) {
                        stack.hurtAndBreak(cellsPainted, player, context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                    }
                }
                if (player != null) {
                    if (failedMaterial > 0) {
                        player.displayClientMessage(Component.translatable("message.signbuilder.smart_fill.partial_material", cellsPainted, failedMaterial).withStyle(ChatFormatting.YELLOW), true);
                    } else if (failedDurability > 0) {
                        player.displayClientMessage(Component.translatable("message.signbuilder.smart_fill.partial_durability", cellsPainted, failedDurability).withStyle(ChatFormatting.YELLOW), true);
                    } else if (cellsPainted > 0) {
                        player.displayClientMessage(Component.translatable("message.signbuilder.smart_fill.success", cellsPainted).withStyle(ChatFormatting.GREEN), true);
                    }
                }
            } else {
                gridBe.markRenderDirty();
                dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.setBlocksDirty(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        if (targetBackplate) {
            SignMaterial currentMat = isBack ? gridBe.getBackplateBackMaterial() : gridBe.getBackplateFrontMaterial();
            if (!hasMaterial && currentMat != SignMaterial.DEFAULT) {
                return InteractionResult.PASS;
            }

            if (hasMaterial && newMaterial != currentMat) {
                if (player != null && !player.isCreative()) {
                    ItemStack costItem = BackplateBlock.getItemForMaterial(newMaterial);
                    if (!costItem.isEmpty()) {
                        if (countItemInInventory(player, costItem.getItem()) < 1) {
                            player.displayClientMessage(Component.translatable("message.signbuilder.need_material", costItem.getHoverName()).withStyle(ChatFormatting.RED), true);
                            return InteractionResult.FAIL;
                        }
                        consumeItemFromInventory(player, costItem.getItem(), 1);
                    }
                }
            }

            if (!level.isClientSide()) {
                boolean rainbow = (selectedColor == -1);
                int color = rainbow ? 0xFFFFFF : getActualHexColor(selectedColor);
                if (isBack) {
                    if (hasMaterial) gridBe.setBackplateBackMaterial(newMaterial);
                    gridBe.setBackplateBackRainbow(rainbow);
                    gridBe.setBackplateBackColor(color);
                } else {
                    if (hasMaterial) gridBe.setBackplateFrontMaterial(newMaterial);
                    gridBe.setBackplateFrontRainbow(rainbow);
                    gridBe.setBackplateFrontColor(color);
                }
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (player != null && !player.isCreative()) {
                    stack.hurtAndBreak(1, player, context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
                level.sendBlockUpdated(pos, state, state, 3);
            } else {
                gridBe.markRenderDirty();
                dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.setBlocksDirty(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        } else if (cell != null) {
            if (hasMaterial && newMaterial != cell.material) {
                if (player != null && !player.isCreative()) {
                    ItemStack costItem = BackplateBlock.getItemForMaterial(newMaterial);
                    if (!costItem.isEmpty()) {
                        if (countItemInInventory(player, costItem.getItem()) < 1) {
                            player.displayClientMessage(Component.translatable("message.signbuilder.need_material", costItem.getHoverName()).withStyle(ChatFormatting.RED), true);
                            return InteractionResult.FAIL;
                        }
                        consumeItemFromInventory(player, costItem.getItem(), 1);
                    }
                }
            }

            if (!level.isClientSide()) {
                SignMaterial mat = hasMaterial ? newMaterial : cell.material;
                boolean rainbow = (selectedColor == -1);
                int color = rainbow ? 0xFFFFFF : getActualHexColor(selectedColor);
                gridBe.setCell(cell.col, cell.row, cell.gridSize, cell.isBack, cell.character, mat, color, rainbow, cell.lightMode, cell.glowInked);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (player != null && !player.isCreative()) {
                    stack.hurtAndBreak(1, player, context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
                level.sendBlockUpdated(pos, state, state, 3);
            } else {
                gridBe.markRenderDirty();
                dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> com.boran.signbuilder.client.ClientHooks.setBlocksDirty(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        return InteractionResult.PASS;
    }
}
