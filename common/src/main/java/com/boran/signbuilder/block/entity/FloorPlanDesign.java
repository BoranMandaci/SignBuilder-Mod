package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.util.SignText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record FloorPlanDesign(String heading, String floor, List<Feature> features, Point marker,
                                  int markerDirection, int rotation) {
    public static final int GRID = 64;
    public static final int DEFAULT_SYMBOL_SIZE = 2;
    public static final int TEXT_LIMIT = 28;
    public static final int LIMIT = 160;
    public static final FloorPlanDesign EMPTY = new FloorPlanDesign("", "", List.of(), null, 0, 0);

    public FloorPlanDesign {
        heading = SignText.clean(heading, TEXT_LIMIT);
        floor = SignText.clean(floor, TEXT_LIMIT);
        features = List.copyOf(features.subList(0, Math.min(features.size(), LIMIT)));
        markerDirection &= 3;
        rotation &= 3;
    }

    public record Point(int x, int y) {
        public Point {
            x = net.minecraft.util.Mth.clamp(x, 0, GRID - 1);
            y = net.minecraft.util.Mth.clamp(y, 0, GRID - 1);
        }

        public Point rotate(int turns) {
            return switch (turns & 3) {
                case 1 -> new Point(GRID - 1 - y, x);
                case 2 -> new Point(GRID - 1 - x, GRID - 1 - y);
                case 3 -> new Point(y, GRID - 1 - x);
                default -> this;
            };
        }

        int pack() { return x + y * GRID; }
        static Point unpack(int packed, boolean legacy) {
            int side = legacy ? 32 : GRID;
            return new Point(packed % side, (packed / side) % side);
        }

        Point expanded() { return new Point(x * 2 + 1, y * 2 + 1); }
    }

    public enum Kind {
        ROOM, CORRIDOR, DOOR, ROUTE, SYMBOL, STAIR;
        private static final Kind[] VALUES = values();
        static Kind fromId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : ROOM; }
    }

    public record Feature(Kind kind, Point start, Point end, int rgb, String label, Mark mark, boolean vertical, int symbolSize) {
        public Feature {
            rgb &= 0xFFFFFF;
            symbolSize = kind == Kind.SYMBOL ? net.minecraft.util.Mth.clamp(symbolSize, 1, 3) : DEFAULT_SYMBOL_SIZE;
            label = SignText.clean(label, TEXT_LIMIT);
            if (!mark.isSymbol()) mark = Mark.NONE;
            if (kind == Kind.DOOR || kind == Kind.SYMBOL) end = start;
        }

        public Feature(Kind kind, Point start, Point end, int rgb, String label, Mark mark, boolean vertical) {
            this(kind, start, end, rgb, label, mark, vertical, DEFAULT_SYMBOL_SIZE);
        }

        public Feature style(int color, String text, Mark symbol, boolean upright, int size) {
            return new Feature(kind, start, end, color, text, symbol, upright, size);
        }

        Feature expanded() {
            if (kind != Kind.ROOM) return new Feature(kind, start.expanded(), end.expanded(), rgb, label, mark, vertical, symbolSize);
            var min = new Point(Math.min(start.x, end.x) * 2, Math.min(start.y, end.y) * 2);
            var max = new Point(Math.max(start.x, end.x) * 2 + 1, Math.max(start.y, end.y) * 2 + 1);
            return new Feature(kind, min, max, rgb, label, mark, vertical, symbolSize);
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putByte("Type", (byte) kind.ordinal());
            tag.putShort("Start", (short) start.pack());
            tag.putShort("End", (short) end.pack());
            tag.putInt("Color", rgb);
            tag.putString("Label", label);
            tag.putByte("Symbol", (byte) mark.ordinal());
            tag.putBoolean("Vertical", vertical);
            if (kind == Kind.SYMBOL) tag.putByte("Size", (byte) symbolSize);
            return tag;
        }

        static Feature load(CompoundTag tag, boolean legacy) {
            var feature = new Feature(Kind.fromId(tag.getByte("Type")), Point.unpack(tag.getShort("Start"), legacy),
                    Point.unpack(tag.getShort("End"), legacy), tag.getInt("Color"), tag.getString("Label"),
                    Mark.fromId(tag.getByte("Symbol")), tag.getBoolean("Vertical"),
                    tag.contains("Size") ? tag.getByte("Size") : DEFAULT_SYMBOL_SIZE);
            return legacy ? feature.expanded() : feature;
        }
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("Grid", GRID);
        tag.putString("Heading", heading);
        tag.putString("Floor", floor);
        var entries = new ListTag();
        for (Feature feature : features) entries.add(feature.save());
        tag.put("Features", entries);
        tag.putShort("Marker", (short) (marker == null ? -1 : marker.pack()));
        tag.putByte("Direction", (byte) markerDirection);
        tag.putByte("Rotation", (byte) rotation);
        return tag;
    }

    public static FloorPlanDesign load(CompoundTag tag) {
        var entries = tag.getList("Features", Tag.TAG_COMPOUND);
        var features = new ArrayList<Feature>();
        boolean legacy = tag.getInt("Grid") < GRID;
        for (int i = 0; i < Math.min(entries.size(), LIMIT); i++) features.add(Feature.load(entries.getCompound(i), legacy));
        return new FloorPlanDesign(tag.getString("Heading"), tag.getString("Floor"), features,
                marker(tag.contains("Marker") ? tag.getShort("Marker") : -1, legacy),
                tag.getByte("Direction"), tag.getByte("Rotation"));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(heading, TEXT_LIMIT * 2);
        buf.writeUtf(floor, TEXT_LIMIT * 2);
        buf.writeVarInt(features.size());
        for (Feature f : features) {
            buf.writeByte(f.kind.ordinal());
            buf.writeShort(f.start.pack());
            buf.writeShort(f.end.pack());
            buf.writeMedium(f.rgb);
            buf.writeUtf(f.label, TEXT_LIMIT * 2);
            buf.writeByte(f.mark.ordinal());
            buf.writeBoolean(f.vertical);
            buf.writeByte(f.symbolSize);
        }
        buf.writeShort(marker == null ? -1 : marker.pack());
        buf.writeByte(markerDirection);
        buf.writeByte(rotation);
    }

    public static FloorPlanDesign read(FriendlyByteBuf buf) {
        return read(buf, false);
    }

    public static FloorPlanDesign readLegacy(FriendlyByteBuf buf) {
        return read(buf, true);
    }

    private static FloorPlanDesign read(FriendlyByteBuf buf, boolean legacy) {
        String heading = buf.readUtf(TEXT_LIMIT * 2);
        String floor = buf.readUtf(TEXT_LIMIT * 2);
        int count = buf.readVarInt();
        if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Invalid map feature count");
        var features = new ArrayList<Feature>(count);
        for (int i = 0; i < count; i++) {
            var feature = new Feature(Kind.fromId(buf.readUnsignedByte()), Point.unpack(buf.readUnsignedShort(), legacy),
                    Point.unpack(buf.readUnsignedShort(), legacy), buf.readUnsignedMedium(), buf.readUtf(TEXT_LIMIT * 2),
                    Mark.fromId(buf.readUnsignedByte()), buf.readBoolean(), legacy ? DEFAULT_SYMBOL_SIZE : buf.readUnsignedByte());
            features.add(legacy ? feature.expanded() : feature);
        }
        int marker = buf.readShort();
        return new FloorPlanDesign(heading, floor, features, marker(marker, legacy),
                buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    private static Point marker(int value, boolean legacy) {
        if (value < 0) return null;
        Point point = Point.unpack(value, legacy);
        return legacy ? point.expanded() : point;
    }
}
