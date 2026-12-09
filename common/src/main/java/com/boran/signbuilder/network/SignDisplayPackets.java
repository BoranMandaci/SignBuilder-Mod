package com.boran.signbuilder.network;

import com.boran.signbuilder.block.FacilityDirectoryBlock;
import com.boran.signbuilder.block.FloorPlanBlock;
import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign;
import com.boran.signbuilder.block.entity.FacilityDirectoryEntity;
import com.boran.signbuilder.block.StorefrontSignBlock;
import com.boran.signbuilder.block.entity.FloorGuideEntity;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.block.entity.StorefrontDesign;
import com.boran.signbuilder.block.entity.StorefrontSignEntity;
import com.boran.signbuilder.block.entity.FloorPlanDesign;
import com.boran.signbuilder.block.entity.FloorPlanEntity;
import com.boran.signbuilder.item.SignBlueprintItem;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public final class SignDisplayPackets {
    private SignDisplayPackets() {}

    private static boolean canEdit(ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && player.canInteractWithBlock(pos, 1.0) && player.level().hasChunkAt(pos)
                && player.level().mayInteract(player, pos);
    }

    public record MapPlan(BlockPos pos, FloorPlanDesign design)
            implements CustomPacketPayload {
        public static final Type<MapPlan> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "edit_wayfinding_map"));
        public static final StreamCodec<FriendlyByteBuf, MapPlan> CODEC = StreamCodec.ofMember(MapPlan::write, MapPlan::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            design.write(buf);
        }

        private static MapPlan read(FriendlyByteBuf buf) {
            return new MapPlan(buf.readBlockPos(), FloorPlanDesign.read(buf));
        }

        @Override public Type<MapPlan> type() { return TYPE; }

        public void handle(NetworkManager.PacketContext context) {
            if (context.getPlayer() instanceof ServerPlayer player && canEdit(player, pos)
                    && player.level().getBlockEntity(pos) instanceof FloorPlanEntity map
                    && map.getBlockState().getBlock() instanceof FloorPlanBlock block) {
                block.expandExisting(player.level(), pos, player);
                if (player.level().getBlockEntity(pos) instanceof FloorPlanEntity updated) updated.edit(design);
            }
        }
    }

    public record Directory(BlockPos pos, boolean tall, FacilityDirectoryDesign design) implements CustomPacketPayload {
        public static final Type<Directory> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "edit_facility_directory"));
        public static final StreamCodec<FriendlyByteBuf, Directory> CODEC = StreamCodec.ofMember(Directory::write, Directory::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeBoolean(tall);
            design.write(buf);
        }

        private static Directory read(FriendlyByteBuf buf) {
            return new Directory(buf.readBlockPos(), buf.readBoolean(), FacilityDirectoryDesign.read(buf));
        }

        @Override public Type<Directory> type() { return TYPE; }

        public void handle(NetworkManager.PacketContext context) {
            if (!(context.getPlayer() instanceof ServerPlayer player) || !canEdit(player, pos)
                    || !(player.level().getBlockEntity(pos) instanceof FacilityDirectoryEntity directory)
                    || !(player.level().getBlockState(pos).getBlock() instanceof FacilityDirectoryBlock block)) return;
            if (block.setLayout(player.level(), pos, player, tall)) {
                directory.edit(design);
            } else {
                player.displayClientMessage(Component.translatable("gui.signbuilder.facility_directory.needs_wall"), true);
            }
        }
    }

    public record Guide(BlockPos pos, List<FloorGuideEntity.Lane> lanes, int count,
                        int recolorMask) implements CustomPacketPayload {
        public static final Type<Guide> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "edit_floor_guide"));
        public static final StreamCodec<FriendlyByteBuf, Guide> CODEC = StreamCodec.ofMember(Guide::write, Guide::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeByte(count);
            buf.writeByte(recolorMask);
            for (var lane : lanes) {
                buf.writeUtf(lane.text(), FloorGuideEntity.TEXT_LIMIT * 2);
                buf.writeMedium(lane.lineColor());
                buf.writeMedium(lane.textColor());
                buf.writeByte(lane.direction().get2DDataValue());
                buf.writeByte(lane.mark().ordinal());
                buf.writeByte(lane.arrows());
                buf.writeByte(lane.exits());
            }
        }

        private static Guide read(FriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            int count = buf.readUnsignedByte();
            int recolor = buf.readUnsignedByte();
            var lanes = new ArrayList<FloorGuideEntity.Lane>(FloorGuideEntity.MAX_LANES);
            for (int i = 0; i < FloorGuideEntity.MAX_LANES; i++) {
                lanes.add(new FloorGuideEntity.Lane(buf.readUtf(FloorGuideEntity.TEXT_LIMIT * 2), buf.readUnsignedMedium(),
                        buf.readUnsignedMedium(), Direction.from2DDataValue(buf.readUnsignedByte()),
                        Mark.fromId(buf.readUnsignedByte()), buf.readUnsignedByte(), buf.readUnsignedByte()));
            }
            return new Guide(pos, List.copyOf(lanes), count, recolor);
        }

        @Override public Type<Guide> type() { return TYPE; }

        public void handle(NetworkManager.PacketContext context) {
            if (!(context.getPlayer() instanceof ServerPlayer player) || !canEdit(player, pos)) return;
            FloorGuideEntity guide = FloorGuideEntity.at(player.level(), pos);
            if (guide == null || (!guide.isSurfaceMounted() && player.level().getBlockEntity(pos) != guide)
                    || count < 1 || count > FloorGuideEntity.MAX_LANES) return;
            var item = ModBlocks.FLOOR_GUIDE_ITEM.get();
            int difference = count - guide.laneCount();
            if (!player.isCreative() && difference > 0) {
                int available = SignBlueprintItem.countItemInInventory(player, item);
                if (available < difference) {
                    SignBlueprintItem.sendMissingMaterialsMessage(player, Map.of(item, difference - available));
                    return;
                }
            }
            if (!guide.edit(player, lanes, count, recolorMask)) {
                player.displayClientMessage(Component.translatable("gui.signbuilder.floor_guide.recolor_failed"), true);
                return;
            }
            if (player.isCreative()) return;
            if (difference > 0) SignBlueprintItem.takeMaterials(player.getInventory(), item, difference);
            else if (difference < 0) {
                var returned = new ItemStack(item, -difference);
                if (!player.getInventory().add(returned)) player.drop(returned, false);
            }
        }
    }

    public record Storefront(BlockPos pos, StorefrontDesign front, StorefrontDesign rear, boolean independent, StorefrontSignBlock.Kind kind)
            implements CustomPacketPayload {
        public static final Type<Storefront> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "edit_storefront_sign"));
        public static final StreamCodec<FriendlyByteBuf, Storefront> CODEC = StreamCodec.ofMember(Storefront::write, Storefront::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeBoolean(independent);
            buf.writeByte(kind.ordinal());
            front.write(buf);
            if (independent) rear.write(buf);
        }

        private static Storefront read(FriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            boolean independent = buf.readBoolean();
            var kind = StorefrontSignBlock.Kind.fromId(buf.readUnsignedByte());
            StorefrontDesign front = StorefrontDesign.read(buf);
            return new Storefront(pos, front, independent ? StorefrontDesign.read(buf) : front, independent, kind);
        }

        @Override public Type<Storefront> type() { return TYPE; }

        public void handle(NetworkManager.PacketContext context) {
            if (context.getPlayer() instanceof ServerPlayer player && canEdit(player, pos)
                    && player.level().getBlockEntity(pos) instanceof StorefrontSignEntity sign) {
                var state = sign.getBlockState();
                var updated = ModBlocks.STOREFRONT_ROUND.get().defaultBlockState()
                        .setValue(StorefrontSignBlock.FACING, state.getValue(StorefrontSignBlock.FACING))
                        .setValue(StorefrontSignBlock.HANGING, state.getValue(StorefrontSignBlock.HANGING))
                        .setValue(StorefrontSignBlock.KIND, kind);
                if (state != updated && !player.level().setBlock(pos, updated, net.minecraft.world.level.block.Block.UPDATE_ALL)) {
                    return;
                }
                if (player.level().getBlockEntity(pos) instanceof StorefrontSignEntity destination) {
                    destination.edit(front, rear, independent);
                }
            }
        }
    }
}
