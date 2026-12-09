package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.util.SignText;
import com.boran.signbuilder.block.FloorGuideBlock;
import com.boran.signbuilder.block.FloorGuideSurface;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FloorGuideEntity extends BlockEntity {
    public static final int TEXT_LIMIT = 32;
    public static final int MAX_LANES = 3;
    private static final int[] NEIGHBOR_Y_OFFSETS = {0, -1, 1};
    private static final int MAX_RECOLOR = 4096;
    private final Lane[] lanes = { Lane.empty(0), Lane.empty(1), Lane.empty(2) };
    private int laneCount = 1;
    private Direction.Axis axis = Direction.Axis.Z;
    private boolean loadedDesign;
    static final String SURFACE_MOUNTED = "SurfaceMounted";
    private boolean surfaceMounted;

    public record Lane(String text, int lineColor, int textColor, Direction direction, Mark mark, int arrows, int exits) {
        public Lane {
            text = SignText.clean(text, TEXT_LIMIT);
            lineColor &= 0xFFFFFF;
            textColor &= 0xFFFFFF;
            direction = direction.getAxis().isHorizontal() ? direction : Direction.NORTH;
            mark = mark.isSymbol() ? mark : Mark.NONE;
            arrows &= 15;
            exits &= 15;
        }

        static Lane empty(int lane) {
            DyeColor dye = switch (lane) { case 1 -> DyeColor.YELLOW; case 2 -> DyeColor.RED; default -> DyeColor.BLUE; };
            return new Lane("", dye.getTextureDiffuseColor(), 0xFFFFFF, Direction.NORTH, Mark.NONE, 0, 0);
        }

        public Lane withLineColor(int color) { return new Lane(text, color, textColor, direction, mark, arrows, exits); }

        public Lane withDirection(Direction facing) { return new Lane(text, lineColor, textColor, facing, mark, arrows, exits); }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("LineColor", lineColor);
            tag.putInt("TextColor", textColor);
            tag.putByte("Direction", (byte) direction.get2DDataValue());
            tag.putString("Text", text);
            tag.putInt("Mark", mark.ordinal());
            tag.putByte("Arrows", (byte) arrows);
            tag.putByte("Exits", (byte) exits);
            return tag;
        }

        static Lane load(CompoundTag tag, int index, boolean legacyPalette) {
            Lane defaults = empty(index);
            int color = tag.contains("LineColor") ? tag.getInt("LineColor") : defaults.lineColor;
            if (legacyPalette) color = switch (color) {
                case 0x3BA8D6 -> empty(0).lineColor;
                case 0xE8B943 -> empty(1).lineColor;
                case 0xC34B50 -> empty(2).lineColor;
                default -> color;
            };
            return new Lane(tag.getString("Text"), color,
                    tag.contains("TextColor") ? tag.getInt("TextColor") : defaults.textColor,
                    tag.contains("Direction") ? Direction.from2DDataValue(tag.getByte("Direction")) : defaults.direction,
                    Mark.fromId(tag.getInt("Mark")), tag.getByte("Arrows"), tag.getByte("Exits"));
        }
    }

    public FloorGuideEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLOOR_GUIDE.get(), pos, state);
        Direction facing = state.getValue(FloorGuideBlock.FACING);
        axis = facing.getAxis();
        for (int i = 0; i < lanes.length; i++) lanes[i] = lanes[i].withDirection(facing);
    }

    public Lane lane(int index) { return lanes[index]; }
    public int laneCount() { return laneCount; }
    public Direction.Axis axis() {
        Direction uphill = surface().uphill();
        return uphill == null ? axis : uphill.getAxis();
    }
    public boolean isSurfaceMounted() { return surfaceMounted; }
    void mountOnSurface() { surfaceMounted = true; }

    public FloorGuideSurface surface() {
        return surfaceMounted && level != null ? FloorGuideSurface.fromSupport(level.getBlockState(worldPosition))
                : FloorGuideSurface.FLAT;
    }
    public boolean hasLoadedDesign() { return loadedDesign; }
    public static int bit(Direction direction) { return 1 << direction.get2DDataValue(); }

    public static final float LANE_SPACING = 0.256F;
    public record Link(Direction side, float cross, FloorGuideEntity neighbor, int neighborLane, float trim, int stepDown) {}
    record EdgeSlot(float cross, int neighborLane) {}
    private record LaneRef(FloorGuideEntity guide, int lane) {}

    public List<Link> links(int index) {
        return links(index, lanes, laneCount);
    }

    public List<Link> links(int index, Lane[] layout, int count) {
        List<Link> links = new ArrayList<>(4);
        Lane lane = layout[index];
        FloorGuideSurface surface = surface();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!surface.allows(side) || !offers(lane, side)) continue;
            FloorGuideEntity adjacent = adjacent(side, surface);
            if (adjacent != null) {
                FloorGuideEntity back = adjacent.adjacent(side.getOpposite(), adjacent.surface());
                if (back == null || !worldPosition.equals(back.worldPosition)) adjacent = null;
            }
            Link link = matchEdge(index, side, layout, count, adjacent);
            if (link != null) links.add(link);
            else if (lane.exits != 0) links.add(unconnected(side, index, count, adjacent != null));
        }
        if (links.size() == 1 && lane.exits == 0) {
            Direction end = links.getFirst().side.getOpposite();
            links.add(unconnected(end, index, count, adjacent(end, surface) != null));
        }
        if (links.isEmpty()) {
            Direction.Axis fallback = count == 1 && surface.uphill() == null ? lane.direction.getAxis() : axis();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (side.getAxis() == fallback) {
                    links.add(unconnected(side, index, count, adjacent(side, surface) != null));
                }
            }
        }
        return links;
    }

    private Link unconnected(Direction side, int index, int count, boolean occupied) {
        return new Link(side, cross(index, count, axis(), side), null, -1, occupied ? 0.1F : 0, 0);
    }

    private Link matchEdge(int index, Direction side, Lane[] layout, int count, FloorGuideEntity next) {
        if (next == null) return null;
        // Both endpoints use the west or north tile's ordering to compute the same block-edge coordinates.
        boolean forward = side == Direction.EAST || side == Direction.SOUTH;
        Direction out = forward ? side : side.getOpposite();
        EdgeSlot slot = forward ? edgeSlot(layout, count, axis(), next.lanes, next.laneCount, next.axis(), out, index, true)
                : edgeSlot(next.lanes, next.laneCount, next.axis(), layout, count, axis(), out, index, false);
        int stepDown = edgeHeight(side) - next.edgeHeight(side.getOpposite());
        return slot == null ? null : new Link(side, slot.cross, next, slot.neighborLane, 0, stepDown);
    }

    static EdgeSlot edgeSlot(Lane[] first, int firstCount, Direction.Axis firstAxis,
                             Lane[] second, int secondCount, Direction.Axis secondAxis,
                             Direction out, int index, boolean forward) {
        // Straight reductions keep the wider group's slots. A turn meets the side run at its own lane positions.
        boolean firstOwnsSlots = firstCount >= secondCount;
        int used = 0;
        for (int left = 0; left < firstCount; left++) {
            Lane origin = first[left];
            if (!offers(origin, out)) continue;
            for (int right = 0; right < secondCount; right++) {
                Lane destination = second[right];
                if ((used & (1 << right)) != 0 || !offers(destination, out.getOpposite())
                        || origin.lineColor != destination.lineColor) continue;
                if (index == (forward ? left : right)) {
                    float offset = firstOwnsSlots
                            ? edgeCross(left, firstCount, firstAxis, right, secondCount, secondAxis, out)
                            : edgeCross(right, secondCount, secondAxis, left, firstCount, firstAxis, out.getOpposite());
                    return new EdgeSlot(offset, forward ? right : left);
                }
                used |= 1 << right;
                break;
            }
        }
        return null;
    }

    private static float edgeCross(int ownerLane, int ownerCount, Direction.Axis ownerAxis,
                                   int neighborLane, int neighborCount, Direction.Axis neighborAxis, Direction side) {
        if (side.getAxis() != ownerAxis && (neighborCount == 1 || side.getAxis() == neighborAxis)) {
            return cross(neighborLane, neighborCount, side.getAxis(), side.getOpposite());
        }
        return cross(ownerLane, ownerCount, ownerAxis, side);
    }

    private static boolean offers(Lane lane, Direction side) {
        return lane.exits == 0 || (lane.exits & bit(side)) != 0;
    }

    private static float cross(int index, int count, Direction.Axis axis, Direction side) {
        // Opposite side branches mirror their lane order. Straight edges keep world-space order.
        if (side.getAxis() != axis && side.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            index = count - 1 - index;
        }
        return 0.5F + (index - (count - 1) / 2F) * LANE_SPACING;
    }

    public void adjustLaneCount(int delta) {
        int next = Math.clamp(laneCount + delta, 1, MAX_LANES);
        if (next == laneCount) return;
        laneCount = next;
        sync();
    }

    public boolean edit(ServerPlayer player, List<Lane> edits, int count, int recolorMask) {
        if (edits.size() != MAX_LANES || count < 1 || count > MAX_LANES) return false;
        var recolors = new ArrayList<Set<LaneRef>>(MAX_LANES);
        for (int lane = 0; lane < MAX_LANES; lane++) {
            Set<LaneRef> path = Set.of();
            if (count == laneCount && lane < count
                    && (recolorMask & (1 << lane)) != 0 && edits.get(lane).lineColor != lanes[lane].lineColor) {
                path = recolorTargets(player, lane);
                if (path == null) return false;
            }
            recolors.add(path);
        }
        Set<FloorGuideEntity> changes = new HashSet<>();
        for (int lane = 0; lane < MAX_LANES; lane++) {
            Lane edit = edits.get(lane);
            for (LaneRef target : recolors.get(lane)) {
                if (target.guide == this) continue;
                target.guide.lanes[target.lane] = target.guide.lanes[target.lane].withLineColor(edit.lineColor);
                changes.add(target.guide);
            }
        }
        for (int lane = 0; lane < MAX_LANES; lane++) lanes[lane] = edits.get(lane).withDirection(lanes[lane].direction);
        laneCount = count;
        changes.add(this);
        changes.forEach(FloorGuideEntity::sync);
        return true;
    }

    private Set<LaneRef> recolorTargets(ServerPlayer player, int lane) {
        var pending = new ArrayDeque<LaneRef>();
        var connected = new HashSet<LaneRef>();
        var first = new LaneRef(this, lane);
        pending.add(first);
        connected.add(first);
        while (!pending.isEmpty()) {
            LaneRef current = pending.removeFirst();
            for (Link link : current.guide.links(current.lane)) {
                if (link.neighbor == null) continue;
                var next = new LaneRef(link.neighbor, link.neighborLane);
                if (connected.contains(next)) continue;
                if (connected.size() >= MAX_RECOLOR || !player.serverLevel().mayInteract(player, next.guide.worldPosition)) return null;
                connected.add(next);
                pending.add(next);
            }
        }
        return connected;
    }

    private int edgeHeight(Direction side) {
        return worldPosition.getY() * 2 + surface().edge(side);
    }

    private FloorGuideEntity adjacent(Direction side, FloorGuideSurface surface) {
        BlockPos pos = worldPosition.relative(side);
        int edgeHeight = surface.edge(side);
        int height = worldPosition.getY() * 2 + edgeHeight;
        Direction opposite = side.getOpposite();
        FloorGuideEntity best = null;
        int bestDistance = 2;
        for (int dy : NEIGHBOR_Y_OFFSETS) {
            if ((dy < 0 && edgeHeight == 2) || (dy > 0 && edgeHeight == 0)) continue;
            FloorGuideEntity candidate = at(level, pos.offset(0, dy, 0));
            if (candidate == null) continue;
            FloorGuideSurface candidateSurface = candidate.surface();
            if (!candidateSurface.allows(opposite) || (candidate.isSurfaceMounted() && candidateSurface == FloorGuideSurface.FLAT)) continue;
            int distance = Math.abs(candidate.worldPosition.getY() * 2 + candidateSurface.edge(opposite) - height);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
                if (distance == 0) break;
            }
        }
        return best;
    }

    public static FloorGuideEntity at(Level level, BlockPos pos) {
        if (level == null || !level.hasChunkAt(pos)) return null;
        FloorGuideEntity guide = level.getBlockEntity(pos) instanceof FloorGuideEntity found ? found : null;
        if (guide != null && (!level.isClientSide() || guide.hasLoadedDesign())) return guide;
        if (level instanceof net.minecraft.server.level.ServerLevel server) return CoveredFloorGuides.lookup(server, pos);
        FloorGuideEntity covered = level.isClientSide() ? com.boran.signbuilder.client.ClientHooks.coveredFloorGuide(level, pos) : null;
        return covered == null ? guide : covered;
    }

    private void sync() {
        if (level instanceof net.minecraft.server.level.ServerLevel server && server.getBlockEntity(worldPosition) != this) {
            CoveredFloorGuides.sync(server, this);
            return;
        }
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        var list = new ListTag();
        for (Lane lane : lanes) list.add(lane.save());
        tag.put("Lanes", list);
        tag.putByte("LaneCount", (byte) laneCount);
        tag.putBoolean("VanillaDyes", true);
        tag.putBoolean("EastWest", axis == Direction.Axis.X);
        if (surfaceMounted) tag.putBoolean(SURFACE_MOUNTED, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        loadedDesign = true;
        surfaceMounted = tag.getBoolean(SURFACE_MOUNTED);
        ListTag list = tag.getList("Lanes", Tag.TAG_COMPOUND);
        boolean legacyPalette = !tag.getBoolean("VanillaDyes");
        if (list.isEmpty()) {
            lanes[0] = Lane.load(tag, 0, legacyPalette);
            for (int i = 1; i < MAX_LANES; i++) lanes[i] = Lane.empty(i);
            laneCount = 1;
            axis = lanes[0].direction.getAxis();
            return;
        }
        for (int i = 0; i < MAX_LANES; i++) lanes[i] = i < list.size() ? Lane.load(list.getCompound(i), i, legacyPalette) : Lane.empty(i);
        laneCount = Math.clamp(tag.getByte("LaneCount"), 1, MAX_LANES);
        axis = tag.getBoolean("EastWest") ? Direction.Axis.X : Direction.Axis.Z;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
