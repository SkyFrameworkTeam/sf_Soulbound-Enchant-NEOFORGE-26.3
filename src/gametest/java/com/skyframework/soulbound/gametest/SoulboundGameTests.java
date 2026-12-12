package com.skyframework.soulbound.gametest;

import com.skyframework.soulbound.SoulboundConfig;
import com.skyframework.soulbound.SoulboundMod;
import com.skyframework.soulbound.enchantment.ModEnchantments;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import net.minecraft.world.entity.Relative;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Automated checks run by {@code ./gradlew runGameTestServer}. They kill a mock player for real
 * ({@code ServerPlayer#die} → drops → {@code PlayerList#respawn}), so the whole event chain is exercised.
 */
@Mod(SoulboundMod.MOD_ID) // second entry point of the same mod, only present in the dev runs (gametest source set)
public final class SoulboundGameTests {
    private static final Identifier EMPTY = SoulboundMod.id("empty");
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, SoulboundMod.MOD_ID);
    private static final List<String> TESTS = List.of("enchantment_definition", "kept_in_same_slot_and_not_dropped",
            "keep_inventory_does_nothing_extra", "durability_loss_when_enabled", "waystones_warp_stone_optional");

    public SoulboundGameTests(IEventBus modBus) {
        FUNCTIONS.register("enchantment_definition", () -> SoulboundGameTests::enchantmentDefinition);
        FUNCTIONS.register("kept_in_same_slot_and_not_dropped", () -> SoulboundGameTests::keptInSameSlotAndNotDropped);
        FUNCTIONS.register("keep_inventory_does_nothing_extra", () -> SoulboundGameTests::keepInventoryDoesNothingExtra);
        FUNCTIONS.register("durability_loss_when_enabled", () -> SoulboundGameTests::durabilityLossWhenEnabled);
        FUNCTIONS.register("waystones_warp_stone_optional", () -> SoulboundGameTests::waystonesWarpStoneOptional);
        FUNCTIONS.register(modBus);
        modBus.addListener(SoulboundGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(SoulboundMod.id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (String name : TESTS) {
            event.registerTest(SoulboundMod.id(name), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, SoulboundMod.id(name)),
                    new TestData<>(environment, EMPTY, 100, 0, true)));
        }
    }
    private static final int CHEST_SLOT = 38; // 36 feet, 37 legs, 38 chest, 39 head
    private static final int OFFHAND_SLOT = 40;

    public static void enchantmentDefinition(GameTestHelper helper) {
        Registry<Enchantment> registry = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> soulbound = registry.getOrThrow(ModEnchantments.SOULBOUND);
        Holder<Enchantment> vanishing = registry.getOrThrow(Enchantments.VANISHING_CURSE);

        helper.assertTrue(soulbound.value().getMaxLevel() == 1, "max level should be 1");
        helper.assertFalse(Enchantment.areCompatible(soulbound, vanishing), "must be incompatible with Curse of Vanishing");
        helper.assertTrue(soulbound.is(EnchantmentTags.IN_ENCHANTING_TABLE), "missing from #in_enchanting_table");
        helper.assertTrue(soulbound.is(EnchantmentTags.ON_RANDOM_LOOT), "missing from #on_random_loot");
        helper.assertTrue(soulbound.is(EnchantmentTags.TRADEABLE), "missing from #tradeable");
        helper.assertFalse(soulbound.is(EnchantmentTags.TREASURE), "must not be treasure");

        for (var item : List.of(Items.DIAMOND_SWORD, Items.NETHERITE_AXE, Items.IRON_PICKAXE, Items.DIAMOND_CHESTPLATE,
                Items.TURTLE_HELMET, Items.SHIELD, Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.MACE, Items.ELYTRA,
                Items.FISHING_ROD)) {
            helper.assertTrue(soulbound.value().isSupportedItem(new ItemStack(item)), "should support " + item);
        }
        helper.assertFalse(soulbound.value().isSupportedItem(new ItemStack(Items.DIRT)), "should not support dirt");
        helper.succeed();
    }

    public static void keptInSameSlotAndNotDropped(GameTestHelper helper) {
        withKeepInventory(helper, false, () -> {
            ServerPlayer player = survivalPlayer(helper);
            Inventory inv = player.getInventory();
            inv.setItem(5, soulbound(helper, Items.DIAMOND_SWORD));
            inv.setItem(CHEST_SLOT, soulbound(helper, Items.DIAMOND_CHESTPLATE));
            inv.setItem(OFFHAND_SLOT, soulbound(helper, Items.SHIELD));
            inv.setItem(20, soulbound(helper, Items.ELYTRA));
            inv.setItem(0, new ItemStack(Items.DIRT, 16));

            ServerPlayer respawned = dieAndRespawn(helper, player, (ground) -> {
                helper.assertTrue(countOnGround(ground, Items.DIRT) == 16, "normal items must still drop");
                helper.assertTrue(countOnGround(ground, Items.DIAMOND_SWORD) + countOnGround(ground, Items.DIAMOND_CHESTPLATE)
                        + countOnGround(ground, Items.SHIELD) + countOnGround(ground, Items.ELYTRA) == 0,
                        "Soulbound items must not drop");
            });

            Inventory after = respawned.getInventory();
            assertSoulbound(helper, after.getItem(5), Items.DIAMOND_SWORD, "main slot 5");
            assertSoulbound(helper, after.getItem(CHEST_SLOT), Items.DIAMOND_CHESTPLATE, "chest slot");
            assertSoulbound(helper, after.getItem(OFFHAND_SLOT), Items.SHIELD, "offhand");
            assertSoulbound(helper, after.getItem(20), Items.ELYTRA, "main slot 20");
            helper.assertTrue(after.countItem(Items.DIRT) == 0, "non-Soulbound items must not come back");
            helper.assertTrue(after.countItem(Items.DIAMOND_SWORD) == 1, "sword duplicated");
            helper.assertFalse(respawned.getPersistentData().contains(SoulboundMod.MOD_ID + ":kept_items"), "pending data left behind");
            disconnect(helper, respawned);
        });
    }

    public static void keepInventoryDoesNothingExtra(GameTestHelper helper) {
        withKeepInventory(helper, true, () -> {
            ServerPlayer player = survivalPlayer(helper);
            player.getInventory().setItem(3, soulbound(helper, Items.IRON_SWORD));
            player.getInventory().setItem(4, new ItemStack(Items.DIRT, 8));

            ServerPlayer respawned = dieAndRespawn(helper, player, (ground) ->
                    helper.assertTrue(ground.isEmpty(), "nothing should drop with keepInventory"));

            assertSoulbound(helper, respawned.getInventory().getItem(3), Items.IRON_SWORD, "slot 3");
            helper.assertTrue(respawned.getInventory().countItem(Items.IRON_SWORD) == 1, "sword duplicated with keepInventory");
            helper.assertTrue(respawned.getInventory().countItem(Items.DIRT) == 8, "keepInventory must keep everything");
            disconnect(helper, respawned);
        });
    }

    public static void durabilityLossWhenEnabled(GameTestHelper helper) {
        boolean oldEnabled = SoulboundConfig.DURABILITY_LOSS_ENABLED.get();
        int oldPercent = SoulboundConfig.DURABILITY_LOSS_PERCENT.get();
        SoulboundConfig.DURABILITY_LOSS_ENABLED.set(true);
        SoulboundConfig.DURABILITY_LOSS_PERCENT.set(10);
        try {
            withKeepInventory(helper, false, () -> {
                ServerPlayer player = survivalPlayer(helper);
                ItemStack sword = soulbound(helper, Items.DIAMOND_SWORD);
                ItemStack worn = soulbound(helper, Items.IRON_PICKAXE);
                worn.setDamageValue(worn.getMaxDamage() - 2);
                player.getInventory().setItem(0, sword);
                player.getInventory().setItem(1, worn);

                ServerPlayer respawned = dieAndRespawn(helper, player, ground -> { });
                ItemStack swordAfter = respawned.getInventory().getItem(0);
                ItemStack wornAfter = respawned.getInventory().getItem(1);
                int expected = (int) Math.ceil(Items.DIAMOND_SWORD.getDefaultInstance().getMaxDamage() * 0.10);
                helper.assertTrue(swordAfter.getDamageValue() == expected,
                        "expected " + expected + " damage, got " + swordAfter.getDamageValue());
                helper.assertTrue(wornAfter.getDamageValue() == wornAfter.getMaxDamage() - 1, "must never break the item");
                disconnect(helper, respawned);
            });
        } finally {
            SoulboundConfig.DURABILITY_LOSS_ENABLED.set(oldEnabled);
            SoulboundConfig.DURABILITY_LOSS_PERCENT.set(oldPercent);
        }
    }

    public static void waystonesWarpStoneOptional(GameTestHelper helper) {
        var warpStoneId = Identifier.fromNamespaceAndPath("waystones", "warp_stone");
        Holder<Enchantment> soulbound = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(ModEnchantments.SOULBOUND);
        if (ModList.get().isLoaded("waystones")) {
            var warpStone = BuiltInRegistries.ITEM.getOptional(warpStoneId);
            helper.assertTrue(warpStone.isPresent(), "Waystones loaded but " + warpStoneId + " is not registered");
            helper.assertTrue(soulbound.value().isSupportedItem(new ItemStack(warpStone.get())), "Warp Stone should accept Soulbound");
            SoulboundMod.LOGGER.info("Waystones present: Warp Stone accepts Soulbound");
        } else {
            helper.assertFalse(BuiltInRegistries.ITEM.containsKey(warpStoneId), "unexpected warp stone");
            SoulboundMod.LOGGER.info("Waystones absent: optional tag entry skipped, tag loaded fine");
        }
        helper.succeed();
    }

    // --- helpers -------------------------------------------------------------------------------------

    private interface GroundCheck {
        void check(List<ItemEntity> ground);
    }

    private static ServerPlayer dieAndRespawn(GameTestHelper helper, ServerPlayer player, GroundCheck groundCheck) {
        // Mock players join at world spawn; move each one into its own test structure so that
        // parallel tests don't see each other's drops.
        Vec3 deathPos = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
        player.teleportTo(helper.getLevel(), deathPos.x, deathPos.y, deathPos.z, Set.<Relative>of(), 0, 0, true);
        AABB area = new AABB(deathPos, deathPos).inflate(3);
        player.kill(helper.getLevel());
        helper.assertTrue(player.isDeadOrDying(), "mock player did not die");

        List<ItemEntity> ground = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area);
        groundCheck.check(ground);
        ground.forEach(Entity::discard);

        return helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
    }

    private static int countOnGround(List<ItemEntity> ground, net.minecraft.world.item.Item item) {
        return ground.stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static ItemStack soulbound(GameTestHelper helper, net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(ModEnchantments.SOULBOUND), 1);
        return stack;
    }

    private static void assertSoulbound(GameTestHelper helper, ItemStack stack, net.minecraft.world.item.Item item, String where) {
        helper.assertTrue(stack.is(item), where + ": expected " + item + " but found " + stack);
        helper.assertTrue(ModEnchantments.getLevel(helper.getLevel(), stack) == 1, where + ": lost the enchantment");
    }

    private static void withKeepInventory(GameTestHelper helper, boolean value, Runnable body) {
        MinecraftServer server = helper.getLevel().getServer();
        GameRules rules = helper.getLevel().getGameRules();
        boolean old = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, value, server);
        try {
            body.run();
            helper.succeed();
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, old, server);
        }
    }

    /** Like {@code GameTestHelper#makeMockServerPlayerInLevel}, which in 26.3 is locked to creative (cannot die). */
    private static ServerPlayer survivalPlayer(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(
                new GameProfile(java.util.UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.markClientLoaded(); // otherwise a player whose client "is still loading" takes no damage
        return player;
    }

    private static void disconnect(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private SoulboundGameTests() {
    }
}
