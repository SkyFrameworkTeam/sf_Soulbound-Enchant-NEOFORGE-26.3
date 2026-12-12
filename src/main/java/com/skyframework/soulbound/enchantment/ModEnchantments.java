package com.skyframework.soulbound.enchantment;

import com.skyframework.soulbound.SoulboundMod;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

/**
 * Soulbound is data-driven: its JSON lives in data/soulbound_sf/enchantment/soulbound.json (weight 5 / anvil 2,
 * vanilla "uncommon"; level 1 only, cost 15-65). It has no effect components; the keep-on-death behaviour
 * lives in {@link com.skyframework.soulbound.event.SoulboundDeathHandler}.
 */
public final class ModEnchantments {
    public static final ResourceKey<Enchantment> SOULBOUND =
            ResourceKey.create(Registries.ENCHANTMENT, SoulboundMod.id("soulbound"));

    /** Level of Soulbound on the stack, honouring NeoForge's enchantment-level hooks. 0 if absent. */
    public static int getLevel(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(SOULBOUND)
                .map(holder -> stack.getEnchantmentLevel((Holder<Enchantment>) holder))
                .orElse(0);
    }

    private ModEnchantments() {
    }
}
