<div align="center">
  <img src="assets/PunisherX_tiny.png" alt="PunisherX — Minecraft moderation" width="240">
  <h1>PunisherX</h1>
  <p><strong>From player reports to the right punishment — keep moderation in one place.</strong></p>
  <p>
    <a href="#-download"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/supported/paper_vector.svg" alt="Supports Paper" height="56"></a>
    <a href="#-download"><img src="assets/badges/folia.svg" alt="Supports Folia" height="56"></a>
    <a href="#-download"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/supported/purpur_vector.svg" alt="Supports Purpur" height="56"></a>
    <a href="#-download"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/supported/spigot_vector.svg" alt="Supports Spigot" height="56"></a><br>
    <a href="#-download"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/supported/velocity_vector.svg" alt="Supports Velocity" height="56"></a>
    <a href="#-download"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/supported/bungeecord_vector.svg" alt="Supports BungeeCord" height="56"></a>
  </p>

[![Build](https://github.com/SyntaxDevTeam/PunisherX/actions/workflows/buildexplorer.yml/badge.svg?branch=main)](https://github.com/SyntaxDevTeam/PunisherX/actions/workflows/buildexplorer.yml)
[![Hangar Downloads](https://img.shields.io/hangar/dt/PunisherX?style=flat)](https://hangar.papermc.io/SyntaxDevTeam/PunisherX)
[![Modrinth Downloads](https://img.shields.io/modrinth/dt/VCNRcwC2)](https://modrinth.com/plugin/punisherx)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

**[Download](#-download)** · **[Quick start](#-quick-start)** · **[Documentation](#-documentation)** · **[Changelog](CHANGELOG.md)** · **[Discord](https://discord.gg/Zk6mxv7eMh)**

</div>

PunisherX brings punishments, player investigations and report handling together for Minecraft staff. Use commands for direct action, open `/panel` for a guided moderation workflow, or apply a configured punishment template when consistency matters.

It works on standalone servers and networks, with a dedicated **Paper/Folia edition**, a **native Spigot edition**, and optional proxy bridges. This README describes the current `main` branch; check the [changelog](CHANGELOG.md) and download's version notes for the features included in a particular release.

**PunisherX 2.0 planning:** the [architecture and implementation plan (Polish)](docs/PUNISHERX-2.0-ARCHITECTURE-PL.md) describes the proposed command contracts, full Paper Brigadier integration, punishment pipeline, cache, asynchronous execution and SyntaxDB storage. It is a design document; these changes are not implemented yet.

## ✨ Moderation tools

| Tool | What your staff can do |
| --- | --- |
| **Punishments** | Ban players or IPs, mute, warn, kick and jail; use timed or indefinite punishments where applicable, and revoke them when needed. |
| **Anti-cheat support** | Mark penalties by check with `--mark=check`, reverse them with `/unmark`, and pause faulty checks until fixed. See [Anti-cheat marks](docs/WIKI/EN/ANTICHEAT-MARKS.md). |
| **Moderation panel** | Search players, inspect active punishments and history, and work with online and offline player lists through `/panel`. |
| **Quick punishments** | Apply templates from `punish-templates.yml`, with escalation levels selected from punishment history. Edit GUI duration and reason presets in-game. |
| **Player reports** | Accept `/report` submissions, browse the staff inbox, resolve or reject reports with an explanation, and retain a history of decisions. |
| **Investigation** | Use `/check`, `/history` and `/banlist`; view IP information with permission, GeoIP details when configured, and recorded logout locations. |
| **Native Paper dialogs** | Use report forms, report management, punishment list views and reason editing on Paper 1.21.7+, with inventory/chat interfaces on older Paper and Spigot. |

### Built for your server's rules

* **Flexible jail release:** choose a configured unjail point, the player's previous location, bed, EssentialsX/FoliEssentials spawn, or world spawn.
* **Automated follow-up:** configure punishment actions and warning escalation, with action-bar countdowns for active mute and jail punishments.
* **Custom messages:** MiniMessage, legacy and plain-text formatting, bundled translations including Korean, and defaults for missing translation keys.
* **Integrations:** Discord webhooks, PlaceholderAPI and asynchronous MaxMind GeoIP lookups when a license key is configured.
* **Database choices:** SQLite, MySQL, MariaDB (MySQL driver), PostgreSQL and SQL Server through SyntaxDB, with export, import and migration tools.
* **Network moderation:** server-scoped punishments and proxy bridges; both proxy bridges enforce active network-wide UUID/IP bans from SQL at login and reconcile online players without executing client-originated plugin messages.

### Safer configuration updates

Run `/prx validate` to check configuration and language YAML without modifying the files. `/prx reload` validates first and keeps the working instance running if a checked YAML file is invalid.

Custom language files use bundled defaults for missing keys instead of being rewritten. An invalid language file at startup can fall back to the bundled translation, preserving the original and creating a safety copy. Read more in [Language and YAML safety](docs/WIKI/EN/CONFIGS.md#safe-yaml-and-database-upgrades).

## 📦 Download

Find published versions on **[Hangar](https://hangar.papermc.io/SyntaxDevTeam/PunisherX)**, **[Modrinth](https://modrinth.com/plugin/punisherx)** and **[GitHub Releases](https://github.com/SyntaxDevTeam/PunisherX/releases)**. Development build artifacts are available from successful [build workflow runs](https://github.com/SyntaxDevTeam/PunisherX/actions/workflows/buildexplorer.yml).

Choose the artifact for the platform where it will run:

| Platform | Artifact | Java |
| --- | --- | --- |
| Paper, Folia, Canvas and compatible forks | `PunisherX-Paper-<version>.jar` | 21+; also meet your server's requirement. |
| Spigot | `PunisherX-Spigot-<version>.jar` | 21+; also meet your server's requirement. |
| Velocity 4 | `PunisherX-Velocity-Bridge-<version>.jar` | 25+ |
| BungeeCord | `PunisherX-BungeeCord-Bridge-<version>.jar` | 21+ |

The server editions currently recognize Minecraft **1.20.6**, **1.21–1.21.11**, **26.1–26.3**. Native dialogs require Paper 1.21.7+. The Paper artifact also runs on Folia and Canvas. Startup, `/prx reload` and shutdown were verified on Canvas 26.2 build 994. For a proxy network, install the bridge on the proxy and PunisherX on the backend servers.

## 🚀 Quick start

1. Download the Paper/Folia or Spigot artifact matching your server and place it in `plugins/`.
2. Start the server to generate the configuration and language files. Back up the plugin folder and database before upgrading; see the [administrator guide](docs/WIKI/EN/ADMIN-GUIDE.md).
3. Configure `config.yml` and your database connection. For a network, configure punishment scope and the proxy bridge's database connection as described in the administrator guide.
4. Grant staff the permissions they need. Start with `punisherx.cmd.panel` for panel access; individual actions require their own permissions.
5. Run `/prx validate`, then `/prx reload` after configuration changes. Restart the server when replacing the plugin JAR.

Open `/panel` to investigate a player, `/reports` to review reports, or use `/punish <player> <template>` to apply a configured template.

## 💬 Commands and permissions

| Task | Commands | Access |
| --- | --- | --- |
| Apply punishments | `/ban`, `/banip`, `/mute`, `/warn`, `/kick`, `/jail` | Corresponding `punisherx.cmd.*` nodes. |
| Revoke punishments | `/unban`, `/unmute`, `/unwarn`, `/unjail`, `/clearall` | Corresponding command permissions. |
| Undo a template punishment | `/unpunish <player> <template>` | `punisherx.cmd.unpunish`; reverses the last punishment and its escalation step. |
| Use punishment templates | `/punish <player> <template> (level)` | `punisherx.cmd.punish` |
| Open the moderation panel | `/panel` | `punisherx.cmd.panel` or management access. |
| Submit a player report | `/report (player) (reason)` | Players; no dedicated permission. |
| Read reports | `/reports`, `/reports view <id>`, `/reports history` | `punisherx.see.reports` or report management access. |
| Handle reports | `/reports resolve <id> <explanation>`, `/reports reject <id> <explanation>` | `punisherx.manage.reports` or management access. |
| Validate and reload | `/prx validate`, `/prx reload` | `punisherx.cmd.prx` |
| Edit GUI duration/reason presets | Preset editor in the punishment GUI. | `punisherx.manage` or `punisherx.manage.*` |

For exact syntax, all permission nodes, parent permissions and Spigot dispatch differences, use the **[command reference](docs/WIKI/EN/COMMANDS.md)** and **[permission reference](docs/WIKI/EN/PERMISSIONS.md)**.

Add `--silent` to `/kick` (including `all`), `/jail`, `/warn`, `/mute`, `/ban`, `/banip`,
`/unjail`, `/unwarn`, `/unmute`, `/unban` (players or IPs), `/clearall`, or `/unpunish` to suppress
target chat notifications and staff broadcasts for that invocation. The operator receives a private
confirmation marked as silent; its text can be customized using `silent_success` in each command’s language section.
Errors are still reported to the operator. Kick/ban disconnect screens, punishment enforcement,
history, logs and configured follow-up actions remain active. Follow-up PunisherX punishment
commands inherit `--silent`; messages from other plugins and custom actions follow their own settings.

`/punish <player> <template> [level] [--force] [--silent]` supports both flags, together
or independently, before or after the optional level. `--force` bypasses punishment immunity;
`--silent` suppresses target chat messages and broadcasts for any punishment type in the template,
while retaining a private silent confirmation for the operator. For example:

```text
/punish Steve spam --force --silent
/punish Steve spam 2 --silent --force
/mute Steve --silent 10m Spam
/unban Steve --silent
```

## 📚 Documentation

| Reference | English | Polski |
| --- | --- | --- |
| Administrator guide | [Setup and workflows](docs/WIKI/EN/ADMIN-GUIDE.md) | [Konfiguracja i obsługa](docs/WIKI/PL/ADMIN-GUIDE.md) |
| Player reports | [Player and staff workflow](docs/WIKI/EN/REPORTS.md) | [Zgłoszenia i ich obsługa](docs/WIKI/PL/REPORTS.md) |
| Anti-cheat integration | [Marks and false positives](docs/WIKI/EN/ANTICHEAT-MARKS.md) | [Oznaczenia i fałszywe detekcje](docs/WIKI/PL/ANTICHEAT-MARKS.md) |
| Commands | [Command reference](docs/WIKI/EN/COMMANDS.md) | [Komendy](docs/WIKI/PL/COMMANDS.md) |
| Permissions | [Permission reference](docs/WIKI/EN/PERMISSIONS.md) | [Uprawnienia](docs/WIKI/PL/PERMISSIONS.md) |
| Configuration | [Configuration reference](docs/WIKI/EN/CONFIGS.md) | [Konfiguracja](docs/WIKI/PL/CONFIGS.md) |
| Placeholders | [Placeholder reference](docs/WIKI/EN/PLACEHOLDERS.md) | [Placeholdery](docs/WIKI/PL/PLACEHOLDERS.md) |
| API | [API reference](docs/WIKI/EN/API.md) | [API](docs/WIKI/PL/API.md) |

Additional references: [LuckPerms display names](docs/WIKI/EN/PLACEHOLDERS.md#luckperms-names-in-messages), [language safety](docs/WIKI/EN/CONFIGS.md#safe-yaml-and-database-upgrades), [report workflow](docs/WIKI/EN/REPORTS.md), and the [GitHub Wiki](https://github.com/SyntaxDevTeam/PunisherX/wiki).

## 🛠️ Build from source

Build all server and proxy modules:

```bash
./gradlew clean buildAll
```

Build only one server edition:

```bash
./gradlew :punisherx-paper:build -Ppunisherx.build.modules=paper
./gradlew :punisherx-spigot:build -Ppunisherx.build.modules=spigot
```

Plugin artifacts are written to each module's `build/libs/` directory. Server modules use a Java 21 toolchain; the Velocity bridge uses Java 25.

Release versions are declared in [build.gradle.kts](build.gradle.kts). Dependency and Gradle plugin versions are centralized in [gradle/libs.versions.toml](gradle/libs.versions.toml), which also supplies the Paper and Spigot runtime library manifests.

## 🤝 Support and contributions

Join our **[Discord](https://discord.gg/Zk6mxv7eMh)** for support, or report a reproducible bug through **[GitHub Issues](https://github.com/SyntaxDevTeam/PunisherX/issues)**. Include your plugin version, server platform/version, relevant logs and steps to reproduce.

Contributions, translations and feedback are welcome. PunisherX is released under the **[MIT License](LICENSE)**.

<p align="center">
  <!-- SVG version -->
<a href="https://buymeacoffee.com/syntaxdevteam"><img alt="buymeacoffee-singular" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/donate/buymeacoffee-singular_vector.svg"></a>

</p>
