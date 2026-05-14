package com.payangar.efmobdisabler.pack;

import com.payangar.efmobdisabler.EpicFightMobDisabler;
import com.payangar.efmobdisabler.config.DisablerConfig;
import com.payangar.efmobdisabler.discovery.PatchedEntitiesDiscovery;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.util.Optional;

public final class PackFindersHandler {
    private final DisablerConfig config;

    public PackFindersHandler(DisablerConfig config) {
        this.config = config;
    }

    /// Listens on the NeoForge mod-bus. Called both for SERVER_DATA (when the server
    /// builds its datapack repository) and CLIENT_RESOURCES (resource packs). We only
    /// inject anything on the SERVER_DATA side — that's where epicfight_mobpatch lives.
    ///
    /// Discovery runs here because by this point Epic Fight has finished posting
    /// EntityPatchRegistryEvent during FMLCommonSetup. Reading the capabilities map
    /// any earlier would catch it half-populated.
    public void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }

        config.load();
        config.mergeAndSave(PatchedEntitiesDiscovery.patchedEntityIds());

        PackLocationInfo location = new PackLocationInfo(
                VirtualDisablerPack.PACK_ID,
                Component.literal("Epic Fight Mob Disabler"),
                PackSource.BUILT_IN,
                Optional.empty());

        Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
            @Override
            public net.minecraft.server.packs.PackResources openPrimary(PackLocationInfo info) {
                return new VirtualDisablerPack(config, info);
            }

            @Override
            public net.minecraft.server.packs.PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) {
                return new VirtualDisablerPack(config, info);
            }
        };

        // Position.TOP + fixed=true means our overrides apply last (highest priority),
        // so they win over any other datapack that registered a patch on the same mob.
        // required=true keeps the pack always-enabled and prevents the user from
        // disabling it from the datapack UI.
        Pack pack = Pack.readMetaAndCreate(
                location,
                supplier,
                PackType.SERVER_DATA,
                new PackSelectionConfig(/*required*/ true, Pack.Position.TOP, /*fixedPosition*/ true));

        if (pack == null) {
            EpicFightMobDisabler.LOGGER.error("Failed to construct virtual disabler pack — disabling will not take effect");
            return;
        }
        event.addRepositorySource(consumer -> consumer.accept(pack));
        EpicFightMobDisabler.LOGGER.info("Virtual disabler pack registered ({} disabled entries)", config.disabled().size());
    }
}
