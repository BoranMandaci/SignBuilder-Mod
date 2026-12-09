package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.SignStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class SignpostArmEntity extends BlockEntity {
    public static final int TEXT_LIMIT = 28;
    public static final int DEFAULT_TEXT_COLOR = 0x252827;
    public static final int DEFAULT_BOARD_COLOR = 0xF1EDE2;
    public enum Mark {
        NONE, LEFT, RIGHT, STRAIGHT, FOOD, ACCESSIBLE, PARKING,
        TRAIN, BUS, PIER, BICYCLE, RESTROOM, INFORMATION, WATER, FIRST_AID,
        BED, CAMP, HIKING, VIEWPOINT, PORTAL, MINE, TRADE, STORAGE,
        EXIT, EMERGENCY_EXIT, STAIRS, ELEVATOR, SWIMMING, LIBRARY, WARNING, NO_ENTRY, ASSEMBLY_POINT;

        public boolean isSymbol() {
            // Keep the retired symbols' IDs reserved so existing Storage signs keep their symbol.
            return this == NONE || ordinal() >= STORAGE.ordinal()
                    || (ordinal() >= FOOD.ordinal() && ordinal() <= VIEWPOINT.ordinal());
        }

        public static Mark fromId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NONE;
        }
    }

    public enum Arrow {
        NONE, LEFT, RIGHT, STRAIGHT;

        public static Arrow fromId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NONE;
        }
    }

    private String text = "";
    private Mark mark = Mark.NONE;
    private boolean markAtTip;
    private Arrow arrow = Arrow.NONE;
    private SignStructure structure = SignStructure.WOOD;
    private int textColor = DEFAULT_TEXT_COLOR;
    private int boardColor = DEFAULT_BOARD_COLOR;

    public SignpostArmEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIGNPOST_ARM.get(), pos, state);
    }

    public String text() { return text; }
    public Mark mark() { return mark; }
    public Arrow arrow() { return arrow; }
    public SignStructure structure() { return structure; }
    public boolean markAtTip() { return markAtTip; }
    public int textColor() { return textColor; }
    public int boardColor() { return boardColor; }

    public void edit(String text, Mark mark, Arrow arrow, int textColor, int boardColor, boolean markAtTip, SignStructure structure) {
        StringBuilder filtered = new StringBuilder();
        text.codePoints().filter(code -> !Character.isISOControl(code) && code != 0xA7).limit(TEXT_LIMIT)
                .forEach(filtered::appendCodePoint);
        this.text = filtered.toString();
        this.mark = mark.isSymbol() ? mark : Mark.NONE;
        this.arrow = arrow;
        this.structure = structure;
        this.markAtTip = markAtTip;
        this.textColor = textColor & 0xFFFFFF;
        this.boardColor = boardColor & 0xFFFFFF;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putString("Text", text);
        tag.putInt("Mark", mark.ordinal());
        tag.putInt("Arrow", arrow.ordinal());
        tag.putInt("Structure", structure.ordinal());
        tag.putBoolean("MarkAtTip", markAtTip);
        tag.putInt("TextColor", textColor);
        tag.putInt("BoardColor", boardColor);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        text = tag.getString("Text");
        mark = Mark.fromId(tag.getInt("Mark"));
        markAtTip = tag.contains("MarkAtTip") ? tag.getBoolean("MarkAtTip") : mark == Mark.RIGHT;
        arrow = tag.contains("Arrow") ? Arrow.fromId(tag.getInt("Arrow")) : Arrow.fromId(mark.ordinal());
        if (!mark.isSymbol()) mark = Mark.NONE;
        structure = SignStructure.fromId(tag.getInt("Structure"));
        textColor = tag.contains("TextColor") ? tag.getInt("TextColor") : DEFAULT_TEXT_COLOR;
        boardColor = tag.contains("BoardColor") ? tag.getInt("BoardColor") : DEFAULT_BOARD_COLOR;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        return saveWithoutMetadata(lookup);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
