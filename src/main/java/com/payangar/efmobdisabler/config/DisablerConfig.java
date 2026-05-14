package com.payangar.efmobdisabler.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.payangar.efmobdisabler.EpicFightMobDisabler;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

public final class DisablerConfig {
    private static final String FILE_NAME = "efmobdisabler.toml";
    private static final String MOBS_TABLE = "mobs";

    private static final String HEADER_COMMENT =
            " Epic Fight Mob Disabler configuration.\n" +
            " Scope: vanilla Minecraft mobs only. Modded mobs are intentionally\n" +
            " excluded from this config — if you need to disable Epic Fight on a\n" +
            " modded mob, write a regular datapack instead.\n" +
            " For each EntityType, set the value to:\n" +
            "   true  -> Epic Fight is active (combat + custom rendering + modified AI)\n" +
            "   false -> Epic Fight is disabled (mob falls back to vanilla)";

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Path file;
    private Map<ResourceLocation, Boolean> entries = new TreeMap<>(
            (a, b) -> a.toString().compareTo(b.toString()));

    public DisablerConfig() {
        this.file = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    public void load() {
        lock.writeLock().lock();
        try {
            if (!Files.exists(file)) {
                entries.clear();
                return;
            }
            try (CommentedFileConfig cfg = CommentedFileConfig.builder(file).sync().build()) {
                cfg.load();
                CommentedConfig table = cfg.get(MOBS_TABLE);
                Map<ResourceLocation, Boolean> fresh = new TreeMap<>(
                        (a, b) -> a.toString().compareTo(b.toString()));
                if (table != null) {
                    for (Config.Entry entry : table.entrySet()) {
                        ResourceLocation rl = ResourceLocation.tryParse(entry.getKey());
                        Object value = entry.getValue();
                        if (rl != null && value instanceof Boolean b) {
                            fresh.put(rl, b);
                        } else {
                            EpicFightMobDisabler.LOGGER.warn(
                                    "Ignoring malformed config entry: {} = {}", entry.getKey(), value);
                        }
                    }
                }
                entries = fresh;
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    /// Adds any EntityTypes from `discovered` that aren't already in the config (defaulted to true)
    /// and rewrites the file if anything changed.
    public void mergeAndSave(Set<ResourceLocation> discovered) {
        lock.writeLock().lock();
        try {
            boolean changed = false;
            for (ResourceLocation rl : discovered) {
                if (!entries.containsKey(rl)) {
                    entries.put(rl, Boolean.TRUE);
                    changed = true;
                }
            }
            if (changed || !Files.exists(file)) {
                writeUnlocked();
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void writeUnlocked() {
        try {
            Files.createDirectories(file.getParent());
        } catch (Exception e) {
            EpicFightMobDisabler.LOGGER.error("Cannot create config directory", e);
            return;
        }
        try (CommentedFileConfig cfg = CommentedFileConfig.builder(file).sync().build()) {
            CommentedConfig mobs = CommentedConfig.inMemory();
            for (Map.Entry<ResourceLocation, Boolean> e : entries.entrySet()) {
                mobs.set(quote(e.getKey().toString()), e.getValue());
            }
            cfg.set(MOBS_TABLE, mobs);
            cfg.setComment(MOBS_TABLE, HEADER_COMMENT);
            cfg.save();
        }
    }

    /// Night-config uses dots as path separators in keys. Wrapping the ResourceLocation in a
    /// single-element path keeps "minecraft:zombie" intact as one key instead of being split
    /// on the colon (or any dots in modded entity ids).
    private static java.util.List<String> quote(String raw) {
        return Collections.singletonList(raw);
    }

    public boolean isEnabled(ResourceLocation entityId) {
        lock.readLock().lock();
        try {
            return entries.getOrDefault(entityId, Boolean.TRUE);
        } finally {
            lock.readLock().unlock();
        }
    }

    public Set<ResourceLocation> disabled() {
        lock.readLock().lock();
        try {
            return entries.entrySet().stream()
                    .filter(e -> !e.getValue())
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        } finally {
            lock.readLock().unlock();
        }
    }
}
