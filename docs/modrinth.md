Carpet Panyaaa Addition is an extension for [Carpet](https://modrinth.com/mod/carpet). It runs on the server and also works in singleplayer.

## Commands

| Command | What it does | Enabled by |
|---|---|---|
| `/view [distance]` | Shows or sets the view distance | `commandView` |
| `/simulation [distance]` | Shows or sets the simulation distance | `commandSimulation` |
| `/customload add, remove, query` | Force loads chunks with a chosen ticket level | `commandCustomload` |
| `/handrestock [on, off]` | Turns hand restock on or off for yourself | `serverSideHandRestock` |

## Rules

| Rule | Default | What it does |
|---|---|---|
| `customloadLimit` | `256` | The largest number of chunks one `/customload` command can load |
| `suggestDefaultFakePlayerNames` | `true` | When `false`, `/player` only suggests the names of online players |
| `allowNonOpFakePlayerGameModes` | `false` | Lets players who are not operators spawn fake players in survival or spectator mode |
| `legacyRandomTickRange` | `false` | Limits random ticks, thunder and precipitation to chunks near players, as before 1.21.5 |
| `serverSideHandRestock` | `false` | Refills the held stack on the server before it runs out |
| `serverSideHandRestockThreshold` | `-1` | The remaining count that starts a refill. `-1` derives it from the ping, `0` disables refilling |
| `parityOptimizations` | `false` | Speeds up explosions, the check whether a chunk may tick, and moving pistons, while keeping the results exactly the same as without this mod (vanilla, or Lithium when installed) |
| `parityOptimizationsExclude` | `none` | Optimizations that `parityOptimizations` leaves off, separated by commas: `explosion`, `ticking-range`, `piston-entity-push`, `piston-border` |

## Requirements

- [Carpet](https://modrinth.com/mod/carpet)
- [Fabric API](https://modrinth.com/mod/fabric-api)
- Minecraft 1.21.11 (Java 21), or 26.1–26.3 (Java 25)
