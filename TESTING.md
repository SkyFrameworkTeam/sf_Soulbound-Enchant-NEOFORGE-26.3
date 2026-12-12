# Pruebas de Soulbound Enchant

## 1. Pruebas automáticas (GameTest)

```sh
./gradlew runGameTestServer                          # sin Waystones
./gradlew runGameTestServer -Pinclude_waystones=true # con Waystones 21.1.46 + Balm
```

Tienen que terminar con `All 5 required tests passed :)`. Matan de verdad a un jugador simulado
(`ServerPlayer#die` → drops → `PlayerList#respawn`), así que prueban toda la cadena de eventos:

| Test | Qué comprueba |
| --- | --- |
| `enchantmentDefinition` | Nivel máx. 1, incompatible con Curse of Vanishing, presente en `in_enchanting_table`, `on_random_loot` y `tradeable`, no es tesoro, admite espada, hacha, pico, armadura, casco de tortuga, escudo, arco, ballesta, tridente, maza, élitros y caña, y no admite tierra. |
| `keptInSameSlotAndNotDropped` | Espada (slot 5), pechera, escudo en la mano secundaria y élitros (slot 20) vuelven al mismo slot. No caen al suelo. La tierra sí cae y no vuelve. Sin duplicados. No quedan datos pendientes. |
| `keepInventoryDoesNothingExtra` | Con `keepInventory` no cae nada, todo se conserva y no hay duplicado. |
| `durabilityLossWhenEnabled` | Con la pérdida activada al 10 %, una espada de diamante vuelve con 157 de daño, y un pico casi roto se queda en 1 de durabilidad sin romperse. |
| `waystonesWarpStoneOptional` | Con Waystones: `waystones:warp_stone` existe y admite Soulbound. Sin Waystones: el tag carga igual. |

## 2. Pruebas manuales

Preparación: `./gradlew runClient` (o `runServer` y un cliente). Mundo en creativo con trucos, y `/gamerule keepInventory false`.

Para conseguir el encantamiento en pruebas:

```
/give @s minecraft:enchanted_book[stored_enchantments={levels:{"soulbound_sf:soulbound":1}}]
/enchant @s soulbound_sf:soulbound
```

Para morir: cambia a supervivencia (`/gamemode survival`) y usa `/kill @s`.

### 2.1 Cada tipo de item

Para cada item: encántalo con Soulbound y ponlo en el slot indicado, pon también un item normal en el inventario, muere y reaparece.

| # | Item | Slot | Esperado |
| --- | --- | --- | --- |
| 1 | Espada / hacha | Hotbar 3 | Vuelve a la hotbar 3 |
| 2 | Pico, pala, azada, tijeras | Inventario principal | Vuelve al mismo slot |
| 3 | Casco, pechera, grebas, botas | Armadura | Vuelve puesto en su slot de armadura |
| 4 | Élitros | Pecho | Vuelven puestos |
| 5 | Escudo | Mano secundaria | Vuelve a la mano secundaria |
| 6 | Arco, ballesta | Hotbar | Vuelve al mismo slot |
| 7 | Tridente, maza | Hotbar | Vuelve al mismo slot |
| 8 | Caña de pescar | Hotbar | Vuelve al mismo slot |
| 9 | Item normal (sin Soulbound) | Cualquiera | Cae al suelo y no vuelve |

En todos los casos, comprueba también que el item Soulbound **no** está en el suelo donde moriste (sin duplicado).

Otros casos:

- [ ] **Slot ocupado:** muere con una espada Soulbound en la hotbar 1. Antes de reaparecer no puedes cambiar
      nada, así que esto aplica sobre todo con otros mods que dan objetos al reaparecer: la espada va a otro slot libre.
- [ ] **Incompatibilidad:** en el yunque, combina un libro de Soulbound con un item que tenga Curse of Vanishing. No se debe poder.
- [ ] **Mesa de encantamientos:** con 15 estanterías, encanta varios items aplicables. Soulbound debe salir alguna vez.
- [ ] **Durabilidad:** en `config/soulbound_sf-common.toml`, pon `durability_loss.enabled = true` y `percent = 25`,
      muere con una espada de hierro nueva (250) y debe volver con 63 de daño. Con la opción en `false` no debe perder nada.
- [ ] **Desconexión en la pantalla de muerte:** muere, sal del mundo sin reaparecer, vuelve a entrar y reaparece. Los items deben volver.
- [ ] **Muerte en el vacío / lava:** los items vuelven igual (no dependen de que el ItemEntity exista).

### 2.2 keepInventory

- [ ] `/gamerule keepInventory true`: muere con items Soulbound y normales. Todo se conserva, en su sitio y sin duplicar.
- [ ] Muere con `keepInventory false`, activa `keepInventory true` antes de reaparecer y reaparece. Los items Soulbound vuelven una sola vez.

### 2.3 Multijugador (servidor dedicado)

`./gradlew runServer` y dos clientes (o un cliente y un amigo en LAN o en el servidor).

- [ ] El jugador A muere con Soulbound. El jugador B va al punto de muerte y **no** puede recoger los items Soulbound de A (no están en el suelo).
- [ ] A y B mueren a la vez con Soulbound. Cada uno recupera **solo** sus items.
- [ ] A muere y se desconecta en la pantalla de muerte. Reinicia el servidor. A entra, reaparece y recupera sus items.
- [ ] Un cliente **sin** el mod no puede entrar (el encantamiento se sincroniza con el registro). Es lo esperado en un mod de contenido.

### 2.4 Con y sin Waystones

Sin Waystones (`./gradlew runClient`):

- [ ] El juego carga sin errores ni avisos de tags del mod (busca `soulbound_enchantable` en `run/logs/latest.log`).
- [ ] Soulbound sigue funcionando como en 2.1.

Con Waystones (`./gradlew runClient -Pinclude_waystones=true`):

- [ ] `/give @s waystones:warp_stone`, y en el yunque combínalo con un libro de Soulbound. Debe aceptarlo.
- [ ] Muere con el Warp Stone Soulbound. Vuelve al mismo slot y no cae.
- [ ] Un Warp Stone sin el encantamiento cae normalmente.

### 2.5 Mods de tumbas (opcional)

Con un mod de tumbas que use `LivingDropsEvent` (p. ej. *Gravestone Mod*):

- [ ] Muere con items Soulbound y normales. La tumba contiene **solo** los normales y los Soulbound vuelven al reaparecer.
- [ ] Si la tumba contiene también los Soulbound (duplicado), anota el mod y la versión: capturaría el inventario
      antes de `LivingDropsEvent`.

## 3. Resultados

| Fecha | Versión | Entorno | Resultado | Notas |
| --- | --- | --- | --- | --- |
| 2026-09-30 | 1.0.0 | GameTest, NeoForge 21.1.252, sin Waystones | 5/5 (x3) | Automático |
| 2026-09-30 | 1.0.0 | GameTest, NeoForge 21.1.252, Waystones 21.1.46 | 5/5 (x3) | Automático |
| | | | | Pruebas manuales pendientes |
