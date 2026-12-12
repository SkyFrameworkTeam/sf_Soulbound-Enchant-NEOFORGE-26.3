package com.skyframework.soulbound;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SoulboundConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue DURABILITY_LOSS_ENABLED;
    public static final ModConfigSpec.IntValue DURABILITY_LOSS_PERCENT;

    static {
        BUILDER.push("durability_loss");
        DURABILITY_LOSS_ENABLED = BUILDER
                .comment("If true, damageable Soulbound items lose durability when they are returned on respawn.")
                .translation("soulbound_sf.configuration.durability_loss_enabled")
                .define("enabled", false);
        DURABILITY_LOSS_PERCENT = BUILDER
                .comment("Durability lost on respawn, as a percentage of the item's MAXIMUM durability.",
                        "Soulbound never breaks an item: durability stops at 1 remaining point.")
                .translation("soulbound_sf.configuration.durability_loss_percent")
                .defineInRange("percent", 10, 0, 100);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private SoulboundConfig() {
    }
}
