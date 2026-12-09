package com.boran.signbuilder.item;

import com.boran.signbuilder.block.ArchPanelBlock;
import com.boran.signbuilder.block.entity.ArchPanelEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A placement UUID owns its lighting, even if its panels are broken or loaded separately. */
public final class ArchLighting extends SavedData {
    private static final Factory<ArchLighting> FACTORY = new Factory<>(ArchLighting::new, ArchLighting::load, null);
    private static final String STORAGE = "signbuilder_arch_lighting";
    private static final List<String> LIGHT_OPTIONS = List.of(
            "DetectsMonsters", "DetectsAnimals", "CustomLightOnTicks", "CustomLightOffTicks", "CustomLightType",
            "CustomLightRange", "CustomLightOffRange", "CustomLightCloseDelayTicks", "CustomLightNightOnly",
            "CustomLightPlayers", "CustomLightLowPower", "CustomLightLookOnly");
    private final Map<UUID, Setting> settings = new HashMap<>();

    private static ArchLighting data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, STORAGE);
    }

    static boolean apply(ServerLevel level, ArchPanelEntity panel, Player player, CompoundTag wrench) {
        UUID id = panel.placement();
        if (id == null || !player.mayBuild() || !level.mayInteract(player, panel.getBlockPos())) return false;
        ArchLighting data = data(level);
        Setting old = data.settings.get(id);
        int mode = Math.clamp(wrench.getInt("WrenchMode"), -1, 11);
        if (mode == -1) {
            if (old == null) return true;
            data.settings.remove(id);
            data.setDirty();
            if (old.paid && !player.isCreative()) {
                ItemStack dust = new ItemStack(Items.GLOWSTONE_DUST);
                if (!player.getInventory().add(dust)) player.drop(dust, false);
            }
            return true;
        }
        boolean paid = old != null && old.paid;
        if (old == null && !player.isCreative()) {
            if (SignBlueprintItem.countItemInInventory(player, Items.GLOWSTONE_DUST) == 0) {
                SignBlueprintItem.sendMissingMaterialsMessage(player, Map.of(Items.GLOWSTONE_DUST, 1));
                return false;
            }
            SignBlueprintItem.takeMaterials(player.getInventory(), Items.GLOWSTONE_DUST, 1);
            paid = true;
        }
        CompoundTag options = new CompoundTag();
        for (String key : LIGHT_OPTIONS) {
            Tag value = wrench.get(key);
            if (value != null) options.put(key, value.copy());
        }
        data.settings.put(id, new Setting(mode, options, bounds(level, panel), paid));
        data.setDirty();
        return true;
    }

    static CompoundTag copyConfiguration(ServerLevel level, ArchPanelEntity panel) {
        Setting setting = data(level).settings.get(panel.placement());
        if (setting == null) {
            CompoundTag off = new CompoundTag();
            off.putInt("WrenchMode", -1);
            off.putInt("ActiveTab", 0);
            return off;
        }
        CompoundTag result = setting.options.copy();
        result.putInt("WrenchMode", setting.mode);
        result.putInt("ActiveTab", 0);
        return result;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ArchPanelEntity panel) {
        if (!(level instanceof ServerLevel server)) return;
        int light = 0;
        if (panel.placement() != null && panel.hasGlyphs()) {
            ArchLighting data = server.getDataStorage().get(FACTORY, STORAGE);
            Setting setting = data == null ? null : data.settings.get(panel.placement());
            if (setting != null && setting.on(server, panel)) light = setting.lightLevel();
        }
        if (state.getValue(ArchPanelBlock.LIGHT) != light) {
            level.setBlock(pos, state.setValue(ArchPanelBlock.LIGHT, light), Block.UPDATE_CLIENTS);
        }
    }

    private static AABB bounds(ServerLevel level, ArchPanelEntity panel) {
        BlockPos pos = panel.getBlockPos();
        Direction right = panel.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        int span = panel.archSpan();
        float curve = panel.curvature();
        if (span >= 2 && span < ArchBlueprint.TEXT_LIMIT && Float.isFinite(curve) && curve < 0) {
            int index = Math.clamp(Math.round(span / 2F + panel.slope() / curve), 0, span);
            int height = Math.round(pos.getY() + panel.center() + curve * index * (span - index) / 2);
            BlockPos column = pos.relative(right, -index);
            BlockPos first = new BlockPos(column.getX(), height, column.getZ());
            BlockPos last = first.relative(right, span).above((int) Math.ceil(-curve * span * span / 8));
            return new AABB(first).minmax(new AABB(last));
        }
        AABB bounds = new AABB(pos);
        for (int x = -24; x <= 24; x++) {
            if (x == 0) continue;
            BlockPos column = pos.relative(right, x);
            if (!level.hasChunkAt(column)) continue;
            for (int y = -4; y <= 4; y++) {
                BlockPos next = column.above(y);
                if (level.getBlockEntity(next) instanceof ArchPanelEntity other && panel.placement().equals(other.placement())) {
                    bounds = bounds.minmax(new AABB(next));
                    break;
                }
            }
        }
        return bounds;
    }

    private static ArchLighting load(CompoundTag tag, HolderLookup.Provider lookup) {
        ArchLighting data = new ArchLighting();
        for (Tag element : tag.getList("Arches", Tag.TAG_COMPOUND)) {
            if (!(element instanceof CompoundTag entry) || !entry.hasUUID("Id")) continue;
            AABB bounds = new AABB(entry.getDouble("MinX"), entry.getDouble("MinY"), entry.getDouble("MinZ"),
                    entry.getDouble("MaxX"), entry.getDouble("MaxY"), entry.getDouble("MaxZ"));
            data.settings.put(entry.getUUID("Id"), new Setting(entry.getInt("Mode"), entry.getCompound("Options"),
                    bounds, entry.getBoolean("Paid")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        settings.forEach((id, settings) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putInt("Mode", settings.mode);
            entry.put("Options", settings.options.copy());
            entry.putBoolean("Paid", settings.paid);
            entry.putDouble("MinX", settings.bounds.minX);
            entry.putDouble("MinY", settings.bounds.minY);
            entry.putDouble("MinZ", settings.bounds.minZ);
            entry.putDouble("MaxX", settings.bounds.maxX);
            entry.putDouble("MaxY", settings.bounds.maxY);
            entry.putDouble("MaxZ", settings.bounds.maxZ);
            list.add(entry);
        });
        tag.put("Arches", list);
        return tag;
    }

    private static final class Setting {
        private final int mode;
        private final CompoundTag options;
        private final AABB bounds;
        private final boolean paid;
        private long evaluated = Long.MIN_VALUE;
        private long lastDetected = Long.MIN_VALUE;
        private boolean lit;
        private boolean music;

        private Setting(int mode, CompoundTag options, AABB bounds, boolean paid) {
            this.mode = mode;
            this.options = options;
            this.bounds = bounds;
            this.paid = paid;
        }

        private boolean on(ServerLevel level, ArchPanelEntity panel) {
            long time = level.getGameTime();
            if (mode == 3) {
                var direction = panel.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
                int phase = direction.getAxis() == Direction.Axis.X ? panel.getBlockPos().getX() * direction.getStepX() :
                        panel.getBlockPos().getZ() * direction.getStepZ();
                return Math.floorMod(time - phase * 3L, 32) < 12;
            }
            if (evaluated == time) return lit;
            evaluated = time;
            lit = switch (mode) {
                case 0, 10 -> true;
                case 1 -> time % 20 < 10;
                case 2 -> time % 4 == 0 && level.getRandom().nextFloat() > 0.7F ? !lit : lit;
                case 4 -> time % 60 < 30;
                case 5 -> time % 10 == 0 || time == 0 ? detects(level, 8, true) : lit;
                case 6 -> level.isNight();
                case 7 -> audio(level, time);
                case 8 -> time % 6 < 3;
                case 9 -> time % 5 == 0 ? lookedAt(level) : lit;
                case 11 -> custom(level, time);
                default -> false;
            };
            return lit;
        }

        private boolean custom(ServerLevel level, long time) {
            return switch (options.getInt("CustomLightType")) {
                case 1 -> {
                    if (time % 10 == 0) {
                        int range = number("CustomLightRange", 8, 32);
                        int offRange = Math.max(range, number("CustomLightOffRange", range, 32));
                        if (detects(level, lit ? offRange : range, flag("CustomLightPlayers", true))) lastDetected = time;
                    }
                    yield lastDetected != Long.MIN_VALUE &&
                            time - lastDetected < 10 + Math.clamp(options.getInt("CustomLightCloseDelayTicks"), 0, 100);
                }
                case 2 -> level.isNight() == flag("CustomLightNightOnly", true);
                case 3 -> time % 5 == 0 ? lookedAt(level) == flag("CustomLightLookOnly", true) : lit;
                default -> {
                    int on = number("CustomLightOnTicks", 10, 1200);
                    int off = number("CustomLightOffTicks", 10, 1200);
                    yield Math.floorMod(time, on + off) < on;
                }
            };
        }

        private boolean detects(ServerLevel level, int range, boolean players) {
            return !level.getEntitiesOfClass(LivingEntity.class, bounds.inflate(range), target ->
                    (players && target instanceof Player)
                            || (flag("DetectsMonsters", true) && target instanceof Monster)
                            || (flag("DetectsAnimals", false) && target instanceof Animal)).isEmpty();
        }

        private boolean lookedAt(ServerLevel level) {
            for (Player player : level.getEntitiesOfClass(Player.class, bounds.inflate(16))) {
                Vec3 eye = player.getEyePosition();
                if (bounds.clip(eye, eye.add(player.getLookAngle().scale(16))).isPresent()) return true;
            }
            return false;
        }

        private boolean audio(ServerLevel level, long time) {
            if (time % 10 == 0) {
                AABB search = bounds.inflate(5);
                music = false;
                for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(search.minX, search.minY, search.minZ),
                        BlockPos.containing(search.maxX, search.maxY, search.maxZ))) {
                    if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox
                            && jukebox.getSongPlayer().isPlaying()) {
                        music = true;
                        break;
                    }
                }
            }
            return music && level.getRandom().nextFloat() > 0.2F;
        }

        private int lightLevel() { return mode == 10 || (mode == 11 && flag("CustomLightLowPower", false)) ? 1 : 2; }

        private boolean flag(String key, boolean fallback) { return options.contains(key) ? options.getBoolean(key) : fallback; }

        private int number(String key, int fallback, int max) {
            return options.contains(key) ? Math.clamp(options.getInt(key), 1, max) : fallback;
        }
    }
}
