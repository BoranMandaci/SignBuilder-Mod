package com.boran.signbuilder.block;

import com.boran.signbuilder.item.BackplateItem;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create("signbuilder", Registries.BLOCK);
    public static final DeferredRegister<Item> BLOCK_ITEMS = DeferredRegister.create("signbuilder", Registries.ITEM);

    public static final List<RegistrySupplier<Block>> ALL_SIGN_BLOCKS = new ArrayList<>();
    public static final List<RegistrySupplier<Item>> LETTER_ITEMS = new ArrayList<>();
    public static final List<RegistrySupplier<Item>> NUMBER_ITEMS = new ArrayList<>();
    public static final List<RegistrySupplier<Item>> SYMBOL_ITEMS = new ArrayList<>();

    private static final ThreadLocal<String> CURRENT_REGISTERING_NAME = new ThreadLocal<>();

    private static BlockBehaviour.Properties createLetterProperties() {
        String name = CURRENT_REGISTERING_NAME.get();
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .strength(0.8f)
                .sound(net.minecraft.world.level.block.SoundType.STONE)
                .noOcclusion()
                .lightLevel(state -> {
                    if (!state.hasProperty(LetterBlock.LIGHT_MODE)) return 0;
                    return switch (state.getValue(LetterBlock.LIGHT_MODE)) {
                        case 1 -> 6;
                        case 2 -> 15;
                        default -> 0;
                    };
                });
        if (name != null) {
            props.setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", name)));
        }
        return props;
    }

    public static BlockState getStandardPlacementState(BlockPlaceContext context, BlockState defaultState) {
        Direction clickedFace = context.getClickedFace();
        BlockState state = defaultState;
        if (state.getBlock() instanceof LetterBlock
                && !GlassSignMount.acceptsFace(context.getLevel().getBlockState(context.getClickedPos().relative(clickedFace.getOpposite())), clickedFace)) {
            return null;
        }

        net.minecraft.world.item.component.BlockItemStateProperties stateProps = context.getItemInHand().get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
        if (stateProps != null && state.hasProperty(LetterBlock.MATERIAL)) {
        }
        
        net.minecraft.world.item.component.CustomData beData = context.getItemInHand().get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA);
        if (beData != null) {
            net.minecraft.nbt.CompoundTag beTag = beData.copyTag();
            if (beTag.contains("SavedMaterial") && state.hasProperty(LetterBlock.MATERIAL)) {
                try { state = state.setValue(LetterBlock.MATERIAL, SignMaterial.valueOf(beTag.getString("SavedMaterial").toUpperCase())); } catch (Exception ignored) {}
            }
        }

        if (clickedFace.getAxis() == Direction.Axis.Y) {
            return state.setValue(BlockStateProperties.ATTACH_FACE, clickedFace == Direction.UP ? net.minecraft.world.level.block.state.properties.AttachFace.FLOOR : net.minecraft.world.level.block.state.properties.AttachFace.CEILING)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getCounterClockWise());
        } else {
            return state.setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, clickedFace);
        }
    }

    private static RegistrySupplier<Block> registerLetterBlock(String name, Supplier<Block> supplier) {
        RegistrySupplier<Block> blockReg = BLOCKS.register(name, () -> {
            CURRENT_REGISTERING_NAME.set(name);
            try {
                return supplier.get();
            } finally {
                CURRENT_REGISTERING_NAME.remove();
            }
        });
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("signbuilder", name));
        RegistrySupplier<Item> itemReg = BLOCK_ITEMS.register(name, () -> new BlockItem(blockReg.get(), new Item.Properties().useBlockDescriptionPrefix().setId(itemKey)));

        ALL_SIGN_BLOCKS.add(blockReg);
        if (name.startsWith("letter_")) LETTER_ITEMS.add(itemReg);
        else if (name.startsWith("number_")) NUMBER_ITEMS.add(itemReg);
        else SYMBOL_ITEMS.add(itemReg);

        return blockReg;
    }

    private static RegistrySupplier<Block> createLetterBlock(String name) {
        return createBoundedGlyphBlock(name, 0, 14, 3, 13);
    }

    // Bounds in the unrotated floor model. Its wall model shares the outline and sits one pixel higher.
    private static RegistrySupplier<Block> createBoundedGlyphBlock(String name, double bottom, double top,
                                                                   double left, double right) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8, bottom, left, 11, top, right);
            private final VoxelShape SHAPE_FLOOR_EAST = Block.box(16 - right, bottom, 8, 16 - left, top, 11);
            private final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5, bottom, 16 - right, 8, top, 16 - left);
            private final VoxelShape SHAPE_FLOOR_WEST = Block.box(left, bottom, 5, right, top, 8);
            private final VoxelShape SHAPE_WALL_NORTH = Block.box(16 - right, bottom + 1, 13, 16 - left, top + 1, 16);
            private final VoxelShape SHAPE_WALL_EAST = Block.box(0, bottom + 1, 16 - right, 3, top + 1, 16 - left);
            private final VoxelShape SHAPE_WALL_SOUTH = Block.box(left, bottom + 1, 0, right, top + 1, 3);
            private final VoxelShape SHAPE_WALL_WEST = Block.box(13, bottom + 1, left, 16, top + 1, right);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createCrossBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 13.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 13.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 13.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 13.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 15.0, 14.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 15.0, 14.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 14.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createTallLetterBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 18.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 18.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 13.0, 18.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 13.0, 18.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 13.0, 19.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 13.0, 19.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 19.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 19.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createGTrBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 2.5, 11.0, 19.0, 13.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.5, 8.0, 19.0, 13.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.5, 0.0, 8.0, 13.5, 19.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.5, 0.0, 5.0, 13.5, 19.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.5, 1.0, 13.0, 13.5, 20.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.5, 1.0, 0.0, 13.5, 20.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.5, 3.0, 20.0, 13.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 2.5, 16.0, 20.0, 13.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createOTrBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 18.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 18.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 18.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 18.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 15.0, 19.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 15.0, 19.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 19.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 19.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createCedillaBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 13.0, 16.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 13.0, 16.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, -1.0, 13.0, 13.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, -1.0, 0.0, 13.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, -1.0, 3.0, 3.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, -1.0, 3.0, 16.0, 15.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createEszettBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 14.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 13.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 15.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 13.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 15.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 15.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createAsteriskBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 2.0, 11.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.0, 8.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.0, 0.0, 8.0, 14.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.0, 0.0, 5.0, 14.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.0, 1.0, 13.0, 14.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.0, 1.0, 0.0, 14.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.0, 3.0, 15.0, 14.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 2.0, 16.0, 15.0, 14.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createInfinityBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 9.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 9.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 9.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 9.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 2.0, 13.0, 15.0, 11.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 2.0, 0.0, 15.0, 11.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 2.0, 1.0, 3.0, 11.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 2.0, 1.0, 16.0, 11.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createCheckmarkBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 0.0, 11.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 0.0, 8.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(0.0, 0.0, 8.0, 16.0, 13.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(0.0, 0.0, 5.0, 16.0, 13.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(0.0, 1.0, 13.0, 16.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(0.0, 1.0, 0.0, 16.0, 13.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 0.0, 3.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 0.0, 16.0, 13.0, 16.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createNumber0Block(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 2.0, 11.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.0, 8.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.0, 0.0, 8.0, 14.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.0, 0.0, 5.0, 14.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.0, 1.0, 13.0, 14.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.0, 1.0, 0.0, 14.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.0, 3.0, 15.0, 14.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 2.0, 16.0, 15.0, 14.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createMBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 2.0, 11.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.0, 8.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.0, 0.0, 8.0, 14.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.0, 0.0, 5.0, 14.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.0, 1.0, 13.0, 14.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.0, 1.0, 0.0, 14.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.0, 3.0, 15.0, 14.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 2.0, 16.0, 15.0, 14.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createWBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.5, 11.0, 14.0, 14.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.5, 8.0, 14.0, 14.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.5, 0.0, 8.0, 14.5, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.5, 0.0, 5.0, 14.5, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.5, 1.0, 13.0, 14.5, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.5, 1.0, 0.0, 14.5, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.5, 3.0, 15.0, 14.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.5, 16.0, 15.0, 14.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createYBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.5, 11.0, 14.0, 12.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.5, 8.0, 14.0, 12.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.5, 0.0, 8.0, 12.5, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.5, 0.0, 5.0, 12.5, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.5, 1.0, 13.0, 12.5, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.5, 1.0, 0.0, 12.5, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.5, 3.0, 15.0, 12.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.5, 16.0, 15.0, 12.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createSlashBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 13.0, 16.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 13.0, 16.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 13.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 13.0, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 16.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createBackslashBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 4.0, 11.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 15.0, 12.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 12.0, 15.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(4.0, 0.0, 5.0, 13.0, 15.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 12.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(4.0, 1.0, 0.0, 13.0, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 16.0, 12.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 4.0, 16.0, 16.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createPlusBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 15.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 15.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 15.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 15.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createHeartBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 15.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 15.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 15.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 15.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createMinusBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 5.5, 1.5, 11.5, 8.5, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(4.5, 5.5, 1.0, 8.0, 8.5, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 5.5, 8.0, 15.0, 8.5, 11.5);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 5.5, 4.5, 15.0, 8.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 6.5, 13.0, 15.0, 9.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 6.5, 0.0, 15.0, 9.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 6.5, 1.0, 3.0, 9.5, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 6.5, 1.0, 16.0, 9.5, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createLeftDotBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 3.0, 6.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 10.0, 8.0, 3.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(10.0, 0.0, 8.0, 13.0, 3.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 6.0, 3.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(10.0, 1.0, 13.0, 13.0, 4.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 6.0, 4.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 10.0, 3.0, 4.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 4.0, 6.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createCenterDotBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 6.5, 11.0, 3.0, 9.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 6.5, 8.0, 3.0, 9.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(6.5, 0.0, 8.0, 9.5, 3.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(6.5, 0.0, 5.0, 9.5, 3.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(6.5, 1.0, 13.0, 9.5, 4.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(6.5, 1.0, 0.0, 9.5, 4.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 6.5, 3.0, 4.0, 9.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 6.5, 16.0, 4.0, 9.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createRightDotBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 10.0, 11.0, 3.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 3.0, 6.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 6.0, 3.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(10.0, 0.0, 5.0, 13.0, 3.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 6.0, 4.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(10.0, 1.0, 0.0, 13.0, 4.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 4.0, 6.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 10.0, 16.0, 4.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createCommaBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 4.0, 7.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 9.0, 8.0, 4.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(9.0, 0.0, 8.0, 13.0, 4.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 7.0, 4.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(9.0, 1.0, 13.0, 13.0, 5.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 7.0, 5.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 9.0, 3.0, 5.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 5.0, 7.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createLeftSquareBracketBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 10.0, 11.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 14.0, 6.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 6.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(10.0, 0.0, 5.0, 15.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 6.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(10.0, 1.0, 0.0, 15.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 15.0, 6.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 10.0, 16.0, 15.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createRightSquareBracketBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 14.0, 6.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 10.0, 8.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(10.0, 0.0, 8.0, 15.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 6.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(10.0, 1.0, 13.0, 15.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 6.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 10.0, 3.0, 15.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 15.0, 6.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createStarBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 0.0, 11.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 0.0, 8.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(0.0, 0.0, 8.0, 16.0, 16.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(0.0, 0.0, 5.0, 16.0, 16.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(0.0, 0.0, 13.0, 16.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 0.0, 0.0, 3.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 0.0, 0.0, 16.0, 16.0, 16.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createAmpersandBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 16.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 16.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 16.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 16.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 0.0, 13.0, 15.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 0.0, 0.0, 15.0, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 0.0, 1.0, 3.0, 16.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 0.0, 1.0, 16.0, 16.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createPercentBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 0.5, 11.0, 16.0, 15.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 0.5, 8.0, 16.0, 15.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(0.5, 0.0, 8.0, 15.5, 16.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(0.5, 0.0, 5.0, 15.5, 16.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(0.5, 0.0, 13.0, 15.5, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(0.5, 0.0, 0.0, 15.5, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 0.0, 0.5, 3.0, 16.0, 15.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 0.0, 0.5, 16.0, 16.0, 15.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createDoubleBracketBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.0, 8.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 0.0, 8.0, 15.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 15.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 1.0, 13.0, 15.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 15.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.0, 3.0, 15.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 15.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createHashtagBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 2.0, 11.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.0, 8.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.0, 0.0, 8.0, 14.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.0, 0.0, 5.0, 14.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.0, 1.0, 13.0, 14.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.0, 1.0, 0.0, 14.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.0, 3.0, 15.0, 14.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 2.0, 16.0, 15.0, 14.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createTLBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.0, 11.0, 14.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.0, 8.0, 14.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.0, 0.0, 8.0, 15.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 0.0, 5.0, 14.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.0, 1.0, 13.0, 15.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 1.0, 0.0, 14.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.0, 3.0, 15.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.0, 16.0, 15.0, 14.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createColonBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 3.0, 3.0, 11.0, 12.0, 6.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 3.0, 10.0, 8.0, 12.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(10.0, 3.0, 8.0, 13.0, 12.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 3.0, 5.0, 6.0, 12.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(10.0, 4.0, 13.0, 13.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 4.0, 0.0, 6.0, 13.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 4.0, 10.0, 3.0, 13.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 4.0, 3.0, 16.0, 13.0, 6.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createSemicolonBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 2.0, 2.0, 11.0, 12.0, 6.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 2.0, 10.0, 8.0, 12.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(10.0, 2.0, 8.0, 14.0, 12.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.0, 2.0, 5.0, 6.0, 12.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(10.0, 3.0, 13.0, 14.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.0, 3.0, 0.0, 6.0, 13.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 3.0, 10.0, 3.0, 13.0, 14.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 3.0, 2.0, 16.0, 13.0, 6.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createQuotesBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 10.0, 4.0, 11.0, 14.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 10.0, 3.0, 8.0, 14.0, 12.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 10.0, 8.0, 12.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(4.0, 10.0, 5.0, 13.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 11.0, 13.0, 12.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(4.0, 11.0, 0.0, 13.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 11.0, 3.0, 3.0, 15.0, 12.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 11.0, 4.0, 16.0, 15.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createApostropheBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 10.0, 3.0, 11.0, 14.0, 7.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 10.0, 9.0, 8.0, 14.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(9.0, 10.0, 8.0, 13.0, 14.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 10.0, 5.0, 7.0, 14.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(9.0, 11.0, 13.0, 13.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 11.0, 0.0, 7.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 11.0, 9.0, 3.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 11.0, 3.0, 16.0, 15.0, 7.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createDivideBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 1.0, 1.0, 11.0, 12.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 1.0, 1.0, 8.0, 12.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 1.0, 8.0, 15.0, 12.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 1.0, 5.0, 15.0, 12.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 2.0, 13.0, 15.0, 13.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 2.0, 0.0, 15.0, 13.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 2.0, 1.0, 3.0, 13.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 2.0, 1.0, 16.0, 13.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createQuestionBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 16.0, 14.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.0, 8.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.0, 0.0, 8.0, 13.0, 16.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 14.0, 16.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.0, 0.0, 13.0, 13.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 0.0, 0.0, 14.0, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 0.0, 3.0, 3.0, 16.0, 14.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 0.0, 2.0, 16.0, 16.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createEqualsBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 2.0, 1.0, 11.5, 11.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(4.5, 2.0, 1.0, 8.0, 11.0, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 2.0, 8.0, 15.0, 11.0, 11.5);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 2.0, 4.5, 15.0, 11.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 3.0, 13.0, 15.0, 12.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 3.0, 0.0, 15.0, 12.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 3.0, 1.0, 3.0, 12.0, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 3.0, 1.0, 16.0, 12.0, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createInequalityBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 13.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 13.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 13.0, 13.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 13.0, 13.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 13.0, 15.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 13.0, 15.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 15.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createNoteBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 2.5, 11.0, 14.5, 13.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 2.5, 8.0, 14.5, 13.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(2.5, 0.0, 8.0, 13.5, 14.5, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(2.5, 0.0, 5.0, 13.5, 14.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(2.5, 1.0, 13.0, 13.5, 15.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(2.5, 1.0, 0.0, 13.5, 15.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 2.5, 3.0, 15.5, 13.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 2.5, 16.0, 15.5, 13.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createDoubleNoteBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 0.0, 11.0, 14.5, 16.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 0.0, 8.0, 14.5, 16.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(0.0, 0.0, 8.0, 16.0, 14.5, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(0.0, 0.0, 5.0, 16.0, 14.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(0.0, 1.0, 13.0, 16.0, 15.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(0.0, 1.0, 0.0, 16.0, 15.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 0.0, 3.0, 15.5, 16.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 0.0, 16.0, 15.5, 16.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createSkullBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 0.5, 11.0, 15.5, 15.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 0.5, 8.0, 15.5, 15.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(0.5, 0.0, 8.0, 15.5, 15.5, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(0.5, 0.0, 5.0, 15.5, 15.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(0.5, 0.0, 13.0, 15.5, 15.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(0.5, 0.0, 0.0, 15.5, 15.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 0.0, 0.5, 3.0, 15.5, 15.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 0.0, 0.5, 16.0, 15.5, 15.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createTildeBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 4.5, 1.5, 11.0, 12.0, 14.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 4.5, 1.5, 8.0, 12.0, 14.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.5, 4.5, 8.0, 14.5, 12.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.5, 4.5, 5.0, 14.5, 12.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.5, 5.5, 13.0, 14.5, 12.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.5, 5.5, 0.0, 14.5, 12.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 5.5, 1.5, 3.0, 12.5, 14.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 5.5, 1.5, 16.0, 12.5, 14.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createKeyBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 3.0, 1.0, 11.0, 11.5, 15.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 3.0, 1.0, 8.0, 11.5, 15.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.0, 3.0, 8.0, 15.0, 11.5, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.0, 3.0, 5.0, 15.0, 11.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.0, 3.0, 13.0, 15.0, 11.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.0, 3.0, 0.0, 15.0, 11.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 3.0, 1.0, 3.0, 11.5, 15.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 3.0, 1.0, 16.0, 11.5, 15.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createTrophyBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 1.5, 11.0, 12.5, 14.5);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 1.5, 8.0, 12.5, 14.5);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(1.5, 0.0, 8.0, 14.5, 12.5, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(1.5, 0.0, 5.0, 14.5, 12.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(1.5, 1.0, 13.0, 14.5, 13.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(1.5, 1.0, 0.0, 14.5, 13.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 1.5, 3.0, 13.5, 14.5);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 1.5, 16.0, 13.5, 14.5);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createLightningBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 14.5, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 14.5, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 13.0, 14.5, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 13.0, 14.5, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 13.0, 15.5, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 13.0, 15.5, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 15.5, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 15.5, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    private static RegistrySupplier<Block> createBitcoinBlock(String name) {
        return registerLetterBlock(name, () -> new LetterBlock(createLetterProperties()) {
            private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.0, 11.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 3.0, 8.0, 15.0, 13.0);
            private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(3.0, 0.0, 8.0, 13.0, 15.0, 11.0);
            private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.0, 0.0, 5.0, 13.0, 15.0, 8.0);
            private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(3.0, 1.0, 13.0, 13.0, 16.0, 16.0);
            private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.0, 1.0, 0.0, 13.0, 16.0, 3.0);
            private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 3.0, 3.0, 16.0, 13.0);
            private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.0, 16.0, 16.0, 13.0);
            { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
            @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
                Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                        ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                        : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
                return LetterBlock.calculateHitbox(state, level, pos, baseShape);
            }
        });
    }

    public static final RegistrySupplier<Block> LETTER_A = createLetterBlock("letter_a");
    public static final RegistrySupplier<Block> LETTER_B = createLetterBlock("letter_b");
    public static final RegistrySupplier<Block> LETTER_C = createLetterBlock("letter_c");
    public static final RegistrySupplier<Block> LETTER_D = createLetterBlock("letter_d");
    public static final RegistrySupplier<Block> LETTER_E = createLetterBlock("letter_e");
    public static final RegistrySupplier<Block> LETTER_F = createLetterBlock("letter_f");
    public static final RegistrySupplier<Block> LETTER_G = createLetterBlock("letter_g");
    public static final RegistrySupplier<Block> LETTER_H = createLetterBlock("letter_h");

    public static final RegistrySupplier<Block> LETTER_I = registerLetterBlock("letter_i", () -> new LetterBlock(createLetterProperties()) {
        private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 6.4, 11.0, 14.0, 9.4);
        private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 6.6, 8.0, 14.0, 9.6);
        private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(6.6, 0.0, 8.0, 9.6, 14.0, 11.0);
        private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(6.4, 0.0, 5.0, 9.4, 14.0, 8.0);
        private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(6.6, 1.0, 13.0, 9.6, 15.0, 16.0);
        private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(6.4, 1.0, 0.0, 9.4, 15.0, 3.0);
        private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 6.6, 3.0, 15.0, 9.6);
        private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 6.4, 16.0, 15.0, 9.4);
        { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
            Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                    : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
            return LetterBlock.calculateHitbox(state, level, pos, baseShape);
        }
    });

    public static final RegistrySupplier<Block> LETTER_J = createLetterBlock("letter_j");
    public static final RegistrySupplier<Block> LETTER_K = createLetterBlock("letter_k");
    public static final RegistrySupplier<Block> LETTER_L = createLetterBlock("letter_l");
    public static final RegistrySupplier<Block> LETTER_M = createMBlock("letter_m");
    public static final RegistrySupplier<Block> LETTER_N = createLetterBlock("letter_n");
    public static final RegistrySupplier<Block> LETTER_O = createBoundedGlyphBlock("letter_o", 0, 14, 1, 15);
    public static final RegistrySupplier<Block> LETTER_P = createLetterBlock("letter_p");
    public static final RegistrySupplier<Block> LETTER_Q = createBoundedGlyphBlock("letter_q", 0, 14, 1, 15);
    public static final RegistrySupplier<Block> LETTER_R = createLetterBlock("letter_r");
    public static final RegistrySupplier<Block> LETTER_S = createLetterBlock("letter_s");
    public static final RegistrySupplier<Block> LETTER_T = createLetterBlock("letter_t");
    public static final RegistrySupplier<Block> LETTER_U = createLetterBlock("letter_u");
    public static final RegistrySupplier<Block> LETTER_V = createBoundedGlyphBlock("letter_v", 0, 14, 2, 14);
    public static final RegistrySupplier<Block> LETTER_W = createWBlock("letter_w");
    public static final RegistrySupplier<Block> LETTER_X = createLetterBlock("letter_x");
    public static final RegistrySupplier<Block> LETTER_Y = createYBlock("letter_y");
    public static final RegistrySupplier<Block> LETTER_Z = createLetterBlock("letter_z");

    public static final RegistrySupplier<Block> LETTER_A_DE = createTallLetterBlock("letter_a_de");
    public static final RegistrySupplier<Block> LETTER_ESZETT = createEszettBlock("letter_eszett");
    public static final RegistrySupplier<Block> LETTER_C_TR = createCedillaBlock("letter_c_tr");
    public static final RegistrySupplier<Block> LETTER_G_TR = createGTrBlock("letter_g_tr");
    public static final RegistrySupplier<Block> LETTER_I_TR = registerLetterBlock("letter_i_tr", () -> new LetterBlock(createLetterProperties()) {
        private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 6.5, 11.0, 18.0, 9.5);
        private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 6.5, 8.0, 18.0, 9.5);
        private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(6.5, 0.0, 8.0, 9.5, 18.0, 11.0);
        private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(6.5, 0.0, 5.0, 9.5, 18.0, 8.0);
        private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(6.5, 1.0, 13.0, 9.5, 19.0, 16.0);
        private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(6.5, 1.0, 0.0, 9.5, 19.0, 3.0);
        private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 6.5, 3.0, 19.0, 9.5);
        private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 6.5, 16.0, 19.0, 9.5);
        { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
            Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                    : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
            return LetterBlock.calculateHitbox(state, level, pos, baseShape);
        }
    });
    public static final RegistrySupplier<Block> LETTER_O_TR = createOTrBlock("letter_o_tr");
    public static final RegistrySupplier<Block> LETTER_S_TR = createCedillaBlock("letter_s_tr");
    public static final RegistrySupplier<Block> LETTER_U_TR = createTallLetterBlock("letter_u_tr");

    public static final RegistrySupplier<Block> NUMBER_0 = createNumber0Block("number_0");

    public static final RegistrySupplier<Block> NUMBER_1 = registerLetterBlock("number_1", () -> new LetterBlock(createLetterProperties()) {
        private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 3.5, 11.0, 14.0, 9.5);
        private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 6.5, 8.0, 14.0, 12.5);
        private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(6.5, 0.0, 8.0, 12.5, 14.0, 11.0);
        private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(3.5, 0.0, 5.0, 9.5, 14.0, 8.0);
        private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(6.5, 1.0, 13.0, 12.5, 15.0, 16.0);
        private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(3.5, 1.0, 0.0, 9.5, 15.0, 3.0);
        private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 1.0, 6.5, 3.0, 15.0, 12.5);
        private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 1.0, 3.5, 16.0, 15.0, 9.5);
        { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
            Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                    : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
            return LetterBlock.calculateHitbox(state, level, pos, baseShape);
        }
    });

    public static final RegistrySupplier<Block> NUMBER_2 = createLetterBlock("number_2");
    public static final RegistrySupplier<Block> NUMBER_3 = createLetterBlock("number_3");
    public static final RegistrySupplier<Block> NUMBER_4 = createLetterBlock("number_4");
    public static final RegistrySupplier<Block> NUMBER_5 = createLetterBlock("number_5");
    public static final RegistrySupplier<Block> NUMBER_6 = createLetterBlock("number_6");
    public static final RegistrySupplier<Block> NUMBER_7 = createLetterBlock("number_7");
    public static final RegistrySupplier<Block> NUMBER_8 = createLetterBlock("number_8");
    public static final RegistrySupplier<Block> NUMBER_9 = createLetterBlock("number_9");

    public static final RegistrySupplier<Block> ARROW_UP = createBoundedGlyphBlock("arrow_up", 0, 14, 2, 14);
    public static final RegistrySupplier<Block> ARROW_DOWN = createBoundedGlyphBlock("arrow_down", 0, 14, 2, 14);
    public static final RegistrySupplier<Block> ARROW_LEFT = createBoundedGlyphBlock("arrow_left", 0, 12, 1, 15);
    public static final RegistrySupplier<Block> ARROW_RIGHT = createBoundedGlyphBlock("arrow_right", 0, 12, 1, 15);

    public static final RegistrySupplier<Block> SYMBOL_PLUS = createPlusBlock("symbol_plus");
    public static final RegistrySupplier<Block> SYMBOL_MINUS = createMinusBlock("symbol_minus");
    public static final RegistrySupplier<Block> SYMBOL_HEART = createHeartBlock("symbol_heart");
    public static final RegistrySupplier<Block> SYMBOL_DOT_LEFT = createLeftDotBlock("symbol_dot_left");
    public static final RegistrySupplier<Block> SYMBOL_DOT_CENTER = createCenterDotBlock("symbol_dot_center");
    public static final RegistrySupplier<Block> SYMBOL_DOT_RIGHT = createRightDotBlock("symbol_dot_right");
    public static final RegistrySupplier<Block> SYMBOL_SLASH = createSlashBlock("symbol_slash");
    public static final RegistrySupplier<Block> SYMBOL_COMMA = createCommaBlock("symbol_comma");

    public static final RegistrySupplier<Block> ARROW_LEFT_UP = createBoundedGlyphBlock("arrow_left_up", 0, 14, 1, 15);
    public static final RegistrySupplier<Block> ARROW_RIGHT_UP = createBoundedGlyphBlock("arrow_right_up", 0, 14, 1, 15);
    public static final RegistrySupplier<Block> ARROW_LEFT_DOWN = createBoundedGlyphBlock("arrow_left_down", 0, 14, 1, 15);
    public static final RegistrySupplier<Block> ARROW_RIGHT_DOWN = createBoundedGlyphBlock("arrow_right_down", 0, 14, 1, 15);

    public static final RegistrySupplier<Block> SYMBOL_BRACKET_LEFT = createLeftSquareBracketBlock("symbol_bracket_left");
    public static final RegistrySupplier<Block> SYMBOL_BRACKET_RIGHT = createRightSquareBracketBlock("symbol_bracket_right");
    public static final RegistrySupplier<Block> SYMBOL_BRACKET_DOUBLE = createDoubleBracketBlock("symbol_bracket_double");

    public static final RegistrySupplier<Block> SYMBOL_SQUARE_BRACKET_LEFT = createLeftSquareBracketBlock("symbol_square_bracket_left");
    public static final RegistrySupplier<Block> SYMBOL_SQUARE_BRACKET_RIGHT = createRightSquareBracketBlock("symbol_square_bracket_right");
    public static final RegistrySupplier<Block> SYMBOL_SQUARE_BRACKET_DOUBLE = createDoubleBracketBlock("symbol_square_bracket_double");

    public static final RegistrySupplier<Block> SYMBOL_HASHTAG = createHashtagBlock("symbol_hashtag");
    public static final RegistrySupplier<Block> SYMBOL_EURO = createPlusBlock("symbol_euro");
    public static final RegistrySupplier<Block> SYMBOL_DOLLAR = createLetterBlock("symbol_dollar");
    public static final RegistrySupplier<Block> SYMBOL_TL = createTLBlock("symbol_tl");
    public static final RegistrySupplier<Block> SYMBOL_YEN = createLetterBlock("symbol_yen");

    public static final RegistrySupplier<Block> SYMBOL_BACKSLASH = createBackslashBlock("symbol_backslash");
    public static final RegistrySupplier<Block> SYMBOL_STAR = createStarBlock("symbol_star");
    public static final RegistrySupplier<Block> SYMBOL_POUND = createLetterBlock("symbol_pound");
    public static final RegistrySupplier<Block> SYMBOL_AT = createStarBlock("symbol_at");
    public static final RegistrySupplier<Block> SYMBOL_AMPERSAND = createAmpersandBlock("symbol_ampersand");
    public static final RegistrySupplier<Block> SYMBOL_PERCENT = createPercentBlock("symbol_percent");

    public static final RegistrySupplier<Block> SYMBOL_COLON = createColonBlock("symbol_colon");
    public static final RegistrySupplier<Block> SYMBOL_SEMICOLON = createSemicolonBlock("symbol_semicolon");

    public static final RegistrySupplier<Block> SYMBOL_EXCLAMATION = registerLetterBlock("symbol_exclamation", () -> new LetterBlock(createLetterProperties()) {
        private static final VoxelShape SHAPE_FLOOR_NORTH = Block.box(8.0, 0.0, 6.5, 11.0, 16.0, 9.5);
        private static final VoxelShape SHAPE_FLOOR_SOUTH = Block.box(5.0, 0.0, 6.5, 8.0, 16.0, 9.5);
        private static final VoxelShape SHAPE_FLOOR_EAST  = Block.box(6.5, 0.0, 8.0, 9.5, 16.0, 11.0);
        private static final VoxelShape SHAPE_FLOOR_WEST  = Block.box(6.5, 0.0, 5.0, 9.5, 16.0, 8.0);
        private static final VoxelShape SHAPE_WALL_NORTH  = Block.box(6.5, 0.0, 13.0, 9.5, 16.0, 16.0);
        private static final VoxelShape SHAPE_WALL_SOUTH  = Block.box(6.5, 0.0, 0.0, 9.5, 16.0, 3.0);
        private static final VoxelShape SHAPE_WALL_EAST   = Block.box(0.0, 0.0, 6.5, 3.0, 16.0, 9.5);
        private static final VoxelShape SHAPE_WALL_WEST   = Block.box(13.0, 0.0, 6.5, 16.0, 16.0, 9.5);
        { this.registerDefaultState(this.stateDefinition.any().setValue(LetterBlock.MATERIAL, SignMaterial.DEFAULT).setValue(LetterBlock.LIGHT_MODE, 0)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACH_FACE, LetterBlock.MATERIAL, LetterBlock.LIGHT_MODE); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return getStandardPlacementState(context, this.defaultBlockState()); }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            net.minecraft.world.level.block.state.properties.AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
            Direction direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            VoxelShape baseShape = (face == net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    ? switch (direction) { case EAST -> SHAPE_WALL_EAST; case WEST -> SHAPE_WALL_WEST; case SOUTH -> SHAPE_WALL_SOUTH; default -> SHAPE_WALL_NORTH; }
                    : switch (direction) { case EAST -> SHAPE_FLOOR_EAST; case WEST -> SHAPE_FLOOR_WEST; case SOUTH -> SHAPE_FLOOR_SOUTH; default -> SHAPE_FLOOR_NORTH; };
            return LetterBlock.calculateHitbox(state, level, pos, baseShape);
        }
    });

    public static final RegistrySupplier<Block> SYMBOL_QUESTION = createQuestionBlock("symbol_question");
    public static final RegistrySupplier<Block> SYMBOL_EQUALS = createEqualsBlock("symbol_equals");
    public static final RegistrySupplier<Block> SYMBOL_DIVIDE = createDivideBlock("symbol_divide");
    public static final RegistrySupplier<Block> SYMBOL_APOSTROPHE = createApostropheBlock("symbol_apostrophe");
    public static final RegistrySupplier<Block> SYMBOL_QUOTES = createQuotesBlock("symbol_quotes");
    public static final RegistrySupplier<Block> SYMBOL_GREATER_THAN = createInequalityBlock("symbol_greater_than");
    public static final RegistrySupplier<Block> SYMBOL_LESS_THAN = createInequalityBlock("symbol_less_than");

    public static final RegistrySupplier<Block> SYMBOL_ASTERISK = createAsteriskBlock("symbol_asterisk");
    public static final RegistrySupplier<Block> SYMBOL_CHECKMARK = createCheckmarkBlock("symbol_checkmark");
    public static final RegistrySupplier<Block> SYMBOL_INFINITY = createInfinityBlock("symbol_infinity");

    public static final RegistrySupplier<Block> SYMBOL_CROSS = createCrossBlock("symbol_cross");
    public static final RegistrySupplier<Block> SYMBOL_CIRCLE = createPlusBlock("symbol_circle");
    public static final RegistrySupplier<Block> SYMBOL_DIAMOND = createPlusBlock("symbol_diamond");
    public static final RegistrySupplier<Block> SYMBOL_NOTE = createNoteBlock("symbol_note");
    public static final RegistrySupplier<Block> SYMBOL_NOTE_DOUBLE = createDoubleNoteBlock("symbol_note_double");
    public static final RegistrySupplier<Block> SYMBOL_SKULL = createSkullBlock("symbol_skull");

    public static final RegistrySupplier<Block> SYMBOL_BITCOIN = createBitcoinBlock("symbol_bitcoin");
    public static final RegistrySupplier<Block> SYMBOL_KEY = createKeyBlock("symbol_key");
    public static final RegistrySupplier<Block> SYMBOL_LIGHTNING = createLightningBlock("symbol_lightning");
    public static final RegistrySupplier<Block> SYMBOL_LOCK = createLetterBlock("symbol_lock");
    public static final RegistrySupplier<Block> SYMBOL_TILDE = createTildeBlock("symbol_tilde");
    public static final RegistrySupplier<Block> SYMBOL_CUTLERY = createBoundedGlyphBlock("symbol_cutlery", 0, 14, 2, 14);
    public static final RegistrySupplier<Block> SYMBOL_ACCESSIBILITY = createBoundedGlyphBlock("symbol_accessibility", 0, 14, 1, 15);
    public static final RegistrySupplier<Block> SYMBOL_TROPHY = createTrophyBlock("symbol_trophy");

    public static final RegistrySupplier<Block> BACKPLATE = BLOCKS.register("backplate",
            () -> new BackplateBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", "backplate")))
                    .strength(0.8f)
                    .sound(net.minecraft.world.level.block.SoundType.WOOD)
                    .noOcclusion()
                    .lightLevel(state -> {
                        if (!state.hasProperty(LetterBlock.LIGHT_MODE)) return 0;
                        return switch (state.getValue(LetterBlock.LIGHT_MODE)) {
                            case 1 -> 6;
                            case 2 -> 15;
                            default -> 0;
                        };
                    })));

    public static final RegistrySupplier<Item> BACKPLATE_ITEM = BLOCK_ITEMS.register("backplate",
            () -> new BackplateItem(BACKPLATE.get(), new Item.Properties().useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("signbuilder", "backplate")))));

    public static final RegistrySupplier<Block> SIGN_PRESS = BLOCKS.register("sign_press",
            () -> new SignPressBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                    .setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", "sign_press")))
                    .strength(5.0f, 6.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));

    public static final RegistrySupplier<Item> SIGN_PRESS_ITEM = BLOCK_ITEMS.register("sign_press",
            () -> new BlockItem(SIGN_PRESS.get(), new Item.Properties().useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("signbuilder", "sign_press")))));

    public static final RegistrySupplier<Block> GRID_SIGN = BLOCKS.register("grid_sign",
            () -> new com.boran.signbuilder.block.GridSignBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", "grid_sign")))
                    .strength(0.8f)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .noOcclusion()
                    .dynamicShape()
                    .isValidSpawn((s, l, p, e) -> false)
                    .lightLevel(state -> {
                        if (!state.hasProperty(com.boran.signbuilder.block.GridSignBlock.LIGHT_MODE)) return 0;
                        return switch (state.getValue(com.boran.signbuilder.block.GridSignBlock.LIGHT_MODE)) {
                            case 1 -> 6;
                            case 2 -> 15;
                            default -> 0;
                        };
                    })));

    public static final RegistrySupplier<Block> LCD_SCREEN = BLOCKS.register("lcd_screen",
            () -> new LcdScreenBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", "lcd_screen")))
                    .strength(1.2f, 3.0f)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> {
                        if (!state.hasProperty(LcdScreenBlock.LIT)) return 0;
                        return state.getValue(LcdScreenBlock.LIT) ? 15 : 0;
                    })));

    public static final RegistrySupplier<Item> LCD_SCREEN_ITEM = BLOCK_ITEMS.register("lcd_screen",
            () -> new BlockItem(LCD_SCREEN.get(), new Item.Properties().useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("signbuilder", "lcd_screen")))));
                    
    public static final RegistrySupplier<Block> SIGNPOST = BLOCKS.register("signpost",
            () -> new SignpostBlock(woodenSignProperties("signpost")));
    public static final RegistrySupplier<Block> SIGNPOST_ARM = BLOCKS.register("signpost_arm",
            () -> new SignpostArmBlock(woodenSignProperties("signpost_arm").dynamicShape(), false));
    public static final RegistrySupplier<Block> LONG_SIGNPOST_ARM = BLOCKS.register("long_signpost_arm",
            () -> new SignpostArmBlock(woodenSignProperties("long_signpost_arm").dynamicShape(), true));
    public static final RegistrySupplier<Block> ARCH_PANEL = BLOCKS.register("arch_panel",
            () -> new ArchPanelBlock(woodenSignProperties("arch_panel").dynamicShape()
                    .lightLevel(state -> state.getValue(ArchPanelBlock.LIGHT) * 7)));

    public static final RegistrySupplier<Item> SIGNPOST_ITEM = BLOCK_ITEMS.register("signpost",
            () -> new BlockItem(SIGNPOST.get(), scenicSignItemProperties("signpost")) {
                @Override
                public Component getName(ItemStack stack) {
                    var properties = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
                    var material = properties.get(SignpostBlock.STRUCTURE);
                    if (material == null) material = SignStructure.WOOD;
                    return Component.empty().append(super.getName(stack))
                            .append(" (").append(Component.translatable(material.labelKey())).append(")");
                }
            });
    public static final RegistrySupplier<Item> SIGNPOST_ARM_ITEM = BLOCK_ITEMS.register("signpost_arm",
            () -> new com.boran.signbuilder.item.SignpostArmItem(SIGNPOST_ARM.get(), scenicSignItemProperties("signpost_arm"), false));
    public static final RegistrySupplier<Item> LONG_SIGNPOST_ARM_ITEM = BLOCK_ITEMS.register("long_signpost_arm",
            () -> new com.boran.signbuilder.item.SignpostArmItem(SIGNPOST_ARM.get(), scenicSignItemProperties("long_signpost_arm"), true));
    public static final RegistrySupplier<Item> ARCH_PANEL_ITEM = BLOCK_ITEMS.register("arch_panel",
            () -> new com.boran.signbuilder.item.ArchPanelItem(ARCH_PANEL.get(), scenicSignItemProperties("arch_panel")));

    public static final RegistrySupplier<Block> WAYFINDING_MAP = BLOCKS.register("wayfinding_map",
            () -> new FloorPlanBlock(woodenSignProperties("wayfinding_map").noCollission()
                    .sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final RegistrySupplier<Item> WAYFINDING_MAP_ITEM = wallBoardItem("wayfinding_map", WAYFINDING_MAP, scenicSignItemProperties("wayfinding_map")
                    .component(net.minecraft.core.component.DataComponents.ITEM_MODEL, ResourceLocation.fromNamespaceAndPath("signbuilder", "floor_plan")));

    public static final RegistrySupplier<Block> FACILITY_DIRECTORY = BLOCKS.register("facility_directory",
            () -> new FacilityDirectoryBlock(woodenSignProperties("facility_directory").noCollission()
                    .sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final RegistrySupplier<Item> FACILITY_DIRECTORY_ITEM = wallBoardItem("facility_directory", FACILITY_DIRECTORY, scenicSignItemProperties("facility_directory"));

    private static RegistrySupplier<Item> wallBoardItem(String id, RegistrySupplier<Block> block, Item.Properties properties) {
        return BLOCK_ITEMS.register(id, () -> new BlockItem(block.get(), properties) {
            @Override protected boolean mustSurvive() { return false; }

            @Override
            protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
                return ((FacilityDirectoryBlock) getBlock()).placeBoard(context, state);
            }
        });
    }

    public static final RegistrySupplier<Block> FLOOR_GUIDE = BLOCKS.register("floor_guide",
            () -> new FloorGuideBlock(BlockBehaviour.Properties.of().strength(0.15F).sound(net.minecraft.world.level.block.SoundType.WOOL)
                    .noCollission().setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", "floor_guide")))));
    public static final RegistrySupplier<Block> STOREFRONT_ROUND = registerStorefront("storefront_round", StorefrontSignBlock.Kind.ROUND);
    // Retain the old IDs for worlds and inventories created before shape selection was added.
    public static final RegistrySupplier<Block> STOREFRONT_SQUARE = registerStorefront("storefront_square", StorefrontSignBlock.Kind.SQUARE);
    public static final RegistrySupplier<Block> STOREFRONT_RECTANGLE = registerStorefront("storefront_rectangle", StorefrontSignBlock.Kind.RECTANGLE);

    public static final RegistrySupplier<Item> FLOOR_GUIDE_ITEM = BLOCK_ITEMS.register("floor_guide",
            () -> new BlockItem(FLOOR_GUIDE.get(), scenicSignItemProperties("floor_guide")) {
                @Override
                public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
                    var level = context.getLevel();
                    var pos = context.getClickedPos();
                    var state = level.getBlockState(pos);
                    boolean surfacePlacement = context.getClickedFace() == Direction.UP
                            && FloorGuideSurface.fromSupport(state) != FloorGuideSurface.FLAT;
                    if (!state.is(getBlock()) && !surfacePlacement) return super.useOn(context);
                    var player = context.getPlayer();
                    if (player == null || !player.mayBuild() || !level.mayInteract(player, pos)) {
                        return net.minecraft.world.InteractionResult.FAIL;
                    }
                    var guide = com.boran.signbuilder.block.entity.FloorGuideEntity.at(level, pos);
                    boolean remove = player.isShiftKeyDown();
                    if (surfacePlacement && (guide == null || !guide.isSurfaceMounted())) {
                        if (guide != null) return net.minecraft.world.InteractionResult.FAIL;
                        if (level instanceof net.minecraft.server.level.ServerLevel server) {
                            if (!com.boran.signbuilder.block.entity.CoveredFloorGuides.mount(server, pos, context.getHorizontalDirection())) {
                                return net.minecraft.world.InteractionResult.FAIL;
                            }
                            context.getItemInHand().consume(1, player);
                            playGuideSound(level, pos, false);
                            level.gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos);
                        }
                        return net.minecraft.world.InteractionResult.SUCCESS;
                    }
                    if (guide == null) return net.minecraft.world.InteractionResult.FAIL;
                    if (guide.isSurfaceMounted() && remove && guide.laneCount() == 1) {
                        if (level instanceof net.minecraft.server.level.ServerLevel server) {
                            com.boran.signbuilder.block.entity.CoveredFloorGuides.detachSurface(server, pos, !player.isCreative());
                            playGuideSound(level, pos, true);
                        }
                        return net.minecraft.world.InteractionResult.SUCCESS;
                    }
                    int next = guide.laneCount() + (remove ? -1 : 1);
                    if (next < 1 || next > com.boran.signbuilder.block.entity.FloorGuideEntity.MAX_LANES) {
                        return net.minecraft.world.InteractionResult.CONSUME;
                    }
                    if (!level.isClientSide()) {
                        guide.adjustLaneCount(remove ? -1 : 1);
                        if (remove && !player.isCreative()) {
                            var stack = getDefaultInstance();
                            if (!player.getInventory().add(stack)) player.drop(stack, false);
                        } else if (!remove) {
                            context.getItemInHand().consume(1, player);
                        }
                        playGuideSound(level, pos, remove);
                    }
                    return net.minecraft.world.InteractionResult.SUCCESS;
                }

                private void playGuideSound(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, boolean remove) {
                    var sound = getBlock().defaultBlockState().getSoundType();
                    level.playSound(null, pos, remove ? sound.getBreakSound() : sound.getPlaceSound(),
                            net.minecraft.sounds.SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
                }

                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, Item.TooltipContext context,
                        java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, lines, flag);
                    lines.add(net.minecraft.network.chat.Component.translatable("tooltip.signbuilder.floor_guide.edit")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                    lines.add(net.minecraft.network.chat.Component.translatable("tooltip.signbuilder.floor_guide.slopes")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                    lines.add(net.minecraft.network.chat.Component.translatable("tooltip.signbuilder.floor_guide.add_lane")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                    lines.add(net.minecraft.network.chat.Component.translatable("tooltip.signbuilder.floor_guide.remove_lane")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
    public static final RegistrySupplier<Item> STOREFRONT_ROUND_ITEM = registerStorefrontItem("storefront_round", STOREFRONT_ROUND);
    public static final RegistrySupplier<Item> STOREFRONT_SQUARE_ITEM = registerStorefrontItem("storefront_square", STOREFRONT_SQUARE);
    public static final RegistrySupplier<Item> STOREFRONT_RECTANGLE_ITEM = registerStorefrontItem("storefront_rectangle", STOREFRONT_RECTANGLE);

    private static RegistrySupplier<Block> registerStorefront(String id, StorefrontSignBlock.Kind kind) {
        return BLOCKS.register(id, () -> new StorefrontSignBlock(woodenSignProperties(id).strength(1.2F).dynamicShape(), kind));
    }

    private static RegistrySupplier<Item> registerStorefrontItem(String id, RegistrySupplier<Block> block) {
        return BLOCK_ITEMS.register(id, () -> new BlockItem(block.get(), scenicSignItemProperties(id)) {
            @Override
            public void appendHoverText(net.minecraft.world.item.ItemStack stack, Item.TooltipContext context,
                    java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                super.appendHoverText(stack, context, lines, flag);
                lines.add(net.minecraft.network.chat.Component.translatable("tooltip.signbuilder.storefront.placement")
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            }

            @Override
            protected BlockState getPlacementState(BlockPlaceContext context) {
                BlockState original = super.getPlacementState(context);
                if (original == null || block == STOREFRONT_ROUND) return original;
                return STOREFRONT_ROUND.get().defaultBlockState()
                        .setValue(StorefrontSignBlock.FACING, original.getValue(StorefrontSignBlock.FACING))
                        .setValue(StorefrontSignBlock.HANGING, original.getValue(StorefrontSignBlock.HANGING))
                        .setValue(StorefrontSignBlock.KIND, original.getValue(StorefrontSignBlock.KIND));
            }
        });
    }

    private static BlockBehaviour.Properties woodenSignProperties(String id) {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.SPRUCE_PLANKS).noOcclusion()
                .setId(ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("signbuilder", id)));
    }

    private static Item.Properties scenicSignItemProperties(String id) {
        return new Item.Properties().useBlockDescriptionPrefix()
                .setId(ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("signbuilder", id)));
    }

    public static void register() {
        BLOCKS.register();
        BLOCK_ITEMS.register();
    }
}
