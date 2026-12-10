package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.StorefrontSignBlock;
import com.boran.signbuilder.block.StorefrontSignBlock.Kind;
import com.boran.signbuilder.block.entity.StorefrontDesign;
import com.boran.signbuilder.block.entity.StorefrontSignEntity;
import com.boran.signbuilder.client.StorefrontImageImport;
import com.boran.signbuilder.client.render.StorefrontSignRenderer.Layout;
import com.boran.signbuilder.client.render.StorefrontSignRenderer;
import com.boran.signbuilder.client.screen.StorefrontTemplate.Face;
import com.boran.signbuilder.network.SignDisplayPackets;
import dev.architectury.networking.NetworkManager;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class StorefrontSignScreen extends SignDisplayEditor {
    private static final String KEY = "gui.signbuilder.storefront.";
    private static final int LOGO_TILES = StorefrontDesign.LOGO_TILES;
    private static final int PREVIEW_CENTER_X = 97;
    private static final int PREVIEW_CENTER_Y = 111;
    private static final float PREVIEW_SCALE = 166;
    private final StorefrontSignEntity sign;
    private Kind kind;
    private Draft design;
    private Face face;
    private Component status;

    private static final class Draft {
        String title;
        String subtitle;
        int background;
        int frame;
        int text;
        StorefrontDesign.Logo logo;

        Draft(StorefrontDesign design) {
            title = design.title();
            subtitle = design.subtitle();
            background = design.background();
            frame = design.frame();
            text = design.textColor();
            logo = design.logo();
        }

        StorefrontDesign design() { return new StorefrontDesign(title, subtitle, background, frame, text, logo); }
    }

    public StorefrontSignScreen(StorefrontSignEntity sign, boolean rear) {
        super(Component.translatable("gui.signbuilder.storefront.title"), 325);
        this.sign = sign;
        kind = sign.getBlockState().getValue(StorefrontSignBlock.KIND);
        var front = sign.design(false);
        var back = sign.design(true);
        face = !sign.independent() ? Face.BOTH
                : front.equals(StorefrontDesign.DEFAULT) ? Face.REAR
                : back.equals(StorefrontDesign.DEFAULT) ? Face.FRONT : rear ? Face.REAR : Face.FRONT;
        design = new Draft(face == Face.REAR ? back : front);
    }

    private Draft draft() { return design; }

    @Override
    protected void controls() {
        Draft draft = draft();
        mode(194, "shared", Face.BOTH);
        mode(252, "front", Face.FRONT);
        mode(310, "rear", Face.REAR);
        input(194, 69, 170, KEY + "name", draft.title, StorefrontDesign.TITLE_LIMIT, value -> draft.title = value);
        input(194, 103, 170, KEY + "subtitle", draft.subtitle, StorefrontDesign.SUBTITLE_LIMIT, value -> draft.subtitle = value);
        colors(194, 140, () -> draft.background, color -> draft.background = color);
        colors(194, 174, () -> draft.frame, color -> draft.frame = color);
        colors(194, 208, () -> draft.text, color -> draft.text = color);
        button(12, 178, 84, KEY + "draw_logo", false, () ->
                minecraft.setScreen(new LcdPixelArtScreen(this, LOGO_TILES, LOGO_TILES, draft.logo.drawing(), art ->
                        draft.logo = new StorefrontDesign.Logo(art, StorefrontDesign.LOGO_SIZE, StorefrontDesign.LOGO_SIZE), true)));
        button(98, 178, 84, KEY + "import_png", false, this::chooseFile);
        for (Kind shape : Kind.values()) {
            Component name = Component.translatable(KEY + "shape." + shape.getSerializedName());
            int index = shape.ordinal();
            choice(12 + 89 * (index % 4), 256 + 21 * (index / 4), 85, name, name, () -> kind == shape, () -> kind = shape);
        }
        button(12, 199, 84, "gui.signbuilder.lcd.art.copy", false, () ->
                minecraft.keyboardHandler.setClipboard(new StorefrontTemplate(kind, face, design.design()).copyCode()));
        button(98, 199, 84, "gui.signbuilder.lcd.art.paste", false, () -> {
            StorefrontTemplate template = StorefrontTemplate.decode(minecraft.keyboardHandler.getClipboard().strip());
            if (template != null) {
                design = new Draft(template.design());
                kind = template.kind();
                face = template.face();
                status = null;
                rebuild();
            } else {
                status = Component.translatable(KEY + "invalid_template");
            }
        });
        button(12, 301, 170, "gui.cancel", false, this::onClose);
        button(194, 301, 170, "gui.signbuilder.blueprint.save", true, () -> {
            var artwork = design.design();
            com.boran.signbuilder.network.ModMessages.sendToServer(new SignDisplayPackets.Storefront(sign.getBlockPos(),
                    face == Face.REAR ? StorefrontDesign.DEFAULT : artwork,
                    face == Face.FRONT ? StorefrontDesign.DEFAULT : artwork, face != Face.BOTH, kind));
            onClose();
        });
    }

    private void mode(int x, String key, Face option) {
        Component name = Component.translatable(KEY + key);
        choice(x, 33, 54, name, name, () -> face == option, () -> face = option);
    }

    private void chooseFile() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var filters = stack.pointers(stack.UTF8("*.png"));
            String path = TinyFileDialogs.tinyfd_openFileDialog(Component.translatable(KEY + "import_png").getString(),
                    null, filters, "PNG", false);
            if (path != null) importFile(Path.of(path));
        } catch (RuntimeException | LinkageError error) {
            status = Component.translatable(KEY + "import_failed");
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (files.size() == 1) importFile(files.get(0));
        else status = Component.translatable(KEY + "import_failed");
    }

    private void importFile(Path path) {
        try {
            draft().logo = StorefrontImageImport.readPng(path);
            status = null;
        } catch (IOException | RuntimeException error) {
            status = Component.translatable(KEY + "import_failed");
        }
    }

    @Override
    protected void drawContent(GuiGraphics g) {
        label(g, "gui.signbuilder.lcd.preview", 12, 34, 170);
        label(g, KEY + "name", 194, 56, 170);
        label(g, KEY + "subtitle", 194, 90, 170);
        label(g, KEY + "background", 194, 126, 170);
        label(g, KEY + "frame", 194, 160, 170);
        label(g, "gui.signbuilder.floor_guide.text_color", 194, 194, 170);
        SignBuilderUi.drawInset(g, 12, 48, 170, 126, false);
        preview(g);
        label(g, KEY + "shape.label", 12, 242, 170);
        Component hint = status == null ? Component.translatable(KEY + "drop_png") : status;
        var lines = font.split(hint, 166);
        for (int i = 0; i < Math.min(lines.size(), 3); i++) {
            g.drawString(font, lines.get(i), 196, 224 + i * 9, status == null ? SignBuilderUi.MUTED : 0xFFFF9999, false);
        }
    }

    private void preview(GuiGraphics g) {
        StorefrontDesign design = draft().design();
        fillFace(g, 1F, design.frame());
        fillFace(g, 0.922F, 0x353B40);
        fillFace(g, StorefrontSignRenderer.FACE_INSET, design.background());
        Layout layout = Layout.forDesign(kind, design);
        if (layout.logo() != null) {
            StorefrontSignRenderer.renderLogoPreview(g, kind, design.logo(), layout.logo(),
                    PREVIEW_CENTER_X, PREVIEW_CENTER_Y, PREVIEW_SCALE);
        }
        previewText(g, design.title(), layout.titleY(), StorefrontSignRenderer.textWidth(kind, layout.titleY(), true), design.textColor());
        previewText(g, design.subtitle(), layout.subtitleY(), StorefrontSignRenderer.textWidth(kind, layout.subtitleY(), false), design.textColor());
    }

    private void fillFace(GuiGraphics g, float scale, int color) {
        int h = Math.round(kind.halfHeight * scale * PREVIEW_SCALE);
        for (int y = -h; y < h; y++) {
            float fraction = -(y + 0.5F) / h;
            int half = Math.round(kind.halfWidthAt(fraction) * scale * PREVIEW_SCALE);
            g.fill(PREVIEW_CENTER_X - half, PREVIEW_CENTER_Y + y, PREVIEW_CENTER_X + half,
                    PREVIEW_CENTER_Y + y + 1, 0xFF000000 | color);
        }
    }

    private void previewText(GuiGraphics g, String text, float y, float width, int color) {
        if (text.isBlank()) return;
        int pixels = Math.round(width * PREVIEW_SCALE);
        SignBuilderUi.drawNativeControlLabel(g, font, Component.literal(text), PREVIEW_CENTER_X - pixels / 2,
                PREVIEW_CENTER_Y - Math.round(y * PREVIEW_SCALE) - 5, pixels, 10, 0xFF000000 | color);
    }
}
