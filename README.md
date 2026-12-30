<img src="assets/icon.png" alt="UniversalAdmin MiniMOTD" width="96" align="right">

# UniversalAdmin MiniMOTD

[![Build](https://github.com/universaladmin-mc/universaladmin-minimotd/actions/workflows/build.yml/badge.svg)](https://github.com/universaladmin-mc/universaladmin-minimotd/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/universaladmin-mc/universaladmin-minimotd?label=release)](https://github.com/universaladmin-mc/universaladmin-minimotd/releases/latest)

With [MiniMOTD](https://modrinth.com/plugin/minimotd) on your server, the
server list says when there is maintenance and until when, and does not give
vanished staff away.

An official extension for
[UniversalAdmin](https://github.com/universaladmin-mc/UniversalAdmin), the free
all-in-one admin plugin for Paper.

## What it does

- **Maintenance:** while this server or the network is in maintenance, the
  server list shows two lines of your own, with "Maintenance" in place of the
  player count. The expected end, the time left, the reason and an icon can be
  part of it. When maintenance ends, MiniMOTD's texts are back at once.
- **Vanish:** vanished players are not counted, and their names are not in the
  list over the player count. MiniMOTD's fake players and "just x more" start
  from the corrected number.
- **Menu:** `/admin` → **Server list** shows the entry as players see it now
  and as it looks during maintenance, and changes the texts.

UniversalAdmin 2.5 or newer leaves vanished players out on its own. But when
MiniMOTD sets a text, only "Maintenance" in place of the player count appears
during maintenance. Older versions do nothing about the server list of a Paper
server.

## Requirements

| | Supported versions |
|---|---|
| Paper | 1.21.7 - 1.21.11, 26.1.1 - 26.4.1 |
| Java | the one your Paper version needs (21 or newer) |
| UniversalAdmin | 2.0 or newer |
| MiniMOTD | tested with 2.2.5; without it the extension does the same for the text from `server.properties` |

Tested on Paper 1.21.7, 1.21.11, 26.3 and 26.4.1, but not behind a proxy. Purpur
is built on Paper and can run it, too, but is not tested. Spigot, CraftBukkit
and Folia are not supported.

## Installation

1. Put `universaladmin-minimotd-<version>.jar` from the
   [releases](https://github.com/universaladmin-mc/universaladmin-minimotd/releases)
   next to UniversalAdmin and MiniMOTD into `plugins/`.
2. Restart the server. `/admin modules` lists the extension.

UniversalAdmin looks for new versions of the extension along with its own.

## The expected end

Once maintenance is on, you can say when it should be over: `/admin minimotd
end 2h30m`, `/admin minimotd end 18:30`, or on the page **Server list**. The
server list then says "Back in about 2 h 30 min". The end is forgotten when
maintenance is over, and no longer shown when it has passed. It does not end the
maintenance: UniversalAdmin's
[schedule](https://universaladmin-mc.github.io/UniversalAdmin/user/modules/schedule/)
can do that.

## Behind a proxy

Behind Velocity or BungeeCord players see the entry of the proxy, and what this
extension does on a Paper server does not reach it. The page says so.

- **Maintenance:** while the network is in maintenance, UniversalAdmin's own
  plugin for the proxy answers with its text (`maintenance-check.motd` in its
  `config.yml`). With MiniMOTD on the proxy, use version 2.5 or newer of it: it
  answers after MiniMOTD.
- **Vanished players:** MiniMOTD on the proxy counts and names every player the
  proxy knows. This extension cannot change that.
- **Passing it on:** with `ping-passthrough = "description"` or `"all"` in
  `velocity.toml`, and without MiniMOTD on the proxy, players see this
  extension's text.

This follows from the source of the plugins and has not been tried with a proxy
yet.

## Commands

| Command | What it does |
|---|---|
| `/admin minimotd` | Opens the page; on the console the same as `status` |
| `/admin minimotd status` | Shows what is on, and the maintenance text |
| `/admin minimotd maintenance <on\|off>` | Switches the maintenance text in the server list on or off |
| `/admin minimotd end <time\|none>` | Says when maintenance should be over: `2h30m`, `18:30`, `none` |
| `/admin minimotd reload` | Makes MiniMOTD read its files again |

`/minimotd` stays MiniMOTD's own command. Maintenance itself is switched with
UniversalAdmin's `/admin maintenance`.

## Permissions

| Permission | Default | Allows |
|---|---|---|
| `universaladmin.minimotd.view` | operators | Seeing the page and the status |
| `universaladmin.minimotd.maintenance` | operators | Switching the maintenance text on and off |
| `universaladmin.minimotd.texts` | operators | Changing the maintenance text |
| `universaladmin.minimotd.end` | operators | Setting the expected end |
| `universaladmin.minimotd.reload` | operators | Reloading MiniMOTD |

With UniversalAdmin 2.6 or newer the
[staff ranks](https://universaladmin-mc.github.io/UniversalAdmin/user/team/#in-the-extensions)
bring them along: admins have all but the last one, owners that one as well. On
an updated server that starts once `ranks.rights-version` is `"2.6"`. Before
that, give them out with your permission plugin.

How many players are vanished is only shown to those who see them anyway
(`universaladmin.bypass.vanish`).

## Settings

On the page **Server list**, in `/admin settings`, or under `minimotd:` in
UniversalAdmin's `config.yml`:

| Setting | Default | Meaning |
|---|---|---|
| `minimotd.maintenance.show` | `true` | Shows the maintenance text for as long as maintenance is on |
| `minimotd.maintenance.line-1` | `<gold><bold>Maintenance` | First line |
| `minimotd.maintenance.line-2` | `<gray>We will be back soon.` | Second line |
| `minimotd.maintenance.line-2-with-end` | `<gray>Back in about <white><remaining>` | Second line while the expected end is known; empty: always the other one |
| `minimotd.maintenance.instead-of-player-count` | `<red>Maintenance` | In place of the player count; empty: the count stays |

The texts are in
[MiniMessage](https://docs.papermc.io/adventure/minimessage/format/) format, as
in MiniMOTD. Until you change them they are in the server's language (English or
German). These are filled in:

| In a text | Shows |
|---|---|
| `<reason>` | The reason staff gave when they switched maintenance on |
| `<end>` | The expected end, for example `18:30` |
| `<remaining>` | The time until then, for example `2 h 10 min` |

For an icon of its own put a PNG of 64 x 64 pixels at
`plugins/UniversalAdminMiniMOTD/maintenance.png`. It needs no restart.

## Good to know

- The reason is not in the default text, because UniversalAdmin shows it to
  staff only. Add `<reason>` if yours are meant for everybody.
- With "Maintenance" in place of the player count the game shows the server as
  if it had another version. Staff can still join.
- Leave both lines empty to keep MiniMOTD's text and only replace the player
  count.
- Links and hover texts are left out, nobody can click them in the server list.
  A text that is far too long for two lines is cut.
- `maintenance.show-in-server-list` of UniversalAdmin 2.5 or newer has no effect
  with this extension, only the settings above count.
- MiniMOTD's own texts, icons and player limit are changed in
  `plugins/MiniMOTD/main.conf`, not in the menu.
- The query protocol (`enable-query` in `server.properties`, off by default)
  still names everybody. Some server list websites use it.
- Every change is in UniversalAdmin's audit log.

## Support

- Documentation:
  [UniversalAdmin MiniMOTD](https://universaladmin-mc.github.io/UniversalAdmin/extensions/minimotd/)
- Bugs and ideas:
  [issues of UniversalAdmin](https://github.com/universaladmin-mc/UniversalAdmin/issues),
  the one place for all extensions

## Building

```bash
./gradlew build   # build/libs/universaladmin-minimotd-<version>.jar
```

It compiles against the UniversalAdmin release named in `gradle.properties`
(from Modrinth's Maven repository); `-PuniversaladminJar=<path>` takes a jar you
built yourself instead. MiniMOTD is not needed. The build also checks the result
against the oldest and the newest supported version of Paper and UniversalAdmin.

For a release: raise `version` in `build.gradle.kts`, add a section to the
[changelog](CHANGELOG.md) and push the tag `v<version>`. The release workflow
publishes it.

## License

[GNU GPL v3.0 or later](LICENSE).
