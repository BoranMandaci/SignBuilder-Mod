package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.util.LcdTextEffects;
import com.boran.signbuilder.util.LcdDocument;
import com.boran.signbuilder.util.LcdPixelArt;
import com.boran.signbuilder.util.LcdLoopContent;
import net.minecraft.world.item.DyeColor;
import com.boran.signbuilder.client.LcdTextAnimation;
import com.boran.signbuilder.client.LcdAnimationFavorites;
import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import com.boran.signbuilder.block.entity.LcdTextFormatter;
import com.boran.signbuilder.client.LcdFontHelper;
import com.boran.signbuilder.client.render.LcdStorageRenderer;
import com.boran.signbuilder.client.render.LcdVisualAnimator;
import com.boran.signbuilder.network.LocateStorageItemC2SPacket;
import com.boran.signbuilder.network.ModMessages;
import com.boran.signbuilder.network.UpdateLcdScreenC2SPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import com.boran.signbuilder.client.gui.GuiEditBox;
import com.boran.signbuilder.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import com.boran.signbuilder.util.RainbowColorHelper;
import org.lwjgl.glfw.GLFW;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class LcdScreenScreen extends com.boran.signbuilder.client.gui.GuiScreen {

    private final BlockPos masterPos;
    private List<String> documentLines;
    private int[] documentStyles;
    private int documentLine;
    private int align;
    private int speed;
    private int fontSize;
    private int color;
    private boolean rainbow;
    private boolean glow;
    private int theme;
    private int widgetTL;
    private int widgetTR;
    private int widgetBL;
    private int widgetBR;
    private int fontStyle = 0;
    private int visualAnim;
    private int lastVisualAnim = 1;
    private int widthBlocks = 1;
    private int heightBlocks = 1;
    private int storageStyle = 0;
    private int storageFilterMode = 0;
    private int storageFlowMode = 0;
    private final List<ItemStack> watchlist = new ArrayList<>();
    private String storageSearchQuery = "";
    private boolean pinFromInventoryMode = false;
    private int storageScrollRow = 0;

    private int visualPage;
    private String gallerySearch = "";
    private boolean favoritesOnly;
    private List<Integer> galleryResults = List.of();
    private final List<PillButton> galleryTiles = new ArrayList<>(GALLERY_PAGE_SIZE);
    private final List<PillButton> galleryStars = new ArrayList<>(GALLERY_PAGE_SIZE);
    private GuiEditBox gallerySearchField;
    private PillButton galleryPrevious;
    private PillButton galleryNext;
    private ModernActionButton loopAnimationSubmit;

    private boolean accessLocked = false;
    private String accessOwnerName = "";
    private boolean canManageAccess = true;
    private final List<String> allowedPlayers = new ArrayList<>();

    private LcdPixelArt pixelArt;
    private boolean pixelArtEdited;
    private boolean loopEnabled;
    private boolean loopShuffle;
    private int loopTransition;
    private int firstLoopStep;
    private int loopDragSource = -1;
    private int loopDragTarget = -1;
    private int loopAnimationChoice;
    private int galleryPageBeforePicker;
    private boolean pickingLoopAnimation;
    private boolean saveTooLarge;
    private static final String LOOP_KEY = "gui.signbuilder.lcd.simple_loop.";
    private static final int LOOP_ROWS = 4;
    private final List<LoopStep> loopSteps = new ArrayList<>();

    private GuiEditBox storageSearchField;
    private PillButton glowButton;

    private static final int PANEL_WIDTH = 356;
    private static final int SIDEBAR_WIDTH = 150;
    private static final int WIDE_HEIGHT = 254;
    private static final int COMPACT_HEIGHT = 294;
    private EditorLayout layout;
    private Page page = Page.TEXT;
    private Output output = Output.TEXT;

    private enum Output {
        TEXT("text"), ANIMATION("gallery"), PLAYLIST("playlist"), STORAGE("monitor"), ART("art");

        private final String label;

        Output(String label) {
            this.label = label;
        }

        Component label() {
            return Component.translatable("gui.signbuilder.lcd.workspace." + label);
        }
    }

    private enum Page {
        TEXT("text", Output.TEXT), ART("art", Output.ART),
        GALLERY("gallery", Output.ANIMATION), LOOP("playlist", Output.PLAYLIST),
        MONITOR("monitor", Output.STORAGE), FINDER("finder", Output.STORAGE), STYLE("style", null);

        private final String key;
        private final Output preview;

        Page(String key, Output preview) {
            this.key = "gui.signbuilder.lcd.workspace." + key;
            this.preview = preview;
        }
    }

    private record EditorLayout(boolean wide, int width, int height, SignBuilderUi.Viewport viewport) {
        static EditorLayout fit(int screenWidth, int screenHeight) {
            boolean wide = screenWidth >= PANEL_WIDTH + SIDEBAR_WIDTH + 12;
            int width = wide ? PANEL_WIDTH + SIDEBAR_WIDTH : PANEL_WIDTH;
            int height = wide ? WIDE_HEIGHT : COMPACT_HEIGHT;
            return new EditorLayout(wide, width, height, SignBuilderUi.Viewport.fit(screenWidth, screenHeight, width, height));
        }

        int panelX() { return wide ? SIDEBAR_WIDTH : 0; }
        int panelY() { return wide ? -10 : 32; }

        int navX(int index) { return wide ? 12 : 12 + index % 4 * 84; }
        int navY(int index) { return wide ? 31 + 18 * index : 26 + index / 4 * 20; }
        int navWidth() { return wide ? SIDEBAR_WIDTH - 24 : 80; }
    }

    private static final int GALLERY_PAGE_SIZE = 12;
    private static final int GALLERY_ANIMATION_COUNT = LcdScreenBlockEntity.VISUAL_ANIMATION_COUNT - 2;
    private static final String GALLERY_KEY = "gui.signbuilder.lcd.gallery_filter.";
    private static final int GALLERY_TILE_WIDTH = 98;
    private static final int GALLERY_TILE_HEIGHT = 12;
    private static final int INSPECTOR_COLS = 3;

    private static int galleryAnimation(int index) {
        int id = index + 1;
        if (id >= LcdScreenBlockEntity.REMOVED_SIGNAL_ROUTE) id++;
        if (id >= LcdScreenBlockEntity.LOOP_PIXEL_ART) id++;
        return id;
    }

    private static int galleryPage(int animation) {
        if (animation <= 0) return 0;
        int index = animation - 1;
        if (animation > LcdScreenBlockEntity.REMOVED_SIGNAL_ROUTE) index--;
        if (animation > LcdScreenBlockEntity.LOOP_PIXEL_ART) index--;
        return index / GALLERY_PAGE_SIZE;
    }

    private static int galleryTileX(int slot) {
        return 18 + slot % 2 * 102;
    }

    private static int galleryTileY(int slot) {
        return 132 + slot / 2 * 13;
    }
    private static final int INSPECTOR_VIS_ROWS = 3;

    private record InspectorGrid(int x, int y, int cellWidth, int totalRows) {
        static final int GAP = 3;
        static final int CELL_HEIGHT = 20;

        static InspectorGrid forEntries(int panelX, int panelY, int entries) {
            int rows = (entries + INSPECTOR_COLS - 1) / INSPECTOR_COLS;
            int availableWidth = rows > INSPECTOR_VIS_ROWS ? 308 : 316;
            return new InspectorGrid(panelX + 20, panelY + 150,
                    (availableWidth - (INSPECTOR_COLS - 1) * GAP) / INSPECTOR_COLS, rows);
        }

        int maxScroll() {
            return Math.max(0, totalRows - INSPECTOR_VIS_ROWS);
        }

        int cellX(int column) {
            return x + column * (cellWidth + GAP);
        }

        int cellY(int row) {
            return y + row * (CELL_HEIGHT + GAP);
        }

        int height() {
            return INSPECTOR_VIS_ROWS * CELL_HEIGHT + (INSPECTOR_VIS_ROWS - 1) * GAP;
        }
    }

    private static final int[] STEP_QUICK_SWATCHES = {
            0x00FFCC, 0x00E5FF, 0x3388FF, 0x00FF66,
            0xAAFF00, 0xFFD700, 0xFF8800, 0xFF3344,
            0xFF44AA, 0xCC44FF, 0x8866FF, 0xFFFFFF
    };

    private static final class LoopStep {
        int animId;
        int durationSec;
        int stepColor;
        String text1;
        String text2;
        int mode1;
        int mode2;
        int align;

        LcdLoopContent content = LcdLoopContent.EMPTY;

        LoopStep(int animId, int durationSec, int stepColor, String text1, String text2, int mode1, int mode2, int align) {
            this.animId = LcdScreenBlockEntity.normalizeLoopAnimation(animId);
            this.durationSec = Math.max(1, Math.min(999, durationSec));
            this.stepColor = (stepColor < 0) ? Math.max(-2, stepColor) : (stepColor & 0xFFFFFF);
            this.text1 = text1 != null ? text1 : "";
            this.text2 = text2 != null ? text2 : "";
            this.mode1 = LcdTextEffects.override(mode1);
            this.mode2 = LcdTextEffects.override(mode2);
            this.align = (align >= 0 && align <= 2) ? align : -1;
        }

        boolean hasCustomText() {
            return !text1.isEmpty() || !text2.isEmpty();
        }

    }

    private record InspectorEntry(ItemStack stack, String name, int count, int share, int rateHr, boolean pinned) {}

    private static final int[] PRESET_COLORS = {
            0x00FF66,
            0x00E5FF,
            0x3388FF,
            0xFFD700,
            0xFF3333,
            0xCC33FF,
            0xFF55A3,
            0xFFFFFF
    };

    private static final String[] PRESET_COLOR_KEYS = {
            "color.signbuilder.green",
            "color.signbuilder.cyan",
            "color.signbuilder.blue",
            "color.signbuilder.yellow",
            "color.signbuilder.red",
            "color.signbuilder.purple",
            "color.signbuilder.pink",
            "color.signbuilder.white"
    };




    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int fontStyle, int visualAnim,
                           int widthBlocks, int heightBlocks, int storageMonitorMode, int storageStyle,
                           int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems,
                           boolean loopEnabled, boolean loopShuffle, int loopTransition,
                           int[] loopAnims, int[] loopDurations, int[] loopColors,
                           String[] loopTexts1, String[] loopTexts2, int[] loopModes1, int[] loopModes2, int[] loopAligns,
                           boolean accessLocked, String ownerName, boolean canManageAccess, List<String> allowedPlayers) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim,
                widthBlocks, heightBlocks, storageMonitorMode, storageStyle, storageFilterMode, storageFlowMode, watchlistItems,
                loopEnabled, loopShuffle, loopTransition, loopAnims, loopDurations, loopColors,
                loopTexts1, loopTexts2, loopModes1, loopModes2, loopAligns);
        this.accessLocked = accessLocked;
        this.accessOwnerName = ownerName != null ? ownerName : "";
        this.canManageAccess = canManageAccess;
        this.allowedPlayers.clear();
        if (allowedPlayers != null) {
            for (String p : allowedPlayers) {
                if (p != null && !p.isBlank() && this.allowedPlayers.size() < LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS) {
                    this.allowedPlayers.add(p.trim());
                }
            }
        }
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int fontStyle, int visualAnim,
                           int widthBlocks, int heightBlocks, int storageMonitorMode, int storageStyle,
                           int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems,
                           boolean loopEnabled, boolean loopShuffle, int loopTransition,
                           int[] loopAnims, int[] loopDurations, int[] loopColors,
                           String[] loopTexts1, String[] loopTexts2, int[] loopModes1, int[] loopModes2, int[] loopAligns) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim,
                widthBlocks, heightBlocks, storageMonitorMode, storageStyle, storageFilterMode, storageFlowMode, watchlistItems);
        this.loopEnabled = loopEnabled;
        this.loopShuffle = loopShuffle;
        this.loopTransition = Math.max(0, Math.min(9, loopTransition));
        this.loopSteps.clear();
        if (loopAnims != null) {
            int n = Math.min(LcdScreenBlockEntity.MAX_LOOP_STEPS, loopAnims.length);
            for (int i = 0; i < n; i++) {
                int a = LcdScreenBlockEntity.normalizeLoopAnimation(loopAnims[i]);
                int d = (loopDurations != null && i < loopDurations.length) ? Math.max(1, Math.min(999, loopDurations[i])) : 6;
                int c = (loopColors != null && i < loopColors.length) ? loopColors[i] : -1;
                String t1 = (loopTexts1 != null && i < loopTexts1.length && loopTexts1[i] != null) ? loopTexts1[i] : "";
                String t2 = (loopTexts2 != null && i < loopTexts2.length && loopTexts2[i] != null) ? loopTexts2[i] : "";
                int m1 = (loopModes1 != null && i < loopModes1.length) ? LcdTextEffects.override(loopModes1[i]) : -1;
                int m2 = (loopModes2 != null && i < loopModes2.length) ? LcdTextEffects.override(loopModes2[i]) : -1;
                int al = (loopAligns != null && i < loopAligns.length && loopAligns[i] >= 0 && loopAligns[i] <= 2) ? loopAligns[i] : -1;
                this.loopSteps.add(new LoopStep(a, d, c, t1, t2, m1, m2, al));
            }
        }
        if (this.output != Output.STORAGE && this.loopEnabled && !this.loopSteps.isEmpty()) {
            this.output = Output.PLAYLIST;
            this.page = Page.LOOP;
            if (this.visualAnim <= 0) {
                this.visualAnim = this.lastVisualAnim > 0 ? this.lastVisualAnim : 1;
            }
        }
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int fontStyle, int visualAnim,
                           int widthBlocks, int heightBlocks, int storageMonitorMode, int storageStyle,
                           int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems,
                           boolean loopEnabled, boolean loopShuffle, int loopTransition,
                           int[] loopAnims, int[] loopDurations, int[] loopColors) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim,
                widthBlocks, heightBlocks, storageMonitorMode, storageStyle, storageFilterMode, storageFlowMode, watchlistItems,
                loopEnabled, loopShuffle, loopTransition, loopAnims, loopDurations, loopColors,
                null, null, null, null, null);
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int fontStyle, int visualAnim,
                           int widthBlocks, int heightBlocks, int storageMonitorMode, int storageStyle,
                           int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim,
                widthBlocks, heightBlocks, storageMonitorMode, storageStyle);
        this.storageFilterMode = Math.max(0, Math.min(2, storageFilterMode));
        this.storageFlowMode = Math.max(0, Math.min(2, storageFlowMode));
        this.watchlist.clear();
        if (watchlistItems != null) {
            for (ItemStack st : watchlistItems) {
                if (st != null && !st.isEmpty()) {
                    this.watchlist.add(LcdScreenBlockEntity.cleanWatchlistCopy(st));
                    if (this.watchlist.size() >= LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS) {
                        break;
                    }
                }
            }
        }
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int fontStyle, int visualAnim,
                           int widthBlocks, int heightBlocks, int storageMonitorMode, int storageStyle) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim);
        this.widthBlocks = Math.max(1, widthBlocks);
        this.heightBlocks = Math.max(1, heightBlocks);
        this.storageStyle = net.minecraft.util.Mth.clamp(storageStyle, 0, LcdScreenBlockEntity.STORAGE_STYLE_COUNT - 1);
        if (storageMonitorMode == 1) {
            this.output = Output.STORAGE;
            this.page = Page.MONITOR;
        }
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int fontStyle, int visualAnim) {
        super(Component.translatable("gui.signbuilder.lcd.title"));
        this.masterPos = masterPos;
        this.documentLines = LcdDocument.split(text);
        this.documentStyles = new int[LcdDocument.MAX_LINES];
        this.documentStyles[0] = LcdTextEffects.normalize(mode);
        this.documentStyles[1] = LcdTextEffects.normalize(mode2);
        this.align = Math.max(0, Math.min(2, align));
        this.speed = Math.max(1, Math.min(4, speed));
        this.fontSize = Math.max(0, Math.min(3, fontSize));
        this.color = color;
        this.rainbow = rainbow;
        this.glow = glow;
        this.theme = Math.max(0, Math.min(14, theme));
        this.widgetTL = Math.max(0, Math.min(11, widgetTL));
        this.widgetTR = Math.max(0, Math.min(11, widgetTR));
        this.widgetBL = Math.max(0, Math.min(11, widgetBL));
        this.widgetBR = Math.max(0, Math.min(11, widgetBR));
        this.fontStyle = Math.max(0, Math.min(4, fontStyle));
        this.visualAnim = LcdScreenBlockEntity.normalizeVisualAnimation(visualAnim);
        this.lastVisualAnim = (this.visualAnim > 0) ? this.visualAnim : 1;
        this.visualPage = galleryPage(this.visualAnim);
        if (this.visualAnim > 0) {
            this.output = Output.ANIMATION;
            this.page = Page.GALLERY;
        }
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR, int visualAnim) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, 0, visualAnim);
    }

    public LcdScreenScreen(BlockPos masterPos, String text, int mode, int mode2, int align, int speed, int fontSize, int color, boolean rainbow, boolean glow,
                           int theme, boolean showTime, boolean showWeather, boolean showPlayer, boolean showDay, int visualAnim) {
        this(masterPos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme,
             showTime ? 1 : 0, showWeather ? 2 : 0, showPlayer ? 3 : 0, showDay ? 4 : 0, 0, visualAnim);
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        syncInputsToState();
        super.resize(minecraft, width, height);
    }

    @Override
    protected void init() {
        if (pixelArt == null) {
            LcdScreenBlockEntity live = liveScreen();
            pixelArt = live == null ? LcdPixelArt.EMPTY : live.getPixelArt();
            if (live != null) {
                for (int i = 0; i < loopSteps.size(); i++) loopSteps.get(i).content = live.getLoopContent(i);
                int[] storedStyles = live.getDocumentStyles();
                System.arraycopy(storedStyles, 0, documentStyles, 0, storedStyles.length);
            }
            if (live != null && live.isPixelArtOutput()) {
                page = Page.ART;
                output = Output.ART;
            }
        }
        this.storageSearchField = null;
        this.gallerySearchField = null;
        this.loopAnimationSubmit = null;
        this.layout = EditorLayout.fit(this.width, this.height);
        int panelX = layout.panelX();
        int panelY = layout.panelY();
        for (Page destination : Page.values()) {
            int index = destination.ordinal();
            var nav = new DynamicPillButton(layout.navX(index), layout.navY(index), layout.navWidth(), 16,
                    () -> Component.translatable(destination.key),
                    () -> openPage(destination), null, () -> page == destination, null,
                    SignBuilderUi.SCREEN_ACCENT, 0xFF216B74);
            nav.active = !pickingLoopAnimation || destination == Page.GALLERY;
            nav.setTooltip(Tooltip.create(Component.translatable(destination.key)));
            addRenderableWidget(nav);
        }

        switch (page) {
            case TEXT -> initDocumentTab(panelX, panelY);
            case LOOP -> initLoopPage(panelX, panelY);
            case GALLERY -> initVisualAnimationsTab(panelX, panelY);
            case ART -> initArtPage(panelX, panelY);
            case FINDER -> initStorageFinderTab(panelX, panelY);
            case MONITOR -> initStorageMonitorTab(panelX, panelY);
            case STYLE -> initThemeAndColorTab(panelX, panelY);
        }

        if (page.preview != null && page != Page.FINDER && !pickingLoopAnimation) {
            var choose = new DynamicPillButton(panelX + 222, panelY + 89, 120, 18,
                    () -> Component.translatable(effectiveOutput() == page.preview
                            ? "gui.signbuilder.lcd.workspace.output_selected" : "gui.signbuilder.lcd.workspace.use_output"),
                    () -> {
                        output = page.preview;
                        if (output == Output.PLAYLIST) loopEnabled = true;
                    }, null, () -> effectiveOutput() == page.preview,
                    () -> page != Page.LOOP || !loopSteps.isEmpty(), 0xFF73DDB3, 0xFF123526);
            choose.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.lcd.workspace.output_help")));
            addRenderableWidget(choose);
        }

        int bottomY = panelY + 231;
        this.addRenderableWidget(new ModernActionButton(
                panelX + 14, bottomY, 88, 20,
                Component.translatable("gui.signbuilder.lcd.cancel"),
                this::onClose,
                0xFF26303B, 0xFF546477, 0xFFD4E0EE
        ));
        if (!pickingLoopAnimation) this.addRenderableWidget(new ModernActionButton(
                panelX + 106, bottomY, 112, 20,
                Component.translatable(this.accessLocked
                        ? "gui.signbuilder.lcd.access.btn_locked"
                        : "gui.signbuilder.lcd.access.btn_public"),
                this::openAccessScreen,
                this.accessLocked ? 0xFF3A1A14 : 0xFF102A36,
                this.accessLocked ? 0xFFFF6644 : 0xFF00E5FF,
                0xFFFFFFFF
        ));
        ModernActionButton submit = addRenderableWidget(new ModernActionButton(
                panelX + 222, bottomY, 120, 20,
                Component.translatable(pickingLoopAnimation ? LOOP_KEY + "add_animation" : "gui.signbuilder.lcd.save"),
                pickingLoopAnimation ? this::confirmLoopAnimation : this::saveAndClose,
                0xFF103A25, 0xFF00FF7F, 0xFFFFFFFF
        ));
        if (pickingLoopAnimation) {
            loopAnimationSubmit = submit;
            submit.active = galleryResults.contains(loopAnimationChoice);
        }
    }

    private void openAccessScreen() {
        syncInputsToState();
        if (this.minecraft != null) {
            this.minecraft.setScreen(new LcdAccessScreen(
                    this,
                    this.accessLocked,
                    this.accessOwnerName,
                    this.canManageAccess,
                    this.allowedPlayers,
                    (newLocked, newAllowed) -> {
                        this.accessLocked = newLocked;
                        this.allowedPlayers.clear();
                        if (newAllowed != null) {
                            this.allowedPlayers.addAll(newAllowed);
                        }
                    }
            ));
        }
    }

    private void openPage(Page destination) {
        if (page == destination) return;
        syncInputsToState();
        page = destination;
        rebuildWidgets();
    }

    private void initStorageFinderTab(int panelX, int panelY) {
        int barY = panelY + 112;

        this.storageSearchField = new GuiEditBox(
                this.font,
                panelX + 35,
                barY + 5,
                187,
                10,
                Component.translatable("gui.signbuilder.lcd.storage.search_hint")
        );
        this.storageSearchField.setMaxLength(64);
        this.storageSearchField.setBordered(false);
        this.storageSearchField.setHint(Component.translatable("gui.signbuilder.lcd.storage.search_hint").withStyle(ChatFormatting.DARK_GRAY));
        this.storageSearchField.setValue(this.storageSearchQuery);
        this.storageSearchField.setResponder(ignored -> {
            String value = this.storageSearchField.getValue();
            if (!value.equals(this.storageSearchQuery)) {
                this.storageSearchQuery = value;
                this.storageScrollRow = 0;
            }
        });
        this.storageSearchField.setTextColor(0xFFFFFFFF);
        this.addRenderableWidget(this.storageSearchField);

        ModernActionButton clearSearchBtn = new ModernActionButton(
                panelX + 229,
                barY,
                18,
                18,
                Component.literal("✕"),
                () -> {
                    if (this.storageSearchQuery != null && !this.storageSearchQuery.isEmpty()) {
                        this.storageSearchQuery = "";
                        if (this.storageSearchField != null) {
                            this.storageSearchField.setValue("");
                        }
                        this.storageScrollRow = 0;
                    } else if (Screen.hasShiftDown() && !this.watchlist.isEmpty()) {
                        this.watchlist.clear();
                    }
                },
                0xFF2A1C24,
                0xFFFF4466,
                0xFFFFAABB
        );
        clearSearchBtn.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.lcd.storage.clear_btn.tooltip")));
        this.addRenderableWidget(clearSearchBtn);

        PillButton invBtn = new PillButton(
                panelX + 250,
                barY,
                92,
                18,
                Component.translatable("gui.signbuilder.lcd.storage.inv_btn"),
                () -> {
                    this.pinFromInventoryMode = !this.pinFromInventoryMode;
                    this.storageScrollRow = 0;
                },
                () -> this.pinFromInventoryMode,
                0xFFFFCC22,
                0xFF3A2B0E
        );
        invBtn.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.lcd.storage.inv_btn.tooltip")));
        this.addRenderableWidget(invBtn);
    }

    private void initStorageMonitorTab(int panelX, int panelY) {
        String[] styleIcons = { "\u25A6", "\u2756", "\u25A4", "\u21C4", "\u25CE", "~", "\u25A3", "\u2195", "\u25A8", "!" };
        int tileStartX = panelX + 20;
        int tileW = 76;
        int tileGap = 4;
        int styleY = panelY + 148;

        for (int i = 0; i < LcdScreenBlockEntity.STORAGE_STYLE_COUNT; i++) {
            final int s = i;
            int col = i % 4;
            int rowY = styleY + i / 4 * 15;
            String labelKey = "gui.signbuilder.lcd.storage.style." + i;
            String tipKey = "gui.signbuilder.lcd.storage.style." + i + ".tooltip";

            StyleTileButton styleBtn = new StyleTileButton(
                    tileStartX + col * (tileW + tileGap), rowY, tileW, 14,
                    styleIcons[i],
                    Component.translatable(labelKey),
                    () -> this.storageStyle = s,
                    () -> this.storageStyle == s
            );
            styleBtn.setTooltip(Tooltip.create(Component.translatable(labelKey).append("\n").append(Component.translatable(tipKey))));
            this.addRenderableWidget(styleBtn);
        }

        int filterX = panelX + 20;
        int flowX = panelX + 188;
        int segmentWidth = 48;
        int segmentY = panelY + 210;

        for (int i = 0; i < 3; i++) {
            final int fm = i;
            String fKey = "gui.signbuilder.lcd.storage.filter_short." + i;
            String fTip = "gui.signbuilder.lcd.storage.filter." + i + ".tooltip";
            int accent = (i == 0) ? 0xFF4CE0FF : 0xFFFFCC22;
            int fill = (i == 0) ? 0xFF122C38 : 0xFF3D2C0B;
            SegmentedOptionButton filterBtn = new SegmentedOptionButton(
                    filterX + i * (segmentWidth + 1), segmentY, segmentWidth, 14, i,
                    Component.translatable(fKey),
                    () -> this.storageFilterMode = fm,
                    () -> this.storageFilterMode == fm,
                    accent, fill
            );
            filterBtn.setTooltip(Tooltip.create(Component.translatable(fTip)));
            this.addRenderableWidget(filterBtn);
        }

        for (int i = 0; i < 3; i++) {
            final int flm = i;
            String flKey = "gui.signbuilder.lcd.storage.flow_short." + i;
            String flTip = "gui.signbuilder.lcd.storage.flow." + i + ".tooltip";
            int accent = (i == 0) ? 0xFF8AA0B8 : 0xFF00FF88;
            int fill = (i == 0) ? 0xFF1D2733 : 0xFF0E3624;
            SegmentedOptionButton flowBtn = new SegmentedOptionButton(
                    flowX + i * (segmentWidth + 1), segmentY, segmentWidth, 14, i,
                    Component.translatable(flKey),
                    () -> this.storageFlowMode = flm,
                    () -> this.storageFlowMode == flm,
                    accent, fill
            );
            flowBtn.setTooltip(Tooltip.create(Component.translatable(flTip)));
            this.addRenderableWidget(flowBtn);
        }
    }

    private void syncInputsToState() {
        if (this.storageSearchField != null) this.storageSearchQuery = this.storageSearchField.getValue();
    }

    private void initDocumentTab(int x, int y) {
        addRenderableWidget(new SignBuilderUi.NativeButton(x + 79, y + 181, 198, 22,
                Component.translatable("gui.signbuilder.lcd.document.open"), true, this::openDocument));
    }

    private void openDocument() {
        minecraft.setScreen(new LcdDocumentScreen(this, documentLines, documentStyles, documentLine, speed, color,
                new int[]{widgetTL, widgetTR, widgetBL, widgetBR}, result -> {
            documentLines = result.lines();
            documentStyles = java.util.Arrays.copyOf(result.styles(), LcdDocument.MAX_LINES);
            documentLine = result.selected();
            speed = result.speed();
            widgetTL = result.corners()[0];
            widgetTR = result.corners()[1];
            widgetBL = result.corners()[2];
            widgetBR = result.corners()[3];
        }));
    }

    private void initVisualAnimationsTab(int panelX, int panelY) {
        Component searchLabel = Component.translatable(GALLERY_KEY + "search");
        gallerySearchField = new GuiEditBox(font, panelX + 18, panelY + 114, 114, 14, searchLabel);
        gallerySearchField.setMaxLength(64);
        gallerySearchField.setHint(searchLabel);
        gallerySearchField.setValue(gallerySearch);
        gallerySearchField.setResponder(query -> {
            gallerySearch = query;
            visualPage = 0;
            refreshGalleryResults();
        });
        addRenderableWidget(gallerySearchField);

        PillButton clearSearch = addRenderableWidget(new PillButton(panelX + 134, panelY + 114, 15, 14,
                Component.literal("\u00D7"), () -> {
                    gallerySearchField.setValue("");
                }, null, SignBuilderUi.ACCENT, 0xFF3A2510));
        clearSearch.setTooltip(Tooltip.create(Component.translatable(GALLERY_KEY + "clear")));
        PillButton favorites = addRenderableWidget(new PillButton(panelX + 151, panelY + 114, 67, 14,
                Component.translatable(GALLERY_KEY + "favorites"), () -> {
                    favoritesOnly = !favoritesOnly;
                    visualPage = 0;
                    refreshGalleryResults();
                }, () -> favoritesOnly, 0xFFFFC761, 0xFF3A2510));
        favorites.setTooltip(Tooltip.create(Component.translatable(GALLERY_KEY + "favorites_hint")));

        galleryTiles.clear();
        galleryStars.clear();
        for (int slot = 0; slot < GALLERY_PAGE_SIZE; slot++) {
            final int tile = slot;
            int x = panelX + galleryTileX(slot);
            int y = panelY + galleryTileY(slot);
            galleryTiles.add(addRenderableWidget(new PillButton(x, y, GALLERY_TILE_WIDTH - 17, GALLERY_TILE_HEIGHT,
                    Component.empty(), () -> selectGalleryAnimation(galleryAnimationAt(tile)),
                    () -> selectedAnimation() == galleryAnimationAt(tile), 0xFFFFAA00, 0xFF3A2510)));
            galleryStars.add(addRenderableWidget(new PillButton(x + GALLERY_TILE_WIDTH - 15, y, 15, GALLERY_TILE_HEIGHT,
                    Component.empty(), () -> {
                        LcdAnimationFavorites.toggle(galleryAnimationAt(tile));
                        refreshGalleryResults();
                    }, () -> LcdAnimationFavorites.contains(galleryAnimationAt(tile)), 0xFFFFC761, 0xFF3A2510)));
        }

        galleryPrevious = addRenderableWidget(galleryPageButton(panelX + 18, panelY + 211, -1, "prev_page"));
        galleryNext = addRenderableWidget(galleryPageButton(panelX + 190, panelY + 211, 1, "next_page"));
        refreshGalleryResults();

        if (pickingLoopAnimation) return;
        String[] speedLabels = {
                "gui.signbuilder.lcd.speed.1",
                "gui.signbuilder.lcd.speed.2",
                "gui.signbuilder.lcd.speed.3",
                "gui.signbuilder.lcd.speed.4"
        };


        for (int i = 0; i < 4; i++) {
            final int s = i + 1;
            this.addRenderableWidget(new PillButton(
                    panelX + 233 + i % 2 * 52, panelY + 194 + i / 2 * 16, 49, 14,
                    Component.translatable(speedLabels[i]),
                    () -> this.speed = s,
                    () -> this.speed == s,
                    0xFF00E5FF, 0xFF102E3B
            ));
        }
    }

    private PillButton galleryPageButton(int x, int y, int direction, String label) {
        return new PillButton(x, y, 28, 15, Component.translatable("gui.signbuilder.lcd." + label), () -> {
            visualPage += direction;
            updateGalleryTiles();
        }, null, 0xFFFFAA00, 0xFF2A1C10);
    }

    private void refreshGalleryResults() {
        String query = normalizeGalleryText(gallerySearch).strip();
        String[] words = query.isEmpty() ? new String[0] : query.split("\\s+");
        List<Integer> matches = new ArrayList<>(GALLERY_ANIMATION_COUNT);
        for (int i = 0; i < GALLERY_ANIMATION_COUNT; i++) {
            int animation = galleryAnimation(i);
            if (favoritesOnly && !LcdAnimationFavorites.contains(animation)) continue;
            String name = normalizeGalleryText(Component.translatable(animationKey(animation)).getString());
            boolean matchesSearch = true;
            for (String word : words) {
                if (!name.contains(word)) {
                    matchesSearch = false;
                    break;
                }
            }
            if (matchesSearch) matches.add(animation);
        }
        galleryResults = matches;
        updateGalleryTiles();
    }

    private void updateGalleryTiles() {
        visualPage = net.minecraft.util.Mth.clamp(visualPage, 0, galleryPageCount() - 1);
        for (int slot = 0; slot < GALLERY_PAGE_SIZE; slot++) {
            int animation = galleryAnimationAt(slot);
            PillButton tile = galleryTiles.get(slot);
            PillButton star = galleryStars.get(slot);
            tile.visible = tile.active = star.visible = star.active = animation != 0;
            if (animation == 0) continue;
            String key = animationKey(animation);
            boolean favorite = LcdAnimationFavorites.contains(animation);
            tile.setMessage(Component.translatable(key));
            tile.setTooltip(Tooltip.create(Component.translatable(key).append("\n")
                    .append(Component.translatable(key + ".tooltip"))));
            star.setMessage(Component.literal(favorite ? "\u2605" : "\u2606"));
            star.setTooltip(Tooltip.create(Component.translatable(GALLERY_KEY + (favorite ? "remove" : "add"),
                    Component.translatable(key))));
        }
        galleryPrevious.active = visualPage > 0;
        galleryNext.active = visualPage + 1 < galleryPageCount();
        if (loopAnimationSubmit != null) loopAnimationSubmit.active = galleryResults.contains(loopAnimationChoice);
    }

    private int galleryAnimationAt(int slot) {
        int index = visualPage * GALLERY_PAGE_SIZE + slot;
        return index < galleryResults.size() ? galleryResults.get(index) : 0;
    }

    private int galleryPageCount() {
        return Math.max(1, (galleryResults.size() + GALLERY_PAGE_SIZE - 1) / GALLERY_PAGE_SIZE);
    }

    private void selectGalleryAnimation(int animation) {
        if (pickingLoopAnimation) {
            loopAnimationChoice = animation;
            loopAnimationSubmit.active = true;
        } else {
            visualAnim = animation;
            lastVisualAnim = animation;
        }
    }

    private static String normalizeGalleryText(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFKD)
                .replaceAll("\\p{M}+", "").replace('\u0131', 'i').replace('\u0142', 'l');
    }

    private static String animationKey(int animation) {
        return "gui.signbuilder.lcd.visual." + animation;
    }

    private void initLoopPage(int x, int y) {
        boolean hasSpace = loopSteps.size() < LcdScreenBlockEntity.MAX_LOOP_STEPS;
        loopButton(x + 20, y + 116, 100, Component.translatable(LOOP_KEY + "add_text"),
                () -> editLoopStep(new LoopStep(0, 6, -1, "", "", -1, -1, -1))).active = hasSpace;
        loopButton(x + 126, y + 116, 100, Component.translatable(LOOP_KEY + "add_art"),
                () -> editLoopStep(new LoopStep(LcdScreenBlockEntity.LOOP_PIXEL_ART, 6, -1, "", "", -1, -1, -1))).active = hasSpace;
        loopButton(x + 232, y + 116, 104, Component.translatable(LOOP_KEY + "add_animation"), this::openLoopAnimationPicker).active = hasSpace;

        for (int row = 0; row < LOOP_ROWS && firstLoopStep + row < loopSteps.size(); row++) {
            int index = firstLoopStep + row;
            LoopStep step = loopSteps.get(index);
            int yRow = loopRowY(y, row);
            var name = new GuiEditBox(font, x + 48, yRow, 141, 16, Component.translatable(LOOP_KEY + "name"));
            name.setMaxLength(LcdLoopContent.MAX_NAME_LENGTH);
            name.setHint(loopStepName(step.animId));
            name.setValue(step.content.name());
            name.setTooltip(Tooltip.create(loopStepName(step.animId)));
            name.setResponder(value -> step.content = new LcdLoopContent(value, step.content.document(), step.content.art()));
            addRenderableWidget(name);

            var duration = new GuiEditBox(font, x + 194, yRow, 34, 16, Component.translatable(LOOP_KEY + "duration"));
            duration.setMaxLength(3);
            duration.setFilter(value -> value.matches("[0-9]{0,3}"));
            duration.setValue(Integer.toString(step.durationSec));
            duration.setTooltip(Tooltip.create(Component.translatable(LOOP_KEY + "duration")));
            duration.setResponder(value -> {
                if (!value.isEmpty()) step.durationSec = net.minecraft.util.Mth.clamp(Integer.parseInt(value), 1, 999);
            });
            addRenderableWidget(duration);

            if (step.animId == 0 || step.animId == LcdScreenBlockEntity.LOOP_PIXEL_ART) {
                loopButton(x + 248, yRow, 62, Component.translatable(LOOP_KEY + "edit"), () -> editLoopStep(step));
            }
            loopButton(x + 315, yRow, 21, Component.literal("\u00D7"), () -> {
                loopSteps.remove(index);
                scrollLoop(0);
            }).setTooltip(Tooltip.create(Component.translatable(LOOP_KEY + "remove")));
        }

        loopButton(x + 20, y + 209, 33, Component.literal("<"), () -> scrollLoop(-LOOP_ROWS)).active = firstLoopStep > 0;
        loopButton(x + 58, y + 209, 239, Component.translatable("gui.signbuilder.lcd.loop.trans." + loopTransition), () ->
                minecraft.setScreen(new LcdLoopTransitionScreen(this, loopTransition, value -> loopTransition = value)));
        loopButton(x + 303, y + 209, 33, Component.literal(">"), () -> scrollLoop(LOOP_ROWS)).active = firstLoopStep + LOOP_ROWS < loopSteps.size();
    }

    private static int loopRowY(int y, int row) {
        return y + 135 + row * 18;
    }

    private SignBuilderUi.NativeButton loopButton(int x, int y, int width, Component label, Runnable click) {
        return addRenderableWidget(new SignBuilderUi.NativeButton(x, y, width, 15, label, false, click));
    }

    private Component loopStepName(int animation) {
        return switch (animation) {
            case 0 -> Output.TEXT.label();
            case LcdScreenBlockEntity.LOOP_PIXEL_ART -> Output.ART.label();
            default -> Component.translatable("gui.signbuilder.lcd.visual." + animation);
        };
    }

    private void openLoopAnimationPicker() {
        pickingLoopAnimation = true;
        loopAnimationChoice = selectedAnimation();
        galleryPageBeforePicker = visualPage;
        visualPage = favoritesOnly || !gallerySearch.isBlank() ? 0 : galleryPage(loopAnimationChoice);
        page = Page.GALLERY;
        rebuildWidgets();
    }

    private void closeLoopAnimationPicker() {
        pickingLoopAnimation = false;
        visualPage = galleryPageBeforePicker;
        page = Page.LOOP;
        rebuildWidgets();
    }

    private void confirmLoopAnimation() {
        if (!galleryResults.contains(loopAnimationChoice)) return;
        int animation = loopAnimationChoice;
        closeLoopAnimationPicker();
        addLoopStep(new LoopStep(animation, 6, -1, "", "", -1, -1, -1));
    }

    private void editLoopStep(LoopStep step) {
        boolean added = loopSteps.contains(step);
        if (step.animId == LcdScreenBlockEntity.LOOP_PIXEL_ART) {
            LcdPixelArt initial = step.content.art() != null ? step.content.art() : pixelArt;
            minecraft.setScreen(new LcdPixelArtScreen(this, widthBlocks, heightBlocks, initial, art -> {
                step.content = new LcdLoopContent(step.content.name(), null, art);
                if (!added) addLoopStep(step);
            }));
        } else {
            LcdLoopContent.Document document = step.content.document();
            if (document == null) document = legacyLoopDocument(step);
            minecraft.setScreen(new LcdDocumentScreen(this, document.lines(), document.styles(), 0, document.speed(), color,
                    document.corners(), result -> {
                step.content = new LcdLoopContent(step.content.name(),
                        new LcdLoopContent.Document(result.lines(), result.styles(), result.speed(), result.corners()), null);
                if (!added) addLoopStep(step);
            }));
        }
    }

    private LcdLoopContent.Document legacyLoopDocument(LoopStep step) {
        List<String> lines = new ArrayList<>(documentLines);
        int[] styles = java.util.Arrays.copyOf(documentStyles, LcdDocument.MAX_LINES);
        if (step.hasCustomText() || step.mode1 >= 0 || step.mode2 >= 0 || step.align >= 0) {
            lines = List.of(step.text1.isEmpty() ? documentLines.get(0) : step.text1,
                    step.text2.isEmpty() && documentLines.size() > 1 ? documentLines.get(1) : step.text2);
            styles[0] = LcdDocument.style(step.mode1 >= 0 ? step.mode1 : LcdDocument.effects(styles[0]), false, step.align);
            styles[1] = LcdDocument.style(step.mode2 >= 0 ? step.mode2 : LcdDocument.effects(styles[1]), false, step.align);
        }
        return new LcdLoopContent.Document(lines, java.util.Arrays.copyOf(styles, lines.size()), speed,
                new int[]{widgetTL, widgetTR, widgetBL, widgetBR});
    }

    private void addLoopStep(LoopStep step) {
        if (loopSteps.size() >= LcdScreenBlockEntity.MAX_LOOP_STEPS) return;
        loopSteps.add(step);
        firstLoopStep = Math.max(0, loopSteps.size() - LOOP_ROWS);
        output = Output.PLAYLIST;
        loopEnabled = true;
        if (minecraft.screen == this) rebuildWidgets();
    }

    private void scrollLoop(int amount) {
        firstLoopStep = net.minecraft.util.Mth.clamp(firstLoopStep + amount, 0, Math.max(0, loopSteps.size() - LOOP_ROWS));
        rebuildWidgets();
    }

    private void updateLoopDropTarget(double x, double y) {
        int firstY = loopRowY(layout.panelY(), 0);
        if (x < layout.panelX() + 17 || x >= layout.panelX() + 341 || y < firstY - 4 || y > firstY + LOOP_ROWS * 18) {
            loopDragTarget = -1;
            return;
        }
        int offset = (int) Math.floor((y - firstY + 9) / 18);
        loopDragTarget = net.minecraft.util.Mth.clamp(firstLoopStep + offset, firstLoopStep, Math.min(firstLoopStep + LOOP_ROWS, loopSteps.size()));
    }

    private void initArtPage(int x, int y) {
        addRenderableWidget(new SignBuilderUi.NativeButton(x + 91, y + 174, 174, 22,
                Component.translatable("gui.signbuilder.lcd.art.edit"), true, () ->
                        minecraft.setScreen(new LcdPixelArtScreen(this, widthBlocks, heightBlocks, pixelArt, art -> {
                            pixelArt = art;
                            pixelArtEdited = true;
                            if (output != Output.PLAYLIST) output = Output.ART;
                        }))));
    }

    private LcdScreenBlockEntity liveScreen() {
        if (minecraft == null || minecraft.level == null || masterPos == null) return null;
        return minecraft.level.getBlockEntity(masterPos) instanceof LcdScreenBlockEntity screen ? screen : null;
    }

    private int[] buildLoopAnimsArray() {
        int[] out = new int[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).animId;
        return out;
    }

    private int[] buildLoopDurationsArray() {
        int[] out = new int[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).durationSec;
        return out;
    }

    private int[] buildLoopColorsArray() {
        int[] out = new int[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).stepColor;
        return out;
    }

    private String[] buildLoopTexts1Array() {
        String[] out = new String[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).text1;
        return out;
    }

    private String[] buildLoopTexts2Array() {
        String[] out = new String[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).text2;
        return out;
    }

    private int[] buildLoopModes1Array() {
        int[] out = new int[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).mode1;
        return out;
    }

    private int[] buildLoopModes2Array() {
        int[] out = new int[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).mode2;
        return out;
    }

    private int[] buildLoopAlignsArray() {
        int[] out = new int[this.loopSteps.size()];
        for (int i = 0; i < out.length; i++) out[i] = this.loopSteps.get(i).align;
        return out;
    }

    private void initThemeAndColorTab(int panelX, int panelY) {
        String[] themeLabels = {
                "gui.signbuilder.lcd.theme.oled",
                "gui.signbuilder.lcd.theme.matrix",
                "gui.signbuilder.lcd.theme.amber",
                "gui.signbuilder.lcd.theme.cyber",
                "gui.signbuilder.lcd.theme.alert",
                "gui.signbuilder.lcd.theme.synthwave",
                "gui.signbuilder.lcd.theme.blueprint",
                "gui.signbuilder.lcd.theme.arcade",
                "gui.signbuilder.lcd.theme.pipboy",
                "gui.signbuilder.lcd.theme.cryo",
                "gui.signbuilder.lcd.theme.magma",
                "gui.signbuilder.lcd.theme.glitch",
                "gui.signbuilder.lcd.theme.eink",
                "gui.signbuilder.lcd.theme.gold",
                "gui.signbuilder.lcd.theme.steampunk"
        };
        String[] themeTooltips = {
                "gui.signbuilder.lcd.theme.oled.tooltip",
                "gui.signbuilder.lcd.theme.matrix.tooltip",
                "gui.signbuilder.lcd.theme.amber.tooltip",
                "gui.signbuilder.lcd.theme.cyber.tooltip",
                "gui.signbuilder.lcd.theme.alert.tooltip",
                "gui.signbuilder.lcd.theme.synthwave.tooltip",
                "gui.signbuilder.lcd.theme.blueprint.tooltip",
                "gui.signbuilder.lcd.theme.arcade.tooltip",
                "gui.signbuilder.lcd.theme.pipboy.tooltip",
                "gui.signbuilder.lcd.theme.cryo.tooltip",
                "gui.signbuilder.lcd.theme.magma.tooltip",
                "gui.signbuilder.lcd.theme.glitch.tooltip",
                "gui.signbuilder.lcd.theme.eink.tooltip",
                "gui.signbuilder.lcd.theme.gold.tooltip",
                "gui.signbuilder.lcd.theme.steampunk.tooltip"
        };
        int themeX = panelX + 20;
        int themeY = panelY + 128;

        for (int i = 0; i < 15; i++) {
            final int t = i;
            int bx = themeX + i % 3 * 58;
            int by = themeY + i / 3 * 19;
            PillButton btn = new PillButton(
                    bx, by, 55, 17,
                    Component.translatable(themeLabels[i]),
                    () -> {
                        this.theme = t;
                        applyThemeColorPreset(t);
                    },
                    () -> this.theme == t,
                    0xFFFF00D4, 0xFF3B1032
            );
            btn.setTooltip(Tooltip.create(Component.translatable(themeTooltips[i])));
            this.addRenderableWidget(btn);
        }

        int colorStartX = panelX + 209;
        int colorY = panelY + 128;
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            addAppearanceSwatch(colorStartX + i * 16, colorY, PRESET_COLORS[i], PRESET_COLOR_KEYS[i]);
        }
        for (DyeColor dye : DyeColor.values()) {
            int id = dye.getId();
            addAppearanceSwatch(colorStartX + (id % 8) * 16, colorY + (1 + id / 8) * 14,
                    com.boran.signbuilder.util.SignDisplayColors.dyeRgb(dye) & 0xFFFFFF, "item.minecraft." + dye.getName() + "_dye");
        }

        int rainbowX = panelX + 209;
        int rainbowW = 60;
        PillButton rainbowBtn = new PillButton(
                rainbowX, panelY + 172, rainbowW, 16,
                Component.translatable("gui.signbuilder.lcd.rainbow"),
                () -> this.rainbow = !this.rainbow,
                () -> this.rainbow,
                0xFFFF00D4, 0xFF3B1032
        );
        rainbowBtn.setTooltip(Tooltip.create(Component.translatable("color.signbuilder.rainbow")));
        this.addRenderableWidget(rainbowBtn);

        int pickerX = panelX + 273;
        int pickerW = 61;
        PillButton pickerBtn = new PillButton(
                pickerX, panelY + 172, pickerW, 16,
                Component.translatable("gui.signbuilder.lcd.color_picker"),
                () -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new ColorPickerScreen(this.color, this, newCol -> {
                            this.color = newCol;
                            this.rainbow = false;
                        }));
                    }
                },
                () -> !this.rainbow && !isPresetColor(this.color),
                0xFFFFAA00, 0xFF3A2810
        );
        pickerBtn.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.color_picker.title")));
        this.addRenderableWidget(pickerBtn);

        int glowY = panelY + 192;
        if (output == Output.TEXT || output == Output.PLAYLIST) {
            this.glowButton = new PillButton(
                    panelX + 209, glowY, 125, 15,
                    getGlowComponent(),
                    () -> {
                        this.glow = !this.glow;
                        this.glowButton.setMessage(getGlowComponent());
                    },
                    () -> this.glow,
                    0xFFFFC857, 0xFF3B3012
            );
            this.glowButton.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.lcd.glow_tooltip")));
            this.addRenderableWidget(this.glowButton);

            PillButton fontBtn = new PillButton(
                    panelX + 209, glowY + 17, 125, 15,
                    getFontStyleComponent(),
                    () -> {
                        this.fontStyle = (this.fontStyle + 1) % LcdFontHelper.FONT_COUNT;
                        this.clearWidgets();
                        this.init();
                    },
                    () -> true,
                    0xFF00FFCC, 0xFF103438
            );
            fontBtn.setTooltip(Tooltip.create(Component.translatable(LcdFontHelper.FONT_STYLE_TOOLTIPS[this.fontStyle])));
            this.addRenderableWidget(fontBtn);
        } else {
            this.glowButton = new PillButton(
                    panelX + 209, glowY, 125, 15,
                    getGlowComponent(),
                    () -> {
                        this.glow = !this.glow;
                        this.glowButton.setMessage(getGlowComponent());
                    },
                    () -> this.glow,
                    0xFFFFC857, 0xFF3B3012
            );
            this.glowButton.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.lcd.glow_tooltip")));
            this.addRenderableWidget(this.glowButton);


        }
    }

    private void addAppearanceSwatch(int x, int y, int rgb, String translationKey) {
        addRenderableWidget(new ColorSwatchButton(x, y, 15, 13, rgb, translationKey,
                () -> { color = rgb; rainbow = false; }, () -> !rainbow && color == rgb));
    }

    private void applyThemeColorPreset(int t) {
        if (t == 0) { this.color = 0x00FF66; this.rainbow = false; }
        else if (t == 1) { this.color = 0x00FF44; this.rainbow = false; }
        else if (t == 2) { this.color = 0xFFAA00; this.rainbow = false; }
        else if (t == 3) { this.color = 0x00E5FF; this.rainbow = false; }
        else if (t == 4) { this.color = 0xFF2233; this.rainbow = false; }
        else if (t == 5) { this.color = 0xFF22AA; this.rainbow = false; }
        else if (t == 6) { this.color = 0x00D4FF; this.rainbow = false; }
        else if (t == 7) { this.color = 0x99B830; this.rainbow = false; }
        else if (t == 8) { this.color = 0x22EE55; this.rainbow = false; }
        else if (t == 9) { this.color = 0x66EEFF; this.rainbow = false; }
        else if (t == 10) { this.color = 0xFF5500; this.rainbow = false; }
        else if (t == 11) { this.color = 0xFF0055; this.rainbow = false; }
        else if (t == 12) { this.color = 0x1E293B; this.rainbow = false; }
        else if (t == 13) { this.color = 0xFFD700; this.rainbow = false; }
        else if (t == 14) { this.color = 0xFF9922; this.rainbow = false; }
    }

    private boolean isPresetColor(int c) {
        for (int p : PRESET_COLORS) {
            if (p == c) return true;
        }
        for (DyeColor dye : DyeColor.values()) {
            if ((com.boran.signbuilder.util.SignDisplayColors.dyeRgb(dye) & 0xFFFFFF) == c) return true;
        }
        return false;
    }

    private Component getGlowComponent() {
        return Component.translatable(this.glow ? "gui.signbuilder.lcd.glow_on" : "gui.signbuilder.lcd.glow_off");
    }

    private Component getFontStyleComponent() {
        return Component.translatable("gui.signbuilder.lcd.font_label", LcdFontHelper.getFontNameComponent(this.fontStyle));
    }

    private boolean sendSavePacket() {
        syncInputsToState();
        String combined = String.join("\n", documentLines);
        List<LcdLoopContent> content = loopSteps.stream().map(step -> step.content).toList();
        saveTooLarge = !LcdLoopContent.fits(pixelArt, content);
        if (saveTooLarge) return false;
        boolean effectiveLoopEnabled = output == Output.PLAYLIST && loopEnabled && !loopSteps.isEmpty();
        int effectiveVisualAnim = output == Output.ANIMATION || output == Output.PLAYLIST ? selectedAnimation() : 0;
        int effectiveStorageMode = output == Output.STORAGE ? 1 : 0;
        ModMessages.sendToServer(new UpdateLcdScreenC2SPacket(
                this.masterPos,
                combined,
                LcdDocument.effects(documentStyles[0]),
                LcdDocument.effects(documentStyles[1]),
                this.align,
                this.speed,
                this.fontSize,
                this.color,
                this.rainbow,
                this.glow,
                this.theme,
                this.widgetTL,
                this.widgetTR,
                this.widgetBL,
                this.widgetBR,
                this.fontStyle,
                effectiveVisualAnim,
                effectiveStorageMode,
                this.storageStyle,
                this.storageFilterMode,
                this.storageFlowMode,
                this.watchlist,
                effectiveLoopEnabled,
                this.loopShuffle,
                this.loopTransition,
                buildLoopAnimsArray(),
                buildLoopDurationsArray(),
                buildLoopColorsArray(),
                buildLoopTexts1Array(),
                buildLoopTexts2Array(),
                buildLoopModes1Array(),
                buildLoopModes2Array(),
                buildLoopAlignsArray(),
                this.canManageAccess,
                this.accessLocked,
                this.allowedPlayers
        ).withDocumentStyles(java.util.Arrays.copyOf(documentStyles, documentLines.size()))
                .withPixelArt(pixelArtEdited ? pixelArt : null, output == Output.ART).withLoopContent(content));
        return true;
    }

    private void saveAndClose() {
        if (sendSavePacket()) this.onClose();
    }

    @Override
    public void onClose() {
        if (pickingLoopAnimation) closeLoopAnimationPicker();
        else super.onClose();
    }

    private boolean isPinnedInGui(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        for (ItemStack ws : this.watchlist) {
            if (LcdScreenBlockEntity.matchesTargetItem(stack, ws)) {
                return true;
            }
        }
        return false;
    }

    private void toggleWatchlistItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        boolean removed = false;
        for (int i = 0; i < this.watchlist.size(); i++) {
            if (LcdScreenBlockEntity.matchesTargetItem(stack, this.watchlist.get(i))) {
                this.watchlist.remove(i);
                removed = true;
                break;
            }
        }
        if (!removed) {
            if (this.watchlist.size() >= LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS) {
                if (this.minecraft != null) {
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.65f));
                }
                return;
            }
            this.watchlist.add(LcdScreenBlockEntity.cleanWatchlistCopy(stack));
        }
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, removed ? 0.85f : 1.18f));
        }
    }

    private static boolean matchesSearchQuery(ItemStack stack, String displayName, String queryLower) {
        if (queryLower == null || queryLower.isEmpty()) return true;
        if (displayName != null && displayName.toLowerCase(Locale.ROOT).contains(queryLower)) {
            return true;
        }
        if (stack != null && !stack.isEmpty()) {
            String path = Registry.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
            return path.contains(queryLower) || path.replace('_', ' ').contains(queryLower);
        }
        return false;
    }

    private List<InspectorEntry> buildInspectorEntries(LcdScreenBlockEntity master) {
        List<InspectorEntry> result = new ArrayList<>();
        String q = (this.storageSearchQuery == null) ? "" : this.storageSearchQuery.trim().toLowerCase(Locale.ROOT);

        if (this.pinFromInventoryMode) {
            Map<String, ItemStack> repStacks = new LinkedHashMap<>();
            Map<String, Integer> counts = new LinkedHashMap<>();
            Inventory inv = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getInventory() : null;
            if (inv != null) {
                int size = inv.getContainerSize();
                for (int i = 0; i < size; i++) {
                    ItemStack st = inv.getItem(i);
                    if (st.isEmpty()) continue;
                    String key = LcdScreenBlockEntity.makeItemKey(st);
                    if (!repStacks.containsKey(key)) {
                        repStacks.put(key, com.boran.signbuilder.util.SignItemData.copyWithCount(st, 1));
                        counts.put(key, st.getCount());
                    } else {
                        counts.put(key, counts.get(key) + st.getCount());
                    }
                }
            }
            for (ItemStack ws : this.watchlist) {
                if (ws == null || ws.isEmpty()) continue;
                String key = LcdScreenBlockEntity.makeItemKey(ws);
                if (!repStacks.containsKey(key)) {
                    repStacks.put(key, com.boran.signbuilder.util.SignItemData.copyWithCount(ws, 1));
                    counts.put(key, 0);
                }
            }
            for (Map.Entry<String, ItemStack> e : repStacks.entrySet()) {
                ItemStack st = e.getValue();
                String name = st.getHoverName().getString();
                if (!matchesSearchQuery(st, name, q)) continue;
                int cnt = counts.getOrDefault(e.getKey(), 0);
                result.add(new InspectorEntry(st, name, cnt, 0, 0, isPinnedInGui(st)));
            }
            return result;
        }

        if (master == null || !master.hasLinkedStorage()) {
            return result;
        }

        int rawCount = master.getStorageEntryCount();
        for (ItemStack ws : this.watchlist) {
            if (ws == null || ws.isEmpty()) continue;
            boolean existsInStock = false;
            for (int i = 0; i < rawCount; i++) {
                if (master.getStorageTopCount(i) > 0 && LcdScreenBlockEntity.matchesTargetItem(master.getStorageTopStack(i), ws)) {
                    existsInStock = true;
                    break;
                }
            }
            if (!existsInStock) {
                ItemStack clean = com.boran.signbuilder.util.SignItemData.copyWithCount(ws, 1);
                String name = clean.getHoverName().getString();
                if (matchesSearchQuery(clean, name, q)) {
                    result.add(new InspectorEntry(clean, name, 0, 0, 0, true));
                }
            }
        }

        for (int i = 0; i < rawCount; i++) {
            int cnt = master.getStorageTopCount(i);
            if (cnt <= 0) continue;
            ItemStack st = master.getStorageTopStack(i);
            String name = master.getStorageTopDisplayName(i);
            if (!matchesSearchQuery(st, name, q)) continue;
            result.add(new InspectorEntry(
                    st,
                    name,
                    cnt,
                    master.getStorageTopShare(i),
                    master.getStorageTopRatePerHour(i),
                    isPinnedInGui(st)
            ));
        }

        return result;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        mouseX = layout.viewport().x(mouseX);
        mouseY = layout.viewport().y(mouseY);
        if (button == 0 && page == Page.LOOP && mouseX >= layout.panelX() + 20 && mouseX < layout.panelX() + 45) {
            int row = (int) Math.floor((mouseY - loopRowY(layout.panelY(), 0)) / 18);
            if (row >= 0 && row < LOOP_ROWS && firstLoopStep + row < loopSteps.size()) {
                loopDragSource = loopDragTarget = firstLoopStep + row;
                setFocused(null);
                return true;
            }
        }
        if (page == Page.FINDER && (button == 0 || button == 1)) {
            int panelX = layout.panelX();
            int panelY = layout.panelY();
            int barY = panelY + 112;
            if (button == 0 && this.storageSearchField != null
                    && mouseX >= panelX + 14 && mouseX < panelX + 226
                    && mouseY >= barY && mouseY < barY + 18) {
                this.storageSearchField.setFocused(true);
                this.setFocused(this.storageSearchField);
                return super.mouseClicked(Math.max(panelX + 35, mouseX), barY + 7, button);
            }

            net.minecraft.world.level.Level level = this.minecraft != null ? this.minecraft.level : null;
            LcdScreenBlockEntity master = (level != null && this.masterPos != null && level.getBlockEntity(this.masterPos) instanceof LcdScreenBlockEntity be) ? be : null;
            if (this.pinFromInventoryMode || (master != null && master.hasLinkedStorage())) {
                List<InspectorEntry> entries = buildInspectorEntries(master);
                if (!entries.isEmpty()) {
                    InspectorGrid grid = InspectorGrid.forEntries(panelX, panelY, entries.size());
                    int scrollRow = Math.max(0, Math.min(grid.maxScroll(), this.storageScrollRow));

                    for (int r = 0; r < INSPECTOR_VIS_ROWS; r++) {
                        int actualRow = scrollRow + r;
                        for (int c = 0; c < INSPECTOR_COLS; c++) {
                            int idx = actualRow * INSPECTOR_COLS + c;
                            if (idx >= entries.size()) break;
                            int cx = grid.cellX(c);
                            int cy = grid.cellY(r);
                            if (mouseX >= cx && mouseX < cx + grid.cellWidth() && mouseY >= cy && mouseY < cy + InspectorGrid.CELL_HEIGHT) {
                                InspectorEntry clicked = entries.get(idx);
                                if (this.pinFromInventoryMode || button == 1) {
                                    toggleWatchlistItem(clicked.stack());
                                    return true;
                                }
                                if (this.minecraft != null) {
                                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                                }
                                if (!sendSavePacket()) return true;
                                ModMessages.sendToServer(new LocateStorageItemC2SPacket(this.masterPos, clicked.stack()));
                                this.onClose();
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        mouseX = layout.viewport().x(mouseX);
        mouseY = layout.viewport().y(mouseY);
        if (button == 0 && loopDragSource >= 0) {
            updateLoopDropTarget(mouseX, mouseY);
            return true;
        }
        dragX /= layout.viewport().scale();
        dragY /= layout.viewport().scale();
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        mouseX = layout.viewport().x(mouseX);
        mouseY = layout.viewport().y(mouseY);
        if (button == 0 && loopDragSource >= 0) {
            updateLoopDropTarget(mouseX, mouseY);
            int source = loopDragSource;
            int target = loopDragTarget;
            loopDragSource = loopDragTarget = -1;
            if (target >= 0 && target != source && target != source + 1) {
                LoopStep step = loopSteps.remove(source);
                loopSteps.add(target > source ? target - 1 : target, step);
                rebuildWidgets();
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        mouseX = layout.viewport().x(mouseX);
        mouseY = layout.viewport().y(mouseY);
        if (page == Page.LOOP && scrollY != 0 && mouseY >= layout.panelY() + 111) {
            scrollLoop(scrollY > 0 ? -1 : 1);
            if (loopDragSource >= 0) updateLoopDropTarget(mouseX, mouseY);
            return true;
        }
        if (page == Page.FINDER) {
            net.minecraft.world.level.Level level = this.minecraft != null ? this.minecraft.level : null;
            LcdScreenBlockEntity master = (level != null && this.masterPos != null && level.getBlockEntity(this.masterPos) instanceof LcdScreenBlockEntity be) ? be : null;
            List<InspectorEntry> entries = buildInspectorEntries(master);
            int totalRows = Math.max(1, (entries.size() + INSPECTOR_COLS - 1) / INSPECTOR_COLS);
            int maxScroll = Math.max(0, totalRows - INSPECTOR_VIS_ROWS);
            if (scrollY < 0) {
                this.storageScrollRow = Math.min(maxScroll, this.storageScrollRow + 1);
                return true;
            } else if (scrollY > 0) {
                this.storageScrollRow = Math.max(0, this.storageScrollRow - 1);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (loopDragSource >= 0 && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            loopDragSource = loopDragTarget = -1;
            return true;
        }
        if (page == Page.LOOP && getFocused() instanceof GuiEditBox field && field.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                rebuildWidgets();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (page == Page.GALLERY && gallerySearchField != null && gallerySearchField.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                setFocused(null);
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (pickingLoopAnimation && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            confirmLoopAnimation();
            return true;
        }
        GuiEditBox[] customInputs = { this.storageSearchField };
        for (GuiEditBox eb : customInputs) {
            if (eb != null && eb.isFocused()) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    eb.setFocused(false);
                    this.setFocused(null);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                    eb.setFocused(false);
                    this.setFocused(null);
                    return true;
                }
                if (eb.keyPressed(keyCode, scanCode, modifiers) || eb.canConsumeInput()) {
                    return true;
                }
            }
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            saveAndClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics) {
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics);
        layout.viewport().push(guiGraphics);
        try {
            renderEditor(guiGraphics, (int) Math.floor(layout.viewport().x(mouseX)), (int) Math.floor(layout.viewport().y(mouseY)), partialTick);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    private void renderEditor(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int panelX = layout.panelX();
        int panelY = layout.panelY();
        SignBuilderUi.drawPanel(guiGraphics, 0, 0, layout.width(), layout.height());
        Component screenSize = Component.translatable("gui.signbuilder.lcd.screen_size_badge",
                this.widthBlocks, this.heightBlocks, this.widthBlocks * this.heightBlocks);
        SignBuilderUi.drawNativeHeader(guiGraphics, font, 1, 1, layout.width() - 2, 21,
                title, screenSize, SignBuilderUi.SCREEN_ACCENT);

        if (layout.wide()) {
            SignBuilderUi.drawInset(guiGraphics, 8, 26, SIDEBAR_WIDTH - 14, layout.height() - 34, false);
            SignBuilderUi.drawInset(guiGraphics, panelX + 6, 26, PANEL_WIDTH - 12, layout.height() - 34, false);
        }
        renderPreviewPane(guiGraphics);
        renderWorkspaceHeading(guiGraphics, panelX, panelY);

        List<Component> storageHoverLines = null;

        if (page == Page.TEXT) {
            renderTextComposer(guiGraphics, panelX, panelY);
        } else if (page == Page.GALLERY) {
            renderAnimationGallery(guiGraphics, panelX, panelY, mouseX, mouseY);
        } else if (page == Page.FINDER) {
            int searchBarX = panelX + 14;
            int searchBarY = panelY + 112;
            int searchBarW = 212;
            int searchBarH = 18;
            boolean searchFocused = this.storageSearchField != null && this.storageSearchField.isFocused();
            guiGraphics.fill(searchBarX, searchBarY, searchBarX + searchBarW, searchBarY + searchBarH, 0xFF090E15);
            guiGraphics.fill(searchBarX + 1, searchBarY + 1, searchBarX + 18, searchBarY + searchBarH - 1, searchFocused ? 0xFF0E2534 : 0xFF0E1621);
            guiGraphics.fill(searchBarX + 18, searchBarY + 3, searchBarX + 19, searchBarY + searchBarH - 3, 0xFF1F2F42);
            guiGraphics.renderOutline(searchBarX, searchBarY, searchBarW, searchBarH, searchFocused ? 0xFF00E5FF : 0xFF2B3E52);
            guiGraphics.drawString(this.font, "⌖", searchBarX + 6, searchBarY + 5, searchFocused ? 0xFF00FFFF : 0xFF6BA8C9, false);

            int statX = panelX + 14;
            int statY = panelY + 133;
            int statW = 328;
            int statH = 95;
            int accentStrip = this.pinFromInventoryMode ? 0xFFFFCC22 : 0xFF00E5FF;
            guiGraphics.fill(statX, statY, statX + statW, statY + statH, 0xFF0B1017);
            guiGraphics.renderOutline(statX, statY, statW, statH, this.pinFromInventoryMode ? 0xFF665018 : 0xFF253649);
            guiGraphics.fill(statX, statY, statX + 2, statY + statH, accentStrip);

            net.minecraft.world.level.Level level = this.minecraft != null ? this.minecraft.level : null;
            LcdScreenBlockEntity master = (level != null && this.masterPos != null && level.getBlockEntity(this.masterPos) instanceof LcdScreenBlockEntity be) ? be : null;

            if (this.pinFromInventoryMode || (master != null && master.hasLinkedStorage())) {
                if (this.pinFromInventoryMode) {
                    String pinBadge = "★ " + this.watchlist.size() + "/" + LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS;
                    int pinW = this.font.width(pinBadge);
                    Component invHeader = Component.translatable("gui.signbuilder.lcd.storage.inv_mode_header");
                    SignBuilderUi.drawNativeText(guiGraphics, font, invHeader, statX + 6, statY + 4, statW - pinW - 20, 0xFFFFCC22);
                    guiGraphics.drawString(this.font, pinBadge, statX + statW - pinW - 6, statY + 4, 0xFFFFD700, true);
                    guiGraphics.fill(statX + 6, statY + 14, statX + statW - 6, statY + 15, 0x55FFCC22);
                } else {
                    int linkedCnt = master.getLinkedStorageCount();
                    String posHeader;
                    if (linkedCnt > 1) {
                        posHeader = "● " + Component.translatable("gui.signbuilder.lcd.storage.linked_multi_title", linkedCnt).getString();
                    } else {
                        BlockPos sp = master.getLinkedStoragePos();
                        posHeader = "● " + Component.translatable("gui.signbuilder.lcd.storage.linked_title").getString() + " [" + sp.getX() + ", " + sp.getY() + ", " + sp.getZ() + "]";
                    }
                    if (!this.watchlist.isEmpty()) {
                        posHeader += " • ★" + this.watchlist.size();
                    }
                    int percent = master.getStoragePercent();
                    int gaugeCol = (percent >= 90) ? 0xFFFF3333 : (percent >= 75 ? 0xFFFFB300 : 0xFF00FF88);
                    String rightStat = percent + "% • " + master.getStorageFilledSlots() + "/" + master.getStorageTotalSlots();
                    String netFlow = LcdScreenBlockEntity.formatFlowRateText(master.getStorageNetRatePerHour(), this.storageFlowMode > 0 ? this.storageFlowMode : 1, true, false);
                    if (!netFlow.isEmpty()) {
                        rightStat += " • " + netFlow;
                    }
                    int rightW = this.font.width(rightStat);

                    SignBuilderUi.drawNativeText(guiGraphics, font, Component.literal(posHeader), statX + 6, statY + 3,
                            statW - rightW - 18, 0xFF00FFCC);
                    guiGraphics.drawString(this.font, rightStat, statX + statW - rightW - 6, statY + 3, gaugeCol, true);

                    int barX = statX + 6;
                    int barY = statY + 12;
                    int barW = statW - 12;
                    int barH = 3;
                    guiGraphics.fill(barX, barY, barX + barW, barY + barH, 0xFF15202E);
                    int fillW = Math.round(barW * (percent / 100.0f));
                    if (fillW == 0 && master.getStorageTotalItems() > 0) fillW = 2;
                    if (fillW > 0) {
                        guiGraphics.fill(barX, barY, barX + fillW, barY + barH, gaugeCol);
                    }
                }

                List<InspectorEntry> entries = buildInspectorEntries(master);
                boolean hasSearch = this.storageSearchQuery != null && !this.storageSearchQuery.trim().isEmpty();
                if (entries.isEmpty()) {
                    Component emptyComp = Component.translatable(hasSearch
                            ? "gui.signbuilder.lcd.storage.search_empty"
                            : "gui.signbuilder.lcd.storage.empty");
                    int ew = this.font.width(emptyComp);
                    guiGraphics.drawString(this.font, emptyComp, statX + (statW - ew) / 2, statY + 46, 0xFF6E8298, false);
                } else {
                    InspectorGrid grid = InspectorGrid.forEntries(panelX, panelY, entries.size());
                    int maxScroll = grid.maxScroll();
                    this.storageScrollRow = Math.max(0, Math.min(maxScroll, this.storageScrollRow));
                    int cellW = grid.cellWidth();
                    int cellH = InspectorGrid.CELL_HEIGHT;
                    boolean blink = (System.currentTimeMillis() / 420L) % 2L == 0L;

                    for (int r = 0; r < INSPECTOR_VIS_ROWS; r++) {
                        int actualRow = this.storageScrollRow + r;
                        for (int c = 0; c < INSPECTOR_COLS; c++) {
                            int idx = actualRow * INSPECTOR_COLS + c;
                            int cx = grid.cellX(c);
                            int cy = grid.cellY(r);

                            if (idx >= entries.size()) {
                                guiGraphics.fill(cx, cy, cx + cellW, cy + cellH, 0xFF0E151E);
                                guiGraphics.renderOutline(cx, cy, cellW, cellH, 0xFF17212E);
                                continue;
                            }

                            InspectorEntry entry = entries.get(idx);
                            boolean isOut = !this.pinFromInventoryMode && entry.pinned() && entry.count() <= 0;
                            boolean hovered = mouseX >= cx && mouseX < cx + cellW && mouseY >= cy && mouseY < cy + cellH;

                            int cellBg;
                            int cellBorder;
                            if (isOut) {
                                cellBg = hovered ? 0xFF3A141D : 0xFF260D13;
                                cellBorder = hovered ? 0xFFFF8888 : (blink ? 0xFFFF3B3B : 0xFFAA2233);
                            } else if (entry.pinned()) {
                                cellBg = hovered ? 0xFF2B2818 : 0xFF1A1912;
                                cellBorder = hovered ? 0xFFFFEE55 : 0xFFD4A017;
                            } else {
                                cellBg = hovered ? 0xFF1A2A3C : 0xFF121C28;
                                cellBorder = hovered ? 0xFF00E5FF : 0xFF263A50;
                            }

                            guiGraphics.fill(cx, cy, cx + cellW, cy + cellH, cellBg);
                            guiGraphics.renderOutline(cx, cy, cellW, cellH, cellBorder);

                            if (!entry.stack().isEmpty()) {
                                guiGraphics.renderFakeItem(entry.stack(), cx + 2, cy + 2);
                            }

                            int textX = cx + 21;
                            int textWidth = cellW - 24;
                            Component itemName = Component.literal((entry.pinned() ? "\u2605 " : "") + entry.name());
                            SignBuilderUi.drawNativeText(guiGraphics, font, itemName, textX, cy + 2, textWidth,
                                    entry.pinned() ? 0xFFFFD777 : SignBuilderUi.TEXT);

                            String amount = isOut ? "0" : LcdScreenBlockEntity.formatCompactCount(entry.count());
                            if (!this.pinFromInventoryMode && entry.rateHr() != 0) {
                                amount += entry.rateHr() > 0 ? " \u2191" : " \u2193";
                            }
                            SignBuilderUi.drawNativeText(guiGraphics, font, Component.literal(amount), textX, cy + 11, textWidth,
                                    isOut ? 0xFFFF8888 : SignBuilderUi.MUTED);

                            if (hovered) {
                                storageHoverLines = new ArrayList<>(5);
                                MutableComponent titleLine = Component.literal((entry.pinned() ? "★ " : "") + entry.name())
                                        .withStyle(entry.pinned() ? ChatFormatting.GOLD : ChatFormatting.WHITE);
                                if (isOut) {
                                    titleLine.append(Component.literal("  ⚠ ").withStyle(ChatFormatting.RED))
                                            .append(Component.translatable("gui.signbuilder.lcd.storage.out_of_stock").withStyle(ChatFormatting.RED));
                                } else {
                                    String shareSuffix = (!this.pinFromInventoryMode && entry.share() > 0) ? (" (" + entry.share() + "%)") : "";
                                    titleLine.append(Component.literal("  x" + entry.count() + shareSuffix).withStyle(ChatFormatting.YELLOW));
                                }
                                storageHoverLines.add(titleLine);

                                if (!this.pinFromInventoryMode && entry.rateHr() != 0) {
                                    int tipFlowMode = this.storageFlowMode > 0 ? this.storageFlowMode : 1;
                                    String flowTxt = LcdScreenBlockEntity.formatFlowRateText(entry.rateHr(), tipFlowMode, true, false);
                                    storageHoverLines.add(Component.literal(flowTxt)
                                            .withStyle(entry.rateHr() > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
                                }

                                if (entry.pinned()) {
                                    storageHoverLines.add(Component.translatable("gui.signbuilder.lcd.storage.pinned_status")
                                            .withStyle(ChatFormatting.GOLD));
                                }

                                if (this.pinFromInventoryMode) {
                                    storageHoverLines.add(Component.translatable("gui.signbuilder.lcd.storage.tip_inv_pin")
                                            .withStyle(ChatFormatting.AQUA));
                                } else {
                                    storageHoverLines.add(Component.translatable("gui.signbuilder.lcd.storage.tip_left_find")
                                            .withStyle(ChatFormatting.AQUA));
                                    storageHoverLines.add(Component.translatable("gui.signbuilder.lcd.storage.tip_right_pin")
                                            .withStyle(ChatFormatting.GRAY));
                                }
                            }
                        }
                    }

                    if (maxScroll > 0) {
                        int sbX = statX + statW - 10;
                        int sbY = grid.y();
                        int sbH = grid.height();
                        guiGraphics.fill(sbX, sbY, sbX + 3, sbY + sbH, 0xFF141E2A);
                        int thumbH = Math.max(8, Math.round(sbH * ((float) INSPECTOR_VIS_ROWS / (float) grid.totalRows())));
                        int thumbY = sbY + Math.round((sbH - thumbH) * ((float) this.storageScrollRow / (float) maxScroll));
                        guiGraphics.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, 0xFF00E5FF);
                    }
                }

                guiGraphics.fill(statX + 6, statY + 85, statX + statW - 6, statY + 86, 0x4424374C);
                Component quickHint = Component.translatable(this.pinFromInventoryMode
                        ? "gui.signbuilder.lcd.storage.quick_hint_inv"
                        : "gui.signbuilder.lcd.storage.quick_hint");
                SignBuilderUi.drawNativeControlLabel(guiGraphics, font, quickHint, statX + 6, statY + 86, statW - 12, 9,
                        this.pinFromInventoryMode ? 0xFFD4B54A : SignBuilderUi.MUTED);
            } else {
                Component warnTitle = Component.translatable("gui.signbuilder.lcd.storage.no_linked");
                Component warnDesc = Component.translatable("gui.signbuilder.lcd.storage.no_linked_desc");
                guiGraphics.drawString(this.font, warnTitle, statX + 10, statY + 24, 0xFFFFAA00, true);
                SignBuilderUi.drawNativeText(guiGraphics, font, warnDesc, statX + 10, statY + 40, statW - 20, SignBuilderUi.MUTED);
            }
        } else if (page == Page.MONITOR) {
            net.minecraft.world.level.Level level = this.minecraft != null ? this.minecraft.level : null;
            LcdScreenBlockEntity master = (level != null && this.masterPos != null && level.getBlockEntity(this.masterPos) instanceof LcdScreenBlockEntity be) ? be : null;

            drawEditorCard(guiGraphics, panelX + 14, panelY + 133, 328, 60, SignBuilderUi.ACCENT,
                    "gui.signbuilder.lcd.storage.sec_style");
            drawEditorCard(guiGraphics, panelX + 14, panelY + 195, 160, 33, 0xFFFFD24C,
                    "gui.signbuilder.lcd.storage.sec_filter");
            drawEditorCard(guiGraphics, panelX + 182, panelY + 195, 160, 33, 0xFF73DDB3,
                    "gui.signbuilder.lcd.storage.sec_flow");
            String pinShort = "\u2605 " + watchlist.size() + "/" + LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS;
            SignBuilderUi.drawNativeText(guiGraphics, font, Component.literal(pinShort),
                    panelX + 290, panelY + 139, 44, 0xFFFFE680);
            if (master != null && master.hasLinkedStorage() && this.storageFlowMode != 0) {
                String rate = LcdScreenBlockEntity.formatFlowRateText(master.getStorageNetRatePerHour(),
                        this.storageFlowMode, true, true);
                SignBuilderUi.drawNativeText(guiGraphics, font, Component.literal(rate),
                        panelX + 266, panelY + 201, 68, SignBuilderUi.MUTED);
            }

            int sumX = panelX + 14;
            int sumY = panelY + 111;
            int sumW = 328;
            int sumH = 20;
            guiGraphics.fill(sumX, sumY, sumX + sumW, sumY + sumH, 0xFF090E15);
            guiGraphics.renderOutline(sumX, sumY, sumW, sumH, 0xFF223244);

            if (master != null && master.hasLinkedStorage()) {
                guiGraphics.fill(sumX, sumY, sumX + 3, sumY + sumH, 0xFF00E5FF);
                int linkedCnt = master.getLinkedStorageCount();
                String leftTop = (linkedCnt > 1)
                        ? ("● " + Component.translatable("gui.signbuilder.lcd.storage.linked_multi_title", linkedCnt).getString())
                        : ("● " + Component.translatable("gui.signbuilder.lcd.storage.linked_title").getString());

                int pct = master.getStoragePercent();
                int gaugeCol = (pct >= 90) ? 0xFFFF3333 : (pct >= 75 ? 0xFFFFB300 : 0xFF00FF88);
                String slotInfo = pct + "% (" + master.getStorageFilledSlots() + "/" + master.getStorageTotalSlots() + ")";
                int slotInfoW = this.font.width(slotInfo);
                int miniBarW = 48;
                int miniBarX = sumX + sumW - miniBarW - 7;
                int miniBarY = sumY + 7;

                guiGraphics.fill(miniBarX, miniBarY, miniBarX + miniBarW, miniBarY + 6, 0xFF141F2C);
                int fillPx = Math.round((miniBarW - 2) * (pct / 100.0f));
                if (fillPx == 0 && master.getStorageTotalItems() > 0) fillPx = 2;
                if (fillPx > 0) {
                    guiGraphics.fill(miniBarX + 1, miniBarY + 1, miniBarX + 1 + fillPx, miniBarY + 5, gaugeCol);
                }
                guiGraphics.renderOutline(miniBarX, miniBarY, miniBarW, 6, 0xFF2B3E52);

                guiGraphics.drawString(font, slotInfo, miniBarX - slotInfoW - 6, sumY + 6, gaugeCol, false);

                int maxLeftW = Math.max(40, miniBarX - slotInfoW - sumX - 18);
                SignBuilderUi.drawNativeText(guiGraphics, font, Component.literal(leftTop), sumX + 8, sumY + 6,
                        maxLeftW, 0xFF00FFCC);
            } else {
                guiGraphics.fill(sumX, sumY, sumX + 3, sumY + sumH, 0xFFFFAA00);
                var noLink = Component.translatable("gui.signbuilder.lcd.storage.no_linked");
                int titleWidth = Math.min(128, font.width(noLink));
                SignBuilderUi.drawNativeText(guiGraphics, font, noLink, sumX + 8, sumY + 6, titleWidth, 0xFFFFAA00);
                SignBuilderUi.drawNativeText(guiGraphics, font, Component.translatable("gui.signbuilder.lcd.storage.no_linked_desc"),
                        sumX + titleWidth + 16, sumY + 6, sumW - titleWidth - 24, SignBuilderUi.MUTED);
            }
        } else if (page == Page.LOOP) {
            drawEditorCard(guiGraphics, panelX + 14, panelY + 111, 328, 117, SignBuilderUi.SCREEN_ACCENT, null);
            for (int row = 0; row < LOOP_ROWS && firstLoopStep + row < loopSteps.size(); row++) {
                int rowY = loopRowY(panelY, row);
                int index = firstLoopStep + row;
                int grip = index == loopDragSource || (mouseX >= panelX + 20 && mouseX < panelX + 45
                        && mouseY >= rowY && mouseY < rowY + 16) ? SignBuilderUi.SCREEN_ACCENT : SignBuilderUi.MUTED;
                for (int dot = 0; dot < 3; dot++) {
                    guiGraphics.fill(panelX + 21, rowY + 4 + dot * 3, panelX + 22, rowY + 5 + dot * 3, grip);
                    guiGraphics.fill(panelX + 24, rowY + 4 + dot * 3, panelX + 25, rowY + 5 + dot * 3, grip);
                }
                SignBuilderUi.drawNativeControlLabel(guiGraphics, font, Component.literal(Integer.toString(index + 1)),
                        panelX + 27, rowY, 18, 16, grip);
                SignBuilderUi.drawNativeText(guiGraphics, font, Component.translatable(LOOP_KEY + "seconds", ""),
                        panelX + 229, rowY + 4, 17, SignBuilderUi.MUTED);
            }
            if (loopDragTarget >= 0) {
                int rowY = loopRowY(panelY, loopDragTarget - firstLoopStep) - 2;
                guiGraphics.fill(panelX + 20, rowY, panelX + 333, rowY + 2, SignBuilderUi.SCREEN_ACCENT);
            }
            if (loopSteps.isEmpty()) {
                SignBuilderUi.drawNativeParagraph(guiGraphics, font, Component.translatable("gui.signbuilder.lcd.simple_loop.empty"),
                        panelX + 26, panelY + 153, 303, 28, SignBuilderUi.MUTED);
            }
        } else if (page == Page.ART) {
            drawEditorCard(guiGraphics, panelX + 14, panelY + 111, 328, 117, SignBuilderUi.SCREEN_ACCENT,
                    "gui.signbuilder.lcd.workspace.art");
            SignBuilderUi.drawNativeParagraph(guiGraphics, font, Component.translatable("gui.signbuilder.lcd.art.help"),
                    panelX + 24, panelY + 136, 304, 30, SignBuilderUi.MUTED);
        } else {
            drawEditorCard(guiGraphics, panelX + 14, panelY + 111, 183, 117, 0xFFE0A3E6, "gui.signbuilder.lcd.tab.theme");
            drawEditorCard(guiGraphics, panelX + 203, panelY + 111, 139, 117, SignBuilderUi.ACCENT,
                    "gui.signbuilder.color_picker.palette");
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (storageHoverLines != null && !storageHoverLines.isEmpty()) {
            setTooltipForNextRenderPass(storageHoverLines.stream().map(Component::getVisualOrderText).toList());
        }
    }

    private Output effectiveOutput() {
        if (output == Output.PLAYLIST && (!loopEnabled || loopSteps.isEmpty())) return Output.ANIMATION;
        return output;
    }

    private void renderWorkspaceHeading(GuiGraphics graphics, int x, int y) {
        int headingY = layout.wide() ? 27 : y + 65;
        int headingBottom = y + 108;
        SignBuilderUi.drawInset(graphics, x + 12, headingY, 332, headingBottom - headingY, false);
        graphics.fill(x + 13, headingY + 1, x + 343, headingY + 2, SignBuilderUi.SCREEN_ACCENT);
        int titleY = headingY + (layout.wide() ? 10 : 5);
        SignBuilderUi.drawNativeText(graphics, font, Component.translatable(page.key).withStyle(ChatFormatting.BOLD),
                x + 19, titleY, 312, SignBuilderUi.TEXT);
        Component summary = saveTooLarge ? Component.translatable(LOOP_KEY + "too_large") : switch (page) {
            case GALLERY -> Component.translatable(pickingLoopAnimation ? LOOP_KEY + "pick" : page.key + ".hint");
            case LOOP -> Component.translatable("gui.signbuilder.lcd.simple_loop.count", loopSteps.size());
            case TEXT -> Component.translatable("gui.signbuilder.lcd.document.count", documentLines.size());
            case ART -> Component.literal(widthBlocks * LcdPixelArt.TILE_SIZE + " x " + heightBlocks * LcdPixelArt.TILE_SIZE);
            case FINDER, MONITOR -> {
                LcdScreenBlockEntity live = liveScreen();
                yield Component.translatable("gui.signbuilder.lcd.workspace.storage_info",
                        live == null ? 0 : live.getLinkedStorageCount(), watchlist.size());
            }
            default -> Component.translatable(page.key + ".hint");
        };
        if (layout.wide()) {
            SignBuilderUi.drawNativeParagraph(graphics, font, summary, x + 19, titleY + 15, 312, 23, saveTooLarge ? 0xFFFFA5A5 : SignBuilderUi.MUTED);
            graphics.fill(x + 19, headingBottom - 23, x + 337, headingBottom - 22, 0xFF394858);
        } else {
            SignBuilderUi.drawNativeText(graphics, font, summary, x + 19, headingY + 16, 312, saveTooLarge ? 0xFFFFA5A5 : SignBuilderUi.MUTED);
        }
        SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.lcd.workspace.output",
                effectiveOutput().label()), x + 19, headingBottom - 14, 195, 0xFF73DDB3);
    }

    private void drawEditorCard(GuiGraphics graphics, int x, int y, int width, int height, int accent, String titleKey) {
        SignBuilderUi.drawInset(graphics, x, y, width, height, false);
        graphics.fill(x + 1, y + 1, x + width - 1, y + 2, accent);
        if (titleKey != null) {
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable(titleKey), x + 6, y + 6, width - 12, accent);
        }
    }

    private void renderTextComposer(GuiGraphics graphics, int x, int y) {
        drawEditorCard(graphics, x + 14, y + 111, 328, 117, SignBuilderUi.SCREEN_ACCENT, "gui.signbuilder.lcd.document.title");
        SignBuilderUi.drawNativeParagraph(graphics, font, Component.translatable("gui.signbuilder.lcd.document.help"),
                x + 24, y + 139, 304, 32, SignBuilderUi.MUTED);
    }

    private void renderAnimationGallery(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        SignBuilderUi.drawInset(graphics, x + 14, y + 110, 208, 118, false);
        drawEditorCard(graphics, x + 227, y + 110, 115, 118, SignBuilderUi.ACCENT, null);
        SignBuilderUi.drawNativeControlLabel(graphics, font, Component.translatable("gui.signbuilder.lcd.page", visualPage + 1, galleryPageCount()),
                x + 49, y + 211, 138, 15, SignBuilderUi.MUTED);
        if (galleryResults.isEmpty()) {
            SignBuilderUi.drawNativeParagraph(graphics, font, Component.translatable(GALLERY_KEY
                            + (favoritesOnly && gallerySearch.isBlank() ? "empty_favorites" : "no_results")),
                    x + 23, y + 151, 190, 45, SignBuilderUi.MUTED);
        }
        int shown = selectedAnimation();
        for (int slot = 0; slot < GALLERY_PAGE_SIZE; slot++) {
            int animation = galleryAnimationAt(slot);
            if (animation == 0) break;
            int tileX = x + galleryTileX(slot);
            int tileY = y + galleryTileY(slot);
            if (mouseX >= tileX && mouseX < tileX + GALLERY_TILE_WIDTH
                    && mouseY >= tileY && mouseY < tileY + GALLERY_TILE_HEIGHT) {
                shown = animation;
                break;
            }
        }
        String key = animationKey(shown);
        SignBuilderUi.drawNativeText(graphics, font, Component.translatable(key), x + 233, y + 118, 103, SignBuilderUi.ACCENT);
        SignBuilderUi.drawNativeParagraph(graphics, font, Component.translatable(key + ".tooltip"), x + 233, y + 132,
                102, 48, SignBuilderUi.MUTED);
        if (!pickingLoopAnimation) {
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.lcd.speed"),
                    x + 233, y + 180, 101, SignBuilderUi.TEXT);
        }
    }

    private void renderPreviewPane(GuiGraphics graphics) {
        int viewportX = layout.wide() ? 14 : 116;
        int viewportY = layout.wide() ? layout.navY(Page.values().length - 1) + 38 : 68;
        int viewportWidth = layout.wide() ? SIDEBAR_WIDTH - 28 : 226;
        int viewportHeight = layout.wide() ? layout.height() - viewportY - 12 : 26;
        if (layout.wide()) {
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.lcd.preview"),
                    viewportX, viewportY - 16, viewportWidth, SignBuilderUi.TEXT);
        } else {
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.lcd.preview"),
                    14, viewportY + 3, 92, SignBuilderUi.TEXT);
            Output preview = page.preview == null ? effectiveOutput() : page.preview;
            SignBuilderUi.drawNativeText(graphics, font, preview.label(), 14, viewportY + 14, 92, SignBuilderUi.MUTED);
        }
        SignBuilderUi.drawInset(graphics, viewportX - 1, viewportY - 1, viewportWidth + 2, viewportHeight + 2, false);
        float ratio = (float) widthBlocks / heightBlocks;
        int previewWidth = Math.min(viewportWidth - 4, Math.max(16, Math.round((viewportHeight - 4) * ratio)));
        int previewHeight = Math.min(viewportHeight - 4, Math.max(12, Math.round(previewWidth / ratio)));
        renderThemedMonitor(graphics, viewportX + (viewportWidth - previewWidth) / 2,
                viewportY + (viewportHeight - previewHeight) / 2, previewWidth, previewHeight);
    }

    private void renderThemedMonitor(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        int bg = switch (this.theme) {
            case 1 -> 0xFF05240E;
            case 2 -> 0xFF2A1502;
            case 3 -> 0xFF081938;
            case 4 -> {
                float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 250.0);
                int r = (int) (48 + pulse * 45);
                yield 0xFF000000 | (r << 16) | (0x07 << 8) | 0x0D;
            }
            case 5 -> 0xFF1C0826;
            case 6 -> 0xFF041230;
            case 7 -> 0xFF1E280E;
            case 8 -> 0xFF081C0C;
            case 9 -> 0xFF041B2B;
            case 10 -> {
                float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 280.0);
                int r = (int) (38 + pulse * 25);
                int g = (int) (12 + pulse * 14);
                yield 0xFF000000 | (r << 16) | (g << 8) | 0x04;
            }
            case 11 -> 0xFF18061E;
            case 12 -> 0xFFE8EBE6;
            case 13 -> 0xFF0A140E;
            case 14 -> 0xFF1C120A;
            default -> 0xFF0A0F17;
        };
        int border = switch (this.theme) {
            case 1 -> 0xFF00FF55;
            case 2 -> 0xFFFFB300;
            case 3 -> 0xFF00F0FF;
            case 4 -> 0xFFFF2233;
            case 5 -> 0xFFFF1493;
            case 6 -> 0xFF00D4FF;
            case 7 -> 0xFF99B830;
            case 8 -> 0xFF22EE55;
            case 9 -> 0xFF66EEFF;
            case 10 -> 0xFFFF5500;
            case 11 -> 0xFFFF006E;
            case 12 -> 0xFF323840;
            case 13 -> 0xFFFFD700;
            case 14 -> 0xFFCD853F;
            default -> 0xFF1F3A4D;
        };

        guiGraphics.fill(x, y, x + width, y + height, bg);
        guiGraphics.renderOutline(x, y, width, height, border);
        guiGraphics.renderOutline(x - 1, y - 1, width + 2, height + 2, 0xFF0B1017);

        int scanColor = switch (this.theme) {
            case 1 -> 0x3000FF44;
            case 2 -> 0x30FFAA00;
            case 3 -> 0x3000E5FF;
            case 4 -> 0x38FF2233;
            case 5 -> 0x30FF1493;
            case 6 -> 0x3000D4FF;
            case 7 -> 0x3099B830;
            case 8 -> 0x3522EE55;
            case 9 -> 0x3066EEFF;
            case 10 -> 0x38FF5500;
            case 11 -> 0x38FF0055;
            case 12 -> 0x0C000000;
            case 13 -> 0x30FFD700;
            case 14 -> 0x30FFAA22;
            default -> 0x18000000;
        };
        for (int lineY = y + 1; lineY < y + height - 1; lineY += 2) {
            guiGraphics.fill(x + 1, lineY, x + width - 1, lineY + 1, scanColor);
        }

        renderLivePreview(guiGraphics, x, y, width, height);
    }

    private int selectedAnimation() {
        if (pickingLoopAnimation) return loopAnimationChoice;
        return visualAnim > 0 ? visualAnim : Math.max(1, lastVisualAnim);
    }

    private void renderArtPreview(GuiGraphics guiGraphics, int x, int y, int width, int height, LcdPixelArt art) {
        float px = (float) (width - 4) / (widthBlocks * LcdPixelArt.TILE_SIZE);
        float py = (float) (height - 4) / (heightBlocks * LcdPixelArt.TILE_SIZE);
        if (art.isEmpty()) return;
        guiGraphics.drawManaged(() -> art.forEachRun(widthBlocks, heightBlocks, (column, row, length, color) -> {
            int startX = Math.round(column * px);
            int endX = Math.round((column + length) * px);
            int startY = Math.round(row * py);
            int endY = Math.round((row + 1) * py);
            if (endX > startX && endY > startY) {
                guiGraphics.fill(x + 2 + startX, y + 2 + startY, x + 2 + endX, y + 2 + endY, color);
            }
        }));
    }

    private void renderLivePreview(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        SignBuilderUi.enableLocalScissor(guiGraphics, x + 2, y + 2, x + width - 2, y + height - 2);
        try {
            renderPreviewContent(guiGraphics, x, y, width, height);
        } finally {
            guiGraphics.popScissor();
        }
    }

    private void renderPreviewContent(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        net.minecraft.world.level.Level clientLevel = this.minecraft != null ? this.minecraft.level : null;

        int rawCol = this.rainbow ? com.boran.signbuilder.util.RainbowColorHelper.getRainbowRgb() : this.color;
        int renderCol = com.boran.signbuilder.client.render.LcdScreenBlockEntityRenderer.resolveTextThemeColor(rawCol, this.theme);

        long timeMs = System.currentTimeMillis();

        Output preview = page.preview == null ? effectiveOutput() : page.preview;
        if (preview == Output.STORAGE) {
            renderStoragePreview(guiGraphics, x, y, width, height, rawCol, timeMs);
            return;
        }

        if (preview == Output.ART) {
            renderArtPreview(guiGraphics, x, y, width, height, pixelArt);
            return;
        }

        if (preview == Output.PLAYLIST && this.loopEnabled && !this.loopSteps.isEmpty()) {
            LcdScreenBlockEntity.LoopPlaybackState loopState = LcdScreenBlockEntity.resolveLoopPlayback(
                    buildLoopAnimsArray(), buildLoopDurationsArray(), buildLoopColorsArray(),
                    loopShuffle, loopTransition, masterPos == null ? 0 : masterPos.asLong(), timeMs);
            int stepSpec = loopState.stepColor();
            boolean stepRainbow = (stepSpec == -2) || (stepSpec == -1 && this.rainbow);
            int stepRawCol = stepRainbow
                    ? com.boran.signbuilder.util.RainbowColorHelper.getRainbowRgb()
                    : (stepSpec >= 0 ? stepSpec : this.color);
            int stepRenderCol = com.boran.signbuilder.client.render.LcdScreenBlockEntityRenderer.resolveTextThemeColor(stepRawCol, this.theme);

            LoopStep step = loopSteps.get(loopState.stepIndex());
            if (loopState.animId() == 0) {
                var document = step.content.document();
                renderPreviewCornerWidgets(guiGraphics, clientLevel, x, y, width, height, stepRenderCol, document);
                if (document != null) {
                    renderPreviewTextContent(guiGraphics, clientLevel, x, y, width, height, stepRenderCol, timeMs, document);
                } else {
                    int sIdx = loopState.stepIndex();
                    LoopStep sStep = (sIdx >= 0 && sIdx < this.loopSteps.size()) ? this.loopSteps.get(sIdx) : null;
                    String pL1 = sStep != null ? sStep.text1 : "";
                    String pL2 = sStep != null ? sStep.text2 : "";
                    int sAlign = sStep != null ? sStep.align : -1;
                    int sMode1 = sStep != null ? sStep.mode1 : -1;
                    int sMode2 = sStep != null ? sStep.mode2 : -1;
                    if (sStep == null || (!sStep.hasCustomText() && sAlign < 0 && sMode1 < 0 && sMode2 < 0)) {
                        renderPreviewTextContent(guiGraphics, clientLevel, x, y, width, height, stepRenderCol, timeMs, (LcdLoopContent.Document) null);
                    } else {
                        renderPreviewTextContent(guiGraphics, clientLevel, x, y, width, height, stepRenderCol, timeMs,
                                pL1, pL2, sAlign, sMode1, sMode2);
                    }
                }
            } else if (loopState.animId() == LcdScreenBlockEntity.LOOP_PIXEL_ART) {
                renderArtPreview(guiGraphics, x, y, width, height, step.content.art() != null ? step.content.art() : pixelArt);
            } else {
                LcdVisualAnimator.render2D(guiGraphics, x + 4, x + width - 4, y + 3, y + height - 3,
                        loopState.animId(), this.speed, stepRenderCol, stepRainbow, timeMs);
                renderSceneCaption(guiGraphics, clientLevel, loopSteps.get(loopState.stepIndex()),
                        x, y, width, height, stepRenderCol, timeMs);
            }
            if (loopState.effectiveTransition() > 0 && loopState.transitionIntensity() > 0.005f) {
                LcdVisualAnimator.renderTransition2D(guiGraphics, x + 2, x + width - 2, y + 2, y + height - 2,
                        loopState.effectiveTransition(), loopState.transitionIntensity(), loopState.transitionOutgoing(),
                        stepRenderCol, this.theme, timeMs);
            }
            return;
        }

        if (preview == Output.ANIMATION || preview == Output.PLAYLIST) {
            LcdVisualAnimator.render2D(guiGraphics, x + 4, x + width - 4, y + 3, y + height - 3,
                    selectedAnimation(), this.speed, renderCol, this.rainbow, timeMs);
            return;
        }

        if (preview == Output.TEXT) {
            renderPreviewCornerWidgets(guiGraphics, clientLevel, x, y, width, height, renderCol, null);
        }
        renderPreviewTextContent(guiGraphics, clientLevel, x, y, width, height, renderCol, timeMs, (LcdLoopContent.Document) null);
    }

    private void renderSceneCaption(GuiGraphics graphics, net.minecraft.world.level.Level level, LoopStep scene,
                                    int x, int y, int width, int height, int color, long time) {
        if (!scene.hasCustomText()) return;
        int bandHeight = Math.max(13, height / 2);
        graphics.fill(x + 2, y + height - bandHeight, x + width - 2, y + height - 2, 0xC0101720);
        renderPreviewTextContent(graphics, level, x, y + height - bandHeight, width, bandHeight, color, time,
                scene.text1, scene.text2, scene.align, scene.mode1, scene.mode2, false);
    }

    private void renderPreviewCornerWidgets(GuiGraphics guiGraphics, net.minecraft.world.level.Level clientLevel,
                                            int x, int y, int width, int height, int renderCol, LcdLoopContent.Document document) {
        int widgetCol = 0xFF000000 | (renderCol & 0x00FFFFFF);
        float wScale = 0.70f;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(wScale, wScale, 1.0f);
        int sxLeft = (int) ((x + 5) / wScale);
        int sxRight = (int) ((x + width - 5) / wScale);
        int syTop = (int) ((y + 4) / wScale);
        int syBottom = (int) ((y + height - 4) / wScale) - this.font.lineHeight;

        for (int corner = 0; corner < 4; corner++) {
            int widget = document != null ? document.corner(corner) : switch (corner) {
                case 0 -> widgetTL;
                case 1 -> widgetTR;
                case 2 -> widgetBL;
                default -> widgetBR;
            };
            if (widget == 0) continue;
            String text = LcdTextFormatter.getWidgetText(widget, clientLevel, masterPos);
            int left = (corner & 1) == 0 ? sxLeft : sxRight - LcdFontHelper.getWidth(font, text, fontStyle);
            guiGraphics.drawString(font, LcdFontHelper.toFormatted(text, fontStyle),
                    left, corner < 2 ? syTop : syBottom, widgetCol, false);
        }
        guiGraphics.pose().popPose();
    }

    private void renderPreviewTextContent(GuiGraphics guiGraphics, net.minecraft.world.level.Level clientLevel,
                                          int x, int y, int width, int height, int renderCol, long timeMs, LcdLoopContent.Document document) {
        List<String> lines = document == null ? documentLines : document.lines();
        int rate = document == null ? speed : document.speed();
        int end = lines.size();
        while (end > 0 && lines.get(end - 1).isBlank()) end--;
        if (end == 0) return;
        float total = 0;
        for (int i = 0; i < end; i++) total += (font.lineHeight + 3) * LcdDocument.lineScale((document == null ? documentStyles[i] : document.style(i)));
        float scale = Math.min(1.0f, Math.max(1, height - 5) / total);
        float rowY = y + (height - total * scale) / 2;
        double motion = 25.0 * rate;
        for (int i = 0; i < end; i++) {
            int style = (document == null ? documentStyles[i] : document.style(i));
            float currentScale = scale * LcdDocument.lineScale(style);
            float rowHeight = (font.lineHeight + 3) * currentScale;
            String line = LcdTextFormatter.resolveAll(lines.get(i), clientLevel, masterPos);
            if (!line.isBlank()) {
                int alignment = LcdDocument.alignment(style);
                int effects = LcdDocument.effects(style);
                if (LcdDocument.heading(style)) line = "\u00A7l" + line;
                if (LcdTextEffects.activeEffect(effects, LcdTextEffects.Group.TRAVEL) == 0) {
                    int measured = LcdFontHelper.getWidth(font, line, fontStyle);
                    currentScale = Math.min(currentScale, Math.max(1, width - 8) / (float) Math.max(1, measured));
                }
                renderPreviewSingleLine(guiGraphics, line, alignment < 0 ? align : alignment,
                        effects, motion, timeMs, renderCol, x + 4,
                        Math.round(rowY + (rowHeight - font.lineHeight * currentScale) / 2), width - 8, currentScale, rate);
            }
            rowY += rowHeight;
        }
    }

    private void renderPreviewTextContent(GuiGraphics guiGraphics, net.minecraft.world.level.Level clientLevel,
                                          int x, int y, int width, int height, int renderCol, long timeMs,
                                          String customL1, String customL2, int customAlign, int customMode1, int customMode2) {
        renderPreviewTextContent(guiGraphics, clientLevel, x, y, width, height, renderCol, timeMs,
                customL1, customL2, customAlign, customMode1, customMode2, true);
    }

    private void renderPreviewTextContent(GuiGraphics guiGraphics, net.minecraft.world.level.Level clientLevel,
                                          int x, int y, int width, int height, int renderCol, long timeMs,
                                          String customL1, String customL2, int customAlign, int customMode1, int customMode2,
                                          boolean inheritEmpty) {
        String l1 = (customL1 != null && (!inheritEmpty || !customL1.isEmpty())) ? customL1 : documentLines.get(0);
        String l2 = (customL2 != null && (!inheritEmpty || !customL2.isEmpty())) ? customL2 : (documentLines.size() > 1 ? documentLines.get(1) : "");
        int effAlign = (customAlign >= 0 && customAlign <= 2) ? customAlign : this.align;
        int effMode1 = customMode1 >= 0 ? LcdTextEffects.normalize(customMode1) : LcdDocument.effects(documentStyles[0]);
        int effMode2 = customMode2 >= 0 ? LcdTextEffects.normalize(customMode2) : LcdDocument.effects(documentStyles[1]);

        l1 = LcdTextFormatter.resolveAll(l1, clientLevel, this.masterPos);
        l2 = LcdTextFormatter.resolveAll(l2, clientLevel, this.masterPos);

        boolean hasL1 = !l1.isEmpty();
        boolean hasL2 = !l2.isEmpty();

        float scale = switch (this.fontSize) {
            case 0 -> 0.75f;
            case 2 -> 1.35f;
            case 3 -> 1.75f;
            default -> 1.0f;
        };

        double pixelsPerSec = switch (this.speed) {
            case 1 -> 25.0;
            case 2 -> 50.0;
            case 3 -> 85.0;
            case 4 -> 135.0;
            default -> 50.0;
        };

        if (hasL1 && hasL2) {
            float lineH = (this.font.lineHeight + 1) * scale;
            float totalH = lineH * 2;
            int startY = y + (int) ((height - totalH) / 2);

            renderPreviewSingleLine(guiGraphics, l1, effAlign, effMode1, pixelsPerSec, timeMs,
                    renderCol, x + 6, startY, width - 12, scale);
            renderPreviewSingleLine(guiGraphics, l2, effAlign, effMode2, pixelsPerSec, timeMs,
                    renderCol, x + 6, startY + (int) lineH, width - 12, scale);
        } else if (hasL1) {
            int lineY = y + (int) ((height - (this.font.lineHeight * scale)) / 2);
            renderPreviewSingleLine(guiGraphics, l1, effAlign, effMode1, pixelsPerSec, timeMs,
                    renderCol, x + 6, lineY, width - 12, scale);
        } else if (hasL2) {
            int lineY = y + (int) ((height - (this.font.lineHeight * scale)) / 2);
            renderPreviewSingleLine(guiGraphics, l2, effAlign, effMode2, pixelsPerSec, timeMs,
                    renderCol, x + 6, lineY, width - 12, scale);
        }
    }

    private void renderStoragePreview(GuiGraphics guiGraphics, int x, int y, int width, int height, int renderCol, long timeMs) {
        net.minecraft.world.level.Level level = this.minecraft != null ? this.minecraft.level : null;
        LcdScreenBlockEntity master = (level != null && this.masterPos != null && level.getBlockEntity(this.masterPos) instanceof LcdScreenBlockEntity be) ? be : null;
        LcdStorageRenderer.render2D(this.font, guiGraphics, master, x, y, width, height,
                this.widthBlocks, this.heightBlocks, this.storageStyle, this.speed,
                this.storageFilterMode, this.storageFlowMode, this.watchlist,
                this.theme, renderCol, this.glow, this.fontStyle, timeMs);
    }

    private void renderPreviewSingleLine(GuiGraphics guiGraphics, String lineText, int align, int mode,
                                         double pixelsPerSec, long timeMs, int renderCol,
                                         int x, int y, int width, float scale) {
        renderPreviewSingleLine(guiGraphics, lineText, align, mode, pixelsPerSec, timeMs, renderCol, x, y, width, scale, speed);
    }

    private void renderPreviewSingleLine(GuiGraphics guiGraphics, String lineText, int align, int mode,
                                         double pixelsPerSec, long timeMs, int renderCol,
                                         int x, int y, int width, float scale, int rate) {
        if (lineText.isEmpty()) return;

        boolean textShadow = this.glow && this.theme != 12;
        float textWidth = LcdFontHelper.getWidth(this.font, lineText, this.fontStyle) * scale;
        float alignedBaseX = switch (align) {
            case 0 -> 0;
            case 2 -> width - textWidth;
            default -> (width - textWidth) / 2.0f;
        };

        LcdTextAnimation.Line frame = LcdTextAnimation.sample(lineText, mode, alignedBaseX, 0, width,
                textWidth, pixelsPerSec, rate, timeMs, renderCol, this.theme == 12);
        if (frame == null) return;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(scale, scale, 1.0f);
        if (LcdTextAnimation.usesGlyphs(mode)) {
            float glyphScale = scale;
            LcdTextAnimation.Line glyphFrame = new LcdTextAnimation.Line(frame.text(), frame.x() / scale, frame.color());
            LcdTextAnimation.drawGlyphs(this.font, this.fontStyle, glyphFrame, mode, y / scale, 0, width / scale,
                    rate, timeMs, this.theme == 12,
                    (text, glyphX, glyphY, color) -> guiGraphics.drawString(this.font,
                            LcdFontHelper.toFormatted(text, this.fontStyle), (int) (x / glyphScale + glyphX),
                            (int) glyphY, 0xFF000000 | color, textShadow));
        } else {
            guiGraphics.drawString(this.font, LcdFontHelper.toFormatted(frame.text(), this.fontStyle),
                    (int) ((x + frame.x()) / scale), (int) (y / scale), 0xFF000000 | frame.color(), textShadow);
        }
        guiGraphics.pose().popPose();
    }


    private static class PillButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final Runnable onClick;
        private final BooleanSupplier isSelected;
        private final int activeBorderColor;
        private final int activeBgColor;

        public PillButton(int x, int y, int width, int height, Component message,
                          Runnable onClick, BooleanSupplier isSelected,
                          int activeBorderColor, int activeBgColor) {
            super(x, y, width, height, message);
            this.onClick = onClick;
            this.isSelected = isSelected;
            this.activeBorderColor = activeBorderColor;
            this.activeBgColor = activeBgColor;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = this.isSelected != null && this.isSelected.getAsBoolean();
            boolean hovered = this.active && this.isHoveredOrFocused();

            int textColor = selected || hovered ? SignBuilderUi.TEXT : SignBuilderUi.MUTED;
            SignBuilderUi.drawControl(graphics, getX(), getY(), width, height, activeBorderColor, selected, hovered, active);
            if (selected) {
                graphics.fill(getX() + 2, getY() + 2, getX() + 4, getY() + height - 2, activeBgColor);
            }
            drawButtonText(graphics, Minecraft.getInstance().font, this.getMessage(), this.getX(), this.getY(), this.width, this.height, textColor);
        }

        @Override
        public void onPress() {
            if (this.onClick != null) {
                this.onClick.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static class ColorSwatchButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final int colorHex;
        private final Runnable onClick;
        private final BooleanSupplier isSelected;

        public ColorSwatchButton(int x, int y, int width, int height, int colorHex, String colorKey, Runnable onClick, BooleanSupplier isSelected) {
            super(x, y, width, height, Component.empty());
            this.colorHex = colorHex;
            this.onClick = onClick;
            this.isSelected = isSelected;
            this.setTooltip(Tooltip.create(Component.translatable(colorKey).withStyle(Style.EMPTY.withColor(colorHex))));
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = this.isSelected != null && this.isSelected.getAsBoolean();
            boolean hovered = this.isHovered();

            int border = selected ? 0xFFFFFFFF : (hovered ? 0xFF9EABB8 : 0xFF283444);
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0xFF0E131A);
            graphics.renderOutline(this.getX(), this.getY(), this.width, this.height, border);

            graphics.fill(this.getX() + 2, this.getY() + 2, this.getX() + this.width - 2, this.getY() + this.height - 2, 0xFF000000 | this.colorHex);

            if (selected) {
                graphics.renderOutline(this.getX() - 1, this.getY() - 1, this.width + 2, this.height + 2, 0xFFFFFFFF);
            }
        }

        @Override
        public void onPress() {
            if (this.onClick != null) {
                this.onClick.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static class ModernActionButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final Runnable onClick;
        private final int baseBg;
        private final int border;
        private final int textColor;

        public ModernActionButton(int x, int y, int width, int height, Component message,
                                  Runnable onClick, int baseBg, int border, int textColor) {
            super(x, y, width, height, message);
            this.onClick = onClick;
            this.baseBg = baseBg;
            this.border = border;
            this.textColor = textColor;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.active && this.isHoveredOrFocused();
            int bg = hovered ? (this.baseBg + 0x00151515) : this.baseBg;
            int bColor = hovered ? 0xFFFFFFFF : this.border;

            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            graphics.renderOutline(this.getX(), this.getY(), this.width, this.height, bColor);

            int textColor = hovered ? 0xFFFFFFFF : this.textColor;
            drawButtonText(graphics, Minecraft.getInstance().font, this.getMessage(), this.getX(), this.getY(), this.width, this.height, textColor);
        }

        @Override
        public void onPress() {
            if (this.onClick != null) {
                this.onClick.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static class StyleTileButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final String iconGlyph;
        private final Runnable onClick;
        private final BooleanSupplier isSelected;

        public StyleTileButton(int x, int y, int width, int height, String iconGlyph, Component message,
                               Runnable onClick, BooleanSupplier isSelected) {
            super(x, y, width, height, message);
            this.iconGlyph = iconGlyph != null ? iconGlyph : "";
            this.onClick = onClick;
            this.isSelected = isSelected;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = this.isSelected != null && this.isSelected.getAsBoolean();
            boolean hovered = this.isHovered();
            Font font = Minecraft.getInstance().font;

            int x = this.getX();
            int y = this.getY();
            int w = this.width;
            int h = this.height;
            int iconBoxW = 16;

            if (selected) {
                graphics.fillGradient(x, y, x + w, y + h, 0xFF38230B, 0xFF221507);
                graphics.fill(x + 1, y + 1, x + iconBoxW, y + h - 1, 0xFFFFAA00);
                graphics.renderOutline(x, y, w, h, 0xFFFFB833);
            } else {
                int bg = hovered ? 0xFF1D2938 : 0xFF121A24;
                int border = hovered ? 0xFF4F6882 : 0xFF212F3F;
                graphics.fill(x, y, x + w, y + h, bg);
                graphics.fill(x + 1, y + 1, x + iconBoxW, y + h - 1, hovered ? 0xFF141E2B : 0xFF0C1219);
                graphics.fill(x + iconBoxW, y + 2, x + iconBoxW + 1, y + h - 2, 0xFF1E2C3C);
                graphics.renderOutline(x, y, w, h, border);
            }

            int iconW = font.width(this.iconGlyph);
            int iconX = x + 1 + (iconBoxW - 1 - iconW) / 2;
            int iconY = y + (h - font.lineHeight) / 2 + 1;
            graphics.drawString(font, this.iconGlyph, iconX, iconY,
                    selected ? 0xFF170E03 : (hovered ? 0xFFFFC44D : 0xFFD49632), false);

            String raw = this.getMessage().getString();
            if (!this.iconGlyph.isEmpty() && raw.startsWith(this.iconGlyph)) {
                raw = raw.substring(this.iconGlyph.length()).trim();
            }
            Component cleanLabel = Component.literal(raw);
            int textCol = selected ? 0xFFFFFFFF : (hovered ? 0xFFE6EFF8 : 0xFF93A7BC);
            drawButtonText(graphics, font, cleanLabel, x + iconBoxW + 2, y, w - iconBoxW - 3, h, textCol);
        }

        @Override
        public void onPress() {
            if (this.onClick != null) {
                this.onClick.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static class SegmentedOptionButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final int segmentPos;
        private final Runnable onClick;
        private final BooleanSupplier isSelected;
        private final int activeAccent;
        private final int activeFill;

        public SegmentedOptionButton(int x, int y, int width, int height, int segmentPos, Component message,
                                     Runnable onClick, BooleanSupplier isSelected,
                                     int activeAccent, int activeFill) {
            super(x, y, width, height, message);
            this.segmentPos = segmentPos;
            this.onClick = onClick;
            this.isSelected = isSelected;
            this.activeAccent = activeAccent;
            this.activeFill = activeFill;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = this.isSelected != null && this.isSelected.getAsBoolean();
            boolean hovered = this.isHovered();
            int x = this.getX();
            int y = this.getY();
            int w = this.width;
            int h = this.height;

            if (selected) {
                graphics.fill(x, y, x + w, y + h, this.activeFill);
                graphics.renderOutline(x, y, w, h, this.activeAccent);
                graphics.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, this.activeAccent);
            } else {
                if (hovered) {
                    graphics.fill(x, y, x + w, y + h, 0xFF15202D);
                }
                if (this.segmentPos < 2) {
                    graphics.fill(x + w - 1, y + 3, x + w, y + h - 3, 0xFF1A2634);
                }
            }

            int textCol = selected ? 0xFFFFFFFF : (hovered ? 0xFFDCE8F5 : 0xFF7D93AA);
            drawButtonText(graphics, Minecraft.getInstance().font, this.getMessage(), x, y, w, h, textCol);
        }

        @Override
        public void onPress() {
            if (this.onClick != null) {
                this.onClick.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static class DynamicPillButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final Supplier<Component> labelSupplier;
        private final Runnable onLeftClick;
        private final Runnable onRightClick;
        private final BooleanSupplier isSelected;
        private final BooleanSupplier isEnabledSupplier;
        private final int activeBorderColor;
        private final int activeBgColor;

        public DynamicPillButton(int x, int y, int width, int height, Supplier<Component> labelSupplier,
                                 Runnable onLeftClick, BooleanSupplier isSelected,
                                 int activeBorderColor, int activeBgColor) {
            this(x, y, width, height, labelSupplier, onLeftClick, null, isSelected, null, activeBorderColor, activeBgColor);
        }

        public DynamicPillButton(int x, int y, int width, int height, Supplier<Component> labelSupplier,
                                 Runnable onLeftClick, Runnable onRightClick,
                                 BooleanSupplier isSelected, BooleanSupplier isEnabledSupplier,
                                 int activeBorderColor, int activeBgColor) {
            super(x, y, width, height, labelSupplier != null ? labelSupplier.get() : Component.empty());
            this.labelSupplier = labelSupplier;
            this.onLeftClick = onLeftClick;
            this.onRightClick = onRightClick;
            this.isSelected = isSelected;
            this.isEnabledSupplier = isEnabledSupplier;
            this.activeBorderColor = activeBorderColor;
            this.activeBgColor = activeBgColor;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.active = this.isEnabledSupplier == null || this.isEnabledSupplier.getAsBoolean();
            Component msg = this.labelSupplier != null ? this.labelSupplier.get() : this.getMessage();
            boolean selected = this.active && this.isSelected != null && this.isSelected.getAsBoolean();
            boolean hovered = this.active && this.isHovered();

            int bg = !this.active ? 0xFF10151C : (selected ? this.activeBgColor : (hovered ? 0xFF2A3646 : 0xFF171E27));
            int border = !this.active ? 0xFF1D2733 : (selected ? this.activeBorderColor : (hovered ? 0xFF5B6E84 : 0xFF2C3949));
            int textColor = !this.active ? 0xFF47586A : (selected ? 0xFFFFFFFF : (hovered ? 0xFFE2EBF5 : 0xFFA0B2C4));

            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            graphics.renderOutline(this.getX(), this.getY(), this.width, this.height, border);
            if (selected) {
                graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + 2, this.activeBorderColor);
            }
            drawButtonText(graphics, Minecraft.getInstance().font, msg, this.getX(), this.getY(), this.width, this.height, textColor);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!this.visible) return false;
            this.active = this.isEnabledSupplier == null || this.isEnabledSupplier.getAsBoolean();
            if (!this.active) return false;
            if (this.isMouseOver(mouseX, mouseY)) {
                if (button == 0) {
                    this.playDownSound(Minecraft.getInstance().getSoundManager());
                    if (this.onLeftClick != null) this.onLeftClick.run();
                    return true;
                } else if (button == 1 && this.onRightClick != null) {
                    this.playDownSound(Minecraft.getInstance().getSoundManager());
                    this.onRightClick.run();
                    return true;
                }
            }
            return false;
        }

        @Override
        public void onPress() {
            if (this.onLeftClick != null) {
                this.onLeftClick.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static void drawButtonText(GuiGraphics graphics, Font font, Component message, int x, int y,
                                       int width, int height, int color) {
        SignBuilderUi.drawNativeControlLabel(graphics, font, message, x, y, width, height, color);
    }
}
