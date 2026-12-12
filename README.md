# Soulbound Enchant

A small NeoForge mod for **Minecraft 1.21.1** by **SkyFramework**. It adds one enchantment, **Soulbound**:
items with it stay with you when you die, and they come back when you respawn, in the same slot when possible.

> Screenshots: _coming soon_ (enchanting table, tooltip, respawn).

## Status

**Version 1.0.0: automated tests pass, manual testing not yet done.**

- ✅ Automated in-game tests (`./gradlew runGameTestServer`): keep on death in the same slot (hotbar, armour,
  offhand), no duplicates, `keepInventory`, durability loss, and the Waystones Warp Stone, with and without Waystones.
- ✅ Starts on a clean NeoForge 21.1.252 dedicated server with only this jar installed (no Waystones).
- ⏳ **Pending, to be done by the author:** manual testing in **multiplayer** (several players dying at once,
  logging out on the death screen, server restart) and with a **grave/tomb mod** installed. See [TESTING.md](TESTING.md).

## Features

- **Soulbound I** (single level, uncommon).
- On death, Soulbound items are **not dropped**. They are returned on respawn to the same slot: main
  inventory, hotbar, armour or offhand. If that slot is taken, they go to any free slot, or drop at your feet
  if your inventory is full.
- Works on dedicated servers and in multiplayer. Items are saved on the player, so logging out on the death
  screen or a server restart before respawning does not lose them.
- Respects `keepInventory`: when it is on, vanilla already keeps everything and this mod does nothing extra.
- Grave/tomb mods that collect from `LivingDropsEvent` simply never see Soulbound items, so there are no duplicates.
- Incompatible with **Curse of Vanishing**.
- Optional durability loss on respawn (off by default).

## Applicable items

Weapons, tools and armour, including shields, bows, crossbows, tridents, maces, fishing rods and elytra, plus
modded gear in the common `c:` tags (`c:tools`, `c:armors`, `c:tools/*`...).

The list is the item tag `soulbound_sf:soulbound_enchantable`. To add more items from a datapack, create
`data/soulbound_sf/tags/item/soulbound_enchantable.json`:

```json
{
  "replace": false,
  "values": [
    "minecraft:compass",
    { "id": "somemod:some_item", "required": false }
  ]
}
```

## How to get it

| Source | How |
| --- | --- |
| Enchanting table | Yes (not a treasure enchantment). Tag `#minecraft:in_enchanting_table`. |
| Chest loot | Yes, on randomly enchanted books and gear. Tag `#minecraft:on_random_loot`. |
| Fishing | Yes, from the treasure category (enchanted books, bows, rods). Vanilla's fishing treasure table uses `#minecraft:on_random_loot`, so no loot modifier is needed. |
| Villagers | Yes, librarian enchanted books. Tag `#minecraft:tradeable`. With the *Villager Trade Rebalance* experiment, swamp librarians (`#minecraft:trades/swamp_common`). |
| Anvil | Combine a Soulbound book with any applicable item. |

Mobs do **not** spawn with Soulbound gear, and villagers do not sell pre-enchanted Soulbound gear (it is not in
`#minecraft:non_treasure`).

## Optional dependencies

- **[Waystones](https://modrinth.com/mod/waystones)**: its **Warp Stone** (`waystones:warp_stone`) can carry
  Soulbound, so you keep it when you die. Apply it with an anvil and a book. The entry is optional
  (`"required": false`), so this mod works the same without Waystones.

Not supported yet:

- **Curios / Accessories** slots. Items in those slots follow whatever that mod does on death.

## Configuration

`config/soulbound_sf-common.toml` (also editable from *Mods → Soulbound Enchant → Config*):

| Option | Default | Description |
| --- | --- | --- |
| `durability_loss.enabled` | `false` | Damageable Soulbound items lose durability when they are returned. |
| `durability_loss.percent` | `10` | Durability lost, as a % of the item's maximum durability (0–100). It never breaks the item. |

## Building

Requires JDK 21.

```sh
./gradlew build              # jar in build/libs/
./gradlew runData            # regenerates src/generated/resources (enchantment JSON + tags)
./gradlew runClient          # dev client
./gradlew runServer          # dev server
./gradlew runGameTestServer  # automated in-game tests (death/respawn, keepInventory, durability, Waystones)
```

To launch the dev runs with Waystones (and Balm) installed, add `-Pinclude_waystones=true`, for example
`./gradlew runClient -Pinclude_waystones=true`. This never adds Waystones to the published jar.

See [TESTING.md](TESTING.md) for the manual test plan.

## License

MIT. See [LICENSE](LICENSE).

## Links

- Issues and suggestions: https://github.com/SkyFrameworkTeam/SkyFrameworkMods-Issues/issues
- Discord: TODO(Javi): add the SkyFramework Discord invite.
- How this mod was made (AI assistance): [AI_DISCLOSURE.md](AI_DISCLOSURE.md)
- Design notes: [DESIGN.md](DESIGN.md)
