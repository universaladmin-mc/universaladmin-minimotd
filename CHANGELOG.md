# Changelog

Format follows [Keep a Changelog](https://keepachangelog.com/).

## [1.0.0] - 2026-12-29

### Added

- First release. While this server or the network is in maintenance, the
  server list shows a maintenance text (two lines, with the reason and the
  expected end if you want them there), "Maintenance" in place of the player
  count, and an icon of its own if you put one there. When maintenance ends,
  the texts of MiniMOTD are back at once.
- Vanished players are neither counted nor listed by name in the server list.
  MiniMOTD's own player count options (fake players, "just x more", maximum)
  start from the corrected number.
- A page "Server list" under `/admin`: the entry as players see it now and
  during maintenance, the texts, the expected end, both switches, and a
  button that reloads MiniMOTD. The same on the command line:
  `/admin minimotd`. Every change has its own permission and is in the audit
  log.
- English and German.
