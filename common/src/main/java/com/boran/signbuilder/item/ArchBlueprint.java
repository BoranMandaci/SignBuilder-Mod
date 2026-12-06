package com.boran.signbuilder.item;

import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.block.entity.ArchPanelEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

public final class ArchBlueprint {
    public static final int TEXT_LIMIT = 25;
    public static final String MODE = "ArchHeight";
    public static final String STRUCTURE = "ArchStructure";
    private static final String START = "ArchStart";
    private static final String DIMENSION = "ArchDimension";
    public static final String HISTORY = "ArchPlacement";

    public record Panel(BlockPos pos, float center, float slope, Block glyph) {}

    public record Plan(List<Panel> panels, Direction right) {
        public Map<Item, Integer> materials(SignStructure structure) {
            Map<Item, Integer> cost = new LinkedHashMap<>();
            cost.put(ModBlocks.ARCH_PANEL_ITEM.get(), panels.size());
            cost.put(structure.archCoating(), panels.size());
            for (Panel panel : panels) {
                if (panel.glyph != null) cost.merge(panel.glyph.asItem(), 1, Integer::sum);
            }
            return cost;
        }

        public boolean canPlace(Level level, Player player, Panel panel) {
            return !level.isOutsideBuildHeight(panel.pos) && level.getWorldBorder().isWithinBounds(panel.pos) &&
                    level.hasChunkAt(panel.pos) && level.mayInteract(player, panel.pos) && level.getBlockState(panel.pos).isAir();
        }

        public List<ArchPanelEntity> existing(Level level) {
            List<ArchPanelEntity> existing = new ArrayList<>(panels.size());
            UUID placement = null;
            for (Panel panel : panels) {
                if (!level.hasChunkAt(panel.pos) || !(level.getBlockEntity(panel.pos) instanceof ArchPanelEntity entity) ||
                        entity.placement() == null || entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING) != right ||
                        Math.abs(entity.center() - panel.center) > 0.001F || Math.abs(entity.slope() - panel.slope) > 0.001F ||
                        (placement != null && !placement.equals(entity.placement()))) return List.of();
                placement = entity.placement();
                existing.add(entity);
            }
            return existing;
        }

        public Map<Item, Integer> replacementMaterials(List<ArchPanelEntity> existing, SignStructure structure) {
            Map<Item, Integer> cost = materials(structure);
            cost.remove(ModBlocks.ARCH_PANEL_ITEM.get());
            for (ArchPanelEntity entity : existing) {
                if (entity.structure() == structure) {
                    cost.computeIfPresent(structure.archCoating(), (item, count) -> count > 1 ? count - 1 : null);
                }
                cost.computeIfPresent(entity.glyph().getItem(), (item, count) -> count > 1 ? count - 1 : null);
            }
            return cost;
        }
    }

    private ArchBlueprint() {}

    public static BlockPos start(Level level, CompoundTag tag) {
        return tag.contains(START) && level.dimension().location().toString().equals(tag.getString(DIMENSION))
                ? BlockPos.of(tag.getLong(START)) : null;
    }

    public static void reset(CompoundTag tag) {
        tag.remove(START);
        tag.remove(DIMENSION);
    }

    public static BlockPos anchor(Level level, BlockPos pos, Direction face) {
        if (level.getBlockEntity(pos) instanceof ArchPanelEntity panel && panel.placement() != null
                && !level.getBlockState(pos.below()).isAir() && !level.getBlockState(pos.below()).is(ModBlocks.ARCH_PANEL.get())) return pos;
        return face == Direction.UP ? pos.above() : null;
    }

    public static Plan plan(BlockPos first, BlockPos last, String text, int height) {
        if (first == null || first.getY() != last.getY()) return null;
        int dx = last.getX() - first.getX();
        int dz = last.getZ() - first.getZ();
        if ((dx == 0) == (dz == 0)) return null;
        int distance = Math.abs(dx) + Math.abs(dz);
        int width = distance + 1;
        int[] letters = text.codePoints().toArray();
        if (width < 3 || width > TEXT_LIMIT || letters.length > width) return null;
        Direction right = dx == 0 ? (dz > 0 ? Direction.SOUTH : Direction.NORTH)
                : (dx > 0 ? Direction.EAST : Direction.WEST);
        int padding = (width - letters.length) / 2;
        float rise = ArchTextLayout.rise(distance, height);
        List<Panel> panels = new ArrayList<>(width);
        for (int i = 0; i < width; i++) {
            float t = i / (float) distance * 2 - 1;
            float offset = rise * (1 - t * t);
            int y = Math.round(offset);
            float slope = -4 * rise * t / distance;
            int index = i - padding;
            Block glyph = index >= 0 && index < letters.length && letters[index] != ' '
                    ? SignBlueprintItem.getBlockForChar(letters[index]) : null;
            panels.add(new Panel(first.relative(right, i).above(y), offset - y, slope, glyph));
        }
        return new Plan(List.copyOf(panels), right);
    }

    static InteractionResult useOn(UseOnContext context, Player player, CompoundTag tag) {
        Level level = context.getLevel();
        ItemStack blueprint = context.getItemInHand();
        BlockPos end = anchor(level, context.getClickedPos(), context.getClickedFace());
        if (end == null) return message(player, "anchor_top");
        BlockPos first = start(level, tag);
        if (first == null || player.isShiftKeyDown()) {
            if (!level.getBlockState(end).isAir() && !level.getBlockState(end).is(ModBlocks.ARCH_PANEL.get())) return message(player, "blocked");
            CustomData.update(DataComponents.CUSTOM_DATA, blueprint, data -> {
                data.putLong(START, end.asLong());
                data.putString(DIMENSION, level.dimension().location().toString());
            });
            player.displayClientMessage(Component.translatable("message.signbuilder.arch.second_anchor"), true);
            return InteractionResult.SUCCESS;
        }
        if (!player.mayBuild() || !level.hasChunkAt(first) || level.getBlockState(first.below()).isAir()) return message(player, "blocked");
        String text = tag.getString("ArchText");
        if (text.isBlank()) return message(player, "no_text");
        Plan plan = plan(first, end, text, tag.getInt(MODE));
        if (plan == null) return message(player, "bad_span");
        List<ArchPanelEntity> existing = plan.existing(level);
        boolean replacing = !existing.isEmpty();
        for (Panel panel : plan.panels) {
            if (replacing ? !level.mayInteract(player, panel.pos) : !plan.canPlace(level, player, panel)) return message(player, "blocked");
        }
        SignStructure structure = SignStructure.fromId(tag.getInt(STRUCTURE));
        if (!player.isCreative()) {
            Map<Item, Integer> missing = SignBlueprintItem.getMissingMaterials(player,
                    replacing ? plan.replacementMaterials(existing, structure) : plan.materials(structure));
            if (!missing.isEmpty()) {
                SignBlueprintItem.sendMissingMaterialsMessage(player, missing);
                return InteractionResult.FAIL;
            }
        }

        UUID placement = replacing ? existing.getFirst().placement() : UUID.randomUUID();
        BlockState state = ModBlocks.ARCH_PANEL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, plan.right);
        List<ArchPanelEntity> placed = replacing ? existing : placePanels(level, plan, state);
        if (placed.isEmpty()) return message(player, "blocked");
        Map<Item, Deque<ItemStack>> reusable = new HashMap<>();
        for (int i = 0; i < existing.size(); i++) {
            ItemStack old = existing.get(i).glyph();
            Block wanted = plan.panels.get(i).glyph;
            if (!old.isEmpty() && (wanted == null || !old.is(wanted.asItem()))) {
                reusable.computeIfAbsent(old.getItem(), item -> new ArrayDeque<>()).add(old);
            }
        }
        List<ItemStack> recoveredCoatings = new ArrayList<>();
        int span = plan.panels.size() - 1;
        float curvature = ArchTextLayout.curvature(span, tag.getInt(MODE));
        for (int i = 0; i < placed.size(); i++) {
            Panel panel = plan.panels.get(i);
            ArchPanelEntity entity = placed.get(i);
            ItemStack glyph = ItemStack.EMPTY;
            if (panel.glyph != null) {
                Item item = panel.glyph.asItem();
                Deque<ItemStack> recovered = reusable.get(item);
                if (entity.glyph().is(item)) glyph = entity.glyph();
                else if (recovered != null && !recovered.isEmpty()) glyph = recovered.removeFirst();
                else glyph = player.isCreative() ? new ItemStack(item) : SignBlueprintItem.takeMaterials(player.getInventory(), item, 1);
            }
            boolean changedCoating = !replacing || entity.structure() != structure;
            ItemStack oldCoating = entity.recoverCoating();
            boolean paidCoating = changedCoating ? !player.isCreative() : !oldCoating.isEmpty();
            if (changedCoating && paidCoating) {
                SignBlueprintItem.takeMaterials(player.getInventory(), structure.archCoating(), 1);
                if (!oldCoating.isEmpty()) recoveredCoatings.add(oldCoating);
            }
            entity.setPanel(glyph, panel.center, panel.slope, curvature, span, placement, structure, paidCoating);
        }
        if (!player.isCreative()) {
            if (!replacing) SignBlueprintItem.takeMaterials(player.getInventory(), ModBlocks.ARCH_PANEL_ITEM.get(), placed.size());
            for (ItemStack coating : recoveredCoatings) {
                if (!player.getInventory().add(coating)) player.drop(coating, false);
            }
            for (Deque<ItemStack> recovered : reusable.values()) {
                for (ItemStack glyph : recovered) {
                    if (!player.getInventory().add(glyph)) player.drop(glyph, false);
                }
            }
            blueprint.hurtAndBreak(1, player, context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                    ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, blueprint, data -> {
            reset(data);
            if (!replacing) {
                data.putLongArray("UndoHistory", plan.panels.stream().mapToLong(panel -> panel.pos.asLong()).toArray());
                data.putUUID(HISTORY, placement);
                data.putString("ArchPlacementDimension", level.dimension().location().toString());
            }
        });
        level.playSound(null, first, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    private static List<ArchPanelEntity> placePanels(Level level, Plan plan, BlockState state) {
        List<ArchPanelEntity> placed = new ArrayList<>(plan.panels.size());
        for (Panel panel : plan.panels) {
            if (level.setBlock(panel.pos, state, Block.UPDATE_ALL)) {
                if (level.getBlockEntity(panel.pos) instanceof ArchPanelEntity entity) {
                    placed.add(entity);
                    continue;
                }
                level.removeBlock(panel.pos, false);
            }
            for (ArchPanelEntity entity : placed) level.removeBlock(entity.getBlockPos(), false);
            return List.of();
        }
        return placed;
    }

    public static boolean canAffordRepair(Player player, SignStructure structure) {
        if (player.isCreative()) return true;
        Item coating = structure.archCoating();
        if (SignBlueprintItem.countItemInInventory(player, coating) > 0) return true;
        if (!player.level().isClientSide()) SignBlueprintItem.sendMissingMaterialsMessage(player, Map.of(coating, 1));
        return false;
    }

    public static boolean payForRepair(Player player, SignStructure structure) {
        return !player.isCreative() &&
                !SignBlueprintItem.takeMaterials(player.getInventory(), structure.archCoating(), 1).isEmpty();
    }

    private static InteractionResult message(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.signbuilder.arch." + key), true);
        return InteractionResult.FAIL;
    }
}
