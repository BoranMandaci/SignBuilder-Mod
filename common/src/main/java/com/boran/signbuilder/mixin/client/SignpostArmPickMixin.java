package com.boran.signbuilder.mixin.client;

import com.boran.signbuilder.client.SignpostArmPicking;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class SignpostArmPickMixin {
    @Inject(method = "pick", at = @At("RETURN"), cancellable = true)
    private void signbuilder$pickDiagonalArm(double range, float partialTick, boolean includeFluids,
                                            CallbackInfoReturnable<HitResult> callback) {
        Entity entity = (Entity) (Object) this;
        if (!entity.level().isClientSide()) return;
        var arm = SignpostArmPicking.pick(entity, range, partialTick, callback.getReturnValue());
        if (arm != null) callback.setReturnValue(arm);
    }
}
