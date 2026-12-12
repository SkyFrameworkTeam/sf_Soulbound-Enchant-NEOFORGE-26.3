package com.skyframework.soulbound;

import com.mojang.logging.LogUtils;
import com.skyframework.soulbound.event.SoulboundDeathHandler;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(SoulboundMod.MOD_ID)
public final class SoulboundMod {
    public static final String MOD_ID = "soulbound_sf";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SoulboundMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.LOCAL, SoulboundConfig.SPEC);

        NeoForge.EVENT_BUS.register(SoulboundDeathHandler.class);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
