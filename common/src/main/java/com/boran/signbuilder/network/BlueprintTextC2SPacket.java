package com.boran.signbuilder.network;

import com.boran.signbuilder.item.SignBlueprintItem;
import dev.architectury.networking.NetworkManager;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public class BlueprintTextC2SPacket implements CustomPacketPayload {
    public static final Type<BlueprintTextC2SPacket> TYPE = new Type<>(com.boran.signbuilder.network.ModMessages.BLUEPRINT_TEXT);
    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintTextC2SPacket> STREAM_CODEC = StreamCodec.ofMember(BlueprintTextC2SPacket::toBytes, BlueprintTextC2SPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record GridCellSpec(int gridSize, int col, int row, boolean isBack, String charPath) {}

    private final String text;
    private final String backText;
    private final int size;
    private final boolean is2x2;
    private final boolean isVertical;
    private final boolean withBackplate;
    private final boolean isGridMode;
    private final int gridSize;
    private final boolean isBannerMode;
    private final String gridText;
    private final String gridBackText;
    private final List<String> gridCells;
    private final List<GridCellSpec> multiGridCells;

    public BlueprintTextC2SPacket(String text, String backText, int size, boolean isVertical, boolean withBackplate, boolean isGridMode, int gridSize, boolean isBannerMode, String gridText, String gridBackText, List<String> gridCells, List<GridCellSpec> multiGridCells) {
        this.text = text != null ? text : "";
        this.backText = backText != null ? backText : "";
        this.size = size;
        this.is2x2 = (size == 2);
        this.isVertical = isVertical;
        this.withBackplate = withBackplate;
        this.isGridMode = isGridMode;
        this.gridSize = gridSize;
        this.isBannerMode = isBannerMode;
        this.gridText = gridText != null ? gridText : "";
        this.gridBackText = gridBackText != null ? gridBackText : "";
        this.gridCells = gridCells != null ? new ArrayList<>(gridCells) : Collections.emptyList();
        this.multiGridCells = multiGridCells != null ? new ArrayList<>(multiGridCells) : Collections.emptyList();
    }

    public BlueprintTextC2SPacket(String text, int size, boolean isVertical, boolean withBackplate, boolean isGridMode, int gridSize, boolean isBannerMode, String gridText, List<String> gridCells, List<GridCellSpec> multiGridCells) {
        this(text, "", size, isVertical, withBackplate, isGridMode, gridSize, isBannerMode, gridText, "", gridCells, multiGridCells);
    }

    public BlueprintTextC2SPacket(String text, int size, boolean isVertical, boolean withBackplate, boolean isGridMode, int gridSize, boolean isBannerMode, String gridText, List<String> gridCells) {
        this(text, "", size, isVertical, withBackplate, isGridMode, gridSize, isBannerMode, gridText, "", gridCells, Collections.emptyList());
    }

    public BlueprintTextC2SPacket(String text, int size, boolean isVertical, boolean withBackplate, boolean isGridMode, int gridSize, String gridText, List<String> gridCells) {
        this(text, size, isVertical, withBackplate, isGridMode, gridSize, true, gridText, gridCells, Collections.emptyList());
    }

    public BlueprintTextC2SPacket(String text, int size, boolean isVertical, boolean withBackplate) {
        this(text, size, isVertical, withBackplate, false, 3, true, "", Collections.emptyList(), Collections.emptyList());
    }

    public BlueprintTextC2SPacket(String text, boolean is2x2, boolean isVertical, boolean withBackplate) {
        this(text, is2x2 ? 2 : 1, isVertical, withBackplate);
    }

    public BlueprintTextC2SPacket(String text, boolean is2x2, boolean isVertical) {
        this(text, is2x2 ? 2 : 1, isVertical, false);
    }

    public BlueprintTextC2SPacket(String text, boolean is2x2) {
        this(text, is2x2 ? 2 : 1, false, false);
    }

    public BlueprintTextC2SPacket(String text) {
        this(text, 1, false, false);
    }

    public BlueprintTextC2SPacket(RegistryFriendlyByteBuf buf) {
        this.text = buf.readUtf();
        this.backText = buf.readUtf();
        this.size = buf.readInt();
        this.is2x2 = (this.size == 2);
        this.isVertical = buf.readBoolean();
        this.withBackplate = buf.readBoolean();
        this.isGridMode = buf.readBoolean();
        this.gridSize = buf.readInt();
        this.isBannerMode = buf.readBoolean();
        this.gridText = buf.readUtf();
        this.gridBackText = buf.readUtf();
        int count = buf.readInt();
        this.gridCells = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            this.gridCells.add(buf.readUtf());
        }
        int multiCount = buf.readInt();
        this.multiGridCells = new ArrayList<>(multiCount);
        for (int i = 0; i < multiCount; i++) {
            this.multiGridCells.add(new GridCellSpec(buf.readInt(), buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readUtf()));
        }
    }

    public void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(this.text);
        buf.writeUtf(this.backText);
        buf.writeInt(this.size);
        buf.writeBoolean(this.isVertical);
        buf.writeBoolean(this.withBackplate);
        buf.writeBoolean(this.isGridMode);
        buf.writeInt(this.gridSize);
        buf.writeBoolean(this.isBannerMode);
        buf.writeUtf(this.gridText);
        buf.writeUtf(this.gridBackText);
        buf.writeInt(this.gridCells.size());
        for (String cell : this.gridCells) {
            buf.writeUtf(cell != null ? cell : "");
        }
        buf.writeInt(this.multiGridCells.size());
        for (GridCellSpec spec : this.multiGridCells) {
            buf.writeInt(spec.gridSize());
            buf.writeInt(spec.col());
            buf.writeInt(spec.row());
            buf.writeBoolean(spec.isBack());
            buf.writeUtf(spec.charPath() != null ? spec.charPath() : "");
        }
    }

    public void handle(NetworkManager.PacketContext context) {
        ServerPlayer player = (ServerPlayer) context.getPlayer();
        if (player != null) {
            ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
            if (!(stack.getItem() instanceof SignBlueprintItem)) {
                stack = player.getItemInHand(InteractionHand.OFF_HAND);
            }

            if (stack.getItem() instanceof SignBlueprintItem) {
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, t -> {
                    t.remove(com.boran.signbuilder.item.ArchBlueprint.MODE);
                    com.boran.signbuilder.item.ArchBlueprint.reset(t);
                    t.putString("BlueprintText", this.text);
                    if (!this.backText.isEmpty()) {
                        t.putString("BlueprintBackText", this.backText);
                    } else {
                        t.remove("BlueprintBackText");
                    }
                    t.putInt("Size", this.size);
                    t.putBoolean("Is2x2", this.is2x2);
                    t.putBoolean("IsVertical", this.isVertical);
                    t.putBoolean("WithBackplate", this.withBackplate);
                    t.putBoolean("IsGridMode", this.isGridMode);
                    t.putInt("GridSize", this.gridSize);
                    t.putBoolean("IsBannerMode", this.isBannerMode);
                    t.putString("GridText", this.gridText);
                    if (!this.gridBackText.isEmpty()) {
                        t.putString("GridBackText", this.gridBackText);
                    } else {
                        t.remove("GridBackText");
                    }
                    ListTag list = new ListTag();
                    if (!this.multiGridCells.isEmpty()) {
                        for (GridCellSpec spec : this.multiGridCells) {
                            CompoundTag cellTag = new CompoundTag();
                            cellTag.putInt("GridSize", spec.gridSize());
                            cellTag.putInt("Col", spec.col());
                            cellTag.putInt("Row", spec.row());
                            cellTag.putBoolean("IsBack", spec.isBack());
                            cellTag.putString("Char", spec.charPath());
                            cellTag.putInt("Index", com.boran.signbuilder.block.entity.GridSignBlockEntity.makeKey(spec.isBack(), spec.gridSize(), spec.col(), spec.row()));
                            list.add(cellTag);
                        }
                    } else {
                        for (int i = 0; i < this.gridCells.size(); i++) {
                            CompoundTag cellTag = new CompoundTag();
                            cellTag.putInt("GridSize", this.gridSize);
                            cellTag.putInt("Col", i % this.gridSize);
                            cellTag.putInt("Row", i / this.gridSize);
                            cellTag.putBoolean("IsBack", false);
                            cellTag.putString("Char", this.gridCells.get(i));
                            cellTag.putInt("Index", i);
                            list.add(cellTag);
                        }
                    }
                    t.put("GridCells", list);
                });
            }
        }
    }
}
