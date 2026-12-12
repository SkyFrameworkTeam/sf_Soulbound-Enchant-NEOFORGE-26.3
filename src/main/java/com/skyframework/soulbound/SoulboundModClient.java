package com.skyframework.soulbound;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// Never loaded on dedicated servers.
@Mod(value = SoulboundMod.MOD_ID, dist = Dist.CLIENT)
public final class SoulboundModClient {
    public SoulboundModClient(ModContainer container) {
        // Mods screen > Soulbound Enchant > Config.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
