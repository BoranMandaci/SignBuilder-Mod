package com.boran.signbuilder.client;

import com.boran.signbuilder.block.SignpostArmBlock;
import com.boran.signbuilder.block.ArchPanelBlock;
import com.boran.signbuilder.block.GlassSignMount;
import com.boran.signbuilder.block.GridSignBlock;
import com.boran.signbuilder.block.LetterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.HashSet;
import java.util.Set;

public final class SignpostArmPicking {
    private SignpostArmPicking() {}

    public static BlockHitResult pick(Entity entity, double range, float partialTick, HitResult original) {
        Vec3 start = entity.getEyePosition(partialTick);
        Vec3 end = original.getType() == HitResult.Type.MISS
                ? start.add(entity.getViewVector(partialTick).scale(range)) : original.getLocation();
        return BlockGetter.traverseBlocks(start, end, new ArmTrace(entity, start, end),
                ArmTrace::checkColumn, trace -> trace.closest);
    }

    private static final class ArmTrace {
        private final Entity entity;
        private final Vec3 start;
        private final Vec3 end;
        private final Set<BlockPos> checked = new HashSet<>();
        private double distance;
        private BlockHitResult closest;

        private ArmTrace(Entity entity, Vec3 start, Vec3 end) {
            this.entity = entity;
            this.start = start;
            this.end = end;
            distance = start.distanceToSqr(end);
        }

        private BlockHitResult checkColumn(BlockPos rayCell) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    check(rayCell.offset(dx, 0, dz), false);
                }
            }
            check(rayCell.above(), true);
            check(rayCell.below(), true);
            // Continue to check the strip before the vanilla hit. The hit must name the owning arm block.
            return null;
        }

        private void check(BlockPos cell, boolean archOnly) {
            BlockPos pos = cell.immutable();
            if (!entity.level().hasChunkAt(pos)) return;
            var state = entity.level().getBlockState(pos);
            if (!(state.getBlock() instanceof ArchPanelBlock)
                    && (archOnly || !(state.getBlock() instanceof SignpostArmBlock)
                    && !((state.getBlock() instanceof LetterBlock || state.getBlock() instanceof GridSignBlock)
                    && GlassSignMount.offset(entity.level(), pos, state) != 0))) return;
            if (!checked.add(pos)) return;
            BlockHitResult hit = state.getShape(entity.level(), pos, CollisionContext.of(entity)).clip(start, end, pos);
            if (hit == null) return;
            double hitDistance = start.distanceToSqr(hit.getLocation());
            if (hitDistance < distance) {
                closest = hit;
                distance = hitDistance;
            }
        }
    }
}
