package com.boran.signbuilder.config;

import com.boran.signbuilder.SignBuilder;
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
    private static final String FILE_NAME = "signbuilder.json";
    private static volatile SignBuilderConfig instance = new SignBuilderConfig();

    public boolean defaultLcdLocked = false;
    public boolean preventBreakingLockedLcd = true;
    public int lcdAdminPermissionLevel = 2;

    public static SignBuilderConfig get() {
        return instance;
    }

    public static void load() {
        Path configDir = Platform.getConfigFolder();
        Path configFile = configDir.resolve(FILE_NAME);
        SignBuilderConfig loaded = null;
        if (Files.exists(configFile)) {
            try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(reader, SignBuilderConfig.class);
            } catch (Exception e) {
                SignBuilder.LOGGER.warn("Failed to read config {}: {}", configFile, e.getMessage());
            }
        }
        if (loaded == null) {
            loaded = new SignBuilderConfig();
        }
        loaded.lcdAdminPermissionLevel = Math.max(0, Math.min(4, loaded.lcdAdminPermissionLevel));
        instance = loaded;
        save(configDir, configFile, loaded);
    }

    private static void save(Path configDir, Path configFile, SignBuilderConfig cfg) {
        try {
            Files.createDirectories(configDir);
            try (Writer writer = Files.newBufferedWriter(configFile, StandardCharsets.UTF_8)) {
                GSON.toJson(cfg, writer);
            }
        } catch (Exception e) {
            SignBuilder.LOGGER.warn("Failed to write config {}: {}", configFile, e.getMessage());
        }
    }
}
