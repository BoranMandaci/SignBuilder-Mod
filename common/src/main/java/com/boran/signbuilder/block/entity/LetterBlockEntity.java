package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.LetterBlock;
import com.boran.signbuilder.block.SignRotation;
import com.boran.signbuilder.block.SignMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public class LetterBlockEntity extends BlockEntity {
    private int rgbColor = 0xFFFFFF;
    private boolean isRainbow = false;
    private int wrenchMode = 0;
    private boolean isActive = false;
    private boolean detectsMonsters = true;
    private boolean detectsAnimals = false;
    private SignMaterial savedMaterial = SignMaterial.DEFAULT;

    private boolean hasBackplate = false;
    private SignMaterial backplateFrontMaterial = SignMaterial.DEFAULT;
    private SignMaterial backplateBackMaterial = SignMaterial.DEFAULT;
    private int backplateFrontColor = 0xFFFFFF;
    private int backplateBackColor = 0xFFFFFF;
    private boolean backplateFrontRainbow = false;
    private boolean backplateBackRainbow = false;
    private boolean backplateFrontGlowInked = false;
    private boolean backplateBackGlowInked = false;
    private ItemStack backGlyph = ItemStack.EMPTY;
    private boolean isGlowInked = false;

    private int size = 1;
    private int facingRotation = -1;
    private boolean isDummy = false;
    private long lastMasterLookupTime = Long.MIN_VALUE;
    @Nullable
    private BlockPos masterPos = null;

    private boolean isAudioPlaying = false;
    private int customLightOnTicks = 10;
    private int customLightOffTicks = 10;
    private int customLightType = 0;
    private int customLightRange = 8;
    private int customLightOffRange = 8;
    private int customLightCloseDelayTicks = 0;
    private int customLightCloseDelayRemaining = 0;
    private boolean customLightCloseDelayPending = false;
    private boolean customLightNightOnly = true;
    private boolean customLightPlayers = true;
    private boolean customLightLowPower = false;
    private boolean customLightLookOnly = true;

    private int buttonMode = 0;
    private int buttonPulseTicks;
    public static final int MAX_BUTTON_PULSE_TICKS = 1200;
    private boolean syncWord = false;
    private boolean isPressed = false;
    private int pressTicks = 0;
    private int holdTimeoutTicks = 0;
    @Nullable
    private UUID holdOwner;
    private String pinCode = "";
    private String enteredBuffer = "";
    private int pinResetTicks = 0;
    private boolean isPinPowered = false;
    private final List<BlockPos> enteredPositions = new ArrayList<>();

    public transient Object clientRenderCache = null;
    private long renderVersion = 0;
    public long getRenderVersion() { return renderVersion; }
    public void markRenderDirty() { this.renderVersion++; }

    public LetterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int getSize() { return this.size; }
    public void setSize(int size) { this.size = size; markRenderDirty(); setChanged(); sync(); }

    public int getFacingRotation() {
        BlockState state = getBlockState();
        if (state != null
                && state.hasProperty(BlockStateProperties.ATTACH_FACE)
                && state.getValue(BlockStateProperties.ATTACH_FACE) == AttachFace.WALL
                && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return SignRotation.fromDirection(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        }
        if (this.facingRotation >= 0) {
            return this.facingRotation;
        }
        return state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? SignRotation.fromDirection(state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
                : 0;
    }

    public void setFacingRotation(int rotation) {
        int normalized = Math.floorMod(rotation, 8);
        if (this.facingRotation != normalized) {
            this.facingRotation = normalized;
            markRenderDirty();
            setChanged();
            sync();
        }
    }

    public void setMultiblockMaster(int size) {
        this.size = size;
        this.isDummy = false;
        this.masterPos = null;
        markRenderDirty();
        setChanged();
        sync();
    }

    public void setMultiblockDummy(BlockPos masterPos) {
        this.size = 1;
        this.isDummy = true;
        this.masterPos = masterPos.immutable();
        markRenderDirty();
        setChanged();
        sync();
    }

    public boolean isLinkedMultiblockPart() {
        if (this.isDummy || this.masterPos != null) {
            return true;
        }
        if (this.level == null || this.size != 1) {
            return false;
        }

        long gameTime = this.level.getGameTime();
        if (this.lastMasterLookupTime != Long.MIN_VALUE && gameTime < this.lastMasterLookupTime + 20) {
            return false;
        }
        this.lastMasterLookupTime = gameTime;
        return LetterBlock.findMaster(this.level, this.worldPosition, this) != this;
    }

    public boolean isBig() { return this.size == 2; }
    public void setBig(boolean big) { this.size = big ? 2 : 1; setChanged(); sync(); }

    public boolean is3x3() { return this.size == 3; }
    public void set3x3(boolean is3x3) { this.size = is3x3 ? 3 : 1; setChanged(); sync(); }

    public int getBlockCount() { return this.size * this.size; }

    public boolean isDummy() { return this.isDummy; }
    public void setDummy(boolean dummy) { this.isDummy = dummy; setChanged(); sync(); }

    @Nullable
    public BlockPos getMasterPos() { return this.masterPos; }
    public void setMasterPos(@Nullable BlockPos pos) { this.masterPos = pos; setChanged(); sync(); }

    public LetterBlockEntity getEffectiveMaster() {
        if (this.isDummy && this.masterPos != null && this.level != null) {
            if (this.level.getBlockEntity(this.masterPos) instanceof LetterBlockEntity master) {
                return master;
            }
        }
        if (this.isDummy && this.level != null) {
            LetterBlockEntity found = LetterBlock.findMaster(this.level, this.worldPosition, this);
            if (found != this) {
                this.masterPos = found.getBlockPos().immutable();
                return found;
            }
        }
        return this;
    }

    public void setSavedMaterial(SignMaterial mat) { this.savedMaterial = mat; markRenderDirty(); setChanged(); sync(); }
    public SignMaterial getSavedMaterial() { return this.savedMaterial; }
    public SignMaterial getMaterial() { return this.savedMaterial; }

    public void setActive(boolean active) { this.isActive = active; setChanged(); sync(); }
    public boolean isActive() { return this.isActive; }
    public boolean isGlowing() { return this.isActive; }
    public void setGlowing(boolean glowing) { this.isActive = glowing; setChanged(); sync(); }

    public boolean isGlowInked() { return this.isGlowInked; }
    public void setGlowInked(boolean glowInked) {
        this.isGlowInked = glowInked;
        markRenderDirty();
        setChanged();
        sync();
    }

    private boolean backGlyphGlowInked = false;
    public boolean isBackGlyphGlowInked() {
        if (this.backGlyph.isEmpty()) return false;
        if (this.backGlyphGlowInked) return true;
        CompoundTag tag = this.backGlyph.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        return tag != null && tag.getBoolean("IsGlowInked");
    }

    public void setBackGlyphGlowInked(boolean glowInked) {
        if (this.backGlyph.isEmpty()) return;
        this.backGlyphGlowInked = glowInked;
        ItemStack copy = this.backGlyph.copy();
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, copy, t -> {
            t.putString("id", "signbuilder:letter_block_entity");
            if (glowInked) {
                t.putBoolean("IsGlowInked", true);
            } else {
                t.remove("IsGlowInked");
            }
        });
        this.backGlyph = copy;
        markRenderDirty();
        setChanged();
        sync();
    }

    public void setWrenchMode(int mode) { this.wrenchMode = mode; setChanged(); sync(); }
    public int getWrenchMode() { return this.wrenchMode; }
    public int getCustomLightOnTicks() { return this.customLightOnTicks; }
    public int getCustomLightOffTicks() { return this.customLightOffTicks; }
    public int getCustomLightType() { return this.customLightType; }
    public int getCustomLightRange() { return this.customLightRange; }
    public int getCustomLightOffRange() { return this.customLightOffRange; }
    public int getCustomLightCloseDelayTicks() { return this.customLightCloseDelayTicks; }
    public boolean isCustomLightNightOnly() { return this.customLightNightOnly; }
    public boolean doesCustomLightDetectPlayers() { return this.customLightPlayers; }
    public boolean isCustomLightLowPower() { return this.customLightLowPower; }
    public boolean isCustomLightLookOnly() { return this.customLightLookOnly; }
    public int getEmittedLightMode() {
        if (!this.isActive) return 0;
        return this.wrenchMode == 10 || (this.wrenchMode == 11 && this.customLightLowPower) ? 1 : 2;
    }
    public void setLightConfiguration(int mode, boolean active, boolean detectsMonsters, boolean detectsAnimals, int onTicks, int offTicks, int customType, int customRange, int customOffRange, int customCloseDelayTicks, boolean customNightOnly, boolean customPlayers, boolean customLowPower, boolean customLookOnly) {
        int clampedOn = Math.max(1, Math.min(1200, onTicks));
        int clampedOff = Math.max(1, Math.min(1200, offTicks));
        int clampedType = Math.max(0, Math.min(3, customType));
        int clampedRange = Math.max(1, Math.min(32, customRange));
        int clampedOffRange = Math.max(clampedRange, Math.min(32, customOffRange));
        int clampedCloseDelay = Math.max(0, Math.min(100, customCloseDelayTicks));
        boolean configuredActive = active && !(mode == 11 && clampedType == 1);
        boolean usesDetectionFilters = mode == 5 || (mode == 11 && clampedType == 1);
        boolean detectorSettingsMatch = !usesDetectionFilters
                || (this.detectsMonsters == detectsMonsters && this.detectsAnimals == detectsAnimals);
        boolean customSettingsMatch = mode != 11 || (this.customLightType == clampedType
                && this.customLightLowPower == customLowPower
                && switch (clampedType) {
            case 1 -> this.customLightRange == clampedRange && this.customLightOffRange == clampedOffRange && this.customLightCloseDelayTicks == clampedCloseDelay && this.customLightPlayers == customPlayers;
            case 2 -> this.customLightNightOnly == customNightOnly;
            case 3 -> this.customLightLookOnly == customLookOnly;
            default -> this.customLightOnTicks == clampedOn && this.customLightOffTicks == clampedOff;
        });
        if (this.wrenchMode == mode && this.isActive == configuredActive && detectorSettingsMatch && customSettingsMatch) return;
        this.wrenchMode = mode;
        this.isActive = configuredActive;
        if (mode == 5 || (mode == 11 && clampedType == 1)) {
            this.detectsMonsters = detectsMonsters;
            this.detectsAnimals = detectsAnimals;
        }
        if (mode == 11) {
            this.customLightType = clampedType;
            this.customLightLowPower = customLowPower;
            this.customLightCloseDelayPending = false;
            this.customLightCloseDelayRemaining = 0;
            if (clampedType == 0) {
                this.customLightOnTicks = clampedOn;
                this.customLightOffTicks = clampedOff;
            } else if (clampedType == 1) {
                this.customLightRange = clampedRange;
                this.customLightOffRange = clampedOffRange;
                this.customLightCloseDelayTicks = clampedCloseDelay;
                this.customLightPlayers = customPlayers;
                this.detectsMonsters = detectsMonsters;
                this.detectsAnimals = detectsAnimals;
            } else if (clampedType == 2) {
                this.customLightNightOnly = customNightOnly;
            } else {
                this.customLightLookOnly = customLookOnly;
            }
        }
        setChanged();
        sync();
    }
    public void setDetectsMonsters(boolean detects) { this.detectsMonsters = detects; setChanged(); sync(); }
    public boolean doesDetectMonsters() { return this.detectsMonsters; }
    public void setDetectsAnimals(boolean detects) { this.detectsAnimals = detects; setChanged(); sync(); }
    public boolean doesDetectAnimals() { return this.detectsAnimals; }

    public void setRgbColor(int color) { this.rgbColor = color; this.isRainbow = false; markRenderDirty(); setChanged(); sync(); }
    public int getRgbColor() { return rgbColor; }
    public int getColorIndex() { return 0; }
    public void setRainbow(boolean rainbow) { this.isRainbow = rainbow; markRenderDirty(); setChanged(); sync(); }
    public boolean isRainbow() { return isRainbow; }

    public boolean hasBackplate() { return this.hasBackplate; }
    public void setHasBackplate(boolean hasBackplate) { this.hasBackplate = hasBackplate; markRenderDirty(); setChanged(); sync(); }

    public ItemStack getBackGlyph() { return this.backGlyph; }
    public void setBackGlyph(ItemStack stack) {
        this.backGlyph = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (this.backGlyph.isEmpty()) {
            this.backGlyphGlowInked = false;
        } else {
            GridSignBlockEntity.ensureBlockEntityDataId(this.backGlyph);
            CompoundTag tag = this.backGlyph.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
            if (tag != null && tag.getBoolean("IsGlowInked")) {
                this.backGlyphGlowInked = true;
            }
        }
        markRenderDirty();
        setChanged();
        sync();
    }

    public SignMaterial getBackplateFrontMaterial() { return backplateFrontMaterial; }
    public void setBackplateFrontMaterial(SignMaterial mat) { this.backplateFrontMaterial = mat; markRenderDirty(); setChanged(); sync(); }

    public SignMaterial getBackplateBackMaterial() { return backplateBackMaterial; }
    public void setBackplateBackMaterial(SignMaterial mat) { this.backplateBackMaterial = mat; markRenderDirty(); setChanged(); sync(); }

    public int getBackplateFrontColor() { return backplateFrontColor; }
    public void setBackplateFrontColor(int color) { this.backplateFrontColor = color; this.backplateFrontRainbow = false; markRenderDirty(); setChanged(); sync(); }

    public int getBackplateBackColor() { return backplateBackColor; }
    public void setBackplateBackColor(int color) { this.backplateBackColor = color; this.backplateBackRainbow = false; markRenderDirty(); setChanged(); sync(); }

    public boolean isBackplateFrontRainbow() { return backplateFrontRainbow; }
    public void setBackplateFrontRainbow(boolean rainbow) { this.backplateFrontRainbow = rainbow; markRenderDirty(); setChanged(); sync(); }

    public boolean isBackplateBackRainbow() { return backplateBackRainbow; }
    public void setBackplateBackRainbow(boolean rainbow) { this.backplateBackRainbow = rainbow; markRenderDirty(); setChanged(); sync(); }

    public boolean isBackplateFrontGlowInked() { return backplateFrontGlowInked; }
    public void setBackplateFrontGlowInked(boolean glow) {
        this.backplateFrontGlowInked = glow;
        markRenderDirty();
        setChanged();
        sync();
    }

    public boolean isBackplateBackGlowInked() { return backplateBackGlowInked; }
    public void setBackplateBackGlowInked(boolean glow) {
        this.backplateBackGlowInked = glow;
        markRenderDirty();
        setChanged();
        sync();
    }

    public int getButtonPulseTicks() { return buttonPulseTicks; }

    public int getEffectiveButtonPulseTicks() {
        return buttonPulseTicks == 0 ? (isWoodMaterial() ? 30 : 20) : buttonPulseTicks;
    }

    public void setButtonPulseTicks(int ticks) {
        buttonPulseTicks = Math.clamp(ticks, 0, MAX_BUTTON_PULSE_TICKS);
        setChanged();
        sync();
    }

    public int getButtonMode() { return this.buttonMode; }
    public void setButtonMode(int mode) {
        if (this.buttonMode == 4 && mode != 4 && this.isPressed) {
            this.holdOwner = null;
            this.holdTimeoutTicks = 0;
            applyPressedState(false, 0);
        }
        this.buttonMode = mode;
        setChanged();
        sync();
    }

    public boolean isSyncWord() { return this.syncWord; }
    public void setSyncWord(boolean sync) { this.syncWord = sync; setChanged(); sync(); }

    public boolean isPressed() { return this.isPressed; }
    public void setPressed(boolean pressed) { this.isPressed = pressed; setChanged(); sync(); }

    public boolean isPinPowered() { return this.isPinPowered; }
    public void setPinPowered(boolean pinPowered) { this.isPinPowered = pinPowered; setChanged(); sync(); }

    public String getPinCode() { return this.pinCode; }
    public void setPinCode(String pin) { this.pinCode = pin != null ? pin : ""; setChanged(); sync(); }

    public boolean isWoodMaterial() {
        return switch (this.savedMaterial) {
            case OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY, BAMBOO, CRIMSON_PLANKS, WARPED_PLANKS -> true;
            default -> false;
        };
    }

    public boolean isMetalMaterial() {
        return switch (this.savedMaterial) {
            case IRON, GOLD, COPPER_BLOCK, NETHERITE_BLOCK -> true;
            default -> false;
        };
    }

    public void triggerPress(@Nullable Player player) {
        if (this.level == null) return;

        if (this.isDummy) {
            LetterBlockEntity master = getEffectiveMaster();
            if (master != this) {
                master.triggerPress(player);
                return;
            }
        }

        if (this.buttonMode == 0) return;

        if (this.buttonMode == 1) {
            if (this.isPressed) return;
            applyPressedState(true, getEffectiveButtonPulseTicks());
            playPressSound(true);
        } else if (this.buttonMode == 2) {
            boolean nextState = !this.isPressed;
            applyPressedState(nextState, 0);
            playPressSound(nextState);
        } else if (this.buttonMode == 3) {
            handlePinInput(player);
        }
    }

    public void setHoldPressed(UUID playerId, boolean pressed) {
        LetterBlockEntity master = getEffectiveMaster();
        if (master != this) {
            master.setHoldPressed(playerId, pressed);
            return;
        }
        if (this.level == null || this.level.isClientSide() || (pressed && this.buttonMode != 4)) return;

        List<LetterBlockEntity> targets = (pressed && this.syncWord) || (!pressed && this.holdOwner != null)
                ? collectConnectedWord()
                : List.of(this);
        boolean changed = false;
        for (LetterBlockEntity target : targets) {
            BlockState state = target.getBlockState();
            if (state.hasProperty(LetterBlock.FACE) && state.getValue(LetterBlock.FACE) == AttachFace.WALL) {
                changed |= target.updateHoldState(playerId, pressed);
            }
        }
        if (changed) this.playPressSound(pressed);
    }

    private boolean updateHoldState(UUID playerId, boolean pressed) {
        if (pressed) {
            if (this.buttonMode != 4 || (this.holdOwner != null && !this.holdOwner.equals(playerId))) return false;
            this.holdOwner = playerId;
            this.holdTimeoutTicks = 60;
            if (this.isPressed) return false;
            applyPressedState(true, 0);
            return true;
        }
        if (!playerId.equals(this.holdOwner)) return false;
        this.holdOwner = null;
        this.holdTimeoutTicks = 0;
        if (!this.isPressed) return false;
        applyPressedState(false, 0);
        return true;
    }

    private void handlePinInput(@Nullable Player player) {
        if (this.level == null || this.level.isClientSide()) return;

        List<LetterBlockEntity> wordMembers = collectConnectedWord();
        if (wordMembers.isEmpty()) return;

        LetterBlockEntity controller = wordMembers.get(0);
        for (LetterBlockEntity member : wordMembers) {
            if (member.getBlockPos().compareTo(controller.getBlockPos()) < 0) {
                controller = member;
            }
        }

        if (controller.isPinPowered) {
            return;
        }

        String targetPin = controller.getPinCode();
        if (targetPin.isEmpty()) {
            for (LetterBlockEntity member : wordMembers) {
                if (!member.getPinCode().isEmpty()) {
                    targetPin = member.getPinCode();
                    controller.setPinCode(targetPin);
                    break;
                }
            }
        }
        if (targetPin.isEmpty()) {
            targetPin = this.pinCode;
            controller.setPinCode(targetPin);
        }
        if (targetPin.isEmpty()) {
            return;
        }

        String cleanTargetPin = targetPin.replace(" ", "");
        if (cleanTargetPin.isEmpty()) return;

        String myChar = LetterBlock.getCharacterFromBlock(getBlockState().getBlock());
        this.applyPressedState(true, 0);
        this.playPressSound(true);

        controller.enteredBuffer += myChar;
        controller.enteredPositions.add(this.worldPosition);
        controller.pinResetTicks = 120;

        if (controller.enteredBuffer.length() >= cleanTargetPin.length()) {
            boolean isMatch = controller.enteredBuffer.equalsIgnoreCase(cleanTargetPin);

            if (isMatch) {
                for (BlockPos p : controller.enteredPositions) {
                    BlockEntity be = this.level.getBlockEntity(p);
                    if (be instanceof LetterBlockEntity rawLbe) {
                        LetterBlockEntity member = LetterBlock.findMaster(this.level, p, rawLbe);
                        member.isPinPowered = true;
                        member.applyPressedState(true, 40);
                    }
                }
                this.level.playSound(null, this.worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.2F);
            } else {
                for (BlockPos p : controller.enteredPositions) {
                    BlockEntity be = this.level.getBlockEntity(p);
                    if (be instanceof LetterBlockEntity rawLbe) {
                        LetterBlockEntity member = LetterBlock.findMaster(this.level, p, rawLbe);
                        member.isPinPowered = false;
                        member.applyPressedState(false, 0);
                    }
                }
                this.level.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.5F);
            }
            controller.enteredBuffer = "";
            controller.enteredPositions.clear();
            controller.pinResetTicks = 0;
        }
    }

    private List<LetterBlockEntity> collectConnectedWord() {
        List<LetterBlockEntity> members = new ArrayList<>();
        if (this.level == null) return members;

        Queue<BlockPos> queue = new LinkedList<>();
        Set<BlockPos> visited = new HashSet<>();
        Set<BlockPos> visitedMasters = new HashSet<>();

        queue.add(this.worldPosition);
        visited.add(this.worldPosition);

        while (!queue.isEmpty() && visited.size() <= 64) {
            BlockPos current = queue.poll();
            BlockEntity be = this.level.getBlockEntity(current);
            if (be instanceof LetterBlockEntity rawLbe) {
                LetterBlockEntity master = LetterBlock.findMaster(this.level, current, rawLbe);
                if (visitedMasters.add(master.getBlockPos())) {
                    members.add(master);
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos neighbor = current.offset(dx, dy, dz);
                        if (!visited.contains(neighbor)) {
                            BlockState ns = this.level.getBlockState(neighbor);
                            if (ns.getBlock() instanceof LetterBlock) {
                                visited.add(neighbor);
                                queue.add(neighbor);
                            }
                        }
                    }
                }
            }
        }
        return members;
    }

    public void applyPressedState(boolean pressed, int duration) {
        this.isPressed = pressed;
        this.pressTicks = duration;
        setChanged();
        sync();

        if (this.level != null && !this.level.isClientSide()) {
            notifyRedstoneNeighbors(this.worldPosition);

            if (this.size > 1) {
                BlockPos[] positions = (this.size == 3)
                        ? LetterBlock.get3x3BlockPositions(this.worldPosition, getBlockState(), getFacingRotation())
                        : LetterBlock.getBigBlockPositions(this.worldPosition, getBlockState(), getFacingRotation());

                for (BlockPos p : positions) {
                    if (!p.equals(this.worldPosition)) {
                        BlockEntity be = this.level.getBlockEntity(p);
                        if (be instanceof LetterBlockEntity dummy) {
                            dummy.isPressed = pressed;
                            dummy.pressTicks = duration;
                            dummy.setChanged();
                            dummy.sync();
                            notifyRedstoneNeighbors(p);
                        }
                    }
                }
            }
        }
    }

    private void releaseButton() {
        if (this.level == null) return;
        this.isPinPowered = false;
        applyPressedState(false, 0);
        playPressSound(false);
    }

    private void notifyRedstoneNeighbors(BlockPos pos) {
        if (this.level == null) return;
        this.level.updateNeighborsAt(pos, getBlockState().getBlock());
        for (Direction dir : Direction.values()) {
            this.level.updateNeighborsAt(pos.relative(dir), getBlockState().getBlock());
        }
    }

    public void playPressSound(boolean pressOn) {
        if (this.level == null) return;
        SoundEvent sound;

        if (isWoodMaterial()) {
            sound = pressOn ? SoundEvents.WOODEN_BUTTON_CLICK_ON : SoundEvents.WOODEN_BUTTON_CLICK_OFF;
        } else if (isMetalMaterial()) {
            sound = pressOn ? SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON : SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF;
        } else {
            sound = pressOn ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF;
        }

        float pitch = pressOn ? 0.6F : 0.5F;
        this.level.playSound(null, this.worldPosition, sound, SoundSource.BLOCKS, 0.4F, pitch);
    }

    public void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("RGBColor", this.rgbColor);
        tag.putBoolean("IsRainbow", this.isRainbow);
        tag.putInt("WrenchMode", this.wrenchMode);
        tag.putBoolean("IsActive", this.isActive);
        tag.putBoolean("Glowing", this.isActive);
        tag.putBoolean("IsGlowInked", this.isGlowInked);
        tag.putBoolean("DetectsMonsters", this.detectsMonsters);
        tag.putBoolean("DetectsAnimals", this.detectsAnimals);
        tag.putString("SavedMaterial", this.savedMaterial.name());
        if (this.customLightOnTicks != 10) tag.putInt("CustomLightOnTicks", this.customLightOnTicks);
        if (this.customLightOffTicks != 10) tag.putInt("CustomLightOffTicks", this.customLightOffTicks);
        if (this.customLightType != 0) tag.putInt("CustomLightType", this.customLightType);
        if (this.customLightRange != 8) tag.putInt("CustomLightRange", this.customLightRange);
        if (this.customLightOffRange != this.customLightRange) tag.putInt("CustomLightOffRange", this.customLightOffRange);
        if (this.customLightCloseDelayTicks != 0) tag.putInt("CustomLightCloseDelayTicks", this.customLightCloseDelayTicks);
        if (!this.customLightNightOnly) tag.putBoolean("CustomLightNightOnly", false);
        if (!this.customLightPlayers) tag.putBoolean("CustomLightPlayers", false);
        if (this.customLightLowPower) tag.putBoolean("CustomLightLowPower", true);
        if (!this.customLightLookOnly) tag.putBoolean("CustomLightLookOnly", false);

        tag.putBoolean("HasBackplate", this.hasBackplate);
        tag.putString("BPFrontMat", this.backplateFrontMaterial.name());
        tag.putString("BPBackMat", this.backplateBackMaterial.name());
        tag.putInt("BPFrontColor", this.backplateFrontColor);
        tag.putInt("BPBackColor", this.backplateBackColor);
        tag.putBoolean("BPFrontRainbow", this.backplateFrontRainbow);
        tag.putBoolean("BPBackRainbow", this.backplateBackRainbow);
        tag.putBoolean("BPFrontGlowInked", this.backplateFrontGlowInked);
        tag.putBoolean("BPBackGlowInked", this.backplateBackGlowInked);
        tag.putBoolean("BackGlyphGlowInked", this.backGlyphGlowInked);
        if (!this.backGlyph.isEmpty()) {
            GridSignBlockEntity.ensureBlockEntityDataId(this.backGlyph);
            tag.put("BackGlyph", this.backGlyph.save(registries, new CompoundTag()));
        }

        tag.putInt("Size", this.size);
        if (this.facingRotation >= 0) tag.putInt("FacingRotation", this.facingRotation);
        tag.putBoolean("IsBig", this.size == 2);
        tag.putBoolean("IsDummy", this.isDummy);
        if (this.masterPos != null) {
            tag.put("MasterPos", net.minecraft.nbt.NbtUtils.writeBlockPos(this.masterPos));
        }

        if (this.buttonMode != 0) tag.putInt("ButtonMode", this.buttonMode);
        if (buttonPulseTicks > 0) tag.putInt("ButtonPulseTicks", buttonPulseTicks);
        if (this.syncWord) tag.putBoolean("SyncWord", this.syncWord);
        if (this.isPressed) tag.putBoolean("IsPressed", this.isPressed);
        if (this.pressTicks > 0) tag.putInt("PressTicks", this.pressTicks);
        if (!this.pinCode.isEmpty()) tag.putString("PinCode", this.pinCode);
        tag.putBoolean("IsPinPowered", this.isPinPowered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("IsRainbow")) this.isRainbow = tag.getBoolean("IsRainbow");
        if (tag.contains("RGBColor") && !this.isRainbow) this.rgbColor = tag.getInt("RGBColor");
        if (tag.contains("SavedMaterial")) {
            try { this.savedMaterial = SignMaterial.valueOf(tag.getString("SavedMaterial").toUpperCase()); } catch (Exception ignored) {}
        }
        if (tag.contains("WrenchMode")) this.wrenchMode = tag.getInt("WrenchMode");
        if (tag.contains("IsActive")) this.isActive = tag.getBoolean("IsActive");
        else if (tag.contains("Glowing")) this.isActive = tag.getBoolean("Glowing");
        if (tag.contains("IsGlowInked")) this.isGlowInked = tag.getBoolean("IsGlowInked");

        if (tag.contains("DetectsMonsters")) this.detectsMonsters = tag.getBoolean("DetectsMonsters");
        if (tag.contains("DetectsAnimals")) this.detectsAnimals = tag.getBoolean("DetectsAnimals");
        this.customLightOnTicks = tag.contains("CustomLightOnTicks") ? Math.max(1, Math.min(1200, tag.getInt("CustomLightOnTicks"))) : 10;
        this.customLightOffTicks = tag.contains("CustomLightOffTicks") ? Math.max(1, Math.min(1200, tag.getInt("CustomLightOffTicks"))) : 10;
        this.customLightType = tag.contains("CustomLightType") ? Math.max(0, Math.min(3, tag.getInt("CustomLightType"))) : 0;
        this.customLightRange = tag.contains("CustomLightRange") ? Math.max(1, Math.min(32, tag.getInt("CustomLightRange"))) : 8;
        this.customLightOffRange = tag.contains("CustomLightOffRange") ? Math.max(this.customLightRange, Math.min(32, tag.getInt("CustomLightOffRange"))) : this.customLightRange;
        this.customLightCloseDelayTicks = tag.contains("CustomLightCloseDelayTicks") ? Math.max(0, Math.min(100, tag.getInt("CustomLightCloseDelayTicks"))) : 0;
        this.customLightCloseDelayRemaining = 0;
        this.customLightCloseDelayPending = false;
        this.customLightNightOnly = !tag.contains("CustomLightNightOnly") || tag.getBoolean("CustomLightNightOnly");
        this.customLightPlayers = !tag.contains("CustomLightPlayers") || tag.getBoolean("CustomLightPlayers");
        this.customLightLowPower = tag.getBoolean("CustomLightLowPower");
        this.customLightLookOnly = !tag.contains("CustomLightLookOnly") || tag.getBoolean("CustomLightLookOnly");

        if (tag.contains("HasBackplate")) this.hasBackplate = tag.getBoolean("HasBackplate");
        if (tag.contains("BPFrontMat")) {
            try { this.backplateFrontMaterial = SignMaterial.valueOf(tag.getString("BPFrontMat").toUpperCase()); } catch (Exception ignored) {}
        } else if (tag.contains("BackplateFrontMaterial")) {
            try { this.backplateFrontMaterial = SignMaterial.valueOf(tag.getString("BackplateFrontMaterial").toUpperCase()); } catch (Exception ignored) {}
        }
        if (tag.contains("BPBackMat")) {
            try { this.backplateBackMaterial = SignMaterial.valueOf(tag.getString("BPBackMat").toUpperCase()); } catch (Exception ignored) {}
        } else if (tag.contains("BackplateBackMaterial")) {
            try { this.backplateBackMaterial = SignMaterial.valueOf(tag.getString("BackplateBackMaterial").toUpperCase()); } catch (Exception ignored) {}
        }
        if (tag.contains("BPFrontColor")) this.backplateFrontColor = tag.getInt("BPFrontColor");
        else if (tag.contains("BackplateFrontColor")) this.backplateFrontColor = tag.getInt("BackplateFrontColor");
        if (tag.contains("BPBackColor")) this.backplateBackColor = tag.getInt("BPBackColor");
        else if (tag.contains("BackplateBackColor")) this.backplateBackColor = tag.getInt("BackplateBackColor");
        if (tag.contains("BPFrontRainbow")) this.backplateFrontRainbow = tag.getBoolean("BPFrontRainbow");
        else if (tag.contains("BackplateFrontRainbow")) this.backplateFrontRainbow = tag.getBoolean("BackplateFrontRainbow");
        if (tag.contains("BPBackRainbow")) this.backplateBackRainbow = tag.getBoolean("BPBackRainbow");
        else if (tag.contains("BackplateBackRainbow")) this.backplateBackRainbow = tag.getBoolean("BackplateBackRainbow");
        if (tag.contains("BPFrontGlowInked")) this.backplateFrontGlowInked = tag.getBoolean("BPFrontGlowInked");
        else if (tag.contains("BackplateFrontGlowInked")) this.backplateFrontGlowInked = tag.getBoolean("BackplateFrontGlowInked");
        else if (tag.contains("backplateFrontGlowInked")) this.backplateFrontGlowInked = tag.getBoolean("backplateFrontGlowInked");
        if (tag.contains("BPBackGlowInked")) this.backplateBackGlowInked = tag.getBoolean("BPBackGlowInked");
        else if (tag.contains("BackplateBackGlowInked")) this.backplateBackGlowInked = tag.getBoolean("BackplateBackGlowInked");
        else if (tag.contains("backplateBackGlowInked")) this.backplateBackGlowInked = tag.getBoolean("backplateBackGlowInked");
        this.backGlyphGlowInked = tag.getBoolean("BackGlyphGlowInked");
        this.backGlyph = tag.contains("BackGlyph", 10) ? net.minecraft.world.item.ItemStack.parse(registries, tag.getCompound("BackGlyph")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        GridSignBlockEntity.ensureBlockEntityDataId(this.backGlyph);
        if (!this.backGlyphGlowInked && isBackGlyphGlowInked()) this.backGlyphGlowInked = true;

        if (tag.contains("Size")) {
            this.size = tag.getInt("Size");
        } else if (tag.getBoolean("IsBig")) {
            this.size = 2;
        } else {
            this.size = 1;
        }
        this.facingRotation = tag.contains("FacingRotation")
                ? Math.floorMod(tag.getInt("FacingRotation"), 8)
                : -1;

        this.isDummy = tag.getBoolean("IsDummy") || tag.contains("MasterPos");
        this.lastMasterLookupTime = Long.MIN_VALUE;
        if (tag.contains("MasterPos")) {
            this.masterPos = net.minecraft.nbt.NbtUtils.readBlockPos(tag, "MasterPos").orElse(null);
        } else {
            this.masterPos = null;
        }

        this.buttonMode = tag.getInt("ButtonMode");
        buttonPulseTicks = Math.clamp(tag.getInt("ButtonPulseTicks"), 0, MAX_BUTTON_PULSE_TICKS);
        this.syncWord = tag.getBoolean("SyncWord");
        this.isPressed = tag.getBoolean("IsPressed");
        this.pressTicks = tag.getInt("PressTicks");
        this.holdTimeoutTicks = 0;
        this.holdOwner = null;
        this.pinCode = tag.contains("PinCode") ? tag.getString("PinCode") : "";
        this.isPinPowered = tag.getBoolean("IsPinPowered");

        if (level != null && level.isClientSide) {
            dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () ->
                    com.boran.signbuilder.client.ClientHooks.setBlocksDirty(worldPosition)
            );
        }
        markRenderDirty();
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public ItemStack getDroppedItemStack(BlockState state) {
        ItemStack stack = new ItemStack(state.getBlock());

        boolean isCustomized = (this.rgbColor != 0xFFFFFF)
                || this.isRainbow
                || this.isGlowInked
                || (this.wrenchMode != 0)
                || this.customLightOnTicks != 10
                || this.customLightOffTicks != 10
                || this.customLightType != 0
                || this.customLightRange != 8
                || this.customLightOffRange != this.customLightRange
                || this.customLightCloseDelayTicks != 0
                || !this.customLightNightOnly
                || !this.customLightPlayers
                || this.customLightLowPower
                || !this.customLightLookOnly
                || this.isActive
                || !this.detectsMonsters
                || this.detectsAnimals
                || (this.savedMaterial != SignMaterial.DEFAULT)
                || this.hasBackplate
                || !this.backGlyph.isEmpty()
                || (this.buttonMode != 0)
                || (buttonPulseTicks > 0)
                || this.syncWord
                || !this.pinCode.isEmpty()
                || isDiagonalFacing(state);

        if (!isCustomized) {
            return stack;
        }

        CompoundTag beTag = new CompoundTag();
        if (isDiagonalFacing(state)) beTag.putInt("FacingRotation", getFacingRotation());

        if (this.rgbColor != 0xFFFFFF) beTag.putInt("RGBColor", this.rgbColor);
        if (this.isRainbow) beTag.putBoolean("IsRainbow", this.isRainbow);
        if (this.isGlowInked) beTag.putBoolean("IsGlowInked", this.isGlowInked);
        if (this.wrenchMode != 0) beTag.putInt("WrenchMode", this.wrenchMode);
        if (this.isActive) {
            beTag.putBoolean("IsActive", this.isActive);
            beTag.putBoolean("Glowing", this.isActive);
        }
        if (this.customLightOnTicks != 10) beTag.putInt("CustomLightOnTicks", this.customLightOnTicks);
        if (this.customLightOffTicks != 10) beTag.putInt("CustomLightOffTicks", this.customLightOffTicks);
        if (this.customLightType != 0) beTag.putInt("CustomLightType", this.customLightType);
        if (this.customLightRange != 8) beTag.putInt("CustomLightRange", this.customLightRange);
        if (this.customLightOffRange != this.customLightRange) beTag.putInt("CustomLightOffRange", this.customLightOffRange);
        if (this.customLightCloseDelayTicks != 0) beTag.putInt("CustomLightCloseDelayTicks", this.customLightCloseDelayTicks);
        if (!this.customLightNightOnly) beTag.putBoolean("CustomLightNightOnly", false);
        if (!this.customLightPlayers) beTag.putBoolean("CustomLightPlayers", false);
        if (this.customLightLowPower) beTag.putBoolean("CustomLightLowPower", true);
        if (!this.customLightLookOnly) beTag.putBoolean("CustomLightLookOnly", false);
        if (!this.detectsMonsters) beTag.putBoolean("DetectsMonsters", this.detectsMonsters);
        if (this.detectsAnimals) beTag.putBoolean("DetectsAnimals", this.detectsAnimals);
        if (this.savedMaterial != SignMaterial.DEFAULT) beTag.putString("SavedMaterial", this.savedMaterial.name());

        if (this.hasBackplate) {
            beTag.putBoolean("HasBackplate", this.hasBackplate);
            if (this.backplateFrontMaterial != SignMaterial.DEFAULT) beTag.putString("BPFrontMat", this.backplateFrontMaterial.name());
            if (this.backplateBackMaterial != SignMaterial.DEFAULT) beTag.putString("BPBackMat", this.backplateBackMaterial.name());
            if (this.backplateFrontColor != 0xFFFFFF) beTag.putInt("BPFrontColor", this.backplateFrontColor);
            if (this.backplateBackColor != 0xFFFFFF) beTag.putInt("BPBackColor", this.backplateBackColor);
            if (this.backplateFrontRainbow) beTag.putBoolean("BPFrontRainbow", this.backplateFrontRainbow);
            if (this.backplateBackRainbow) beTag.putBoolean("BPBackRainbow", this.backplateBackRainbow);
            if (this.backplateFrontGlowInked) beTag.putBoolean("BPFrontGlowInked", this.backplateFrontGlowInked);
            if (this.backplateBackGlowInked) beTag.putBoolean("BPBackGlowInked", this.backplateBackGlowInked);
            if (!this.backGlyph.isEmpty()) {
                GridSignBlockEntity.ensureBlockEntityDataId(this.backGlyph);
                beTag.put("BackGlyph", this.backGlyph.save(this.level.registryAccess()));
            }
        }

        if (this.buttonMode != 0) beTag.putInt("ButtonMode", this.buttonMode);
        if (buttonPulseTicks > 0) beTag.putInt("ButtonPulseTicks", buttonPulseTicks);
        if (this.syncWord) beTag.putBoolean("SyncWord", this.syncWord);
        if (!this.pinCode.isEmpty()) beTag.putString("PinCode", this.pinCode);

        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, stack, t -> t.merge(beTag));

        if (this.savedMaterial != SignMaterial.DEFAULT) {
            CompoundTag stateTag = new CompoundTag();
            stateTag.putString("material", this.savedMaterial.name().toLowerCase());
            stack.set(net.minecraft.core.component.DataComponents.BLOCK_STATE, net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
        }

        return stack;
    }

    private boolean isDiagonalFacing(BlockState state) {
        if (!state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            return false;
        }
        int cardinalRotation = SignRotation.fromDirection(state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING));
        return getFacingRotation() != cardinalRotation;
    }

    public static int getActualHexColor(int colorValue) {
        if (colorValue > 15 || colorValue < -1) return colorValue;
        return switch (colorValue) {
            case 0 -> 0xFFFFFF; case 1 -> 0xD87F33; case 2 -> 0xB24CD8; case 3 -> 0x6699D8; case 4 -> 0xE5E533; case 5 -> 0x7FCC19;
            case 6 -> 0xF27FA5; case 7 -> 0x4C4C4C; case 8 -> 0x999999; case 9 -> 0x4C7F99; case 10 -> 0x7F3FB2;
            case 11 -> 0x334CB2; case 12 -> 0x664C33; case 13 -> 0x667F33; case 14 -> 0xCF2323; case 15 -> 0x191919;
            default -> 0xFFFFFF;
        };
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LetterBlockEntity entity) {
        if (entity.getSize() > 1 && (level.getGameTime() & 15L) == 0) {
            LetterBlock.unlinkPaneAssembly(level, entity);
        }
        if (entity.isDummy()) {
            return;
        }

        if (!level.isClientSide()) {
            if (entity.getWrenchMode() == 11 && entity.customLightType == 1 && entity.customLightCloseDelayPending) {
                if (entity.customLightCloseDelayRemaining > 0) {
                    entity.customLightCloseDelayRemaining--;
                }
            }
            if (entity.pressTicks > 0) {
                entity.pressTicks--;
                if (entity.pressTicks == 0) {
                    entity.releaseButton();
                }
            }
            if (entity.holdTimeoutTicks > 0) {
                entity.holdTimeoutTicks--;
                if (entity.holdTimeoutTicks == 0 && entity.isPressed) {
                    entity.holdOwner = null;
                    entity.applyPressedState(false, 0);
                    entity.playPressSound(false);
                }
            } else if (entity.buttonMode == 4 && entity.isPressed) {
                entity.applyPressedState(false, 0);
            }
            if (entity.pinResetTicks > 0) {
                entity.pinResetTicks--;
                if (entity.pinResetTicks == 0) {
                    for (BlockPos p : entity.enteredPositions) {
                        BlockEntity be = level.getBlockEntity(p);
                        if (be instanceof LetterBlockEntity rawLbe) {
                            LetterBlockEntity member = LetterBlock.findMaster(level, p, rawLbe);
                            member.isPinPowered = false;
                            member.applyPressedState(false, 0);
                        }
                    }
                    entity.enteredBuffer = "";
                    entity.enteredPositions.clear();
                }
            }
        }

        if (level.isClientSide) {
            boolean dirty = false;
            float hue = (level.getGameTime() % 120) / 120f;
            int rainbowRgb = Color.HSBtoRGB(hue, 1.0f, 1.0f) & 0xFFFFFF;

            if (entity.isRainbow()) {
                entity.rgbColor = rainbowRgb;
                dirty = true;
            }
            if (entity.isBackplateFrontRainbow()) {
                entity.backplateFrontColor = rainbowRgb;
                dirty = true;
            }
            if (entity.isBackplateBackRainbow()) {
                entity.backplateBackColor = rainbowRgb;
                dirty = true;
            }


        }

        if (!level.isClientSide()) {
            if (entity.getWrenchMode() == 0 || entity.getWrenchMode() == 10) {
                int expectedMode = entity.getEmittedLightMode();
                if (state.hasProperty(LetterBlock.LIGHT_MODE) && state.getValue(LetterBlock.LIGHT_MODE) != expectedMode) {
                    LetterBlock.updateLightLevel(level, pos, state, entity);
                }
                return;
            }

            boolean isCurrentlyGlowing = entity.isActive();
            boolean shouldGlow = false;
            long time = level.getGameTime();

            if (entity.isActive() || entity.getWrenchMode() != 0) {
                switch (entity.getWrenchMode()) {
                    case 1: shouldGlow = (time % 20) < 10; break;
                    case 2: shouldGlow = isCurrentlyGlowing; if (time % 4 == 0 && Math.random() > 0.7) shouldGlow = !isCurrentlyGlowing; break;
                    case 3: shouldGlow = SignRotation.calculateWaveGlow(pos, state, entity.getFacingRotation(), time); break;
                    case 4: shouldGlow = (time % 60) < 30; break;
                    case 5:
                        if (Math.floorMod(time + pos.asLong(), 10L) == 0) {
                            AABB bounds = new AABB(pos).inflate(entity.getSize() == 3 ? 10.0 : (entity.getSize() == 2 ? 8.0 : 6.0));
                            shouldGlow = !level.getEntitiesOfClass(LivingEntity.class, bounds,
                                    t -> t instanceof Player ||
                                            (entity.doesDetectMonsters() && t instanceof Monster) ||
                                            (entity.doesDetectAnimals() && t instanceof Animal)).isEmpty();
                        } else shouldGlow = isCurrentlyGlowing; break;
                    case 6: shouldGlow = (time % 20 == 0) ? level.isNight() : isCurrentlyGlowing; break;
                    case 7:
                        if (Math.floorMod(time + pos.asLong(), 10L) == 0) {
                            entity.isAudioPlaying = false;
                            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-5, -5, -5), pos.offset(5, 5, 5))) {
                                if (level.getBlockEntity(p) instanceof JukeboxBlockEntity jbe) {
                                    if (jbe.getSongPlayer().isPlaying()) { entity.isAudioPlaying = true; break; }
                                }
                            }
                        }
                        shouldGlow = entity.isAudioPlaying && Math.random() > 0.2;
                        break;
                    case 8: shouldGlow = (time % 6) < 3; break;
                    case 9:
                        if (Math.floorMod(time + pos.asLong(), 5L) == 0) {
                            AABB bounds = new AABB(pos);
                            if (entity.getSize() == 3) bounds = bounds.inflate(2.0);
                            else if (entity.getSize() == 2) bounds = bounds.inflate(1.0);
                            shouldGlow = false;
                            for (Player p : level.players()) {
                                if (p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 256) {
                                    Vec3 eye = p.getEyePosition();
                                    Vec3 look = p.getLookAngle();
                                    Vec3 end = eye.add(look.x * 16, look.y * 16, look.z * 16);
                                    if (bounds.clip(eye, end).isPresent()) {
                                        shouldGlow = true;
                                        break;
                                    }
                                }
                            }
                        } else {
                            shouldGlow = isCurrentlyGlowing;
                        }
                        break;
                    case 11:
                        if (entity.customLightType == 1) {
                            if (Math.floorMod(time + pos.asLong(), 10L) == 0) {
                                boolean hasSelectedTargets = entity.customLightPlayers || entity.doesDetectMonsters() || entity.doesDetectAnimals();
                                if (!hasSelectedTargets) {
                                    entity.customLightCloseDelayPending = false;
                                    entity.customLightCloseDelayRemaining = 0;
                                    shouldGlow = false;
                                } else {
                                    int threshold = isCurrentlyGlowing ? entity.customLightOffRange : entity.customLightRange;
                                    AABB customBounds = new AABB(pos).inflate(threshold);
                                    double thresholdSquared = threshold * (double) threshold;
                                    double centerX = pos.getX() + 0.5;
                                    double centerY = pos.getY() + 0.5;
                                    double centerZ = pos.getZ() + 0.5;
                                    Predicate<LivingEntity> inRange = target -> target.distanceToSqr(centerX, centerY, centerZ) <= thresholdSquared;
                                    List<? extends LivingEntity> targets;
                                    if (entity.customLightPlayers && !entity.doesDetectMonsters() && !entity.doesDetectAnimals()) {
                                        targets = level.getEntitiesOfClass(Player.class, customBounds, inRange);
                                    } else if (!entity.customLightPlayers && entity.doesDetectMonsters() && !entity.doesDetectAnimals()) {
                                        targets = level.getEntitiesOfClass(Monster.class, customBounds, inRange);
                                    } else if (!entity.customLightPlayers && !entity.doesDetectMonsters() && entity.doesDetectAnimals()) {
                                        targets = level.getEntitiesOfClass(Animal.class, customBounds, inRange);
                                    } else {
                                        targets = level.getEntitiesOfClass(LivingEntity.class, customBounds,
                                                target -> ((target instanceof Player && entity.customLightPlayers) ||
                                                        (entity.doesDetectMonsters() && target instanceof Monster) ||
                                                        (entity.doesDetectAnimals() && target instanceof Animal)) && inRange.test(target));
                                    }
                                    if (!targets.isEmpty()) {
                                        entity.customLightCloseDelayPending = false;
                                        entity.customLightCloseDelayRemaining = 0;
                                        shouldGlow = true;
                                    } else if (isCurrentlyGlowing && entity.customLightCloseDelayTicks > 0) {
                                        if (!entity.customLightCloseDelayPending) {
                                            entity.customLightCloseDelayPending = true;
                                            entity.customLightCloseDelayRemaining = entity.customLightCloseDelayTicks;
                                            shouldGlow = true;
                                        } else {
                                            shouldGlow = entity.customLightCloseDelayRemaining > 0;
                                            if (!shouldGlow) {
                                                entity.customLightCloseDelayPending = false;
                                                entity.customLightCloseDelayRemaining = 0;
                                            }
                                        }
                                    } else {
                                        entity.customLightCloseDelayPending = false;
                                        entity.customLightCloseDelayRemaining = 0;
                                        shouldGlow = false;
                                    }
                                }
                            } else {
                                shouldGlow = isCurrentlyGlowing;
                            }
                        } else if (entity.customLightType == 2) {
                            if (Math.floorMod(time + pos.asLong(), 20L) == 0) {
                                shouldGlow = level.isNight() == entity.customLightNightOnly;
                            } else {
                                shouldGlow = isCurrentlyGlowing;
                            }
                        } else if (entity.customLightType == 3) {
                            if (Math.floorMod(time + pos.asLong(), 10L) == 0) {
                                AABB lookBounds = new AABB(pos);
                                if (entity.getSize() == 3) lookBounds = lookBounds.inflate(2.0);
                                else if (entity.getSize() == 2) lookBounds = lookBounds.inflate(1.0);
                                boolean lookedAt = false;
                                for (Player player : level.players()) {
                                    if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 256.0) {
                                        Vec3 eye = player.getEyePosition();
                                        Vec3 look = player.getLookAngle();
                                        Vec3 end = eye.add(look.x * 16.0, look.y * 16.0, look.z * 16.0);
                                        if (lookBounds.clip(eye, end).isPresent()) {
                                            lookedAt = true;
                                            break;
                                        }
                                    }
                                }
                                shouldGlow = entity.customLightLookOnly == lookedAt;
                            } else {
                                shouldGlow = isCurrentlyGlowing;
                            }
                        } else {
                            int cycleLength = entity.customLightOnTicks + entity.customLightOffTicks;
                            shouldGlow = Math.floorMod(time, cycleLength) < entity.customLightOnTicks;
                        }
                        break;
                }
            }
            if (shouldGlow != isCurrentlyGlowing) {
                entity.setActive(shouldGlow);
                LetterBlock.updateLightLevel(level, pos, state, entity);
            } else {
                int expectedMode = entity.getEmittedLightMode();
                if (state.hasProperty(LetterBlock.LIGHT_MODE) && state.getValue(LetterBlock.LIGHT_MODE) != expectedMode) {
                    LetterBlock.updateLightLevel(level, pos, state, entity);
                }
            }
        }
    }

    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1000000.0);
    }
}
