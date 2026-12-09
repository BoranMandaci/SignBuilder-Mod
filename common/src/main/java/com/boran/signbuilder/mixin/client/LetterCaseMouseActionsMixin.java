package com.boran.signbuilder.mixin.client;

import com.boran.signbuilder.item.LetterCaseItem;
import com.boran.signbuilder.network.CycleLetterCasePacket;
import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class LetterCaseMouseActionsMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void signbuilder$cycleGlyph(long window, double horizontal, double vertical, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if (vertical == 0 || window != client.getWindow().getWindow() || client.player == null
                || !(client.screen instanceof AbstractContainerScreen<?> screen)) return;
        var slot = ((SlotAccess) screen).signbuilder$hoveredSlot();
        if (slot == null || !slot.allowModification(client.player) || !LetterCaseItem.canCycleGlyph(slot.getItem())) return;
        com.boran.signbuilder.network.ModMessages.sendToServer(new CycleLetterCasePacket(screen.getMenu().containerId, slot.index, vertical < 0));
        callback.cancel();
    }

    @Mixin(AbstractContainerScreen.class)
    interface SlotAccess {
        @Accessor("hoveredSlot")
        Slot signbuilder$hoveredSlot();
    }
}
