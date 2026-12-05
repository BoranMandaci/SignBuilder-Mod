package com.boran.signbuilder.mixin.client;

import com.boran.signbuilder.item.LetterCaseItem;
import net.minecraft.client.gui.BundleMouseActions;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BundleMouseActions.class)
abstract class LetterCaseMouseActionsMixin {
    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private void signbuilder$recognizeLetterCase(Slot slot, CallbackInfoReturnable<Boolean> callback) {
        if (slot.getItem().getItem() instanceof LetterCaseItem) callback.setReturnValue(true);
    }
}
