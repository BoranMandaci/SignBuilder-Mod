package com.boran.signbuilder.mixin;

import com.boran.signbuilder.block.entity.CoveredFloorGuides;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
abstract class CoveredFloorGuideChunkSenderMixin {
    @Inject(method = "playerLoadedChunk", at = @At("RETURN"))
    private void signbuilder$sendCoveredGuides(ServerPlayer player, MutableObject<ClientboundLevelChunkWithLightPacket> packet,
                                               LevelChunk chunk, CallbackInfo callback) {
        CoveredFloorGuides.sendChunk((ServerLevel) chunk.getLevel(), player, chunk.getPos());
    }
}
