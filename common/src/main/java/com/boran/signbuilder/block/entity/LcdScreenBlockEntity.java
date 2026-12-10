package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.util.LcdTextEffects;
import com.boran.signbuilder.util.LcdDocument;
import com.boran.signbuilder.util.LcdPixelArt;
import com.boran.signbuilder.util.LcdLoopContent;
import com.boran.signbuilder.block.LcdScreenBlock;
import com.boran.signbuilder.config.SignBuilderConfig;
import com.boran.signbuilder.util.StorageAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class LcdScreenBlockEntity extends BlockEntity {

    private String text = "";
    private int mode = 0;
    private int mode2 = 0;
    private int align = 1;
    private int speed = 2;
    private int fontSize = 1;
    private int color = 0x00FF66;
    private boolean rainbow = false;
    private boolean glow = true;
    private int theme = 0;
    private int widgetTL = 0;
    private int widgetTR = 0;
    private int widgetBL = 0;
    private int widgetBR = 0;
    private int fontStyle = 0;
    private int visualAnim = 0;
    private LcdPixelArt pixelArt = LcdPixelArt.EMPTY;
    private boolean pixelArtOutput;

    private boolean loopEnabled = false;
    private boolean loopShuffle = false;
    private int loopTransition = 1;
    private int[] loopAnims = new int[0];
    private List<LcdLoopContent> loopContent = List.of();
    private LcdLoopContent.Document lastLoopDocument;
    private String[] resolvedLoopDocument;
    private long loopDocumentTick;

    public LcdLoopContent getLoopContent(int index) {
        return index >= 0 && index < loopContent.size() ? loopContent.get(index) : LcdLoopContent.EMPTY;
    }

    public void setLoopContent(List<LcdLoopContent> content) {
        loopContent = List.copyOf(content);
        lastLoopDocument = null;
    }

    public String[] resolveLoopDocument(LcdLoopContent.Document document, @Nullable Level level) {
        long tick = level == null ? 0 : level.getGameTime();
        if (lastLoopDocument != document || tick - loopDocumentTick >= 4 || tick < loopDocumentTick) {
            lastLoopDocument = document;
            loopDocumentTick = tick;
            resolvedLoopDocument = new String[document.lines().size()];
            for (int i = 0; i < resolvedLoopDocument.length; i++) {
                resolvedLoopDocument[i] = LcdTextFormatter.resolveAll(document.lines().get(i), level, worldPosition);
            }
        }
        return resolvedLoopDocument;
    }
    private int[] loopDurations = new int[0];
    private int[] loopColors = new int[0];
    private String[] loopTexts1 = new String[0];
    private String[] loopTexts2 = new String[0];
    private int[] loopModes1 = new int[0];
    private int[] loopModes2 = new int[0];
    private int[] loopAligns = new int[0];

    public static final int VISUAL_ANIMATION_COUNT = 70;
    public static final int REMOVED_SIGNAL_ROUTE = 61;
    public static final int LOOP_PIXEL_ART = 65;
    public static final int STORAGE_SHELF_CARDS = 6;
    public static final int STORAGE_SHIPMENT_BOARD = 7;
    public static final int STORAGE_HEATMAP = 8;
    public static final int STORAGE_CRITICAL_BOARD = 9;
    public static final int STORAGE_STYLE_COUNT = STORAGE_CRITICAL_BOARD + 1;

    public static int normalizeLoopAnimation(int animation) {
        return animation == LOOP_PIXEL_ART ? animation : normalizeVisualAnimation(animation);
    }

    public static int normalizeVisualAnimation(int animation) {
        return animation == REMOVED_SIGNAL_ROUTE || animation == LOOP_PIXEL_ART ? 0 : net.minecraft.util.Mth.clamp(animation, 0, VISUAL_ANIMATION_COUNT);
    }
    public static final int MAX_LOOP_STEPS = 64;
    public static final int MAX_LINKED_STORAGES = 32;
    public static final double MAX_LINK_DISTANCE = 48.0;
    public static final int MAX_SYNCED_ITEMS = 256;
    public static final int MAX_SYNCED_SLOTS = 216;
    public static final int MAX_WATCHLIST_ITEMS = 24;
    public static final int MAX_ALLOWED_PLAYERS = 16;
    private static final int FLOW_RING_SIZE = 30;
    private static final ThreadLocal<int[]> LOOP_PERM_SCRATCH = ThreadLocal.withInitial(() -> new int[MAX_LOOP_STEPS * 2]);

    @Nullable
    private UUID ownerUuid = null;
    private String ownerName = "";
    private boolean locked = false;
    private final List<String> allowedPlayers = new ArrayList<>();

    public record LocatedContainer(BlockPos minPos, BlockPos maxPos, int itemCount) {}
    public record LoopPlaybackState(int stepIndex, int animId, int stepColor, long elapsedMs, long stepDurationMs,
                                    float transitionIntensity, boolean transitionOutgoing, int effectiveTransition) {}

    private final List<BlockPos> linkedStoragePositions = new ArrayList<>();
    private final List<ItemStack> watchlistItems = new ArrayList<>();
    private int storageMonitorMode = 0;
    private int storageStyle = 0;
    private int storageFilterMode = 0;
    private int storageFlowMode = 0;

    private int storagePercent = 0;
    private int storageTotalItems = 0;
    private int storageMaxCapacity = 0;
    private int storageFilledSlots = 0;
    private int storageTotalSlots = 0;
    private int storageUniqueTypes = 0;
    private int storageNetRatePerHour = 0;
    private byte[] storageSlotFills = new byte[0];
    private byte[] storageContainerFill = new byte[0];
    private int[] storageSlotPalette = new int[0];
    private int[] storageSlotCounts = new int[0];
    private ItemStack[] storageItemStacks = new ItemStack[0];
    private String[] storageItemNames = new String[0];
    private int[] storageItemCounts = new int[0];
    private int[] storageItemShares = new int[0];
    private int[] storageItemRatesPerHour = new int[0];
    private byte[] storageItemPinned = new byte[0];

    private transient final int[] flowTotalHistory = new int[FLOW_RING_SIZE];
    private transient final long[] flowTickHistory = new long[FLOW_RING_SIZE];
    private transient final Map<String, ItemFlowHistory> flowItemHistory = new HashMap<>();
    private transient int flowHead = 0;
    private transient int flowSampleCount = 0;
    private transient long lastFlowSampleTick = -100L;

    public long lastRenderNanoTime = 0L;
    public long lastRenderGameTime = -1L;
    public float lastRenderPartialTick = -1.0f;
    public BlockPos activeRenderPos = null;

    public BlockPos cachedMasterPos = null;
    public int cachedWidthBlocks = 1;
    public int cachedHeightBlocks = 1;
    public long lastCacheUpdateTick = -100L;

    private int[] documentStyles = new int[0];
    private String[] resolvedLines = { "" };
    public long lastResolvedTick = -100L;
    public String lastResolvedRawText = null;

    public String cachedWidgetTLText = "";
    public String cachedWidgetTRText = "";
    public String cachedWidgetBLText = "";
    public String cachedWidgetBRText = "";
    public long lastWidgetTick = -100L;

    public void invalidateGridCache() {
        this.cachedMasterPos = null;
        this.lastCacheUpdateTick = -100L;
    }

    public LcdScreenBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LCD_SCREEN_BLOCK_ENTITY.get(), pos, state);
    }

    public String getText() {
        return text != null ? text : "";
    }

    public void setText(String text) {
        this.text = text != null ? text : "";
        this.lastResolvedRawText = null;
        setChanged();
        sync();
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = LcdTextEffects.normalize(mode);
        setChanged();
        sync();
    }

    public int getMode2() {
        return mode2;
    }

    public void setMode2(int mode2) {
        this.mode2 = LcdTextEffects.normalize(mode2);
        setChanged();
        sync();
    }

    public int getAlign() {
        return align;
    }

    public void setAlign(int align) {
        this.align = Math.max(0, Math.min(2, align));
        setChanged();
        sync();
    }

    public int getSpeed() {
        return speed;
    }

    public void setSpeed(int speed) {
        this.speed = Math.max(1, Math.min(4, speed));
        setChanged();
        sync();
    }

    public int getFontSize() {
        return fontSize;
    }

    public void setFontSize(int fontSize) {
        this.fontSize = Math.max(0, Math.min(3, fontSize));
        setChanged();
        sync();
    }

    public int getColor() {
        return color;
    }

    public void setColor(int color) {
        this.color = color;
        setChanged();
        sync();
    }

    public boolean isRainbow() {
        return rainbow;
    }

    public void setRainbow(boolean rainbow) {
        this.rainbow = rainbow;
        setChanged();
        sync();
    }

    public boolean isGlow() {
        return glow;
    }

    public void setGlow(boolean glow) {
        this.glow = glow;
        setChanged();
        sync();
    }

    public int getTheme() {
        return theme;
    }

    public void setTheme(int theme) {
        this.theme = Math.max(0, Math.min(14, theme));
        setChanged();
        sync();
    }

    public int getWidgetTL() {
        return widgetTL;
    }

    public void setWidgetTL(int widgetTL) {
        this.widgetTL = Math.max(0, Math.min(11, widgetTL));
        setChanged();
        sync();
    }

    public int getWidgetTR() {
        return widgetTR;
    }

    public void setWidgetTR(int widgetTR) {
        this.widgetTR = Math.max(0, Math.min(11, widgetTR));
        setChanged();
        sync();
    }

    public int getWidgetBL() {
        return widgetBL;
    }

    public void setWidgetBL(int widgetBL) {
        this.widgetBL = Math.max(0, Math.min(11, widgetBL));
        setChanged();
        sync();
    }

    public int getWidgetBR() {
        return widgetBR;
    }

    public void setWidgetBR(int widgetBR) {
        this.widgetBR = Math.max(0, Math.min(11, widgetBR));
        setChanged();
        sync();
    }

    public boolean isShowTime() {
        return widgetTL == 1 || widgetTR == 1 || widgetBL == 1 || widgetBR == 1;
    }

    public boolean isShowWeather() {
        return widgetTL == 2 || widgetTR == 2 || widgetBL == 2 || widgetBR == 2;
    }

    public boolean isShowPlayer() {
        return widgetTL == 3 || widgetTR == 3 || widgetBL == 3 || widgetBR == 3;
    }

    public boolean isShowDay() {
        return widgetTL == 4 || widgetTR == 4 || widgetBL == 4 || widgetBR == 4;
    }

    public boolean hasWidgets() {
        return widgetTL > 0 || widgetTR > 0 || widgetBL > 0 || widgetBR > 0;
    }

    public int getFontStyle() {
        return fontStyle;
    }

    public void setFontStyle(int fontStyle) {
        this.fontStyle = Math.max(0, Math.min(3, fontStyle));
        setChanged();
        sync();
    }

    public int getVisualAnim() {
        return visualAnim;
    }

    public void setVisualAnim(int visualAnim) {
        this.visualAnim = normalizeVisualAnimation(visualAnim);
        setChanged();
        sync();
    }

    public boolean isLoopEnabled() {
        return loopEnabled;
    }

    public boolean isActiveVisualLoop() {
        return storageMonitorMode == 0 && loopEnabled && loopAnims != null && loopAnims.length > 0;
    }

    public boolean isLoopShuffle() {
        return loopShuffle;
    }

    public int getLoopTransition() {
        return loopTransition;
    }

    public int getLoopStepCount() {
        return loopAnims != null ? loopAnims.length : 0;
    }

    public int[] getLoopAnims() {
        return loopAnims != null ? loopAnims.clone() : new int[0];
    }

    public int[] getLoopDurations() {
        return loopDurations != null ? loopDurations.clone() : new int[0];
    }

    public int[] getLoopColors() {
        return loopColors != null ? loopColors.clone() : new int[0];
    }

    public String[] getLoopTexts1() {
        return loopTexts1 != null ? loopTexts1.clone() : new String[0];
    }

    public String[] getLoopTexts2() {
        return loopTexts2 != null ? loopTexts2.clone() : new String[0];
    }

    public int[] getLoopModes1() {
        return loopModes1 != null ? loopModes1.clone() : new int[0];
    }

    public int[] getLoopModes2() {
        return loopModes2 != null ? loopModes2.clone() : new int[0];
    }

    public int[] getLoopAligns() {
        return loopAligns != null ? loopAligns.clone() : new int[0];
    }

    public void setLoopConfig(boolean enabled, boolean shuffle, int transition,
                              int[] anims, int[] durations, int[] colors,
                              String[] texts1, String[] texts2, int[] modes1, int[] modes2, int[] aligns) {
        this.loopEnabled = enabled;
        this.loopShuffle = shuffle;
        this.loopTransition = Math.max(0, Math.min(9, transition));
        int count = anims != null ? Math.min(MAX_LOOP_STEPS, anims.length) : 0;
        this.loopAnims = new int[count];
        this.loopDurations = new int[count];
        this.loopColors = new int[count];
        this.loopTexts1 = new String[count];
        this.loopTexts2 = new String[count];
        this.loopModes1 = new int[count];
        this.loopModes2 = new int[count];
        this.loopAligns = new int[count];
        for (int i = 0; i < count; i++) {
            this.loopAnims[i] = normalizeLoopAnimation(anims[i]);
            int dur = (durations != null && i < durations.length) ? durations[i] : 6;
            this.loopDurations[i] = Math.max(1, Math.min(999, dur));
            int col = (colors != null && i < colors.length) ? colors[i] : -1;
            this.loopColors[i] = (col < 0) ? Math.max(-2, col) : (col & 0xFFFFFF);
            this.loopTexts1[i] = (texts1 != null && i < texts1.length && texts1[i] != null) ? texts1[i] : "";
            this.loopTexts2[i] = (texts2 != null && i < texts2.length && texts2[i] != null) ? texts2[i] : "";
            this.loopModes1[i] = (modes1 != null && i < modes1.length) ? LcdTextEffects.override(modes1[i]) : -1;
            this.loopModes2[i] = (modes2 != null && i < modes2.length) ? LcdTextEffects.override(modes2[i]) : -1;
            this.loopAligns[i] = (aligns != null && i < aligns.length && aligns[i] >= 0 && aligns[i] <= 2) ? aligns[i] : -1;
        }
        setChanged();
        sync();
    }

    public void setLoopConfig(boolean enabled, boolean shuffle, int transition, int[] anims, int[] durations, int[] colors) {
        setLoopConfig(enabled, shuffle, transition, anims, durations, colors, null, null, null, null, null);
    }

    private int lastLoopStepIdx = -1;
    private String lastLoopRaw1 = null;
    private String lastLoopRaw2 = null;
    private String cachedLoopLine1 = "";
    private String cachedLoopLine2 = "";
    private long lastLoopTick = -100L;

    public static String clampSceneText(String text) {
        if (text == null) return "";
        if (text.length() <= 128) return text;
        return text.substring(0, Character.isHighSurrogate(text.charAt(127)) ? 127 : 128);
    }

    public boolean hasSceneOverlay(int index) {
        return index >= 0 && index < loopTexts1.length
                && (!loopTexts1[index].isEmpty() || !loopTexts2[index].isEmpty());
    }

    public String getLoopResolvedLine(int stepIdx, int line, @Nullable Level level) {
        if (stepIdx >= 0 && stepIdx < loopAnims.length) {
            String raw1 = (loopTexts1 != null && stepIdx < loopTexts1.length && loopTexts1[stepIdx] != null) ? loopTexts1[stepIdx] : "";
            String raw2 = (loopTexts2 != null && stepIdx < loopTexts2.length && loopTexts2[stepIdx] != null) ? loopTexts2[stepIdx] : "";
            if (!raw1.isEmpty() || !raw2.isEmpty()) {
                long currentTick = level != null ? level.getGameTime() : 0L;
                boolean hasVars = raw1.indexOf('{') >= 0 || raw2.indexOf('{') >= 0;
                if (stepIdx != this.lastLoopStepIdx || !raw1.equals(this.lastLoopRaw1) || !raw2.equals(this.lastLoopRaw2) || (hasVars && currentTick - this.lastLoopTick >= 4L)) {
                    this.lastLoopStepIdx = stepIdx;
                    this.lastLoopRaw1 = raw1;
                    this.lastLoopRaw2 = raw2;
                    this.lastLoopTick = currentTick;
                    this.cachedLoopLine1 = !raw1.isEmpty() ? LcdTextFormatter.resolveAll(raw1, level, this.worldPosition) : "";
                    this.cachedLoopLine2 = !raw2.isEmpty() ? LcdTextFormatter.resolveAll(raw2, level, this.worldPosition) : "";
                }
                if (line == 0 && !raw1.isEmpty()) {
                    return this.cachedLoopLine1;
                }
                if (line == 1 && !raw2.isEmpty()) {
                    return this.cachedLoopLine2;
                }
            }
        }
        return stepIdx >= 0 && stepIdx < loopAnims.length && loopAnims[stepIdx] != 0 ? "" : getResolvedLine(line, level);
    }

    public int getLoopEffectiveMode(int stepIdx, int line) {
        if (stepIdx >= 0 && stepIdx < loopAnims.length) {
            if (line == 0 && loopModes1 != null && stepIdx < loopModes1.length && loopModes1[stepIdx] >= 0) {
                return loopModes1[stepIdx];
            }
            if (line == 1 && loopModes2 != null && stepIdx < loopModes2.length && loopModes2[stepIdx] >= 0) {
                return loopModes2[stepIdx];
            }
        }
        return line == 0 ? this.mode : this.mode2;
    }

    public int getLoopEffectiveAlign(int stepIdx) {
        if (stepIdx >= 0 && stepIdx < loopAnims.length) {
            if (loopAligns != null && stepIdx < loopAligns.length && loopAligns[stepIdx] >= 0) {
                return loopAligns[stepIdx];
            }
        }
        return this.align;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static void fillRawPermutation(int[] out, int offset, int n, long epoch, long posSeed) {
        for (int i = 0; i < n; i++) {
            out[offset + i] = i;
        }
        long seed = mix64(epoch * 0x9E3779B97F4A7C15L ^ mix64(posSeed ^ 0xD1B54A32D192ED03L));
        for (int i = n - 1; i > 0; i--) {
            seed = mix64(seed + 0x9E3779B97F4A7C15L);
            int j = (int) Math.floorMod(seed >>> 1, i + 1);
            int tmp = out[offset + i];
            out[offset + i] = out[offset + j];
            out[offset + j] = tmp;
        }
    }

    public static LoopPlaybackState resolveLoopPlayback(int[] anims, int[] durations, int[] colors,
                                                        boolean shuffle, int transition, long posSeed, long timeMs) {
        int n = anims != null ? Math.min(MAX_LOOP_STEPS, anims.length) : 0;
        if (n <= 0) {
            return new LoopPlaybackState(0, 1, -1, 0L, 6000L, 0.0f, false, 0);
        }
        if (n == 1) {
            int anim = normalizeLoopAnimation(anims[0]);
            int col = (colors != null && colors.length > 0) ? colors[0] : -1;
            long stepMs = ((durations != null && durations.length > 0) ? Math.max(1, Math.min(999, durations[0])) : 6) * 1000L;
            long el = Math.floorMod(timeMs, stepMs);
            return new LoopPlaybackState(0, anim, col, el, stepMs, 0.0f, false, 0);
        }

        long totalMs = 0L;
        for (int i = 0; i < n; i++) {
            int d = (durations != null && i < durations.length) ? Math.max(1, Math.min(999, durations[i])) : 6;
            totalMs += d * 1000L;
        }
        if (totalMs <= 0L) totalMs = n * 6000L;

        long epoch = Math.floorDiv(timeMs, totalMs);
        long posMs = Math.floorMod(timeMs, totalMs);

        int[] scratch = LOOP_PERM_SCRATCH.get();
        if (shuffle) {
            if (n == 2) {
                int first = (int) (posSeed & 1L);
                scratch[0] = first;
                scratch[1] = 1 - first;
            } else {
                fillRawPermutation(scratch, 0, n, epoch, posSeed);
                fillRawPermutation(scratch, MAX_LOOP_STEPS, n, epoch - 1L, posSeed);
                int prevLast = scratch[MAX_LOOP_STEPS + n - 1];
                if (scratch[0] == prevLast) {
                    int tmp = scratch[0];
                    scratch[0] = scratch[1];
                    scratch[1] = tmp;
                }
            }
        }

        for (int slot = 0; slot < n; slot++) {
            int idx = shuffle ? scratch[slot] : slot;
            int d = (durations != null && idx < durations.length) ? Math.max(1, Math.min(999, durations[idx])) : 6;
            long stepMs = d * 1000L;
            if (posMs < stepMs || slot == n - 1) {
                long elapsedMs = Math.max(0L, Math.min(stepMs - 1L, posMs));
                long remainingMs = stepMs - elapsedMs;
                float intensity = 0.0f;
                boolean outgoing = false;
                int effTrans = 0;
                if (transition > 0) {
                    long transHalfMs = Math.min(260L, stepMs / 5L);
                    if (transHalfMs > 0L) {
                        if (elapsedMs < transHalfMs) {
                            intensity = 1.0f - ((float) elapsedMs / (float) transHalfMs);
                            outgoing = false;
                        } else if (remainingMs < transHalfMs) {
                            intensity = 1.0f - ((float) remainingMs / (float) transHalfMs);
                            outgoing = true;
                        }
                    }
                    if (intensity > 0.0f) {
                        if (transition == 9) {
                            long boundaryId = epoch * (long) n + slot + (outgoing ? 1L : 0L);
                            long h = mix64(boundaryId * 0x9E3779B97F4A7C15L ^ mix64(posSeed ^ 0x517CC1B727220A95L));
                            effTrans = 1 + (int) Math.floorMod(h >>> 1, 8);
                        } else {
                            effTrans = Math.min(8, transition);
                        }
                    }
                }
                int anim = normalizeLoopAnimation(anims[idx]);
                int col = (colors != null && idx < colors.length) ? colors[idx] : -1;
                return new LoopPlaybackState(idx, anim, col, elapsedMs, stepMs, intensity, outgoing, effTrans);
            }
            posMs -= stepMs;
        }
        return new LoopPlaybackState(0, normalizeLoopAnimation(anims[0]), -1, 0L, 6000L, 0.0f, false, 0);
    }

    public boolean hasLinkedStorage() {
        return !linkedStoragePositions.isEmpty();
    }

    public int getLinkedStorageCount() {
        return linkedStoragePositions.size();
    }

    public List<BlockPos> getLinkedStoragePositions() {
        return linkedStoragePositions;
    }

    @Nullable
    public BlockPos getLinkedStoragePos() {
        return linkedStoragePositions.isEmpty() ? null : linkedStoragePositions.get(0);
    }

    public void resetFlowHistory() {
        Arrays.fill(this.flowTotalHistory, 0);
        Arrays.fill(this.flowTickHistory, 0L);
        this.flowItemHistory.clear();
        this.flowHead = 0;
        this.flowSampleCount = 0;
        this.lastFlowSampleTick = -100L;
        this.storageNetRatePerHour = 0;
        this.storageItemRatesPerHour = new int[this.storageItemCounts != null ? this.storageItemCounts.length : 0];
    }

    public static String makeItemKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        String id = Registry.ITEM.getKey(stack.getItem()).toString();
        if (stack.hasCustomHoverName()) {
            return id + "|" + stack.getHoverName().getString();
        }
        return id;
    }

    public static boolean matchesTargetItem(ItemStack candidate, ItemStack target) {
        if (candidate == null || candidate.isEmpty() || target == null || target.isEmpty()) return false;
        if (candidate.getItem() != target.getItem()) return false;
        if (target.hasCustomHoverName() || candidate.hasCustomHoverName()) {
            return candidate.getHoverName().getString().equals(target.getHoverName().getString());
        }
        return true;
    }

    public static ItemStack cleanWatchlistCopy(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = new ItemStack(stack.getItem(), 1);
        if (stack.hasCustomHoverName()) {
            copy.setHoverName(stack.getHoverName());
        }
        return copy;
    }

    public void setLinkedStoragePos(@Nullable BlockPos pos) {
        this.linkedStoragePositions.clear();
        if (pos != null) {
            this.linkedStoragePositions.add(pos.immutable());
        }
        this.storageContainerFill = new byte[0];
        resetFlowHistory();
        this.lastResolvedRawText = null;
        setChanged();
        sync();
    }

    public void setLinkedStoragePositions(List<BlockPos> positions) {
        this.linkedStoragePositions.clear();
        if (positions != null) {
            for (BlockPos p : positions) {
                if (p != null && !this.linkedStoragePositions.contains(p)) {
                    this.linkedStoragePositions.add(p.immutable());
                    if (this.linkedStoragePositions.size() >= MAX_LINKED_STORAGES) {
                        break;
                    }
                }
            }
        }
        this.storageContainerFill = new byte[0];
        resetFlowHistory();
        this.lastResolvedRawText = null;
        setChanged();
        sync();
    }

    public int getStorageMonitorMode() {
        return storageMonitorMode;
    }

    public void setStorageMonitorMode(int mode) {
        this.storageMonitorMode = Math.max(0, Math.min(1, mode));
        setChanged();
        sync();
    }

    public int getStorageStyle() {
        return storageStyle;
    }

    public void setStorageStyle(int style) {
        this.storageStyle = net.minecraft.util.Mth.clamp(style, 0, STORAGE_STYLE_COUNT - 1);
        setChanged();
        sync();
    }

    public int getStorageFilterMode() {
        return storageFilterMode;
    }

    public void setStorageFilterMode(int filterMode) {
        this.storageFilterMode = Math.max(0, Math.min(2, filterMode));
        setChanged();
        sync();
    }

    public int getStorageFlowMode() {
        return storageFlowMode;
    }

    public void setStorageFlowMode(int flowMode) {
        this.storageFlowMode = Math.max(0, Math.min(2, flowMode));
        setChanged();
        sync();
    }

    public List<ItemStack> getWatchlistItems() {
        List<ItemStack> out = new ArrayList<>(this.watchlistItems.size());
        for (ItemStack st : this.watchlistItems) {
            if (st != null && !st.isEmpty()) {
                out.add(st.copy());
            }
        }
        return out;
    }

    public void setWatchlistItems(List<ItemStack> items) {
        this.watchlistItems.clear();
        if (items != null) {
            for (ItemStack st : items) {
                if (st == null || st.isEmpty()) continue;
                ItemStack cleaned = cleanWatchlistCopy(st);
                boolean dup = false;
                for (ItemStack existing : this.watchlistItems) {
                    if (matchesTargetItem(existing, cleaned)) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    this.watchlistItems.add(cleaned);
                    if (this.watchlistItems.size() >= MAX_WATCHLIST_ITEMS) {
                        break;
                    }
                }
            }
        }
        setChanged();
        sync();
    }

    public int getStorageNetRatePerHour() {
        return storageNetRatePerHour;
    }

    public int getStorageTopRatePerHour(int index) {
        if (storageItemRatesPerHour == null || index < 0 || index >= storageItemRatesPerHour.length) return 0;
        return storageItemRatesPerHour[index];
    }

    public boolean isStorageTopPinned(int index) {
        if (storageItemPinned == null || index < 0 || index >= storageItemPinned.length) return false;
        return storageItemPinned[index] != 0;
    }

    public static String formatFlowRateText(int ratePerHour, int flowMode, boolean includeArrow, boolean showZero) {
        int effectiveMode = (flowMode <= 0) ? 1 : flowMode;
        int val = (effectiveMode == 1) ? Math.round(ratePerHour / 60.0f) : ratePerHour;
        if (val == 0 && !showZero) {
            return "";
        }
        String unit = Component.translatable(effectiveMode == 2
                ? "gui.signbuilder.lcd.storage.per_hour"
                : "gui.signbuilder.lcd.storage.per_min").getString();
        if (val > 0) {
            return (includeArrow ? "▲+" : "+") + formatCompactCount(val) + unit;
        }
        if (val < 0) {
            return (includeArrow ? "▼-" : "-") + formatCompactCount(Math.abs(val)) + unit;
        }
        return "0" + unit;
    }

    public int getStorageTotalItems() {
        return storageTotalItems;
    }

    public int getStorageMaxCapacity() {
        return storageMaxCapacity;
    }

    public int getStorageFilledSlots() {
        return storageFilledSlots;
    }

    public int getStorageTotalSlots() {
        return storageTotalSlots;
    }

    public int getStorageUniqueTypes() {
        return storageUniqueTypes;
    }

    public int getStorageContainerFill(int index) {
        return index >= 0 && index < storageContainerFill.length ? storageContainerFill[index] : -1;
    }

    public byte[] getStorageSlotFills() {
        return storageSlotFills != null ? storageSlotFills : new byte[0];
    }

    public int getStorageSlotFill(int slot) {
        if (storageSlotFills == null || slot < 0 || slot >= storageSlotFills.length) return 0;
        return storageSlotFills[slot] & 0xFF;
    }

    public int getStorageSlotCountVal(int slot) {
        if (storageSlotCounts == null || slot < 0 || slot >= storageSlotCounts.length) return 0;
        return storageSlotCounts[slot];
    }

    public ItemStack getStorageSlotStack(int slot) {
        if (storageSlotPalette == null || slot < 0 || slot >= storageSlotPalette.length) return ItemStack.EMPTY;
        int palIdx = storageSlotPalette[slot];
        if (palIdx < 0 || storageItemStacks == null || palIdx >= storageItemStacks.length) return ItemStack.EMPTY;
        ItemStack st = storageItemStacks[palIdx];
        return st != null ? st : ItemStack.EMPTY;
    }

    public int getStorageEntryCount() {
        return storageItemCounts != null ? storageItemCounts.length : 0;
    }

    public ItemStack getStorageTopStack(int index) {
        if (storageItemStacks == null || index < 0 || index >= storageItemStacks.length) return ItemStack.EMPTY;
        ItemStack st = storageItemStacks[index];
        return st != null ? st : ItemStack.EMPTY;
    }

    public int getStorageTopCount(int index) {
        if (storageItemCounts == null || index < 0 || index >= storageItemCounts.length) return 0;
        return storageItemCounts[index];
    }

    public int getStorageTopShare(int index) {
        if (storageItemShares == null || index < 0 || index >= storageItemShares.length) return 0;
        return storageItemShares[index];
    }

    public String getStorageTopDisplayName(int index) {
        if (index < 0 || index >= getStorageEntryCount()) return "";
        ItemStack st = getStorageTopStack(index);
        if (!st.isEmpty()) {
            return st.getHoverName().getString();
        }
        if (storageItemNames != null && index < storageItemNames.length && storageItemNames[index] != null) {
            return storageItemNames[index];
        }
        return "";
    }

    public String getStorageTopItem1Name() {
        return getStorageTopDisplayName(0);
    }

    public int getStorageTopItem1Count() {
        return getStorageTopCount(0);
    }

    public String getStorageTopItem2Name() {
        return getStorageTopDisplayName(1);
    }

    public int getStorageTopItem2Count() {
        return getStorageTopCount(1);
    }

    public String getStorageTopItem3Name() {
        return getStorageTopDisplayName(2);
    }

    public int getStorageTopItem3Count() {
        return getStorageTopCount(2);
    }

    public int getStoragePercent() {
        return Math.min(100, Math.max(0, storagePercent));
    }

    public String getStoragePercentString() {
        return getStoragePercent() + "%";
    }

    public String getStorageItemsString() {
        return formatCompactCount(storageTotalItems) + " (" + storageFilledSlots + "/" + storageTotalSlots + ")";
    }

    public static String formatCompactCount(int count) {
        if (count >= 1_000_000) {
            return String.format(java.util.Locale.ROOT, "%.1fM", count / 1_000_000.0);
        }
        if (count >= 10_000) {
            return String.format(java.util.Locale.ROOT, "%.1fK", count / 1_000.0);
        }
        return String.valueOf(count);
    }

    public String getStorageBarString(int barLength) {
        int percent = getStoragePercent();
        int filled = Math.min(barLength, Math.max(0, (percent * barLength + 50) / 100));
        if (filled == 0 && storageTotalItems > 0 && barLength > 0) {
            filled = 1;
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < filled; i++) {
            sb.append("█");
        }
        for (int i = filled; i < barLength; i++) {
            sb.append("░");
        }
        sb.append("]");
        return sb.toString();
    }

    public String getStorageTopItemString() {
        String n = getStorageTopDisplayName(0);
        int c = getStorageTopCount(0);
        if (!n.isEmpty() && c > 0) {
            return n + " x" + c;
        }
        return "";
    }

    private static final class AggregatedItem {
        final ItemStack repStack;
        final String name;
        final String key;
        int totalCount;
        double slotUnits;
        int pinnedOrder = -1;
        int ratePerHour = 0;
        int sortedIndex = -1;

        AggregatedItem(ItemStack repStack, String name) {
            this.repStack = repStack;
            this.name = name;
            this.key = makeItemKey(repStack);
        }
    }

    private record ItemFlowHistory(ItemStack representative, String name, int[] counts) {}

    public List<LocatedContainer> locateItemInContainers(Level level, ItemStack target) {
        List<LocatedContainer> found = new ArrayList<>();
        if (level == null || level.isClientSide() || target == null || target.isEmpty() || this.linkedStoragePositions.isEmpty()) {
            return found;
        }

        double maxDistSq = MAX_LINK_DISTANCE * MAX_LINK_DISTANCE;
        Set<BlockPos> visitedPositions = new HashSet<>();
        Set<Object> visitedIdentities = Collections.newSetFromMap(new IdentityHashMap<>());

        for (BlockPos sPos : this.linkedStoragePositions) {
            if (sPos == null) continue;
            if (this.worldPosition.distSqr(sPos) > maxDistSq) continue;
            if (!level.isLoaded(sPos)) continue;
            if (!visitedPositions.add(sPos)) continue;

            BlockPos controllerPos = StorageAccess.getMultiblockControllerPos(level, sPos);
            if (controllerPos != null && !controllerPos.equals(sPos) && !visitedPositions.add(controllerPos)) continue;

            BlockState targetState = level.getBlockState(sPos);
            BlockPos minPos = sPos.immutable();
            BlockPos maxPos = sPos.immutable();

            if (targetState.getBlock() instanceof ChestBlock) {
                if (targetState.hasProperty(ChestBlock.TYPE) && targetState.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                    BlockPos otherHalf = sPos.relative(ChestBlock.getConnectedDirection(targetState));
                    minPos = new BlockPos(
                            Math.min(sPos.getX(), otherHalf.getX()),
                            Math.min(sPos.getY(), otherHalf.getY()),
                            Math.min(sPos.getZ(), otherHalf.getZ())
                    );
                    maxPos = new BlockPos(
                            Math.max(sPos.getX(), otherHalf.getX()),
                            Math.max(sPos.getY(), otherHalf.getY()),
                            Math.max(sPos.getZ(), otherHalf.getZ())
                    );
                }
            }

            StorageAccess.StorageViewHandle handle = StorageAccess.openStorage(level, sPos, visitedPositions);
            if (handle == null) continue;
            Object identityKey = handle.identityKey();
            if (identityKey != null && !visitedIdentities.add(identityKey)) continue;

            long[] matchedCount = {0L};
            handle.forEachSlot((slotStack, count, slotCap) -> {
                if (count > 0 && !slotStack.isEmpty() && matchesTargetItem(slotStack, target)) {
                    matchedCount[0] += count;
                }
            });
            if (matchedCount[0] > 0L) {
                found.add(new LocatedContainer(minPos, maxPos, StorageAccess.clampLongToInt(matchedCount[0])));
            }
        }

        found.sort((a, b) -> Integer.compare(b.itemCount(), a.itemCount()));
        return found;
    }

    private static int computeRatePerHour(int delta, long tickSpan) {
        if (delta == 0) return 0;
        double denomTicks = Math.max(200.0, (double) tickSpan);
        return (int) Math.max(-Integer.MAX_VALUE, Math.min(Integer.MAX_VALUE, Math.round(delta * (72000.0 / denomTicks))));
    }

    public LcdPixelArt getPixelArt() {
        return pixelArt;
    }

    public boolean isPixelArtOutput() {
        return pixelArtOutput;
    }

    public void setPixelArt(LcdPixelArt art, boolean output) {
        pixelArt = art;
        pixelArtOutput = output;
        setChanged();
    }

    public LoopPlaybackState getLoopPlayback(long timeMs) {
        return resolveLoopPlayback(loopAnims, loopDurations, loopColors, loopShuffle, loopTransition,
                worldPosition.asLong(), timeMs);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LcdScreenBlockEntity entity) {
        if (level.isClientSide() || entity.linkedStoragePositions.isEmpty()
                || Math.floorMod(level.getGameTime() + pos.asLong(), 10L) != 0L) return;
        if (state.getValue(LcdScreenBlock.UP) || state.getValue(LcdScreenBlock.LEFT)) return;
        if (pos.equals(LcdScreenBlock.getMasterPos(level, pos, state))) entity.refreshStorageStats(level);
    }

    public void refreshStorageStats(Level level) {
        if (level == null || level.isClientSide() || this.linkedStoragePositions.isEmpty()) return;

        double maxDistSq = MAX_LINK_DISTANCE * MAX_LINK_DISTANCE;
        List<StorageAccess.StorageViewHandle> handles = new ArrayList<>(this.linkedStoragePositions.size());
        List<Integer> handleLinks = new ArrayList<>(this.linkedStoragePositions.size());
        byte[] containerFill = new byte[this.linkedStoragePositions.size()];
        Arrays.fill(containerFill, (byte) -1);
        Set<BlockPos> visitedPositions = new HashSet<>();
        Set<Object> visitedIdentities = Collections.newSetFromMap(new IdentityHashMap<>());

        for (int link = 0; link < linkedStoragePositions.size(); link++) {
            BlockPos sPos = linkedStoragePositions.get(link);
            if (sPos == null) continue;
            if (this.worldPosition.distSqr(sPos) > maxDistSq) continue;
            if (!level.isLoaded(sPos)) continue;
            if (!visitedPositions.add(sPos)) continue;

            BlockPos controllerPos = StorageAccess.getMultiblockControllerPos(level, sPos);
            if (controllerPos != null && !controllerPos.equals(sPos) && !visitedPositions.add(controllerPos)) continue;

            StorageAccess.StorageViewHandle handle = StorageAccess.openStorage(level, sPos, visitedPositions);
            if (handle == null) continue;
            Object identityKey = handle.identityKey();
            if (identityKey != null && !visitedIdentities.add(identityKey)) continue;

            handles.add(handle);
            handleLinks.add(link);
        }

        if (handles.isEmpty()) {
            if (!Arrays.equals(storageContainerFill, containerFill)) {
                storageContainerFill = containerFill;
                setChanged();
                sync();
            }
            return;
        }

        int totalSlots = 0;
        for (StorageAccess.StorageViewHandle h : handles) {
            totalSlots += h.slotCount();
        }

        long[] totalItemsRef = {0L};
        long[] maxCapRef = {0L};
        int[] filledSlotsRef = {0};
        double[] slotRatioSumRef = {0.0};
        boolean[] allFilledMaxedRef = {true};
        int slotArrayLen = Math.min(totalSlots, MAX_SYNCED_SLOTS);
        byte[] slotFills = new byte[slotArrayLen];
        int[] rawSlotAggIdx = new int[slotArrayLen];
        Arrays.fill(rawSlotAggIdx, -1);
        int[] slotCounts = new int[slotArrayLen];

        List<AggregatedItem> rawAggList = new ArrayList<>();
        Map<Item, List<Integer>> aggIndicesByItem = new IdentityHashMap<>();
        int[] globalSlotIdxRef = {0};

        for (int handleIndex = 0; handleIndex < handles.size(); handleIndex++) {
            StorageAccess.StorageViewHandle handle = handles.get(handleIndex);
            double initialFill = slotRatioSumRef[0];
            int firstSlot = globalSlotIdxRef[0];
            handle.forEachSlot((stack, count, slotCap) -> {
                int slotIdx = globalSlotIdxRef[0];
                int safeCap = Math.max(1, slotCap);
                if (count > 0 && stack != null && !stack.isEmpty()) {
                    totalItemsRef[0] += count;
                    filledSlotsRef[0]++;
                    maxCapRef[0] += safeCap;

                    double ratio = Math.min(1.0, (double) count / (double) safeCap);
                    slotRatioSumRef[0] += ratio;
                    if (count < safeCap) {
                        allFilledMaxedRef[0] = false;
                    }

                    int foundIdx = -1;
                    List<Integer> bucket = aggIndicesByItem.get(stack.getItem());
                    if (bucket != null) {
                        for (int k = 0; k < bucket.size(); k++) {
                            int idx = bucket.get(k);
                            if (matchesTargetItem(rawAggList.get(idx).repStack, stack)) {
                                foundIdx = idx;
                                break;
                            }
                        }
                    }

                    AggregatedItem agg;
                    if (foundIdx >= 0) {
                        agg = rawAggList.get(foundIdx);
                    } else {
                        String hoverName = stack.getHoverName().getString();
                        ItemStack cleanCopy = com.boran.signbuilder.util.SignItemData.copyWithCount(stack, 1);
                        CompoundTag ct = cleanCopy.getTag();
                        if (ct != null) {
                            ct.remove("BlockEntityTag");
                            ct.remove("Items");
                        }
                        agg = new AggregatedItem(cleanCopy, hoverName);
                        foundIdx = rawAggList.size();
                        rawAggList.add(agg);
                        aggIndicesByItem.computeIfAbsent(stack.getItem(), ignored -> new ArrayList<>(2)).add(foundIdx);
                    }
                    agg.totalCount = StorageAccess.clampLongToInt((long) agg.totalCount + (long) count);
                    agg.slotUnits += ratio;

                    if (slotIdx < slotArrayLen) {
                        int cellPct = (count >= safeCap) ? 100 : Math.max(1, Math.min(99, (int) Math.round(ratio * 100.0)));
                        slotFills[slotIdx] = (byte) cellPct;
                        slotCounts[slotIdx] = count;
                        rawSlotAggIdx[slotIdx] = foundIdx;
                    }
                } else {
                    maxCapRef[0] += safeCap;
                }
                globalSlotIdxRef[0] = slotIdx + 1;
            });
            int visitedSlots = globalSlotIdxRef[0] - firstSlot;
            if (visitedSlots > 0) {
                double ratio = (slotRatioSumRef[0] - initialFill) / visitedSlots;
                int percent = ratio <= 0 ? 0 : ratio >= 1 ? 100 : net.minecraft.util.Mth.clamp((int) Math.round(ratio * 100), 1, 99);
                containerFill[handleLinks.get(handleIndex)] = (byte) percent;
            }
        }

        int totalItems = StorageAccess.clampLongToInt(totalItemsRef[0]);
        int maxCap = StorageAccess.clampLongToInt(maxCapRef[0]);
        int filledSlots = filledSlotsRef[0];
        double slotRatioSum = slotRatioSumRef[0];
        boolean allFilledMaxed = allFilledMaxedRef[0];

        int computedPercent;
        if (totalSlots <= 0 || totalItems <= 0) {
            computedPercent = 0;
        } else if (filledSlots >= totalSlots && allFilledMaxed) {
            computedPercent = 100;
        } else {
            computedPercent = (int) Math.round((slotRatioSum / (double) totalSlots) * 100.0);
            if (computedPercent <= 0) computedPercent = 1;
            if (computedPercent >= 100) computedPercent = 99;
        }

        long gameTime = level.getGameTime();
        if (gameTime < this.lastFlowSampleTick) {
            resetFlowHistory();
        }
        if (this.flowSampleCount == 0 || gameTime - this.lastFlowSampleTick >= 40L) {
            int ringIdx = this.flowHead;
            this.flowTotalHistory[ringIdx] = totalItems;
            this.flowTickHistory[ringIdx] = gameTime;

            for (ItemFlowHistory history : this.flowItemHistory.values()) {
                history.counts()[ringIdx] = 0;
            }
            for (AggregatedItem agg : rawAggList) {
                if (!agg.key.isEmpty()) {
                    ItemFlowHistory history = this.flowItemHistory.computeIfAbsent(agg.key,
                            k -> new ItemFlowHistory(agg.repStack, agg.name, new int[FLOW_RING_SIZE]));
                    history.counts()[ringIdx] = agg.totalCount;
                }
            }
            if (this.flowItemHistory.size() > 512) {
                this.flowItemHistory.entrySet().removeIf(e -> {
                    for (int v : e.getValue().counts()) {
                        if (v != 0) return false;
                    }
                    return true;
                });
            }

            this.flowHead = (this.flowHead + 1) % FLOW_RING_SIZE;
            if (this.flowSampleCount < FLOW_RING_SIZE) {
                this.flowSampleCount++;
            }
            this.lastFlowSampleTick = gameTime;
        }

        int computedNetRateHr = 0;
        int newestRingIdx = -1;
        int oldestRingIdx = -1;
        long tickSpan = 40L;
        if (this.flowSampleCount >= 2) {
            newestRingIdx = (this.flowHead - 1 + FLOW_RING_SIZE) % FLOW_RING_SIZE;
            oldestRingIdx = (this.flowSampleCount < FLOW_RING_SIZE) ? 0 : this.flowHead;
            tickSpan = Math.max(20L, this.flowTickHistory[newestRingIdx] - this.flowTickHistory[oldestRingIdx]);
            int netDelta = this.flowTotalHistory[newestRingIdx] - this.flowTotalHistory[oldestRingIdx];
            computedNetRateHr = computeRatePerHour(netDelta, tickSpan);
        }

        int uniqueTypes = rawAggList.size();
        List<AggregatedItem> combinedItems = new ArrayList<>(rawAggList.size() + this.watchlistItems.size());
        combinedItems.addAll(rawAggList);

        for (int w = 0; w < this.watchlistItems.size(); w++) {
            ItemStack watchStack = this.watchlistItems.get(w);
            if (watchStack == null || watchStack.isEmpty()) continue;
            AggregatedItem matched = null;
            for (AggregatedItem cand : combinedItems) {
                if (cand.pinnedOrder < 0 && matchesTargetItem(cand.repStack, watchStack)) {
                    matched = cand;
                    break;
                }
            }
            if (matched != null) {
                matched.pinnedOrder = w;
            } else {
                ItemStack zeroCopy = com.boran.signbuilder.util.SignItemData.copyWithCount(watchStack, 1);
                AggregatedItem zeroAgg = new AggregatedItem(zeroCopy, zeroCopy.getHoverName().getString());
                zeroAgg.totalCount = 0;
                zeroAgg.slotUnits = 0.0;
                zeroAgg.pinnedOrder = w;
                combinedItems.add(zeroAgg);
            }
        }

        if (this.flowSampleCount >= 2 && newestRingIdx >= 0 && oldestRingIdx >= 0) {
            if (this.storageStyle == STORAGE_SHIPMENT_BOARD && this.storageFilterMode != 2) {
                Set<String> knownItems = new HashSet<>();
                for (AggregatedItem item : combinedItems) knownItems.add(item.key);
                for (Map.Entry<String, ItemFlowHistory> row : this.flowItemHistory.entrySet()) {
                    ItemFlowHistory history = row.getValue();
                    if (history.counts()[oldestRingIdx] > 0 && !knownItems.contains(row.getKey())) {
                        combinedItems.add(new AggregatedItem(history.representative(), history.name()));
                    }
                }
            }
            for (AggregatedItem item : combinedItems) {
                ItemFlowHistory history = this.flowItemHistory.get(item.key);
                if (history != null) {
                    int delta = item.totalCount - history.counts()[oldestRingIdx];
                    item.ratePerHour = computeRatePerHour(delta, tickSpan);
                }
            }
        }

        final boolean prioritizePinned = (this.storageFilterMode >= 1);
        combinedItems.sort((a, b) -> {
            if (prioritizePinned) {
                boolean aPin = a.pinnedOrder >= 0;
                boolean bPin = b.pinnedOrder >= 0;
                if (aPin != bPin) {
                    return aPin ? -1 : 1;
                }
                if (aPin) {
                    return Integer.compare(a.pinnedOrder, b.pinnedOrder);
                }
            } else {
                boolean aZero = a.totalCount <= 0;
                boolean bZero = b.totalCount <= 0;
                if (aZero != bZero) {
                    return aZero ? 1 : -1;
                }
            }
            int cmp = Double.compare(b.slotUnits, a.slotUnits);
            if (cmp != 0) return cmp;
            int cntCmp = Integer.compare(b.totalCount, a.totalCount);
            if (cntCmp != 0) return cntCmp;
            return Integer.compare(a.pinnedOrder, b.pinnedOrder);
        });

        int itemCount = Math.min(MAX_SYNCED_ITEMS, combinedItems.size());
        ItemStack[] nextStacks = new ItemStack[itemCount];
        String[] nextNames = new String[itemCount];
        int[] nextCounts = new int[itemCount];
        int[] nextShares = new int[itemCount];
        int[] nextRatesHr = new int[itemCount];
        byte[] nextPinned = new byte[itemCount];

        for (int i = 0; i < itemCount; i++) {
            AggregatedItem item = combinedItems.get(i);
            item.sortedIndex = i;
            nextStacks[i] = item.repStack;
            nextNames[i] = item.name;
            nextCounts[i] = item.totalCount;
            int sh = totalSlots > 0 ? (int) Math.round((item.slotUnits / (double) totalSlots) * 100.0) : 0;
            if (sh <= 0 && item.totalCount > 0) sh = 1;
            nextShares[i] = Math.min(100, sh);
            nextRatesHr[i] = item.ratePerHour;
            nextPinned[i] = (byte) (item.pinnedOrder >= 0 ? 1 : 0);
        }

        int[] slotPalette = new int[slotArrayLen];
        for (int i = 0; i < slotArrayLen; i++) {
            int rawIdx = rawSlotAggIdx[i];
            slotPalette[i] = (rawIdx >= 0 && rawIdx < rawAggList.size()) ? rawAggList.get(rawIdx).sortedIndex : -1;
        }

        boolean changed = (this.storagePercent != computedPercent)
                || (this.storageTotalItems != totalItems)
                || (this.storageMaxCapacity != maxCap)
                || (this.storageFilledSlots != filledSlots)
                || (this.storageTotalSlots != totalSlots)
                || (this.storageUniqueTypes != uniqueTypes)
                || (this.storageNetRatePerHour != computedNetRateHr)
                || !Arrays.equals(this.storageContainerFill, containerFill)
                || !Arrays.equals(this.storageSlotFills, slotFills)
                || !Arrays.equals(this.storageSlotPalette, slotPalette)
                || !Arrays.equals(this.storageSlotCounts, slotCounts)
                || !Arrays.equals(this.storageItemCounts, nextCounts)
                || !Arrays.equals(this.storageItemShares, nextShares)
                || !Arrays.equals(this.storageItemRatesPerHour, nextRatesHr)
                || !Arrays.equals(this.storageItemPinned, nextPinned);

        if (!changed) {
            if (this.storageItemStacks.length != nextStacks.length) {
                changed = true;
            } else {
                for (int i = 0; i < nextStacks.length; i++) {
                    if (!ItemStack.isSameItemSameTags(this.getStorageTopStack(i), nextStacks[i])) {
                        changed = true;
                        break;
                    }
                }
            }
        }

        if (changed) {
            this.storagePercent = computedPercent;
            this.storageTotalItems = totalItems;
            this.storageMaxCapacity = maxCap;
            this.storageFilledSlots = filledSlots;
            this.storageTotalSlots = totalSlots;
            this.storageUniqueTypes = uniqueTypes;
            this.storageNetRatePerHour = computedNetRateHr;
            this.storageSlotFills = slotFills;
            this.storageContainerFill = containerFill;
            this.storageSlotPalette = slotPalette;
            this.storageSlotCounts = slotCounts;
            this.storageItemStacks = nextStacks;
            this.storageItemNames = nextNames;
            this.storageItemCounts = nextCounts;
            this.storageItemShares = nextShares;
            this.storageItemRatesPerHour = nextRatesHr;
            this.storageItemPinned = nextPinned;
            this.lastResolvedRawText = null;
            this.setChanged();
            this.sync();
        }
    }

    public void copySettingsFrom(LcdScreenBlockEntity other) {
        copyFrom(other);
    }

    @Nullable
    public UUID getOwnerUuid() {
        return this.ownerUuid;
    }

    public String getOwnerName() {
        return this.ownerName != null ? this.ownerName : "";
    }

    public void setOwner(@Nullable UUID uuid, @Nullable String name) {
        this.ownerUuid = uuid;
        this.ownerName = name != null ? name : "";
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public List<String> getAllowedPlayers() {
        return new ArrayList<>(this.allowedPlayers);
    }

    public void setAllowedPlayers(@Nullable List<String> players) {
        this.allowedPlayers.clear();
        if (players == null) return;
        for (String p : players) {
            if (p == null) continue;
            String trimmed = p.trim();
            if (!trimmed.isEmpty() && trimmed.length() <= 36 && !containsAllowedPlayer(trimmed)) {
                this.allowedPlayers.add(trimmed);
                if (this.allowedPlayers.size() >= MAX_ALLOWED_PLAYERS) {
                    break;
                }
            }
        }
    }

    private boolean containsAllowedPlayer(String candidate) {
        for (String existing : this.allowedPlayers) {
            if (existing.equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAdmin(@Nullable Player player) {
        return player != null && player.hasPermissions(SignBuilderConfig.get().lcdAdminPermissionLevel);
    }

    public boolean isOwner(@Nullable Player player) {
        return player != null && this.ownerUuid != null && this.ownerUuid.equals(player.getUUID());
    }

    public boolean canManageAccess(@Nullable Player player) {
        if (player == null) return false;
        return this.ownerUuid == null || isOwner(player) || isAdmin(player);
    }

    public boolean canInteract(@Nullable Player player) {
        if (player == null) return false;
        if (!this.locked) return true;
        if (this.ownerUuid == null) return true;
        if (isOwner(player) || isAdmin(player)) return true;
        String name = player.getGameProfile() != null ? player.getGameProfile().getName() : "";
        String uuidStr = player.getUUID().toString();
        for (String allowed : this.allowedPlayers) {
            if (allowed.equalsIgnoreCase(name) || allowed.equalsIgnoreCase(uuidStr)) {
                return true;
            }
        }
        return false;
    }

    public boolean canBreak(@Nullable Player player) {
        if (!SignBuilderConfig.get().preventBreakingLockedLcd) return true;
        return canInteract(player);
    }

    public Component getLockedDeniedMessage() {
        String owner = getOwnerName();
        if (owner.isEmpty()) {
            return Component.translatable("message.signbuilder.lcd.locked");
        }
        return Component.translatable("message.signbuilder.lcd.locked_by", owner);
    }

    public void copyFrom(LcdScreenBlockEntity other) {
        if (other == null) return;
        this.text = other.text;
        this.documentStyles = other.documentStyles;
        this.pixelArt = other.pixelArt;
        this.pixelArtOutput = other.pixelArtOutput;
        this.mode = other.mode;
        this.mode2 = other.mode2;
        this.align = other.align;
        this.speed = other.speed;
        this.fontSize = other.fontSize;
        this.color = other.color;
        this.rainbow = other.rainbow;
        this.glow = other.glow;
        this.theme = other.theme;
        this.widgetTL = other.widgetTL;
        this.widgetTR = other.widgetTR;
        this.widgetBL = other.widgetBL;
        this.widgetBR = other.widgetBR;
        this.fontStyle = other.fontStyle;
        this.visualAnim = other.visualAnim;
        this.loopEnabled = other.loopEnabled;
        this.loopShuffle = other.loopShuffle;
        this.loopTransition = other.loopTransition;
        setLoopContent(other.loopContent);
        this.loopAnims = other.loopAnims != null ? other.loopAnims.clone() : new int[0];
        this.loopDurations = other.loopDurations != null ? other.loopDurations.clone() : new int[0];
        this.loopColors = other.loopColors != null ? other.loopColors.clone() : new int[0];
        this.loopTexts1 = other.loopTexts1 != null ? other.loopTexts1.clone() : new String[0];
        this.loopTexts2 = other.loopTexts2 != null ? other.loopTexts2.clone() : new String[0];
        this.loopModes1 = other.loopModes1 != null ? other.loopModes1.clone() : new int[0];
        this.loopModes2 = other.loopModes2 != null ? other.loopModes2.clone() : new int[0];
        this.loopAligns = other.loopAligns != null ? other.loopAligns.clone() : new int[0];
        this.ownerUuid = other.ownerUuid;
        this.ownerName = other.ownerName != null ? other.ownerName : "";
        this.locked = other.locked;
        this.allowedPlayers.clear();
        this.allowedPlayers.addAll(other.allowedPlayers);
        this.linkedStoragePositions.clear();
        this.linkedStoragePositions.addAll(other.linkedStoragePositions);
        this.watchlistItems.clear();
        for (ItemStack st : other.watchlistItems) {
            if (st != null && !st.isEmpty()) {
                this.watchlistItems.add(st.copy());
            }
        }
        this.storageMonitorMode = other.storageMonitorMode;
        this.storageStyle = other.storageStyle;
        this.storageFilterMode = other.storageFilterMode;
        this.storageFlowMode = other.storageFlowMode;
        this.storagePercent = other.storagePercent;
        this.storageTotalItems = other.storageTotalItems;
        this.storageMaxCapacity = other.storageMaxCapacity;
        this.storageFilledSlots = other.storageFilledSlots;
        this.storageTotalSlots = other.storageTotalSlots;
        this.storageUniqueTypes = other.storageUniqueTypes;
        this.storageNetRatePerHour = other.storageNetRatePerHour;
        this.storageContainerFill = other.storageContainerFill.clone();
        this.storageSlotFills = other.storageSlotFills != null ? other.storageSlotFills.clone() : new byte[0];
        this.storageSlotPalette = other.storageSlotPalette != null ? other.storageSlotPalette.clone() : new int[0];
        this.storageSlotCounts = other.storageSlotCounts != null ? other.storageSlotCounts.clone() : new int[0];
        int len = other.getStorageEntryCount();
        this.storageItemStacks = new ItemStack[len];
        this.storageItemNames = new String[len];
        this.storageItemCounts = new int[len];
        this.storageItemShares = new int[len];
        this.storageItemRatesPerHour = new int[len];
        this.storageItemPinned = new byte[len];
        for (int i = 0; i < len; i++) {
            ItemStack st = other.getStorageTopStack(i);
            this.storageItemStacks[i] = st.isEmpty() ? ItemStack.EMPTY : st.copy();
            this.storageItemNames[i] = other.storageItemNames[i];
            this.storageItemCounts[i] = other.storageItemCounts[i];
            this.storageItemShares[i] = other.storageItemShares[i];
            this.storageItemRatesPerHour[i] = other.getStorageTopRatePerHour(i);
            this.storageItemPinned[i] = (byte) (other.isStorageTopPinned(i) ? 1 : 0);
        }
        this.lastResolvedRawText = null;
        this.lastWidgetTick = -100L;
    }

    public int[] getDocumentStyles() {
        return documentStyles.clone();
    }

    public void setDocumentStyles(int[] styles) {
        documentStyles = LcdDocument.sanitizeStyles(styles);
    }

    public int getDocumentStyle(int index) {
        if (index < documentStyles.length) return documentStyles[index];
        return index == 0 ? mode : index == 1 ? mode2 : 0;
    }

    public String[] getResolvedLines(@Nullable Level level) {
        String raw = getText();
        long tick = level != null ? level.getGameTime() : 0L;
        if (!raw.equals(lastResolvedRawText) || (raw.indexOf('{') >= 0 && tick - lastResolvedTick >= 4L)) {
            lastResolvedRawText = raw;
            lastResolvedTick = tick;
            var lines = LcdDocument.split(raw);
            resolvedLines = new String[lines.size()];
            for (int i = 0; i < resolvedLines.length; i++) {
                resolvedLines[i] = LcdTextFormatter.resolveAll(lines.get(i), level, worldPosition);
            }
        }
        return resolvedLines;
    }

    public String getResolvedLine(int line, @Nullable Level level) {
        String[] lines = getResolvedLines(level);
        return line >= 0 && line < lines.length ? lines[line] : "";
    }

    public String getResolvedWidgetText(int corner, @Nullable Level level) {
        long currentTick = level != null ? level.getGameTime() : 0L;
        if (currentTick - lastWidgetTick >= 4L) {
            lastWidgetTick = currentTick;
            cachedWidgetTLText = widgetTL > 0 ? LcdTextFormatter.getWidgetText(widgetTL, level, this.worldPosition) : "";
            cachedWidgetTRText = widgetTR > 0 ? LcdTextFormatter.getWidgetText(widgetTR, level, this.worldPosition) : "";
            cachedWidgetBLText = widgetBL > 0 ? LcdTextFormatter.getWidgetText(widgetBL, level, this.worldPosition) : "";
            cachedWidgetBRText = widgetBR > 0 ? LcdTextFormatter.getWidgetText(widgetBR, level, this.worldPosition) : "";
        }
        return switch (corner) {
            case 0 -> cachedWidgetTLText;
            case 1 -> cachedWidgetTRText;
            case 2 -> cachedWidgetBLText;
            case 3 -> cachedWidgetBRText;
            default -> "";
        };
    }

    public void sync() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!pixelArt.isEmpty()) tag.put("LcdPixelArt", pixelArt.save());
        if (pixelArtOutput) tag.putBoolean("LcdPixelArtOutput", true);
        tag.putString("LcdText", getText());
        if (documentStyles.length > 0) tag.putIntArray("LcdDocumentStyles", documentStyles);
        tag.putInt("LcdMode", this.mode);
        tag.putInt("LcdMode2", this.mode2);
        tag.putInt("LcdAlign", this.align);
        tag.putInt("LcdSpeed", this.speed);
        tag.putInt("LcdFontSize", this.fontSize);
        tag.putInt("LcdColor", this.color);
        tag.putBoolean("LcdRainbow", this.rainbow);
        tag.putBoolean("LcdGlow", this.glow);
        tag.putInt("LcdTheme", this.theme);
        tag.putInt("LcdWidgetTL", this.widgetTL);
        tag.putInt("LcdWidgetTR", this.widgetTR);
        tag.putInt("LcdWidgetBL", this.widgetBL);
        tag.putInt("LcdWidgetBR", this.widgetBR);
        tag.putInt("LcdFontStyle", this.fontStyle);
        tag.putBoolean("LcdShowTime", isShowTime());
        tag.putBoolean("LcdShowWeather", isShowWeather());
        tag.putBoolean("LcdShowPlayer", isShowPlayer());
        tag.putBoolean("LcdShowDay", isShowDay());
        tag.putInt("LcdVisualAnim", this.visualAnim);
        if (this.ownerUuid != null) {
            tag.putUUID("LcdOwnerUuid", this.ownerUuid);
        }
        if (this.ownerName != null && !this.ownerName.isEmpty()) {
            tag.putString("LcdOwnerName", this.ownerName);
        }
        tag.putBoolean("LcdLocked", this.locked);
        if (!this.allowedPlayers.isEmpty()) {
            ListTag allowedList = new ListTag();
            for (String entry : this.allowedPlayers) {
                if (entry != null && !entry.isBlank()) {
                    allowedList.add(StringTag.valueOf(entry));
                }
            }
            if (!allowedList.isEmpty()) {
                tag.put("LcdAllowedPlayers", allowedList);
            }
        }
        tag.putBoolean("LcdLoopEnabled", this.loopEnabled);
        tag.putBoolean("LcdLoopShuffle", this.loopShuffle);
        tag.putInt("LcdLoopTransition", this.loopTransition);
        if (this.loopAnims != null && this.loopAnims.length > 0) {
            tag.putIntArray("LcdLoopAnims", this.loopAnims);
            tag.putIntArray("LcdLoopDurations", this.loopDurations != null ? this.loopDurations : new int[0]);
            tag.putIntArray("LcdLoopColors", this.loopColors != null ? this.loopColors : new int[0]);
            ListTag loopStepList = new ListTag();
            int count = this.loopAnims.length;
            for (int i = 0; i < count; i++) {
                CompoundTag sTag = new CompoundTag();
                sTag.putInt("Anim", this.loopAnims[i]);
                sTag.putInt("Dur", (this.loopDurations != null && i < this.loopDurations.length) ? this.loopDurations[i] : 6);
                sTag.putInt("Col", (this.loopColors != null && i < this.loopColors.length) ? this.loopColors[i] : -1);
                if (this.loopTexts1 != null && i < this.loopTexts1.length && this.loopTexts1[i] != null && !this.loopTexts1[i].isEmpty()) {
                    sTag.putString("Text1", this.loopTexts1[i]);
                }
                if (this.loopTexts2 != null && i < this.loopTexts2.length && this.loopTexts2[i] != null && !this.loopTexts2[i].isEmpty()) {
                    sTag.putString("Text2", this.loopTexts2[i]);
                }
                if (this.loopModes1 != null && i < this.loopModes1.length && this.loopModes1[i] >= 0) {
                    sTag.putInt("Mode1", this.loopModes1[i]);
                }
                if (this.loopModes2 != null && i < this.loopModes2.length && this.loopModes2[i] >= 0) {
                    sTag.putInt("Mode2", this.loopModes2[i]);
                }
                if (this.loopAligns != null && i < this.loopAligns.length && this.loopAligns[i] >= 0) {
                    sTag.putInt("Align", this.loopAligns[i]);
                }
                LcdLoopContent content = getLoopContent(i);
                if (!content.isEmpty()) sTag.put("Content", content.save());
                loopStepList.add(sTag);
            }
            tag.put("LcdLoopStepList", loopStepList);
        }

        if (!this.linkedStoragePositions.isEmpty()) {
            long[] posLongs = new long[this.linkedStoragePositions.size()];
            for (int i = 0; i < this.linkedStoragePositions.size(); i++) {
                posLongs[i] = this.linkedStoragePositions.get(i).asLong();
            }
            tag.putLongArray("LinkedStorageList", posLongs);
            tag.putLong("LinkedStoragePos", posLongs[0]);
        }
        tag.putInt("StorageMonitorMode", this.storageMonitorMode);
        tag.putInt("StorageStyle", this.storageStyle);
        tag.putInt("StorageFilterMode", this.storageFilterMode);
        tag.putInt("StorageFlowMode", this.storageFlowMode);
        tag.putInt("StoragePct", this.storagePercent);
        tag.putInt("StorageTotalItems", this.storageTotalItems);
        tag.putInt("StorageMaxCap", this.storageMaxCapacity);
        tag.putInt("StorageFilledSlots", this.storageFilledSlots);
        tag.putInt("StorageTotalSlots", this.storageTotalSlots);
        tag.putInt("StorageUnique", this.storageUniqueTypes);
        tag.putInt("StorageNetRateHr", this.storageNetRatePerHour);

        ListTag watchTagList = new ListTag();
        for (ItemStack ws : this.watchlistItems) {
            if (ws != null && !ws.isEmpty()) {
                CompoundTag stTag = new CompoundTag();
                ws.save(stTag);
                watchTagList.add(stTag);
            }
        }
        tag.put("StorageWatchlist", watchTagList);

        if (storageContainerFill.length > 0) tag.putByteArray("StorageContainerFill", storageContainerFill);
        if (this.storageSlotFills != null && this.storageSlotFills.length > 0) {
            tag.putByteArray("StorageSlots", this.storageSlotFills);
        }
        if (this.storageSlotPalette != null && this.storageSlotPalette.length > 0) {
            tag.putIntArray("StorageSlotPal", this.storageSlotPalette);
        }
        if (this.storageSlotCounts != null && this.storageSlotCounts.length > 0) {
            tag.putIntArray("StorageSlotCnt", this.storageSlotCounts);
        }
        ListTag topList = new ListTag();
        int entryLen = getStorageEntryCount();
        for (int i = 0; i < entryLen; i++) {
            ItemStack st = getStorageTopStack(i);
            int cnt = this.storageItemCounts[i];
            if (!st.isEmpty() || cnt > 0) {
                CompoundTag entry = new CompoundTag();
                if (!st.isEmpty()) {
                    CompoundTag stackTag = new CompoundTag();
                    st.save(stackTag);
                    entry.put("Stack", stackTag);
                }
                entry.putString("Name", this.storageItemNames[i] != null ? this.storageItemNames[i] : "");
                entry.putInt("Count", cnt);
                entry.putInt("Share", this.storageItemShares[i]);
                entry.putInt("RateHr", getStorageTopRatePerHour(i));
                entry.putBoolean("Pin", isStorageTopPinned(i));
                topList.add(entry);
            }
        }
        tag.put("StorageTopList", topList);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        pixelArt = LcdPixelArt.load(tag.getCompound("LcdPixelArt"));
        pixelArtOutput = tag.getBoolean("LcdPixelArtOutput");
        if (!tag.contains("LcdPixelArt") && tag.contains("LcdScenes")) {
            LcdPixelArt oldLogo = LcdPixelArt.fromLegacyLogo(tag.getCompound("LcdScenes").getString("Logo"));
            if (oldLogo != null) pixelArt = oldLogo;
        }
        if (tag.contains("LcdText")) this.text = tag.getString("LcdText");
        documentStyles = LcdDocument.sanitizeStyles(tag.getIntArray("LcdDocumentStyles"));
        lastResolvedRawText = null;
        if (tag.contains("LcdMode")) this.mode = LcdTextEffects.normalize(tag.getInt("LcdMode"));
        if (tag.contains("LcdMode2")) this.mode2 = LcdTextEffects.normalize(tag.getInt("LcdMode2"));
        else this.mode2 = this.mode;
        if (tag.contains("LcdAlign")) this.align = tag.getInt("LcdAlign");
        if (tag.contains("LcdSpeed")) this.speed = tag.getInt("LcdSpeed");
        if (tag.contains("LcdFontSize")) this.fontSize = tag.getInt("LcdFontSize");
        if (tag.contains("LcdColor")) this.color = tag.getInt("LcdColor");
        if (tag.contains("LcdRainbow")) this.rainbow = tag.getBoolean("LcdRainbow");
        if (tag.contains("LcdGlow")) this.glow = tag.getBoolean("LcdGlow");
        if (tag.contains("LcdTheme")) this.theme = tag.getInt("LcdTheme");
        if (tag.contains("LcdWidgetTL")) this.widgetTL = tag.getInt("LcdWidgetTL");
        else if (tag.contains("LcdShowTime") && tag.getBoolean("LcdShowTime")) this.widgetTL = 1;
        if (tag.contains("LcdWidgetTR")) this.widgetTR = tag.getInt("LcdWidgetTR");
        else if (tag.contains("LcdShowWeather") && tag.getBoolean("LcdShowWeather")) this.widgetTR = 2;
        if (tag.contains("LcdWidgetBL")) this.widgetBL = tag.getInt("LcdWidgetBL");
        else if (tag.contains("LcdShowPlayer") && tag.getBoolean("LcdShowPlayer")) this.widgetBL = 3;
        if (tag.contains("LcdWidgetBR")) this.widgetBR = tag.getInt("LcdWidgetBR");
        else if (tag.contains("LcdShowDay") && tag.getBoolean("LcdShowDay")) this.widgetBR = 4;
        if (tag.contains("LcdFontStyle")) this.fontStyle = tag.getInt("LcdFontStyle");
        this.visualAnim = normalizeVisualAnimation(tag.getInt("LcdVisualAnim"));
        this.ownerUuid = tag.hasUUID("LcdOwnerUuid") ? tag.getUUID("LcdOwnerUuid") : null;
        this.ownerName = tag.contains("LcdOwnerName") ? tag.getString("LcdOwnerName") : "";
        this.locked = tag.contains("LcdLocked") && tag.getBoolean("LcdLocked");
        this.allowedPlayers.clear();
        if (tag.contains("LcdAllowedPlayers", Tag.TAG_LIST)) {
            ListTag allowedList = tag.getList("LcdAllowedPlayers", Tag.TAG_STRING);
            int count = Math.min(MAX_ALLOWED_PLAYERS, allowedList.size());
            for (int i = 0; i < count; i++) {
                String entry = allowedList.getString(i).trim();
                if (!entry.isEmpty() && !containsAllowedPlayer(entry)) {
                    this.allowedPlayers.add(entry);
                }
            }
        }
        this.loopEnabled = tag.contains("LcdLoopEnabled") && tag.getBoolean("LcdLoopEnabled");
        this.loopShuffle = tag.contains("LcdLoopShuffle") && tag.getBoolean("LcdLoopShuffle");
        this.loopTransition = tag.contains("LcdLoopTransition") ? Math.max(0, Math.min(9, tag.getInt("LcdLoopTransition"))) : 1;
        setLoopContent(List.of());
        if (tag.contains("LcdLoopStepList", Tag.TAG_LIST)) {
            ListTag list = tag.getList("LcdLoopStepList", Tag.TAG_COMPOUND);
            int count = Math.min(MAX_LOOP_STEPS, list.size());
            this.loopAnims = new int[count];
            this.loopDurations = new int[count];
            this.loopColors = new int[count];
            this.loopTexts1 = new String[count];
            this.loopTexts2 = new String[count];
            this.loopModes1 = new int[count];
            this.loopModes2 = new int[count];
            this.loopAligns = new int[count];
            List<LcdLoopContent> content = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                CompoundTag sTag = list.getCompound(i);
                this.loopAnims[i] = normalizeLoopAnimation(sTag.getInt("Anim"));
                content.add(LcdLoopContent.load(sTag.getCompound("Content"))
                        .forStep(this.loopAnims[i] == 0, this.loopAnims[i] == LOOP_PIXEL_ART));
                this.loopDurations[i] = Math.max(1, Math.min(999, sTag.contains("Dur") ? sTag.getInt("Dur") : 6));
                int col = sTag.contains("Col") ? sTag.getInt("Col") : -1;
                this.loopColors[i] = (col < 0) ? Math.max(-2, col) : (col & 0xFFFFFF);
                this.loopTexts1[i] = clampSceneText(sTag.getString("Text1"));
                this.loopTexts2[i] = clampSceneText(sTag.getString("Text2"));
                this.loopModes1[i] = sTag.contains("Mode1") ? LcdTextEffects.normalize(sTag.getInt("Mode1")) : -1;
                this.loopModes2[i] = sTag.contains("Mode2") ? LcdTextEffects.normalize(sTag.getInt("Mode2")) : -1;
                this.loopAligns[i] = sTag.contains("Align") ? Math.max(0, Math.min(2, sTag.getInt("Align"))) : -1;
            }
            setLoopContent(content);
        } else if (tag.contains("LcdLoopAnims", Tag.TAG_INT_ARRAY)) {
            int[] rawAnims = tag.getIntArray("LcdLoopAnims");
            int[] rawDurs = tag.contains("LcdLoopDurations", Tag.TAG_INT_ARRAY) ? tag.getIntArray("LcdLoopDurations") : new int[0];
            int[] rawCols = tag.contains("LcdLoopColors", Tag.TAG_INT_ARRAY) ? tag.getIntArray("LcdLoopColors") : new int[0];
            int count = Math.min(MAX_LOOP_STEPS, rawAnims.length);
            this.loopAnims = new int[count];
            this.loopDurations = new int[count];
            this.loopColors = new int[count];
            this.loopTexts1 = new String[count];
            this.loopTexts2 = new String[count];
            this.loopModes1 = new int[count];
            this.loopModes2 = new int[count];
            this.loopAligns = new int[count];
            for (int i = 0; i < count; i++) {
                this.loopAnims[i] = normalizeLoopAnimation(rawAnims[i]);
                this.loopDurations[i] = Math.max(1, Math.min(999, i < rawDurs.length ? rawDurs[i] : 6));
                int col = i < rawCols.length ? rawCols[i] : -1;
                this.loopColors[i] = (col < 0) ? Math.max(-2, col) : (col & 0xFFFFFF);
                this.loopTexts1[i] = "";
                this.loopTexts2[i] = "";
                this.loopModes1[i] = -1;
                this.loopModes2[i] = -1;
                this.loopAligns[i] = -1;
            }
        } else {
            this.loopAnims = new int[0];
            this.loopDurations = new int[0];
            this.loopColors = new int[0];
            this.loopTexts1 = new String[0];
            this.loopTexts2 = new String[0];
            this.loopModes1 = new int[0];
            this.loopModes2 = new int[0];
            this.loopAligns = new int[0];
        }

        this.linkedStoragePositions.clear();
        if (tag.contains("LinkedStorageList", Tag.TAG_LONG_ARRAY)) {
            long[] posLongs = tag.getLongArray("LinkedStorageList");
            int lim = Math.min(MAX_LINKED_STORAGES, posLongs.length);
            for (int i = 0; i < lim; i++) {
                BlockPos p = BlockPos.of(posLongs[i]);
                if (!this.linkedStoragePositions.contains(p)) {
                    this.linkedStoragePositions.add(p);
                }
            }
        } else if (tag.contains("LinkedStoragePos")) {
            this.linkedStoragePositions.add(BlockPos.of(tag.getLong("LinkedStoragePos")));
        }
        if (tag.contains("StorageMonitorMode")) this.storageMonitorMode = tag.getInt("StorageMonitorMode");
        if (tag.contains("StorageStyle")) this.storageStyle = net.minecraft.util.Mth.clamp(tag.getInt("StorageStyle"), 0, STORAGE_STYLE_COUNT - 1);
        if (tag.contains("StorageFilterMode")) this.storageFilterMode = Math.max(0, Math.min(2, tag.getInt("StorageFilterMode")));
        if (tag.contains("StorageFlowMode")) this.storageFlowMode = Math.max(0, Math.min(2, tag.getInt("StorageFlowMode")));
        if (tag.contains("StoragePct")) this.storagePercent = tag.getInt("StoragePct");
        if (tag.contains("StorageTotalItems")) this.storageTotalItems = tag.getInt("StorageTotalItems");
        if (tag.contains("StorageMaxCap")) this.storageMaxCapacity = tag.getInt("StorageMaxCap");
        if (tag.contains("StorageFilledSlots")) this.storageFilledSlots = tag.getInt("StorageFilledSlots");
        if (tag.contains("StorageTotalSlots")) this.storageTotalSlots = tag.getInt("StorageTotalSlots");
        if (tag.contains("StorageUnique")) this.storageUniqueTypes = tag.getInt("StorageUnique");
        this.storageNetRatePerHour = tag.contains("StorageNetRateHr") ? tag.getInt("StorageNetRateHr") : 0;

        this.watchlistItems.clear();
        if (tag.contains("StorageWatchlist", Tag.TAG_LIST)) {
            ListTag watchTagList = tag.getList("StorageWatchlist", Tag.TAG_COMPOUND);
            int wLim = Math.min(MAX_WATCHLIST_ITEMS, watchTagList.size());
            for (int i = 0; i < wLim; i++) {
                ItemStack parsed = ItemStack.of(watchTagList.getCompound(i));
                if (!parsed.isEmpty()) {
                    this.watchlistItems.add(cleanWatchlistCopy(parsed));
                }
            }
        }

        byte[] fills = tag.getByteArray("StorageContainerFill");
        storageContainerFill = fills.length == linkedStoragePositions.size() ? fills : new byte[0];
        if (tag.contains("StorageSlots", Tag.TAG_BYTE_ARRAY)) {
            this.storageSlotFills = tag.getByteArray("StorageSlots");
        } else {
            this.storageSlotFills = new byte[0];
        }
        if (tag.contains("StorageSlotPal", Tag.TAG_INT_ARRAY)) {
            this.storageSlotPalette = tag.getIntArray("StorageSlotPal");
        } else {
            this.storageSlotPalette = new int[0];
        }
        if (tag.contains("StorageSlotCnt", Tag.TAG_INT_ARRAY)) {
            this.storageSlotCounts = tag.getIntArray("StorageSlotCnt");
        } else {
            this.storageSlotCounts = new int[0];
        }
        if (tag.contains("StorageTopList", Tag.TAG_LIST)) {
            ListTag topList = tag.getList("StorageTopList", Tag.TAG_COMPOUND);
            int lim = Math.min(MAX_SYNCED_ITEMS, topList.size());
            this.storageItemStacks = new ItemStack[lim];
            this.storageItemNames = new String[lim];
            this.storageItemCounts = new int[lim];
            this.storageItemShares = new int[lim];
            this.storageItemRatesPerHour = new int[lim];
            this.storageItemPinned = new byte[lim];
            for (int i = 0; i < lim; i++) {
                CompoundTag entry = topList.getCompound(i);
                if (entry.contains("Stack", Tag.TAG_COMPOUND)) {
                    this.storageItemStacks[i] = ItemStack.of(entry.getCompound("Stack"));
                } else {
                    this.storageItemStacks[i] = ItemStack.EMPTY;
                }
                this.storageItemNames[i] = entry.getString("Name");
                this.storageItemCounts[i] = entry.getInt("Count");
                this.storageItemShares[i] = entry.getInt("Share");
                this.storageItemRatesPerHour[i] = entry.contains("RateHr") ? entry.getInt("RateHr") : 0;
                this.storageItemPinned[i] = (byte) (entry.getBoolean("Pin") ? 1 : 0);
            }
        } else {
            this.storageItemStacks = new ItemStack[0];
            this.storageItemNames = new String[0];
            this.storageItemCounts = new int[0];
            this.storageItemShares = new int[0];
            this.storageItemRatesPerHour = new int[0];
            this.storageItemPinned = new byte[0];
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public AABB cachedRenderBoundingBox = null;

    public AABB getRenderBoundingBox() {
        if (this.cachedRenderBoundingBox == null) {
            int w = Math.max(1, this.cachedWidthBlocks);
            int h = Math.max(1, this.cachedHeightBlocks);
            if (w == 1 && h == 1) {
                this.cachedRenderBoundingBox = new AABB(this.worldPosition);
            } else {
                this.cachedRenderBoundingBox = new AABB(this.worldPosition).inflate(Math.max(w, h));
            }
        }
        return this.cachedRenderBoundingBox;
    }
    public Component getBreakDeniedMessage() {
        String name = getOwnerName();
        if (!name.isEmpty()) {
            return Component.translatable("message.signbuilder.lcd.break_denied_owner", name);
        }
        return Component.translatable("message.signbuilder.lcd.break_denied");
    }
}
