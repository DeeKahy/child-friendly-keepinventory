# Child Friendly Keep Inventory

A **server-side only** Fabric mod for Minecraft **26.2** that gives every player their own
`keepInventory` switch, controlled entirely by operators. Vanilla clients can join normally —
nothing is required on the client.

Typical use case: the kids on the family server keep their stuff when they die, everyone else
plays with normal death rules.

## How it works

The mod replaces the vanilla `keep_inventory` gamerule check in the three places the game
consults it for players:

| Vanilla code | Decides |
|---|---|
| `Player.dropEquipment` | whether the inventory drops on the ground |
| `Player.getBaseExperienceReward` | whether XP orbs drop |
| `ServerPlayer.restoreFrom` | whether the respawned player gets inventory/XP/score back |

In all three, the player's **per-player setting** (or the configured default) is used instead of
the gamerule. Consequences:

- The vanilla `keepInventory` gamerule is **ignored for players** — it can be set to anything;
  this mod's per-player value always wins. (It still applies to mobs, i.e. `/gamerule keep_inventory true`
  would still stop mob item drops in the usual vanilla way — leave it at `false` unless you want that.)
- A player with the setting **true** dies exactly like vanilla keepInventory: no item drops, no XP
  orbs, inventory + XP + score restored on respawn.
- A player with the setting **false** (or no override while the default is false) dies normally.

## Commands

All commands require **operator permission level 2** (gamemaster).

| Command | Effect |
|---|---|
| `/ikeepinv set <player> <true\|false>` | Set an explicit override for a player. `<player>` can be an online player name, a selector (`@a`, `@p`, …), a name known to the server (has joined before), or a raw UUID (works even for players who have never joined). |
| `/ikeepinv get <player>` | Show the player's effective setting and whether it's an override or the default. |
| `/ikeepinv clear <player>` | Remove a player's override so they fall back to the default. |
| `/ikeepinv default <true\|false>` | Set the default used for players without an override. |
| `/ikeepinv default` | Show the current default. |
| `/ikeepinv list` | List the default and all explicit overrides (with names when known). |

## Config / persistence

Settings are saved on **every change** (and again on server stop) to:

```
config/child_friendly_keepinventory/settings.json
```

Format (keyed by player UUID, not name, so renames are safe):

```json
{
  "default": false,
  "players": {
    "069a79f4-44e9-4726-a5be-fca90e38aaf5": true,
    "aa4960f7-fc8a-3787-92fc-a10f6d575f90": false
  }
}
```

You can edit the file by hand while the server is **stopped**; it is read once at startup.

## Building

Requires JDK 25.

```
./gradlew build
```

The mod jar lands in `build/libs/child_friendly_keepinventory-1.0.0.jar`
(the `-sources` jar is not needed on the server). Drop it into the server's `mods/`
folder together with **Fabric API**.

## Edge cases & notes

- **Unknown player by name on an offline-mode server**: `/ikeepinv set SomeNewKid true` for a
  player who has *never* joined resolves the name through vanilla's resolver; on offline-mode
  servers the vanilla parser lowercases the name first, which can produce a UUID that doesn't
  match the one the player gets when they actually join (offline UUIDs are case-sensitive).
  If the player has joined at least once, or the server is in online mode, names are safe.
  When in doubt, use the UUID form — it is always exact.
- Ender chests are untouched (vanilla never drops them anyway).
- Items with Curse of Vanishing are still destroyed on death when keepInventory is off for that
  player (vanilla behavior), and kept when it is on — same as vanilla keepInventory.
- `/ikeepinv set @a true` works if you want to flip everyone currently online at once.
- Works on dedicated servers and LAN/single-player hosts (the logic runs on the integrated
  server, ops-only commands still apply).

## Minecraft 26.x API notes (for future maintenance)

- The Fabric example template no longer uses yarn mappings — Loom 1.17 defaults to **official
  Mojang mappings**.
- Gamerules were refactored into `net.minecraft.world.level.gamerules`: rules are now typed
  `GameRule<T>` constants (`GameRules.KEEP_INVENTORY` is a `GameRule<Boolean>`, string id
  `keep_inventory`) read via a generic `GameRules.get(GameRule<T>)`. The old
  `getBoolean(RULE_KEEPINVENTORY)` shape is gone, so older per-player keepInventory mixin
  recipes will not port 1:1.
- Command permissions moved from integer levels (`source.hasPermission(2)`) to a
  `PermissionCheck` system: `.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))`.
- `GameProfileArgument.getGameProfiles` now returns `net.minecraft.server.players.NameAndId`
  records instead of authlib `GameProfile`s; the usercache is reached via
  `server.services().nameToIdCache()`.
- There is still no Fabric API event for "player about to drop inventory on death", so the mod
  uses two small `@WrapOperation` mixins (MixinExtras, bundled with Fabric Loader) that wrap
  only the `GameRules.get(KEEP_INVENTORY)` calls — friendlier to other mods than `@Redirect`.
