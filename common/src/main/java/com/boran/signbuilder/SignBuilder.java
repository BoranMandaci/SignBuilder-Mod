package com.boran.signbuilder;

import com.boran.signbuilder.block.GridSignBlock;
import com.boran.signbuilder.block.FloorGuideSurface;
import com.boran.signbuilder.block.LcdScreenBlock;
import com.boran.signbuilder.block.LetterBlock;
import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.entity.FloorGuideEntity;
import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import com.boran.signbuilder.block.entity.ModBlockEntities;
import com.boran.signbuilder.client.ClientHooks;
import com.boran.signbuilder.config.SignBuilderConfig;
import com.boran.signbuilder.item.ModCreativeModeTabs;
import com.boran.signbuilder.item.ModItems;
import com.boran.signbuilder.item.PaintBrushItem;
import com.boran.signbuilder.item.SignBlueprintItem;
import com.boran.signbuilder.item.WrenchItem;
import com.boran.signbuilder.menu.ModMenuTypes;
import com.boran.signbuilder.network.ModMessages;
import com.mojang.logging.LogUtils;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.BlockEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

public class SignBuilder {

    public static final String MODID = "signbuilder";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static void init() {
        SignBuilderConfig.load();

        ModBlocks.register();
        ModItems.register();

        ModBlockEntities.register();
        ModMenuTypes.register();
        com.boran.signbuilder.item.MaterialSignpostRecipe.register();
        ModCreativeModeTabs.register();

        ModMessages.register();
        dev.architectury.event.events.common.TickEvent.SERVER_LEVEL_POST.register(
                com.boran.signbuilder.block.entity.CoveredFloorGuides::restore);

        InteractionEvent.RIGHT_CLICK_BLOCK.register((player, hand, pos, face) -> {
            ItemStack held = player.getItemInHand(hand);
            boolean holdingInk = player.getMainHandItem().is(net.minecraft.world.item.Items.GLOW_INK_SAC)
                    || player.getMainHandItem().is(net.minecraft.world.item.Items.INK_SAC)
                    || player.getOffhandItem().is(net.minecraft.world.item.Items.GLOW_INK_SAC)
                    || player.getOffhandItem().is(net.minecraft.world.item.Items.INK_SAC);

            if (held.getItem() instanceof PaintBrushItem || held.getItem() instanceof WrenchItem || held.getItem() instanceof SignBlueprintItem || holdingInk) {
                return EventResult.pass();
            }

            if (hand == InteractionHand.MAIN_HAND) {
                if (held.getItem() instanceof BlockItem bi && bi.getBlock() instanceof LetterBlock) {
                    boolean isGridMode = !player.level.isClientSide()
                            ? com.boran.signbuilder.server.ServerGridModeState.getGridSize(player.getUUID()) > 1
                            : false;
                    if (isGridMode) {
                        return EventResult.interruptFalse();
                    }
                }
            }

            if (player.isShiftKeyDown()) {
                Level level = player.level;
                BlockState state = level.getBlockState(pos);

                if (hand == InteractionHand.MAIN_HAND && held.isEmpty() && face == Direction.UP
                        && player.mayBuild() && level.mayInteract(player, pos)
                        && FloorGuideSurface.fromSupport(state) != FloorGuideSurface.FLAT) {
                    var guide = FloorGuideEntity.at(level, pos);
                    if (guide != null && guide.isSurfaceMounted()) {
                        if (level.isClientSide()) EnvExecutor.runInEnv(Env.CLIENT, () -> () -> ClientHooks.openFloorGuide(guide));
                        return EventResult.interruptTrue();
                    }
                }

                if (!level.isClientSide() && state.getBlock() instanceof GridSignBlock) {
                    return EventResult.interruptFalse();
                }

                if (hand == InteractionHand.MAIN_HAND && !holdingInk && state.getBlock() instanceof LetterBlock) {
                    if (LetterBlock.tryDetachBackplate(level, pos, player)) {
                        return EventResult.interruptTrue();
                    }
                }
            }
            return EventResult.pass();
        });

        BlockEvent.BREAK.register((level, pos, state, player, xp) -> {
            if (!level.isClientSide() && state.getBlock() instanceof LcdScreenBlock) {
                net.minecraft.core.BlockPos masterPos = LcdScreenBlock.getMasterPos(level, pos, state);
                if (level.getBlockEntity(masterPos) instanceof LcdScreenBlockEntity masterBe) {
                    if (!masterBe.canBreak(player)) {
                        if (player != null) {
                            player.displayClientMessage(masterBe.getBreakDeniedMessage().copy().withStyle(ChatFormatting.RED), true);
                            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.7f, 1.0f);
                        }
                        return EventResult.interruptFalse();
                    }
                }
            }
            return EventResult.pass();
        });

        EnvExecutor.runInEnv(Env.CLIENT, () -> () -> {
            com.boran.signbuilder.client.ClientModEvents.init();
        });
    }

    public static int getColorHex(int index) {
        return switch (index) {
            case 0 -> 0xFFFFFF; case 1 -> 0xD87F33; case 2 -> 0xB24CD8; case 3 -> 0x6699D8;
            case 4 -> 0xE5E533; case 5 -> 0x7FCC19; case 6 -> 0xF27FA5; case 7 -> 0x4C4C4C;
            case 8 -> 0x999999; case 9 -> 0x4C7F99; case 10 -> 0x7F3FB2; case 11 -> 0x334CB2;
            case 12 -> 0x664C33; case 13 -> 0x667F33; case 14 -> 0x993333; case 15 -> 0x191919;
            default -> 0xFFFFFF;
        };
    }
}
