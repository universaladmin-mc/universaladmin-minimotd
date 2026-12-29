# UniversalAdmin MiniMOTD

[![Build](https://github.com/universaladmin-mc/universaladmin-minimotd/actions/workflows/build.yml/badge.svg)](https://github.com/universaladmin-mc/universaladmin-minimotd/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)

[MiniMOTD](https://modrinth.com/plugin/minimotd) for UniversalAdmin: the
server list says when there is maintenance, and does not give vanished staff
away.

An official extension for [UniversalAdmin](https://github.com/universaladmin-mc/UniversalAdmin),
the free all-in-one admin plugin for Paper.

- **Maintenance:** while this server or the network is in maintenance, the
  server list shows a text of its own with "Maintenance" in place of the
  player count. The reason, the expected end and the time left can be part of
  it, and it can have its own icon. When maintenance ends, MiniMOTD's texts
  are back at once.
- **Vanish:** vanished players are not counted, and their names are not in the
  list that appears over the player count. MiniMOTD's fake players and "just x
  more" start from the corrected number.
- **Menu:** `/admin` > *Server list* shows the entry as players see it now and
  as it looks during maintenance, and changes everything below.

Without this extension the two plugins do not know of each other: MiniMOTD
goes on showing its usual text during maintenance. UniversalAdmin 2.5 and
newer leave vanished players out themselves and put "Maintenance" in place of
the player count; older versions leave the entry of a Paper server alone, so
that vanished staff are counted and named.

MiniMOTD keeps its own files: the usual text, icons and player limit are still
set in `plugins/MiniMOTD/main.conf`. If MiniMOTD is not installed, the
extension does the same for the text from `server.properties`.

## Installing

Put the jar from the [releases](https://github.com/universaladmin-mc/universaladmin-minimotd/releases)
next to UniversalAdmin and MiniMOTD in `plugins/` and restart. UniversalAdmin's
update check covers this extension too.

| | Supported |
|---|---|
| Paper | 1.21.7 - 1.21.11, 26.1.1 - 26.4.1 |
| UniversalAdmin | 2.0 or newer |
| MiniMOTD | tested with 2.2.5 on Paper 1.21.7, 1.21.11, 26.3 and 26.4.1; optional |
| Behind Velocity or BungeeCord | see [In a network](#in-a-network) |

## Maintenance text

Change it on the page *Server list*, in `/admin settings`, or under `minimotd:`
in UniversalAdmin's `config.yml`:

| Setting | Default | |
|---|---|---|
| `minimotd.maintenance.show` | `true` | Shows the maintenance text for as long as maintenance is on |
| `minimotd.maintenance.line-1` | `<gold><bold>Maintenance` | First line |
| `minimotd.maintenance.line-2` | `<gray>We will be back soon.` | Second line |
| `minimotd.maintenance.line-2-with-end` | `<gray>Back in about <white><remaining>` | Second line while the expected end is known. Empty: always the other one |
| `minimotd.maintenance.instead-of-player-count` | `<red>Maintenance` | In place of the player count. Empty: the player count stays |

With this extension only these settings count: `maintenance.show-in-server-list`
of UniversalAdmin 2.5 and newer has no effect. Vanished players are always
left out; there is no setting for it.

The texts are [MiniMessage](https://docs.papermc.io/adventure/minimessage/format/),
as in MiniMOTD. Until you change them they are in the server's language
(English or German). Leave both lines empty to keep MiniMOTD's text and only
replace the player count.

| In a text | |
|---|---|
| `<reason>` | What staff gave as the reason when they switched maintenance on |
| `<end>` | The expected end, e.g. `18:30` |
| `<remaining>` | The time until then, e.g. `2 h 10 min` |

The reason is not in the default text: UniversalAdmin shows it to staff only.
Add `<reason>` if yours are meant for everybody.

The expected end is something you say yourself, once maintenance is on:
`/admin minimotd end 2h30m`, `/admin minimotd end 18:30`, or on the page. It
is forgotten when maintenance ends, and no longer shown when it has passed. It
does not end the maintenance - that is what `/admin schedule` is for.

For an icon of its own put a PNG of 64 x 64 pixels at
`plugins/UniversalAdminMiniMOTD/maintenance.png`. It is picked up without a
restart.

With "Maintenance" in place of the player count the game shows the server as
if it had another version. Staff can still click *Join Server*.

## Commands

| Command | |
|---|---|
| `/admin minimotd` | Opens the page; on the console the same as `status` |
| `/admin minimotd status` | What is on, and the maintenance text |
| `/admin minimotd maintenance <on\|off>` | The maintenance text in the server list |
| `/admin minimotd end <time\|none>` | When maintenance should be over: `2h30m`, `18:30`, `none` |
| `/admin minimotd reload` | Makes MiniMOTD read its files again |

`/minimotd` stays MiniMOTD's own command. Maintenance itself is switched with
UniversalAdmin's `/admin maintenance`.

## Permissions

Operators have all of them. UniversalAdmin's staff ranks do not include
permissions of extensions: give them with your permission plugin.

| Permission | |
|---|---|
| `universaladmin.minimotd.view` | See the page and the status |
| `universaladmin.minimotd.maintenance` | Switch the maintenance text on and off |
| `universaladmin.minimotd.texts` | Change the maintenance text |
| `universaladmin.minimotd.end` | Set the expected end |
| `universaladmin.minimotd.reload` | Reload MiniMOTD |

Every change is in UniversalAdmin's audit log.

## In a network

Players see the entry of the server they connect to. Behind Velocity or
BungeeCord that is the proxy, and what this extension does on a Paper server
does not reach the server list. The page says so when the server is set up for
a proxy.

- **Maintenance:** UniversalAdmin's own plugin for the proxy answers with its
  maintenance text (`maintenance-check.motd` in its `config.yml`) while the
  *network* is in maintenance. If MiniMOTD is installed on the proxy too,
  use version 2.5 or newer of that plugin: going by the source of both, it
  answers after MiniMOTD. Before 2.5 MiniMOTD writes its text over that one
  on Velocity, and only "Maintenance" in place of the player count stays; on
  BungeeCord it depends on the start which of the two wins.
- **Vanished players:** MiniMOTD on the proxy counts and names every player
  the proxy knows. This extension cannot change that.
- Velocity can pass the entry of a server on (`ping-passthrough` in
  `velocity.toml`). With `description` or `all`, and without MiniMOTD on the
  proxy, players see this extension's text.

None of this has been tried with a proxy yet.

## What it does not do

- The query protocol (`enable-query` in `server.properties`), which some
  server list websites use, still names everybody.
- MiniMOTD's texts cannot be edited in the menu, only reloaded.

**Bugs and ideas:** [UniversalAdmin's issues](https://github.com/universaladmin-mc/UniversalAdmin/issues)

## Developing

```bash
./gradlew build   # build/libs/universaladmin-minimotd-<version>.jar
```

It compiles against the UniversalAdmin release named in `gradle.properties`
(from Modrinth's Maven repository); `-PuniversaladminJar=<path>` builds
against a local UniversalAdmin build instead. The build also checks the jar
against the oldest and newest supported Paper and UniversalAdmin
(`binaryCompatibility`). MiniMOTD is not needed to build. Releases: bump
`version` in `build.gradle.kts`, add a `CHANGELOG.md` section, tag
`v<version>` - the release workflow publishes to GitHub.

### How it fits together with MiniMOTD

Read from MiniMOTD's source (commit
[`1445370`](https://github.com/jpenilla/MiniMOTD/tree/1445370dc7e9703466c00d8f62f93025fe317697),
after 2.2.5) and checked with 2.2.5 on a server:

- **The event.** On Paper MiniMOTD answers `PaperServerListPingEvent` at the
  normal priority (`platform/paper/.../PingListener.java:44`): it sets the
  text, the icon, the count and the maximum, clears the names
  (`disable-player-list-hover`) or hides the count (`hide-player-count`), and
  never touches the version. So this extension has one handler before it
  (`LOWEST`, vanished players) and one after it (`HIGHEST`, maintenance).
- **UniversalAdmin 2.5** does the first itself (`LOWEST`) and puts its own
  maintenance text in before MiniMOTD (`LOW`). This extension then leaves the
  players to it, and takes that text out again right after it, also at `LOW`:
  UniversalAdmin registers its listeners first. The count is worked out from
  who is on the server, not by taking players off a number - so nobody is
  taken off twice, whatever has been there before.
- **The count.** MiniMOTD starts from `event.getNumPlayers()`
  (`PingListener.java:48`) and works everything else out from that
  (`MOTDConfig.modifyPlayerCount`). Correcting the number before it is enough
  for fake players, "just x more" and the maximum.
- **The names** are drawn up by the server itself, every few seconds and for
  twelve players at most. MiniMOTD on Paper never adds any. Because they are a
  little old, everybody who is not online any more is taken out as well:
  whether somebody who has just left was vanished is not known any more.
- **No API.** MiniMOTD has no events or methods for other plugins, and its
  Paper version keeps its own instance private (`MiniMOTDPaper.java:50`). The
  extension therefore never writes MiniMOTD's files, and reloads it with its
  command, `/minimotd reload`. That is safe: if a file has a mistake,
  MiniMOTD keeps what it had (`MiniMOTD.java:125`) and says so
  (`CommandHandler.java:73`).
- **Proxies.** MiniMOTD on Velocity registers its ping listener while the
  proxy starts (`MiniMOTDVelocity.java:88`), after those of the plugins' main
  classes, and sets the description from its own configuration
  (`platform/velocity/.../PingListener.java:55`, `:95`); at the same priority
  Velocity calls listeners in that order. On BungeeCord it listens at the
  normal priority; between two of the same priority the order is not defined.
  UniversalAdmin's proxy plugins answer at a later priority from 2.5 on.

The page *Server list* shows what the server really answers: it pings its own
port, as the game does.

## License

[GNU GPL v3.0 or later](LICENSE).
