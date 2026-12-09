package com.boran.signbuilder.network;

import com.boran.signbuilder.util.LcdTextEffects;
import com.boran.signbuilder.util.LcdPixelArt;
import com.boran.signbuilder.util.LcdLoopContent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import com.boran.signbuilder.util.LcdDocument;
import com.boran.signbuilder.block.LcdScreenBlock;
import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import dev.architectury.networking.NetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UpdateLcdScreenC2SPacket implements CustomPacketPayload {
    public static final Type<UpdateLcdScreenC2SPacket> TYPE = new Type<>(ModMessages.UPDATE_LCD_SCREEN);
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateLcdScreenC2SPacket> STREAM_CODEC =
            StreamCodec.ofMember(UpdateLcdScreenC2SPacket::toBytes, UpdateLcdScreenC2SPacket::new);

    private final BlockPos pos;
    private final String text;
    private final int mode;
    private final int mode2;
    private final int align;
    private final int speed;
    private final int fontSize;
    private final int color;
    private final boolean rainbow;
    private final boolean glow;
    private final int theme;
    private final int widgetTL;
    private final int widgetTR;
    private final int widgetBL;
    private final int widgetBR;
    private final int fontStyle;
    private final int visualAnim;
    private final int storageMonitorMode;
    private final int storageStyle;
    private final int storageFilterMode;
    private final int storageFlowMode;
    private final List<ItemStack> watchlistItems;
    private final boolean loopEnabled;
    private final boolean loopShuffle;
    private final int loopTransition;
    private final int[] loopAnims;
    private final int[] loopDurations;
    private final int[] loopColors;
    private final String[] loopTexts1;
    private final String[] loopTexts2;
    private final int[] loopModes1;
    private final int[] loopModes2;
    private final int[] loopAligns;
    private final boolean updateAccess;
    private final boolean locked;
    private final List<String> allowedPlayers;

    private int[] documentStyles = new int[0];
    private List<LcdLoopContent> loopContent = List.of();

    public UpdateLcdScreenC2SPacket withLoopContent(List<LcdLoopContent> content) {
        this.loopContent = List.copyOf(content);
        return this;
    }
    private LcdPixelArt pixelArt;

    public UpdateLcdScreenC2SPacket withDocumentStyles(int[] styles) {
        this.documentStyles = LcdDocument.sanitizeStyles(styles);
        return this;
    }
    private boolean pixelArtOutput;

    public UpdateLcdScreenC2SPacket withPixelArt(LcdPixelArt art, boolean output) {
        this.pixelArt = art;
        this.pixelArtOutput = output;
        return this;
    }

    public UpdateLcdScreenC2SPacket(BlockPos pos, String text, int mode, int mode2, int align, int speed, int fontSize,
                                    int color, boolean rainbow, boolean glow,
                                    int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR,
                                    int fontStyle, int visualAnim, int storageMonitorMode, int storageStyle,
                                    int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems,
                                    boolean loopEnabled, boolean loopShuffle, int loopTransition,
                                    int[] loopAnims, int[] loopDurations, int[] loopColors,
                                    String[] loopTexts1, String[] loopTexts2, int[] loopModes1, int[] loopModes2, int[] loopAligns,
                                    boolean updateAccess, boolean locked, List<String> allowedPlayers) {
        this.pos = pos;
        this.text = text != null ? text : "";
        this.mode = mode;
        this.mode2 = mode2;
        this.align = align;
        this.speed = speed;
        this.fontSize = fontSize;
        this.color = color;
        this.rainbow = rainbow;
        this.glow = glow;
        this.theme = theme;
        this.widgetTL = widgetTL;
        this.widgetTR = widgetTR;
        this.widgetBL = widgetBL;
        this.widgetBR = widgetBR;
        this.fontStyle = fontStyle;
        this.visualAnim = visualAnim;
        this.storageMonitorMode = storageMonitorMode;
        this.storageStyle = storageStyle;
        this.storageFilterMode = storageFilterMode;
        this.storageFlowMode = storageFlowMode;
        this.watchlistItems = new ArrayList<>();
        if (watchlistItems != null) {
            for (ItemStack st : watchlistItems) {
                if (st != null && !st.isEmpty()) {
                    this.watchlistItems.add(LcdScreenBlockEntity.cleanWatchlistCopy(st));
                    if (this.watchlistItems.size() >= LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS) {
                        break;
                    }
                }
            }
        }
        this.loopEnabled = loopEnabled;
        this.loopShuffle = loopShuffle;
        this.loopTransition = Math.max(0, Math.min(9, loopTransition));
        int lLen = loopAnims != null ? Math.min(LcdScreenBlockEntity.MAX_LOOP_STEPS, loopAnims.length) : 0;
        this.loopAnims = new int[lLen];
        this.loopDurations = new int[lLen];
        this.loopColors = new int[lLen];
        this.loopTexts1 = new String[lLen];
        this.loopTexts2 = new String[lLen];
        this.loopModes1 = new int[lLen];
        this.loopModes2 = new int[lLen];
        this.loopAligns = new int[lLen];
        for (int i = 0; i < lLen; i++) {
            this.loopAnims[i] = LcdScreenBlockEntity.normalizeLoopAnimation(loopAnims[i]);
            this.loopDurations[i] = Math.max(1, Math.min(999, (loopDurations != null && i < loopDurations.length) ? loopDurations[i] : 6));
            int c = (loopColors != null && i < loopColors.length) ? loopColors[i] : -1;
            this.loopColors[i] = (c < 0) ? Math.max(-2, c) : (c & 0xFFFFFF);
            this.loopTexts1[i] = LcdScreenBlockEntity.clampSceneText(loopTexts1 != null && i < loopTexts1.length ? loopTexts1[i] : "");
            this.loopTexts2[i] = LcdScreenBlockEntity.clampSceneText(loopTexts2 != null && i < loopTexts2.length ? loopTexts2[i] : "");
            this.loopModes1[i] = (loopModes1 != null && i < loopModes1.length) ? LcdTextEffects.override(loopModes1[i]) : -1;
            this.loopModes2[i] = (loopModes2 != null && i < loopModes2.length) ? LcdTextEffects.override(loopModes2[i]) : -1;
            this.loopAligns[i] = (loopAligns != null && i < loopAligns.length && loopAligns[i] >= 0 && loopAligns[i] <= 2) ? loopAligns[i] : -1;
        }
        this.updateAccess = updateAccess;
        this.locked = locked;
        this.allowedPlayers = new ArrayList<>();
        if (allowedPlayers != null) {
            for (String p : allowedPlayers) {
                if (p == null) continue;
                String trimmed = p.trim();
                if (!trimmed.isEmpty() && trimmed.length() <= 36) {
                    boolean dup = false;
                    for (String ex : this.allowedPlayers) {
                        if (ex.equalsIgnoreCase(trimmed)) {
                            dup = true;
                            break;
                        }
                    }
                    if (!dup) {
                        this.allowedPlayers.add(trimmed);
                        if (this.allowedPlayers.size() >= LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS) {
                            break;
                        }
                    }
                }
            }
        }
    }

    public UpdateLcdScreenC2SPacket(BlockPos pos, String text, int mode, int mode2, int align, int speed, int fontSize,
                                    int color, boolean rainbow, boolean glow,
                                    int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR,
                                    int fontStyle, int visualAnim, int storageMonitorMode, int storageStyle,
                                    int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems,
                                    boolean loopEnabled, boolean loopShuffle, int loopTransition,
                                    int[] loopAnims, int[] loopDurations, int[] loopColors,
                                    String[] loopTexts1, String[] loopTexts2, int[] loopModes1, int[] loopModes2, int[] loopAligns) {
        this(pos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR,
                fontStyle, visualAnim, storageMonitorMode, storageStyle, storageFilterMode, storageFlowMode, watchlistItems,
                loopEnabled, loopShuffle, loopTransition, loopAnims, loopDurations, loopColors,
                loopTexts1, loopTexts2, loopModes1, loopModes2, loopAligns, false, false, List.of());
    }

    public UpdateLcdScreenC2SPacket(BlockPos pos, String text, int mode, int mode2, int align, int speed, int fontSize,
                                    int color, boolean rainbow, boolean glow,
                                    int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR,
                                    int fontStyle, int visualAnim, int storageMonitorMode, int storageStyle,
                                    int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems,
                                    boolean loopEnabled, boolean loopShuffle, int loopTransition,
                                    int[] loopAnims, int[] loopDurations, int[] loopColors) {
        this(pos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR,
                fontStyle, visualAnim, storageMonitorMode, storageStyle, storageFilterMode, storageFlowMode, watchlistItems,
                loopEnabled, loopShuffle, loopTransition, loopAnims, loopDurations, loopColors,
                null, null, null, null, null);
    }

    public UpdateLcdScreenC2SPacket(BlockPos pos, String text, int mode, int mode2, int align, int speed, int fontSize,
                                    int color, boolean rainbow, boolean glow,
                                    int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR,
                                    int fontStyle, int visualAnim, int storageMonitorMode, int storageStyle,
                                    int storageFilterMode, int storageFlowMode, List<ItemStack> watchlistItems) {
        this(pos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR,
                fontStyle, visualAnim, storageMonitorMode, storageStyle, storageFilterMode, storageFlowMode, watchlistItems,
                false, false, 1, new int[0], new int[0], new int[0]);
    }

    public UpdateLcdScreenC2SPacket(BlockPos pos, String text, int mode, int mode2, int align, int speed, int fontSize,
                                    int color, boolean rainbow, boolean glow,
                                    int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR,
                                    int fontStyle, int visualAnim, int storageMonitorMode, int storageStyle) {
        this(pos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim, storageMonitorMode, storageStyle, 0, 0, List.of());
    }

    public UpdateLcdScreenC2SPacket(BlockPos pos, String text, int mode, int mode2, int align, int speed, int fontSize,
                                    int color, boolean rainbow, boolean glow,
                                    int theme, int widgetTL, int widgetTR, int widgetBL, int widgetBR,
                                    int fontStyle, int visualAnim) {
        this(pos, text, mode, mode2, align, speed, fontSize, color, rainbow, glow, theme, widgetTL, widgetTR, widgetBL, widgetBR, fontStyle, visualAnim, 0, 0, 0, 0, List.of());
    }

    public UpdateLcdScreenC2SPacket(RegistryFriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.text = String.join("\n", LcdDocument.split(buf.readUtf()));
        int styleCount = buf.readVarInt();
        if (styleCount < 0 || styleCount > LcdDocument.MAX_LINES) throw new io.netty.handler.codec.DecoderException("Invalid LCD line count");
        int[] styles = new int[styleCount];
        for (int i = 0; i < styleCount; i++) styles[i] = buf.readVarInt();
        documentStyles = LcdDocument.sanitizeStyles(styles);
        this.mode = buf.readInt();
        this.mode2 = buf.readInt();
        this.align = buf.readInt();
        this.speed = buf.readInt();
        this.fontSize = buf.readInt();
        this.color = buf.readInt();
        this.rainbow = buf.readBoolean();
        this.glow = buf.readBoolean();
        this.theme = buf.readInt();
        this.widgetTL = buf.readInt();
        this.widgetTR = buf.readInt();
        this.widgetBL = buf.readInt();
        this.widgetBR = buf.readInt();
        this.fontStyle = buf.readInt();
        this.visualAnim = buf.readInt();
        this.storageMonitorMode = buf.readInt();
        this.storageStyle = buf.readInt();
        this.storageFilterMode = buf.readInt();
        this.storageFlowMode = buf.readInt();
        int watchCount = Math.min(LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS, Math.max(0, buf.readVarInt()));
        this.watchlistItems = new ArrayList<>(watchCount);
        for (int i = 0; i < watchCount; i++) {
            ItemStack st = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            if (!st.isEmpty()) {
                this.watchlistItems.add(st);
            }
        }
        this.loopEnabled = buf.readBoolean();
        this.loopShuffle = buf.readBoolean();
        this.loopTransition = Math.max(0, Math.min(9, buf.readVarInt()));
        int stepCount = Math.min(LcdScreenBlockEntity.MAX_LOOP_STEPS, Math.max(0, buf.readVarInt()));
        this.loopAnims = new int[stepCount];
        this.loopDurations = new int[stepCount];
        this.loopColors = new int[stepCount];
        this.loopTexts1 = new String[stepCount];
        this.loopTexts2 = new String[stepCount];
        this.loopModes1 = new int[stepCount];
        this.loopModes2 = new int[stepCount];
        this.loopAligns = new int[stepCount];
        for (int i = 0; i < stepCount; i++) {
            this.loopAnims[i] = LcdScreenBlockEntity.normalizeLoopAnimation(buf.readVarInt());
            this.loopDurations[i] = Math.max(1, Math.min(999, buf.readVarInt()));
            this.loopColors[i] = buf.readInt();
            this.loopTexts1[i] = buf.readUtf(128);
            this.loopTexts2[i] = buf.readUtf(128);
            this.loopModes1[i] = LcdTextEffects.override(buf.readVarInt());
            this.loopModes2[i] = LcdTextEffects.override(buf.readVarInt());
            this.loopAligns[i] = buf.readByte();
        }
        this.pixelArtOutput = buf.readBoolean();
        var art = buf.readNbt();
        this.pixelArt = art == null ? null : LcdPixelArt.load(art);
        CompoundTag encodedLoop = buf.readNbt();
        if (encodedLoop != null) {
            ListTag list = encodedLoop.getList("Steps", Tag.TAG_COMPOUND);
            var content = new ArrayList<LcdLoopContent>();
            for (int i = 0; i < Math.min(list.size(), stepCount); i++) {
                int type = loopAnims[i];
                content.add(LcdLoopContent.load(list.getCompound(i)).forStep(type == 0,
                        type == LcdScreenBlockEntity.LOOP_PIXEL_ART));
            }
            loopContent = List.copyOf(content);
        }
        this.updateAccess = buf.readBoolean();
        this.locked = buf.readBoolean();
        int allowCount = Math.min(LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS, Math.max(0, buf.readVarInt()));
        this.allowedPlayers = new ArrayList<>(allowCount);
        for (int i = 0; i < allowCount; i++) {
            String p = buf.readUtf(36).trim();
            if (!p.isEmpty()) {
                this.allowedPlayers.add(p);
            }
        }
    }

    public void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        buf.writeUtf(this.text);
        buf.writeVarInt(documentStyles.length);
        for (int style : documentStyles) buf.writeVarInt(style);
        buf.writeInt(this.mode);
        buf.writeInt(this.mode2);
        buf.writeInt(this.align);
        buf.writeInt(this.speed);
        buf.writeInt(this.fontSize);
        buf.writeInt(this.color);
        buf.writeBoolean(this.rainbow);
        buf.writeBoolean(this.glow);
        buf.writeInt(this.theme);
        buf.writeInt(this.widgetTL);
        buf.writeInt(this.widgetTR);
        buf.writeInt(this.widgetBL);
        buf.writeInt(this.widgetBR);
        buf.writeInt(this.fontStyle);
        buf.writeInt(this.visualAnim);
        buf.writeInt(this.storageMonitorMode);
        buf.writeInt(this.storageStyle);
        buf.writeInt(this.storageFilterMode);
        buf.writeInt(this.storageFlowMode);
        int watchCount = Math.min(LcdScreenBlockEntity.MAX_WATCHLIST_ITEMS, this.watchlistItems.size());
        buf.writeVarInt(watchCount);
        for (int i = 0; i < watchCount; i++) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, this.watchlistItems.get(i));
        }
        buf.writeBoolean(this.loopEnabled);
        buf.writeBoolean(this.loopShuffle);
        buf.writeVarInt(this.loopTransition);
        int stepCount = this.loopAnims != null ? Math.min(LcdScreenBlockEntity.MAX_LOOP_STEPS, this.loopAnims.length) : 0;
        buf.writeVarInt(stepCount);
        for (int i = 0; i < stepCount; i++) {
            buf.writeVarInt(this.loopAnims[i]);
            buf.writeVarInt(i < this.loopDurations.length ? this.loopDurations[i] : 6);
            buf.writeInt(i < this.loopColors.length ? this.loopColors[i] : -1);
            buf.writeUtf(this.loopTexts1[i], 128);
            buf.writeUtf(this.loopTexts2[i], 128);
            buf.writeVarInt(this.loopModes1[i]);
            buf.writeVarInt(this.loopModes2[i]);
            buf.writeByte(this.loopAligns[i]);
        }
        buf.writeBoolean(this.pixelArtOutput);
        buf.writeNbt(this.pixelArt == null ? null : this.pixelArt.save());
        CompoundTag encodedLoop = null;
        if (!loopContent.isEmpty()) {
            encodedLoop = new CompoundTag();
            ListTag list = new ListTag();
            for (int i = 0; i < Math.min(loopContent.size(), stepCount); i++) list.add(loopContent.get(i).save());
            encodedLoop.put("Steps", list);
        }
        buf.writeNbt(encodedLoop);
        buf.writeBoolean(this.updateAccess);
        buf.writeBoolean(this.locked);
        int allowCount = Math.min(LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS, this.allowedPlayers.size());
        buf.writeVarInt(allowCount);
        for (int i = 0; i < allowCount; i++) {
            buf.writeUtf(this.allowedPlayers.get(i), 36);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(NetworkManager.PacketContext context) {
        ServerPlayer player = (ServerPlayer) context.getPlayer();
        if (player == null) return;
        Level level = player.level();
        if (!level.isLoaded(this.pos)) return;
        if (player.distanceToSqr(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5) > 64.0 * 64.0) {
            return;
        }

        BlockState masterState = level.getBlockState(this.pos);
        if (!(masterState.getBlock() instanceof LcdScreenBlock)) return;

        BlockPos trueMaster = LcdScreenBlock.getMasterPos(level, this.pos, masterState);
        if (!(level.getBlockEntity(trueMaster) instanceof LcdScreenBlockEntity masterBe)) return;
        if (!masterBe.canInteract(player)) {
            player.displayClientMessage(masterBe.getLockedDeniedMessage().copy().withStyle(ChatFormatting.RED), true);
            level.playSound(null, this.pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.7f, 1.0f);
            return;
        }

        LcdPixelArt savedArt = this.pixelArt == null ? masterBe.getPixelArt() : this.pixelArt;
        if (!LcdLoopContent.fits(savedArt, loopContent)) {
            player.displayClientMessage(Component.translatable("gui.signbuilder.lcd.simple_loop.too_large"), true);
            return;
        }

        UUID finalOwnerUuid = masterBe.getOwnerUuid();
        String finalOwnerName = masterBe.getOwnerName();
        boolean finalLocked = masterBe.isLocked();
        List<String> finalAllowed = masterBe.getAllowedPlayers();
        if (this.updateAccess && masterBe.canManageAccess(player)) {
            if (finalOwnerUuid == null && (this.locked || !this.allowedPlayers.isEmpty())) {
                finalOwnerUuid = player.getUUID();
                finalOwnerName = player.getGameProfile() != null ? player.getGameProfile().getName() : "";
            }
            finalLocked = this.locked;
            finalAllowed = this.allowedPlayers;
        }

        net.minecraft.core.Direction facing = masterState.getValue(LcdScreenBlock.FACING);
        net.minecraft.world.level.block.state.properties.AttachFace face = masterState.getValue(LcdScreenBlock.FACE);
        net.minecraft.core.Direction[] dirs = {
                LcdScreenBlock.getScreenUpDir(facing, face),
                LcdScreenBlock.getScreenDownDir(facing, face),
                LcdScreenBlock.getScreenLeftDir(facing, face),
                LcdScreenBlock.getScreenRightDir(facing, face)
        };

        java.util.Set<BlockPos> visited = new java.util.HashSet<>();
        java.util.Queue<BlockPos> queue = new java.util.ArrayDeque<>();
        queue.add(trueMaster);
        visited.add(trueMaster);

        while (!queue.isEmpty() && visited.size() <= 128) {
            BlockPos cur = queue.poll();
            if (level.getBlockEntity(cur) instanceof LcdScreenBlockEntity lcdBe) {
                lcdBe.setDocumentStyles(this.documentStyles);
                lcdBe.setText(this.text);
                lcdBe.setMode(this.mode);
                lcdBe.setMode2(this.mode2);
                lcdBe.setAlign(this.align);
                lcdBe.setSpeed(this.speed);
                lcdBe.setFontSize(this.fontSize);
                lcdBe.setColor(this.color);
                lcdBe.setRainbow(this.rainbow);
                lcdBe.setGlow(this.glow);
                lcdBe.setTheme(this.theme);
                lcdBe.setWidgetTL(this.widgetTL);
                lcdBe.setWidgetTR(this.widgetTR);
                lcdBe.setWidgetBL(this.widgetBL);
                lcdBe.setWidgetBR(this.widgetBR);
                lcdBe.setFontStyle(this.fontStyle);
                lcdBe.setVisualAnim(this.visualAnim);
                lcdBe.setStorageMonitorMode(this.storageMonitorMode);
                lcdBe.setStorageStyle(this.storageStyle);
                lcdBe.setStorageFilterMode(this.storageFilterMode);
                lcdBe.setStorageFlowMode(this.storageFlowMode);
                lcdBe.setWatchlistItems(this.watchlistItems);
                lcdBe.setLoopConfig(this.loopEnabled, this.loopShuffle, this.loopTransition, this.loopAnims, this.loopDurations, this.loopColors,
                        this.loopTexts1, this.loopTexts2, this.loopModes1, this.loopModes2, this.loopAligns);
                if (cur.equals(trueMaster)) {
                    lcdBe.setPixelArt(savedArt, this.pixelArtOutput);
                    lcdBe.setLoopContent(loopContent);
                } else {
                    lcdBe.setLoopContent(List.of());
                }
                lcdBe.setOwner(finalOwnerUuid, finalOwnerName);
                lcdBe.setLocked(finalLocked);
                lcdBe.setAllowedPlayers(finalAllowed);

                BlockState st = level.getBlockState(cur);
                if (st.hasProperty(LcdScreenBlock.LIT) && st.getValue(LcdScreenBlock.LIT) != this.glow) {
                    level.setBlock(cur, st.setValue(LcdScreenBlock.LIT, this.glow), 3);
                }

                lcdBe.setChanged();
                lcdBe.sync();
            }

            for (net.minecraft.core.Direction d : dirs) {
                if (LcdScreenBlock.isConnectedNeighbor(level, cur, d, facing, face)) {
                    BlockPos next = cur.relative(d);
                    if (visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }

        masterBe.refreshStorageStats(level);
    }
}
