package com.payangar.efmobdisabler.discovery;

import com.payangar.efmobdisabler.EpicFightMobDisabler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.provider.CommonEntityPatchProvider;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class PatchedEntitiesDiscovery {
    /// Hard scope: this mod only ever exposes vanilla Minecraft mobs. Patches contributed
    /// by other mods (via EntityPatchRegistryEvent or their own datapack) are deliberately
    /// excluded so that the user's config stays focused on vanilla content.
    public static final String VANILLA_NAMESPACE = "minecraft";

    /// `CommonEntityPatchProvider.capabilities` is private. ModDevGradle does not apply
    /// our access transformer to third-party mod jars at compile time, so we read it via
    /// reflection. Single one-shot call at boot; performance is irrelevant.
    private static final String CAPABILITIES_FIELD = "capabilities";

    private PatchedEntitiesDiscovery() {}

    /// Lists every vanilla EntityType for which Epic Fight has a hardcoded patch provider.
    /// Entries from other mods are filtered out at this stage — see VANILLA_NAMESPACE.
    public static Set<ResourceLocation> patchedEntityIds() {
        Map<EntityType<?>, ?> capabilities = readCapabilitiesMap();
        if (capabilities == null) {
            return Collections.emptySet();
        }
        Set<ResourceLocation> ids = new TreeSet<>((a, b) -> a.toString().compareTo(b.toString()));
        for (EntityType<?> type : capabilities.keySet()) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id == null || id.equals(BuiltInRegistries.ENTITY_TYPE.getDefaultKey())) {
                continue;
            }
            if (!VANILLA_NAMESPACE.equals(id.getNamespace())) {
                continue;
            }
            ids.add(id);
        }
        // The PLAYER entity is in the registry but disabling Epic Fight on players is
        // out of scope (huge UX implications) — strip it.
        ids.remove(BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.PLAYER));
        return new LinkedHashSet<>(ids);
    }

    @SuppressWarnings("unchecked")
    private static Map<EntityType<?>, ?> readCapabilitiesMap() {
        try {
            Field field = CommonEntityPatchProvider.class.getDeclaredField(CAPABILITIES_FIELD);
            field.setAccessible(true);
            return (Map<EntityType<?>, ?>) field.get(EpicFightCapabilities.ENTITY_PATCH_PROVIDER);
        } catch (NoSuchFieldException e) {
            EpicFightMobDisabler.LOGGER.error(
                    "Field CommonEntityPatchProvider.{} no longer exists — Epic Fight likely renamed it. "
                            + "Discovery yields no entries; config will only contain mobs added manually.",
                    CAPABILITIES_FIELD, e);
            return null;
        } catch (IllegalAccessException e) {
            EpicFightMobDisabler.LOGGER.error(
                    "Cannot reflectively read CommonEntityPatchProvider.{} — JVM denied access.",
                    CAPABILITIES_FIELD, e);
            return null;
        } catch (Throwable t) {
            EpicFightMobDisabler.LOGGER.error("Unexpected failure reading Epic Fight's patch registry", t);
            return null;
        }
    }
}
