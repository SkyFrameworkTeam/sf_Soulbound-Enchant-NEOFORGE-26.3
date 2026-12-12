package com.skyframework.soulbound.event;

import com.skyframework.soulbound.SoulboundConfig;
import com.skyframework.soulbound.SoulboundMod;
import com.skyframework.soulbound.enchantment.ModEnchantments;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.Prediction;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Keeps Soulbound items through death.
 *
 * <p>Vanilla/NeoForge 26.3 player death order ({@code ServerPlayer#die}):
 * {@code LivingDeathEvent} → {@code Player#dropEquipment} (Vanishing items destroyed, then
 * {@code Inventory#dropAll} turns every stack into a captured {@link ItemEntity}) → {@code LivingDropsEvent}
 * → drops spawned unless that event is cancelled.
 *
 * <ol>
 *   <li>{@link #onDeath} (LOWEST, only if no one cancelled the death) remembers which inventory slot
 *       each Soulbound stack lives in. Nothing is removed yet, so a death cancelled later changes nothing.</li>
 *   <li>{@link #onDrops} (HIGHEST, before grave/tomb mods, which collect from {@code LivingDropsEvent})
 *       takes the Soulbound {@link ItemEntity}s out of the drops and stores the stacks in the dead
 *       player's persistent NBT. Since they leave the drop list, they can never also land on the ground
 *       or in a grave: no duplication.</li>
 *   <li>{@link #onClone} (on respawn after death) moves them into the new player, into the same slot when
 *       it is free. Storing them on the player NBT means logging out on the death screen or a server
 *       restart before respawning keeps them too.</li>
 * </ol>
 *
 * <p>With {@code keepInventory} on, vanilla already keeps everything, so this handler does nothing.
 *
 * <p>TODO: Curios / Accessories slots are not handled yet: Soulbound items in those slots follow whatever
 * that mod does on death.
 */
public final class SoulboundDeathHandler {
    private static final String KEPT_ITEMS_KEY = SoulboundMod.MOD_ID + ":kept_items";
    private static final String SLOT_KEY = "Slot";
    private static final String ITEM_KEY = "Item";
    private static final int NO_SLOT = -1;

    /** Soulbound stack (by identity) → inventory slot, from {@link #onDeath} until {@link #onDrops}. */
    private static final Map<UUID, Map<ItemStack, Integer>> SLOTS_AT_DEATH = new ConcurrentHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        SLOTS_AT_DEATH.remove(player.getUUID());
        if (keepsInventory(player)) {
            return;
        }

        Inventory inventory = player.getInventory();
        Map<ItemStack, Integer> slots = new IdentityHashMap<>();
        // Flat container indices: 0-35 main, 36-39 armour (feet → head), 40 offhand.
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (ModEnchantments.getLevel(player.level(), stack) > 0) {
                slots.put(stack, slot);
            }
        }
        if (!slots.isEmpty()) {
            SLOTS_AT_DEATH.put(player.getUUID(), slots);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Map<ItemStack, Integer> slots = SLOTS_AT_DEATH.remove(player.getUUID());
        if (keepsInventory(player)) {
            return;
        }

        HolderLookup.Provider registries = player.registryAccess();
        ListTag kept = new ListTag();
        Iterator<ItemEntity> drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            ItemStack stack = drops.next().getItem();
            if (ModEnchantments.getLevel(player.level(), stack) <= 0) {
                continue;
            }
            // Inventory#dropAll hands the very same stack instance to the ItemEntity, so the identity lookup
            // recovers its slot. Anything else (e.g. added to the drops by another mod) goes to any free slot.
            Integer slot = slots != null ? slots.get(stack) : null;
            CompoundTag entry = new CompoundTag();
            entry.putInt(SLOT_KEY, slot != null ? slot : NO_SLOT);
            entry.store(ITEM_KEY, ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries), stack);
            kept.add(entry);
            drops.remove();
        }

        if (!kept.isEmpty()) {
            CompoundTag data = player.getPersistentData();
            ListTag pending = data.getListOrEmpty(KEPT_ITEMS_KEY);
            pending.addAll(kept);
            data.put(KEPT_ITEMS_KEY, pending);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer newPlayer)) {
            return;
        }
        CompoundTag oldData = event.getOriginal().getPersistentData();
        if (oldData.getList(KEPT_ITEMS_KEY).isEmpty()) {
            return;
        }
        ListTag kept = oldData.getListOrEmpty(KEPT_ITEMS_KEY);
        oldData.remove(KEPT_ITEMS_KEY);

        // The new player is not placed in the world yet: anything that doesn't fit waits for onRespawn.
        ListTag leftovers = restoreIntoInventory(newPlayer, kept, true);
        if (!leftovers.isEmpty()) {
            newPlayer.getPersistentData().put(KEPT_ITEMS_KEY, leftovers);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            giveLeftovers(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        // A dead player's pending items are for onClone; only recover leftovers of a living player
        // (e.g. the server stopped between Clone and PlayerRespawnEvent).
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive()) {
            giveLeftovers(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SLOTS_AT_DEATH.remove(event.getEntity().getUUID());
    }

    private static void giveLeftovers(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (data.getList(KEPT_ITEMS_KEY).isEmpty()) {
            return;
        }
        ListTag leftovers = restoreIntoInventory(player, data.getListOrEmpty(KEPT_ITEMS_KEY), false);
        data.remove(KEPT_ITEMS_KEY);
        HolderLookup.Provider registries = player.registryAccess();
        for (int i = 0; i < leftovers.size(); i++) {
            // Inventory still full: drop at the player's feet, where only they are around to pick it up.
            leftovers.getCompoundOrEmpty(i).read(ITEM_KEY, ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries))
                    .ifPresent(stack -> player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY));
        }
    }

    /** Puts the stacks back, preferring their original slot. Returns what did not fit. */
    private static ListTag restoreIntoInventory(ServerPlayer player, ListTag entries, boolean applyDurabilityLoss) {
        HolderLookup.Provider registries = player.registryAccess();
        Inventory inventory = player.getInventory();
        ListTag leftovers = new ListTag();

        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompoundOrEmpty(i);
            ItemStack stack = entry.read(ITEM_KEY, ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries)).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                SoulboundMod.LOGGER.warn("Could not restore a Soulbound item for {}: {}", player.getPlainTextName(), entry);
                continue;
            }
            if (applyDurabilityLoss) {
                applyDurabilityLoss(stack);
            }

            int slot = entry.getIntOr(SLOT_KEY, NO_SLOT);
            if (slot >= 0 && slot < inventory.getContainerSize() && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, stack);
                continue;
            }
            inventory.add(stack); // shrinks the stack by whatever fit
            if (!stack.isEmpty()) {
                CompoundTag rest = new CompoundTag();
                rest.putInt(SLOT_KEY, NO_SLOT);
                rest.store(ITEM_KEY, ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries), stack);
                leftovers.add(rest);
            }
        }
        return leftovers;
    }

    private static void applyDurabilityLoss(ItemStack stack) {
        if (!SoulboundConfig.DURABILITY_LOSS_ENABLED.get() || !stack.isDamageableItem()) {
            return;
        }
        int maxDamage = stack.getMaxDamage();
        int loss = Mth.ceil(maxDamage * SoulboundConfig.DURABILITY_LOSS_PERCENT.get() / 100.0);
        if (loss > 0) {
            // Never break the item: keep at least 1 durability point.
            stack.setDamageValue(Math.min(stack.getDamageValue() + loss, maxDamage - 1));
        }
    }

    private static boolean keepsInventory(ServerPlayer player) {
        return player.level().getGameRules().get(GameRules.KEEP_INVENTORY);
    }

    private SoulboundDeathHandler() {
    }
}
