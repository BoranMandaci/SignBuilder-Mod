package com.boran.signbuilder.mixin.client;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface LcdMiningProgressAccessor {
    @Accessor("destroyProgress")
    float signbuilder$getDestroyProgress();
}
