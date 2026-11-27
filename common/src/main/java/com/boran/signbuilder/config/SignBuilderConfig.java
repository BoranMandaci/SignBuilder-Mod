package com.boran.signbuilder.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.architectury.platform.Platform;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SignBuilderConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile ConfigData data = new ConfigData();

    public static final class ConfigData {
        public boolean defaultLcdLocked = false;
        public boolean preventBreakingLockedLcd = true;
        public int lcdAdminPermissionLevel = 2;
    }

    private SignBuilderConfig() {
    }

    public static void load() {
        try {
            Path configDir = Platform.getConfigFolder();
            Path configFile = configDir.resolve("signbuilder.json");
            if (Files.exists(configFile)) {
                try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                    ConfigData loaded = GSON.fromJson(reader, ConfigData.class);
                    if (loaded != null) {
                        loaded.lcdAdminPermissionLevel = Math.max(0, Math.min(4, loaded.lcdAdminPermissionLevel));
                        data = loaded;
                    }
                }
            } else {
                Files.createDirectories(configDir);
                ConfigData defaults = new ConfigData();
                data = defaults;
                try (Writer writer = Files.newBufferedWriter(configFile, StandardCharsets.UTF_8)) {
                    GSON.toJson(defaults, writer);
                }
            }
        } catch (Throwable ignored) {
            data = new ConfigData();
        }
    }

    public static boolean isDefaultLcdLocked() {
        return data.defaultLcdLocked;
    }

    public static boolean isPreventBreakingLockedLcd() {
        return data.preventBreakingLockedLcd;
    }

    public static int getLcdAdminPermissionLevel() {
        return data.lcdAdminPermissionLevel;
    }
}
