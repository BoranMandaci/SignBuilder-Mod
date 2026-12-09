package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.util.SignText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record FacilityDirectoryDesign(String title, String location, List<Row> rows) {
    public static final int MAX_ROWS = 8;
    public static final int TITLE_LIMIT = 40;
    public static final int LOCATION_LIMIT = 40;
    public static final int TARGET_LIMIT = 44;
    public static final int FLOOR_LIMIT = 16;
    public static final FacilityDirectoryDesign EMPTY = new FacilityDirectoryDesign("", "", List.of());

    public FacilityDirectoryDesign {
        title = SignText.clean(title, TITLE_LIMIT);
        location = SignText.clean(location, LOCATION_LIMIT);
        rows = List.copyOf(rows.subList(0, Math.min(rows.size(), MAX_ROWS)));
    }

    public enum Arrow {
        NONE, LEFT, STRAIGHT, RIGHT, DOWN;

        public static Arrow fromId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NONE;
        }
    }

    public record Row(String target, String floor, Mark symbol, Arrow arrow, int route) {
        public static final int NO_ROUTE = -1;
        public static final Row EMPTY = new Row("", "", Mark.NONE, Arrow.NONE, NO_ROUTE);

        public Row {
            target = SignText.clean(target, TARGET_LIMIT);
            floor = SignText.clean(floor, FLOOR_LIMIT);
            if (!symbol.isSymbol()) symbol = Mark.NONE;
            route = route == NO_ROUTE ? NO_ROUTE : route & 0xFFFFFF;
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putString("Target", target);
            tag.putString("Floor", floor);
            tag.putByte("Symbol", (byte) symbol.ordinal());
            tag.putByte("Arrow", (byte) arrow.ordinal());
            if (route != NO_ROUTE) tag.putInt("Route", route);
            return tag;
        }

        static Row load(CompoundTag tag) {
            return new Row(tag.getString("Target"), tag.getString("Floor"), Mark.fromId(tag.getByte("Symbol")),
                    Arrow.fromId(tag.getByte("Arrow")), tag.contains("Route", Tag.TAG_INT) ? tag.getInt("Route") : NO_ROUTE);
        }
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(title, TITLE_LIMIT * 2);
        buf.writeUtf(location, LOCATION_LIMIT * 2);
        buf.writeByte(rows.size());
        for (Row row : rows) {
            buf.writeUtf(row.target(), TARGET_LIMIT * 2);
            buf.writeUtf(row.floor(), FLOOR_LIMIT * 2);
            buf.writeByte(row.symbol().ordinal());
            buf.writeByte(row.arrow().ordinal());
            buf.writeInt(row.route());
        }
    }

    public static FacilityDirectoryDesign read(FriendlyByteBuf buf) {
        String title = buf.readUtf(TITLE_LIMIT * 2);
        String location = buf.readUtf(LOCATION_LIMIT * 2);
        int count = buf.readUnsignedByte();
        if (count > MAX_ROWS) throw new IllegalArgumentException("Too many directory rows");
        var rows = new ArrayList<Row>(count);
        for (int i = 0; i < count; i++) {
            rows.add(new Row(buf.readUtf(TARGET_LIMIT * 2), buf.readUtf(FLOOR_LIMIT * 2),
                    Mark.fromId(buf.readUnsignedByte()), Arrow.fromId(buf.readUnsignedByte()), buf.readInt()));
        }
        return new FacilityDirectoryDesign(title, location, rows);
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("Title", title);
        tag.putString("Location", location);
        var entries = new ListTag();
        for (Row row : rows) entries.add(row.save());
        tag.put("Rows", entries);
        return tag;
    }

    public static FacilityDirectoryDesign load(CompoundTag tag) {
        ListTag entries = tag.getList("Rows", Tag.TAG_COMPOUND);
        var rows = new ArrayList<Row>();
        for (int i = 0; i < Math.min(entries.size(), MAX_ROWS); i++) rows.add(Row.load(entries.getCompound(i)));
        return new FacilityDirectoryDesign(tag.getString("Title"), tag.getString("Location"), rows);
    }
}
