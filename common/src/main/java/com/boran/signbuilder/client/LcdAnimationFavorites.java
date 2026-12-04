package com.boran.signbuilder.client;

import com.boran.signbuilder.SignBuilder;
import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import dev.architectury.platform.Platform;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.TreeSet;

public final class LcdAnimationFavorites {
    private static final Gson GSON = new Gson();
    private static final Set<Integer> FAVORITES = load();

    private LcdAnimationFavorites() {}

    public static boolean contains(int animation) {
        return FAVORITES.contains(animation);
    }

    public static void toggle(int animation) {
        if (!isAnimation(animation)) return;
        if (!FAVORITES.remove(animation)) FAVORITES.add(animation);
        Path file = file();
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), "signbuilder-lcd-", ".tmp");
            Files.writeString(temporary, GSON.toJson(FAVORITES));
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            SignBuilder.LOGGER.warn("Could not save LCD animation favorites", e);
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException cleanupError) {
                    SignBuilder.LOGGER.debug("Could not clean up temporary LCD favorites file", cleanupError);
                }
            }
        }
    }

    private static Set<Integer> load() {
        Set<Integer> favorites = new TreeSet<>();
        Path file = file();
        if (!Files.exists(file)) return favorites;
        try (Reader reader = Files.newBufferedReader(file)) {
            int[] ids = GSON.fromJson(reader, int[].class);
            if (ids != null) {
                for (int animation : ids) {
                    if (isAnimation(animation)) favorites.add(animation);
                }
            }
        } catch (IOException | JsonParseException e) {
            SignBuilder.LOGGER.warn("Could not load LCD animation favorites", e);
        }
        return favorites;
    }

    private static Path file() {
        return Platform.getConfigFolder().resolve("signbuilder-lcd-favorites.json");
    }

    private static boolean isAnimation(int id) {
        return id > 0 && LcdScreenBlockEntity.normalizeVisualAnimation(id) == id;
    }
}
