package com.payangar.efmobdisabler;

import com.payangar.efmobdisabler.config.DisablerConfig;
import com.payangar.efmobdisabler.pack.PackFindersHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(EpicFightMobDisabler.MOD_ID)
public final class EpicFightMobDisabler {
    public static final String MOD_ID = "efmobdisabler";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public EpicFightMobDisabler(IEventBus modBus, ModContainer container) {
        DisablerConfig config = new DisablerConfig();
        PackFindersHandler packHandler = new PackFindersHandler(config);
        modBus.addListener(packHandler::onAddPackFinders);
        LOGGER.info("{} initialized", MOD_ID);
    }
}
