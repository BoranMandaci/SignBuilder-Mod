package com.boran.signbuilder.mixin;

import com.boran.signbuilder.block.entity.CoveredFloorGuides;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerChunkSender.class)
abstract class CoveredFloorGuideChunkSenderMixin {
    @Inject(method = "sendChunk", at = @At("RETURN"))
    private static void signbuilder$sendCoveredGuides(ServerGamePacketListenerImpl listener, ServerLevel level,
                                                      LevelChunk chunk, CallbackInfo callback) {
        CoveredFloorGuides.sendChunk(level, listener.player, chunk.getPos());
    }
}
