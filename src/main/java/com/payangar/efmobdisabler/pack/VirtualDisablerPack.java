package com.payangar.efmobdisabler.pack;

import com.payangar.efmobdisabler.EpicFightMobDisabler;
import com.payangar.efmobdisabler.config.DisablerConfig;
import com.payangar.efmobdisabler.discovery.PatchedEntitiesDiscovery;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/// PackResources implementation that exposes one JSON `{"disabled":true}` per
/// EntityType the user has switched off in `efmobdisabler.toml`. Reading the
/// config snapshot happens on every `listResources`/`getResource` call.
public final class VirtualDisablerPack implements PackResources {
    public static final String PACK_ID = "efmobdisabler/virtual";
    private static final String MOBPATCH_DIR = "epicfight_mobpatch";
    private static final byte[] DISABLED_JSON_BYTES =
            "{\"disabled\":true}\n".getBytes(StandardCharsets.UTF_8);
    private static final int DATAPACK_FORMAT_1_21_1 = 48;

    private final DisablerConfig config;
    private final PackLocationInfo location;

    public VirtualDisablerPack(DisablerConfig config, PackLocationInfo location) {
        this.config = config;
        this.location = location;
    }

    /// Snapshot of currently-disabled entities grouped by namespace, taken once per
    /// scan so a single listResources call sees a consistent view. Modded entities
    /// are filtered out here too: the pack only ever serves vanilla overrides, even
    /// if someone hand-edits the TOML to add a non-vanilla entry.
    private Map<String, Set<String>> snapshotByNamespace() {
        Map<String, Set<String>> out = new TreeMap<>();
        for (ResourceLocation id : config.disabled()) {
            if (!PatchedEntitiesDiscovery.VANILLA_NAMESPACE.equals(id.getNamespace())) {
                continue;
            }
            out.computeIfAbsent(id.getNamespace(), k -> new HashSet<>()).add(id.getPath());
        }
        return out;
    }

    private static ResourceLocation jsonPathFor(String namespace, String entityPath) {
        return ResourceLocation.fromNamespaceAndPath(namespace, MOBPATCH_DIR + "/" + entityPath + ".json");
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        // Nothing at pack root other than the synthetic pack.mcmeta we serve via
        // getMetadataSection — return null for everything else.
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.SERVER_DATA) {
            return null;
        }
        if (!PatchedEntitiesDiscovery.VANILLA_NAMESPACE.equals(location.getNamespace())) {
            return null;
        }
        if (!location.getPath().startsWith(MOBPATCH_DIR + "/") || !location.getPath().endsWith(".json")) {
            return null;
        }
        String entityPath = location.getPath().substring(
                MOBPATCH_DIR.length() + 1,
                location.getPath().length() - ".json".length());
        ResourceLocation entityId = ResourceLocation.fromNamespaceAndPath(location.getNamespace(), entityPath);
        if (!config.isEnabled(entityId)) {
            return () -> new ByteArrayInputStream(DISABLED_JSON_BYTES);
        }
        return null;
    }

    @Override
    public void listResources(PackType type, String namespace, String path, PackResources.ResourceOutput output) {
        if (type != PackType.SERVER_DATA) {
            return;
        }
        if (!MOBPATCH_DIR.equals(path) && !path.startsWith(MOBPATCH_DIR + "/")) {
            return;
        }
        Set<String> entityPaths = snapshotByNamespace().get(namespace);
        if (entityPaths == null) {
            return;
        }
        for (String entityPath : entityPaths) {
            ResourceLocation file = jsonPathFor(namespace, entityPath);
            output.accept(file, () -> new ByteArrayInputStream(DISABLED_JSON_BYTES));
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        if (type != PackType.SERVER_DATA) {
            return Set.of();
        }
        return snapshotByNamespace().keySet();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getMetadataSection(MetadataSectionSerializer<T> deserializer) {
        if (deserializer == PackMetadataSection.TYPE) {
            return (T) new PackMetadataSection(
                    Component.literal("Epic Fight Mob Disabler — generated patch overrides"),
                    DATAPACK_FORMAT_1_21_1,
                    java.util.Optional.empty());
        }
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public String packId() {
        return PACK_ID;
    }

    @Override
    public void close() {
        // Stateless — nothing to release.
        EpicFightMobDisabler.LOGGER.debug("Virtual pack closed");
    }
}
