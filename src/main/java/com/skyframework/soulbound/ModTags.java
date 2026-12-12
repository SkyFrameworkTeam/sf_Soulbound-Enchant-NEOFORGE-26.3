package com.skyframework.soulbound;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;

public final class ModTags {
    public static final class Items {
        /** Items that can carry Soulbound. Extend it from any datapack with {@code "replace": false}. */
        public static final TagKey<Item> SOULBOUND_ENCHANTABLE =
                TagKey.create(Registries.ITEM, SoulboundMod.id("soulbound_enchantable"));

        private Items() {
        }
    }

    public static final class Enchantments {
        /** Enchantments that cannot be combined with Soulbound (vanilla layout: tags/enchantment/exclusive_set/). */
        public static final TagKey<Enchantment> SOULBOUND_EXCLUSIVE =
                TagKey.create(Registries.ENCHANTMENT, SoulboundMod.id("exclusive_set/soulbound"));

        private Enchantments() {
        }
    }

    private ModTags() {
    }
}
