package com.boran.signbuilder.block;

import com.boran.signbuilder.block.entity.StorefrontSignEntity;
import com.boran.signbuilder.client.ClientHooks;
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
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import java.util.List;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class StorefrontSignBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty HANGING = BooleanProperty.create("hanging");
    public static final EnumProperty<Kind> KIND = EnumProperty.create("shape", Kind.class);
    public static final float THICKNESS = 0.10F;
    public static final float CENTER_Y = 0.46F;

    public enum Kind implements StringRepresentable {
        ROUND(0.34F, 0.34F), SQUARE(0.33F, 0.33F), RECTANGLE(0.40F, 0.255F),
        CAPSULE(0.425F, 0.235F), SHIELD(0.35F, 0.37F), DIAMOND(0.37F, 0.37F), OCTAGON(0.36F, 0.34F);

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Kind fromId(int id) {
            return id >= 0 && id < values().length ? values()[id] : ROUND;
        }

        public float halfWidthAt(float y) {
            float v = Math.min(1F, Math.abs(y));
            return switch (this) {
                case ROUND -> halfWidth * (float) Math.sqrt(1 - v * v);
                case CAPSULE -> halfWidth - halfHeight + halfHeight * (float) Math.sqrt(1 - v * v);
                case SHIELD -> halfWidth * (y < -0.2F ? Math.max(0, (y + 1F) / 0.8F)
                        : y > 0.65F ? 1F - (y - 0.65F) * 0.78F : 1F);
                case DIAMOND -> halfWidth * (1 - v);
                case OCTAGON -> halfWidth * (1F - Math.max(0, v - 0.46F));
                default -> halfWidth;
            };
        }

        public float mountHeight(float offset) {
            for (int n = 24; n >= 0; n--) {
                float y = n / 24F;
                if (halfWidthAt(y) >= offset) return CENTER_Y + halfHeight * y;
            }
            return CENTER_Y;
        }

        public final float halfWidth;
        public final float halfHeight;

        Kind(float halfWidth, float halfHeight) {
            this.halfWidth = halfWidth;
            this.halfHeight = halfHeight;
        }
    }

    private final Kind kind;
    private final VoxelShape[] outlines = new VoxelShape[Kind.values().length * 8];

    public StorefrontSignBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.EAST).setValue(HANGING, false).setValue(KIND, kind));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (boolean hanging : new boolean[]{false, true}) {
                for (Kind shape : Kind.values()) {
                    outlines[index(facing, hanging, shape)] = outline(facing, hanging, shape);
                }
            }
        }
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(props -> new StorefrontSignBlock(props, kind));
    }

    public static float centerX(boolean hanging) { return hanging ? 0.5F : 0.55F; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HANGING, KIND);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction click = context.getClickedFace();
        if (click == Direction.UP) return null;
        boolean hanging = click == Direction.DOWN;
        Direction facing = hanging ? context.getHorizontalDirection().getClockWise() : click;
        BlockState state = defaultBlockState().setValue(FACING, facing).setValue(HANGING, hanging);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    private static Direction support(BlockState state) {
        return state.getValue(HANGING) ? Direction.UP : state.getValue(FACING).getOpposite();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction side = support(state);
        BlockPos backing = pos.relative(side);
        return level.getBlockState(backing).isFaceSturdy(level, backing, side.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == support(state) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlines[index(state.getValue(FACING), state.getValue(HANGING), state.getValue(KIND))];
    }

    private static int index(Direction facing, boolean hanging, Kind kind) {
        return kind.ordinal() * 8 + facing.get2DDataValue() * 2 + (hanging ? 1 : 0);
    }

    private VoxelShape outline(Direction facing, boolean hanging, Kind kind) {
        float center = centerX(hanging);
        VoxelShape shape = Shapes.empty();
        int rows = kind == Kind.SQUARE || kind == Kind.RECTANGLE ? 1 : 16;
        for (int row = 0; row < rows; row++) {
            float bottom = -1F + row * 2F / rows;
            float top = -1F + (row + 1) * 2F / rows;
            double width = Math.max(kind.halfWidthAt(bottom), kind.halfWidthAt(top));
            if (bottom <= 0 && top >= 0) width = kind.halfWidth;
            shape = Shapes.or(shape, rotatedBox(facing, center - width, CENTER_Y + bottom * kind.halfHeight,
                    0.5 - THICKNESS / 2, center + width, CENTER_Y + top * kind.halfHeight, 0.5 + THICKNESS / 2));
        }
        for (int side : new int[]{-1, 1}) {
            if (hanging) {
                float x = center + side * 0.16F;
                shape = Shapes.or(shape, rotatedBox(facing, x - 0.038, kind.mountHeight(0.16F) - 0.016F, 0.46, x + 0.038, 1, 0.54));
            } else {
                float y = CENTER_Y + side * 0.14F;
                shape = Shapes.or(shape, rotatedBox(facing, 0, y - 0.032, 0.461, center - kind.halfWidthAt(side * 0.14F / kind.halfHeight) + 0.075F,
                        y + 0.032, 0.539));
            }
        }
        if (!hanging) shape = Shapes.or(shape, rotatedBox(facing, 0, 0.26, 0.414, 0.035, 0.66, 0.586));
        return shape;
    }

    private static VoxelShape rotatedBox(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (facing) {
            case SOUTH -> Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2);
            case WEST -> Shapes.box(1 - x2, y1, 1 - z2, 1 - x1, y2, 1 - z1);
            case NORTH -> Shapes.box(z1, y1, 1 - x2, z2, y2, 1 - x1);
            default -> Shapes.box(x1, y1, z1, x2, y2, z2);
        };
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var drops = super.getDrops(state, params);
        if (SilkSignDrop.preserve(drops, params, ModBlocks.STOREFRONT_ROUND_ITEM.get())) {
            for (ItemStack drop : drops) {
                if (drop.is(ModBlocks.STOREFRONT_ROUND_ITEM.get())) {
                    drop.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(KIND, state));
                    var kind = state.getValue(KIND);
                    if (kind != Kind.ROUND) drop.set(DataComponents.CUSTOM_MODEL_DATA,
                            new net.minecraft.world.item.component.CustomModelData(kind.ordinal()));
                }
            }
        }
        return drops;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StorefrontSignEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !level.mayInteract(player, pos)
                || !(level.getBlockEntity(pos) instanceof StorefrontSignEntity sign)) return InteractionResult.PASS;
        Direction front = state.getValue(FACING).getClockWise();
        boolean rear = (player.getX() - pos.getX() - 0.5) * front.getStepX()
                + (player.getZ() - pos.getZ() - 0.5) * front.getStepZ() < 0;
        if (level.isClientSide()) EnvExecutor.runInEnv(Env.CLIENT, () -> () -> ClientHooks.openStorefrontSign(sign, rear));
        return InteractionResult.SUCCESS;
    }
}
