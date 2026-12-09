package com.boran.signbuilder.mixin.client;

import com.boran.signbuilder.client.render.CoveredFloorGuideRenderer;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientChunkCache.class)
abstract class CoveredFloorGuideClientChunksMixin {
    @Inject(method = "drop", at = @At("TAIL"))
    private void signbuilder$forgetCoveredGuides(int x, int z, CallbackInfo callback) {
        CoveredFloorGuideRenderer.forget(new ChunkPos(x, z));
    }
}
