package com.boran.signbuilder.mixin.client;

import com.boran.signbuilder.block.ArchPanelBlock;
import com.boran.signbuilder.block.BackplateBlock;
import com.boran.signbuilder.block.SignpostArmBlock;
import com.boran.signbuilder.block.SignpostBlock;
import com.boran.signbuilder.block.GridSignBlock;
import com.boran.signbuilder.block.LetterBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ParticleEngine.class)
abstract class SignBreakParticlesMixin {
    @Shadow protected ClientLevel level;
    @Shadow public abstract void add(Particle particle);

    @Inject(method = "destroy", at = @At("HEAD"), cancellable = true)
    private void signbuilder$limitSignBreakParticles(BlockPos pos, BlockState state, CallbackInfo callback) {
        boolean architectural = state.getBlock() instanceof ArchPanelBlock || state.getBlock() instanceof SignpostBlock
                || state.getBlock() instanceof SignpostArmBlock
                || state.getBlock() instanceof com.boran.signbuilder.block.FloorGuideBlock
                || state.getBlock() instanceof com.boran.signbuilder.block.FacilityDirectoryBlock
                || state.getBlock() instanceof com.boran.signbuilder.block.StorefrontSignBlock;
        if (!architectural && !(state.getBlock() instanceof LetterBlock || state.getBlock() instanceof BackplateBlock
                || state.getBlock() instanceof GridSignBlock)) return;
        callback.cancel();
        if (level == null || !state.shouldSpawnTerrainParticles()) return;
        List<AABB> boxes = state.getShape(level, pos).toAabbs();
        if (boxes.isEmpty()) return;
        RandomSource random = level.getRandom();
        int count = architectural ? 3 : 6;
        for (int i = 0; i < count; i++) {
            AABB box = boxes.get(random.nextInt(boxes.size()));
            double x = Mth.lerp(random.nextDouble(), box.minX, box.maxX);
            double y = Mth.lerp(random.nextDouble(), box.minY, box.maxY);
            double z = Mth.lerp(random.nextDouble(), box.minZ, box.maxZ);
            Vec3 center = box.getCenter();
            add(new TerrainParticle(level, pos.getX() + x, pos.getY() + y, pos.getZ() + z,
                    x - center.x, y - center.y, z - center.z, state, pos));
        }
    }
}
