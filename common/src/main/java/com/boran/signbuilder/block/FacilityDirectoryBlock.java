package com.boran.signbuilder.block;

import com.boran.signbuilder.block.entity.FacilityDirectoryEntity;
import com.boran.signbuilder.client.ClientHooks;
import com.mojang.serialization.MapCodec;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public class FacilityDirectoryBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<FacilityDirectoryBlock> CODEC = simpleCodec(FacilityDirectoryBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final String SAVED_TALL = "SavedTallDirectory";
    public static final int HORIZONTAL_HEIGHT = 84; // Render units per block: 128.
    private static final VoxelShape[][] SHAPES = new VoxelShape[Part.values().length][4];

    public enum Part implements StringRepresentable {
        SINGLE("single", 0, 0, false, false), BASE("base", 0, 0, false, true), TOP("top", 0, 1, false, true),
        WIDE("wide", 0, 0, true, false), WIDE_RIGHT("wide_right", 1, 0, true, false),
        LOWER_LEFT("lower_left", 0, 0, true, true), LOWER_RIGHT("lower_right", 1, 0, true, true),
        UPPER_LEFT("upper_left", 0, 1, true, true), UPPER_RIGHT("upper_right", 1, 1, true, true),
        MAP_BOTTOM_LEFT("map_bottom_left", 0, 0, true, true), MAP_BOTTOM_MIDDLE("map_bottom_middle", 1, 0, true, true),
        MAP_BOTTOM_RIGHT("map_bottom_right", 2, 0, true, true), MAP_TOP_LEFT("map_top_left", 0, 1, true, true),
        MAP_TOP_MIDDLE("map_top_middle", 1, 1, true, true), MAP_TOP_RIGHT("map_top_right", 2, 1, true, true);

        private final String id;
        private final int column;
        private final int row;
        private final boolean wide;
        private final boolean tall;

        Part(String id, int column, int row, boolean wide, boolean tall) {
            this.id = id;
            this.column = column;
            this.row = row;
            this.wide = wide;
            this.tall = tall;
        }

        public boolean wide() { return wide; }
        public boolean tall() { return tall; }
        public boolean extendedMap() { return ordinal() >= MAP_BOTTOM_LEFT.ordinal(); }
        public boolean anchor() { return column == 0 && row == 0; }

        private BlockPos at(BlockPos anchor, Direction facing) {
            return anchor.relative(facing.getCounterClockWise(), column).above(row);
        }

        private BlockPos root(BlockPos pos, Direction facing) {
            return pos.relative(facing.getClockWise(), column).below(row);
        }

        @Override public String getSerializedName() { return id; }
    }

    private static final List<Part> LEGACY_SINGLE = List.of(Part.SINGLE);
    private static final List<Part> LEGACY_TALL = List.of(Part.BASE, Part.TOP);
    private static final List<Part> HORIZONTAL = List.of(Part.WIDE, Part.WIDE_RIGHT);
    private static final List<Part> VERTICAL = List.of(Part.LOWER_LEFT, Part.LOWER_RIGHT, Part.UPPER_LEFT, Part.UPPER_RIGHT);

    private static final List<Part> EXTENDED_MAP = List.of(Part.MAP_BOTTOM_LEFT, Part.MAP_BOTTOM_MIDDLE, Part.MAP_BOTTOM_RIGHT,
            Part.MAP_TOP_LEFT, Part.MAP_TOP_MIDDLE, Part.MAP_TOP_RIGHT);

    static {
        double horizontalHalfHeight = HORIZONTAL_HEIGHT / 16.0;
        for (Part part : Part.values()) {
            double minX = part.column == 0 ? 0.5 : 0;
            double maxX = part.wide && part.column == 0 ? 16 : 15.5;
            if (part.extendedMap()) {
                minX = part.column == 0 ? 4 : 0;
                maxX = part.column == 2 ? 12 : 16;
            }
            double minY = part.tall ? (part.row == 0 ? 1.375 : 0) : 8 - horizontalHalfHeight;
            double maxY = part.tall ? (part.row == 0 ? 16 : 14.625) : 8 + horizontalHalfHeight;
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                SHAPES[part.ordinal()][facing.get2DDataValue()] = switch (facing) {
                    case NORTH -> box(16 - maxX, minY, 14.5, 16 - minX, maxY, 16);
                    case WEST -> box(14.5, minY, minX, 16, maxY, maxX);
                    case EAST -> box(0, minY, 16 - maxX, 1.5, maxY, 16 - minX);
                    default -> box(minX, minY, 0, maxX, maxY, 1.5);
                };
            }
        }
    }

    public FacilityDirectoryBlock(Properties props) {
        this(props, Part.WIDE);
    }

    protected FacilityDirectoryBlock(Properties props, Part initialPart) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(PART, initialPart));
    }

    @Override protected MapCodec<FacilityDirectoryBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        if (!facing.getAxis().isHorizontal()) return null;
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        if (!backed(level, anchor, facing)) return null;
        Part anchorPart = defaultBlockState().getValue(PART);
        if (anchorPart == Part.WIDE && context.getItemInHand().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getBoolean(SAVED_TALL)) anchorPart = Part.LOWER_LEFT;
        for (Part part : footprint(anchorPart)) {
            if (!part.anchor() && !canFill(level, part.at(anchor, facing), facing, context.getPlayer())) return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, anchorPart);
    }

    public boolean placeBoard(BlockPlaceContext context, BlockState state) {
        BlockPos anchor = context.getClickedPos();
        Direction facing = state.getValue(FACING);
        var changes = new ArrayList<Change>();
        for (Part part : footprint(state.getValue(PART))) {
            changes.add(new Change(part.at(anchor, facing), state.setValue(PART, part)));
        }
        return apply(context.getLevel(), changes);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART).ordinal()][state.getValue(FACING).get2DDataValue()];
    }

    private static boolean backed(LevelReader level, BlockPos pos, Direction facing) {
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    private static boolean canFill(Level level, BlockPos pos, Direction facing, Player player) {
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos) && (player == null || level.mayInteract(player, pos))
                && level.getBlockState(pos).isAir() && backed(level, pos, facing);
    }

    private boolean isPart(BlockState state, Direction facing, Part part) {
        return state.is(this) && state.getValue(FACING) == facing && state.getValue(PART) == part;
    }

    private static List<Part> footprint(Part part) {
        if (part.extendedMap()) return EXTENDED_MAP;
        return part.wide ? (part.tall ? VERTICAL : HORIZONTAL) : (part.tall ? LEGACY_TALL : LEGACY_SINGLE);
    }

    public static BlockPos anchor(BlockPos pos, BlockState state) {
        return state.getValue(PART).root(pos, state.getValue(FACING));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        if (!backed(level, pos, facing)) return false;
        BlockPos anchor = anchor(pos, state);
        for (Part part : footprint(state.getValue(PART))) {
            BlockPos slot = part.at(anchor, facing);
            if (!slot.equals(pos) && level.hasChunkAt(slot) && !isPart(level.getBlockState(slot), facing, part)) return false;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction side, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (side != state.getValue(FACING) && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
    }

    public boolean canSetLayout(Level level, BlockPos anchor, BlockState state, Player player, boolean tall) {
        return layoutChanges(level, anchor, state, player, tall ? Part.LOWER_LEFT : Part.WIDE) != null;
    }

    public boolean setLayout(Level level, BlockPos anchor, Player player, boolean tall) {
        return setBoardPart(level, anchor, player, tall ? Part.LOWER_LEFT : Part.WIDE);
    }

    protected boolean setBoardPart(Level level, BlockPos anchor, Player player, Part target) {
        List<Change> changes = layoutChanges(level, anchor, level.getBlockState(anchor), player, target);
        return changes != null && apply(level, changes);
    }

    private List<Change> layoutChanges(Level level, BlockPos anchor, BlockState state, Player player, Part target) {
        if (!state.is(this) || !state.getValue(PART).anchor()) return null;
        Direction facing = state.getValue(FACING);
        List<Part> oldParts = footprint(state.getValue(PART));
        List<Part> newParts = footprint(target);
        var changes = new ArrayList<Change>(4);
        for (Part part : oldParts) {
            BlockPos slot = part.at(anchor, facing);
            if (!level.hasChunkAt(slot) || !level.mayInteract(player, slot)
                    || !isPart(level.getBlockState(slot), facing, part)) return null;
            if (newParts.stream().noneMatch(next -> next.column == part.column && next.row == part.row)) changes.add(new Change(slot, Blocks.AIR.defaultBlockState()));
        }
        for (Part part : newParts) {
            BlockPos slot = part.at(anchor, facing);
            boolean existing = oldParts.stream().anyMatch(old -> old.column == part.column && old.row == part.row);
            if (existing ? !backed(level, slot, facing) : !canFill(level, slot, facing, player)) return null;
            BlockState replacement = state.setValue(PART, part);
            if (level.getBlockState(slot) != replacement) changes.add(new Change(slot, replacement));
        }
        return changes;
    }

    private record Change(BlockPos pos, BlockState state) {}

    private static boolean apply(Level level, List<Change> changes) {
        // Publish a complete footprint before notifying adjacent blocks about shape changes.
        int flags = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;
        var previous = new ArrayList<Change>(changes.size());
        for (Change change : changes) {
            var old = level.getBlockState(change.pos);
            if (!level.setBlock(change.pos, change.state, flags)) {
                for (Change undo : previous) level.setBlock(undo.pos, undo.state, flags);
                return false;
            }
            previous.add(new Change(change.pos, old));
        }
        for (Change change : changes) {
            level.updateNeighborsAt(change.pos, change.state.getBlock());
            change.state.updateNeighbourShapes(level, change.pos, UPDATE_CLIENTS);
        }
        return true;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var drops = super.getDrops(state, params);
        Part part = state.getValue(PART);
        if (SilkSignDrop.preserve(drops, params, asItem())
                && defaultBlockState().getValue(PART) == Part.WIDE && (part == Part.LOWER_LEFT || part == Part.BASE)) {
            for (ItemStack drop : drops) {
                if (drop.is(asItem())) CustomData.update(DataComponents.CUSTOM_DATA, drop, tag -> tag.putBoolean(SAVED_TALL, true));
            }
        }
        return drops;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !state.getValue(PART).anchor()) {
            BlockPos root = anchor(pos, state);
            BlockState rootState = level.getBlockState(root);
            if (rootState.is(this) && rootState.getValue(PART).anchor() && level.mayInteract(player, root)
                    && rootState.getValue(FACING) == state.getValue(FACING)) {
                var entity = level.getBlockEntity(root);
                if (level.destroyBlock(root, false, player) && !player.isCreative()) {
                    Block.dropResources(rootState, level, root, entity, player, player.getMainHandItem());
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART).anchor() ? new FacilityDirectoryEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos anchor = anchor(pos, state);
        if (!player.mayBuild() || !level.mayInteract(player, pos) || !level.mayInteract(player, anchor)
                || !(level.getBlockEntity(anchor) instanceof FacilityDirectoryEntity directory)) return InteractionResult.PASS;
        if (level.isClientSide()) EnvExecutor.runInEnv(Env.CLIENT, () -> () -> ClientHooks.openFacilityDirectory(directory));
        return InteractionResult.SUCCESS;
    }
}
