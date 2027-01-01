# OmnessSkyBlock

Skyblock and a shared garden for the OmnessEmpire server. It targets Paper 1.21.11 and Java 21, with one Paper process per set of worlds. Folia and proxy synchronisation are not supported.

## Installation

1. Stop the server and make a backup.
2. Copy `dist/OmnessSkyBlock-1.0.0.jar` to `plugins/`.
3. Start the server. The plugin creates `plugins/OmnessSkyBlock/`, a SQLite database and the worlds `omness_islands` and `omness_garden`.
4. Run `/osb validate`, then `/is`.

Change `worlds` in `config.yml` only before the first island exists. Players arrive on their island at Y=20, the garden is at Y=100. No template contains bedrock.

2 GB of memory are enough for up to 8 players. Give the server at least 4 GB for 12 or more (`-Xms4G -Xmx4G`) and leave about 1 GB free. With too little memory the game stops for half a second now and then. Measured with `view-distance=6`, a larger distance needs more.

## Player commands

| Command | Purpose |
|---|---|
| `/is` | Main menu or island choice |
| `/is create [type]` | New island: default, sand, ice, bedrock, nether |
| `/is home`, `sethome`, `info [player]`, `top` | Home, details and ranking |
| `/is team`, `invite`, `accept`, `decline`, `leave`, `kick` | Team and invitations |
| `/is promote`, `demote`, `transfer`, `permissions` | Roles, ownership and rights |
| `/is lock`, `unlock`, `visit`, `ban`, `unban`, `expel` | Visitors |
| `/is setwarp <name> [public\|private]`, `delwarp`, `warp` | Up to 10 warps |
| `/is bank`, `stock`, `missions`, `upgrades`, `settings` | Menus |
| `/is lang [hr\|en]`, `/is chat [message]`, `/tc [message]` | Language and team chat |
| `/is disband`, `reset`, `confirm <code>`, `cancel` | Deletion with a code and a delay |
| `/is nether`, `/is end` | Only when enabled |
| `/garden` | Enters the garden and builds it on the first visit |
| `/garden menu`, `orders`, `xp`, `upgrades`, `skins`, `tool`, `home`, `help` | Garden menus |
| `/omnitool` (`/ot`) | Tool workshop |

## Administrator commands

| Command | Purpose |
|---|---|
| `/osb` | State and jobs |
| `/osb validate`, `/osb reload` | Checks and loads the settings. Invalid ones are not applied |
| `/osb inspect <player>` | Island and plot details |
| `/osb jobs`, `/osb retry <job> [paid\|refused]` | Unfinished jobs. The answer is only for Vault deposits |
| `/osb repair <player> <garden\|recount\|B3>` | Repairs the garden, a farm or the points |
| `/osb coins`, `farming-xp <player> <amount> <reason>` | Changes a balance and records it |
| `/osb stock <player> <item> <amount> <reason>` | Changes the stock and records it |
| `/osb mission create <id>` | Writes a disabled mission template |
| `/osb schematic check [id]` | Checks the templates |
| `/osb backup`, `/osb migrate <sqlite\|mysql> <check\|run>` | Backup and move to another storage |
| `/osb audit`, `/osb bypass` | Action log and temporary protection bypass |

## Permissions

Everyone has `omnessskyblock.use` and `omnessskyblock.garden`. Operators have `omnessskyblock.bypass` and `omnessskyblock.admin.*`. Each administrator command has its own node, for example `omnessskyblock.admin.reload`.

## Missions

One file in `plugins/OmnessSkyBlock/misije/` is one mission. No compilation is needed.

1. `/osb mission create my_mission`
2. Edit the file and set `enabled: true`. Keep the description within 35 characters.
3. `/osb validate`, then `/osb reload`.

Goals: `MINE_GENERATED`, `HARVEST`, `DELIVER_STOCK`, `CRAFT`, `FISH`, `KILL`, `ORDER_COMPLETE`, `UNLOCK_PLOT`, `UPGRADE`. Repeat: `ONCE`, `DAILY`, `WEEKLY`, `COOLDOWN`. Progress stays stored when a mission is removed.

## Crops

Prices, licences and switches of the existing crops are in `farme.yml`. To add a crop, add it to `src/main/resources/farme.yml`, add a layout in `rules/FarmLayout.java` if no existing one fits, run `./gradlew generateSchematics verifySchematics test` and build the JAR.

Your own templates go to `plugins/OmnessSkyBlock/schematics/` under the same path and take priority. Add a `manifest.json` when the arrival point or the chest of an island moves. Check them with `/osb schematic check`.

## Settings

| File | Content |
|---|---|
| `config.yml` | Storage, worlds, features, island upgrades, build speed |
| `farme.yml`, `garden.yml`, `omnitool.yml` | Crops, garden and tool |
| `narudzbe.yml`, `misije/` | Orders and missions |
| `poruke.yml`, `menus.yml` | All texts, colours, button places and icons |
| `worth.yml` | Points for the ranking |

`jobs.global-max-blocks-per-tick` and `global-budget-ms` limit building. Lower them if the server lags. Vault is off by default. It only deposits server money into the island bank. Enter a whole amount such as `1500` or `1.500`; `1.5` is refused. Tested with Vault 1.7.3 and EssentialsX 2.22.1.

`/is reset` is off by default (`features.reset`). Once on, it works only after `starter.recreate-cooldown-hours` since the island was created. Nether and End are switched on under `worlds` in `config.yml` with a restart, then they also appear in the main menu.

Text style: gold for headings and values, white for text, gray for bars and subtitles, green for available, red for locked. In `poruke.yml` a line `~` marks where the plugin inserts its data. A one-line message gets the prefix, a longer one gets an empty line before and after.

## SQLite → MySQL

1. Create an empty database and a user. Put the login in the environment variables `OMNESS_DB_USER` and `OMNESS_DB_PASSWORD`, not in a file.
2. Set `host`, `port` and `database` in `config.yml`, keep `storage.type: sqlite` and restart.
3. `/osb migrate mysql check`, then `/osb migrate mysql run`. The plugin makes a backup, copies and compares every record. Changes stay frozen.
4. Set `storage.type: mysql` and restart.

The way back is the same with `sqlite`. Move the old `data/omness.db` away first, because the target must be empty.

## Restoring a backup

`/osb backup` stores the database, worlds and settings in `plugins/OmnessSkyBlock/backups/<time>/`.

1. Stop the server and keep the current state somewhere else.
2. Put the folders from `worlds/` back where they came from. On Paper 1.21.11 this can be `<main world>/dimensions/minecraft/`.
3. Put the YAML files and `misije/` back into `plugins/OmnessSkyBlock/`.
4. Copy `data.db` to `plugins/OmnessSkyBlock/data/omness.db`. For MySQL start with `sqlite` first, then migrate into an empty database.
5. Start the server, run `/osb inspect <player>` and look at the garden.

Always restore the database and the worlds together.

## When the database is down

Purchases, payments, harvesting and new islands are refused with a message and nothing changes. Islands and gardens stay protected. `/osb` shows the state, and every 5 seconds the plugin checks whether the database works again.

- Builds that already started and items that were already handed in wait and are stored once when the database returns. If the server dies in the meantime, this happens at the next start.
- When the database stored a change but its answer was lost, the player first sees the error. The confirmation comes as soon as the database works again, and an ordered build then starts by itself. A Vault payment is cancelled in this case and no money is taken.
- After a server crash Minecraft returns the world to its last save. Plants picked after that are ripe again, and the harvest stays in the stock.

## Building

```bash
cd plugin && ./gradlew build assembleDistribution
```

Java 21 is required. The result is in `dist/`, and the task replaces that whole folder. MySQL tests only run when `OSB_MYSQL_PORT` is set.

Test results are in [TEST-REPORT.md](TEST-REPORT.md), libraries in [LICENCE-BIBLIOTEKA.md](LICENCE-BIBLIOTEKA.md).
