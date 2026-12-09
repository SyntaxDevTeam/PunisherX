# Changelog

The Velocity and BungeeCord bridges live in the separate [PunisherX-Proxy-Bridge](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge) repository. See its [changelog](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/blob/main/CHANGELOG.md) for their version history.

## [1.9.0] Unreleased

### Functional changes

* **Added Staff Notes — private moderation observations.** [PR #96](https://github.com/SyntaxDevTeam/PunisherX/pull/96)
  * Use `/note add|list|remove` on Paper/Folia and Spigot, or open Staff Notes from the player management panel. Notes record the author, creation time and server of origin. The list is paginated and changes are audited.
  * `punisherx.see.notes` grants read access. `punisherx.manage.notes` grants read, add and remove access. Deletion is scoped to the specified player.
  * Notes accept 3–500 characters, reject control characters and display the text literally. They are separate from punishment history and escalation.
  * Trusted JVM integrations can read notes through the PunisherX API. Database exports and imports include notes, and Paper's UUID migration and rollback support them. Polish and English guides cover commands, permissions, storage and API usage.

* **Added anti-cheat marks and `/unmark`.**
  * All punishment commands on Paper/Folia and Spigot support `--mark` and `--mark=check`. Use `/unmark <player|all> [check]` to reverse marked penalties while preserving audit history.
  * `/unmark pause <check>` persistently suppresses future penalties for that check. `/unmark resume <check>` restores them. Automatic PunisherX penalties inherit the originating mark, and manual punishments are preserved.

* **Added `/unpunish <player> <template> [--silent]`.**
  * Reverses the latest matching template punishment and its escalation step on Paper/Folia and Spigot, including expired or previously revoked punishments. The audited history is preserved. A multi-IP ban counts as one escalation step.

* **Added DiscordSRV public punishment announcements.** [PR #101](https://github.com/SyntaxDevTeam/PunisherX/pull/101), [PR #102](https://github.com/SyntaxDevTeam/PunisherX/pull/102)
  * Announces WARN, MUTE, KICK, BAN, BANIP and JAIL, including template punishments. Removal announcements cover confirmed `/unwarn`, `/unmute`, `/unban` and `/unjail` commands. Automatic expiry, bulk undo and GUI-only removals are outside this scope.
  * Uses the existing DiscordSRV bot and mapped Minecraft chat channel, `global` by default. A separate webhook or token is unnecessary. The administrative Discord webhook operates independently.
  * Respects `--silent`, redacts IP targets and common IP address literals, neutralizes mentions and hides moderator names by default. Reasons and moderator names can be toggled independently.
  * The `integration.discordsrv` section controls chat blocking, announcements, the destination channel, reason and moderator visibility, and which punishment types to announce. Paper/Folia and Spigot include customizable announcement templates in all 12 bundled languages.

* **Added player-specific IP privacy.**
  * Control IP visibility on Paper/Folia and Spigot with `punisherx.privacy.hide_ip`, protected UUID/name lists, a global display switch and an option to require an explicit IP-view permission for operators.
  * The policy covers `/check`, `/history`, online and offline player lists, administrator GUI lists and BANIP identifiers in punishment lists and details. Permission preferences are saved at join and logout for offline display.
  * The configuration panel exposes IP visibility, operator restrictions and protected-player lists. It validates player input and checks permissions when users click controls or submit chat input.

* **Added jail restrictions and online-only sentences.**
  * Configure JAIL chat and command restrictions independently. JAIL can block chat without creating a separate MUTE, and any existing MUTE remains in effect.
  * The optional online-only countdown pauses when the player disconnects and persists across logout and graceful shutdown. Unexpected process termination can lose the logout checkpoint. Back up before downgrading because paused deadlines use a new negative encoding.
  * The configuration panel exposes the chat, command and countdown settings. It checks permissions when users click controls or submit chat input. The countdown mode can be changed once all active jail sentences end.

* **Added report books.**
  * Configurable book interfaces let players submit reports and staff manage them through paginated menus, confirmations, history and existing decision commands. The existing GUI and dialog options remain available. Includes Polish and English messages.

* **Added LuckPerms display names and message placeholders.**
  * Paper/Folia and Spigot support configurable nickname color metadata and separate display layouts for the punished player and the operator.
  * `<player_display>` and `<operator_display>` show the prefix, nickname and suffix. Use `<player_prefix>`, `<operator_prefix>`, `<player_suffix>` and `<operator_suffix>` for individual parts.

* **Added Discord webhook time placeholders.**
  * On Paper/Folia and Spigot, `{t_start}` shows when a punishment was issued. `{t_end}` shows when it ends, and `{time}` shows the time remaining when the webhook is sent. For permanent punishments, the end and remaining-time placeholders use the configured permanent-punishment label.

* **Changed punishment command options and feedback.**
  * Punishment and removal commands support `--silent`, including `kick all`, `/punish`, `/unpunish` and `/clearall`. Silent mode suppresses target chat notifications and staff broadcasts, and the operator gets a private confirmation marked as silent. Errors, disconnect screens, enforcement, history and logs still apply.
  * `/punish` accepts independent `--force` and `--silent` flags for every template punishment type. The flags can appear on either side of the optional level, and configured follow-up PunisherX punishment commands inherit silent mode.
  * Customizable `silent_success` messages are available in all bundled languages. Confirmations include the relevant target, reason, duration and punishment ID where applicable.

* **Changed punishment panel undo.**
  * The panel now opens a paginated list of active punishments. Administrators select and confirm one event to reverse. Cancelling leaves the punishments unchanged. Confirmation and history-audit texts are translated into all bundled languages.

* **Changed command help and panel localization.**
  * `/prx help` covers staff notes, marked punishments, templates, reports and additional administration commands. The `command-help` section in each bundled language file controls the text, command entries, layout and clickable navigation. Added Polish help and preserved `<...>` placeholders. Pagination follows the translated list and handles an empty list.
  * On Paper/Folia and Spigot, the server name in `/panel` comes from `GUI.PunisherMain.serwerInfo.name` in the language file. All 12 bundled languages supply a default, and the name displays without the plugin message prefix.

* **Changed database configuration, backups and migration.**
  * Existing `database.type`, `database.sql.*`, table names and SQLite file paths carry over to SyntaxDB. Added default database ports, a MariaDB alias and the optional `database.sql.jdbc-url` setting.
  * `/prx export` and `/prx import` run off the server thread on Paper/Folia and Spigot. They report start, success and handled errors, and allow one backup operation at a time. Backups cover all PunisherX tables, including reports, decisions, player cache, bridge events and identity migration records.
  * Imports append records in a transaction and roll back if a conflict occurs, such as reimporting the same backup. The importer validates supported INSERT statements and accepts PunisherX backups. Database dumps from tools such as `mysqldump` and `pg_dump` are outside its supported formats.
  * Database-engine migration validates the source, takes a backup, checks row counts, restores generated IDs and rejects populated targets. The configuration changes after a successful transfer. Run migrations during a maintenance window.

* **Removed H2 database support.** Export and transfer existing H2 data to a supported engine before upgrading. Selecting a different database type only changes the connection settings.
* **Removed Bulk Undo from the punishment panel.** The old bulk action was removed when the panel switched to confirmation for individual punishments.

### Technical changes

* **Proxy bridges moved to their own repository.** The Velocity and BungeeCord bridges are developed and released separately in [PunisherX-Proxy-Bridge](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge). This build produces only the Paper/Folia and Spigot editions; `punisherx.build.modules` accepts `paper`, `spigot` and `all`. The bridges read the `punishments` table, so changes to it must stay compatible with them.

* **Canvas support.** The Paper edition uses Folia's region-aware schedulers on Canvas through SyntaxCore `1.5.1-R0.2-SNAPSHOT`. Verified startup with SQLite, `/prx reload` and shutdown on Canvas 26.2 build 994.

* **Message formatting and platform compatibility.**
  * Updated MessageHandler to `1.3.0-R0.4-SNAPSHOT` on Paper/Folia and Spigot. It handles name parsing, component serialization and literal book placeholders while preserving colors, formatting and placeholders in messages, books and player names.
  * One `PunisherX-Paper-*.jar` supports Paper and Folia from Minecraft 1.20.6 through 26.3 and uses the server's Adventure 4 or 5 libraries. On 1.21.7 and later it uses native Minecraft dialogs and the newer login listener. Older supported versions use chat input and the legacy login listener.
  * Spigot uses its own `PunisherX-Spigot-*.jar` and loads one set of Adventure classes. `./gradlew buildAll` produces both server JARs.
  * Verified startup and message formatting on Paper 1.20.6, 1.21.7, 1.21.11, 26.1.2, 26.2 and 26.3, and on Folia 1.20.6, 26.1.2, 26.2 and 26.3. Spigot passed its automated tests and packaging checks.

* **SyntaxDB and backup internals.**
  * SyntaxDB replaces SyntaxCore's database layer on Paper/Folia and Spigot for connection pooling, queries, generated IDs, transactions and schema initialization. Both modules download their database libraries at startup. Gradle checks the packaged artifacts.
  * New MySQL/MariaDB tables use `utf8mb4` and server plugins connect with UTF-8 encoding. Existing table encodings are preserved and may need conversion to store Unicode punishment reasons.
  * Backup files are replaced atomically. Backup operations still process data in memory. Tests cover the commands and a 100,000-record SQLite backup and restore. PostgreSQL and SQL Server backup and restore still need verification before a stable release.

* **Configuration migrations.**
  * Version 168 adds the report book settings. Version 169 adds `privacy.ip.enabled`, `privacy.ip.restrict_operators`, `privacy.ip.hidden_players`, `jail.restrictions.mute`, `jail.restrictions.commands` and `jail.online_time_only`. The 168-to-169 migration backs up the file and preserves administrator settings and existing defaults. `punisherx.view_ip` and `punisherx.privacy.hide_ip` use `default: false`. The display policy retains OP access when operator restrictions are disabled.
  * Version 171 adds the DiscordSRV settings and automatically migrates older files with a backup. Version 172 updates identity settings documentation and migrates existing files with a backup.

* **Integration and history internals.**
  * DiscordSRV remains an optional compile-only dependency. Tests isolate its API and relocated Adventure classes and cover relay cancellation, formatting, silent mode, privacy and configuration.
  * BookManager provides reusable player-bound, single-use menu actions that expire.
  * Template history tracks template identity independently of the reason and records kicks in template ladders. Earlier history still uses reason-based matching.
  * Expanded coverage for database compatibility, backup and import, rollback, commands, runtime dependencies, template flags, private confirmations and identity migration. CI checks the MessageHandler source version.

### Bug fixes

* **Fixed `mute.cmd` missing namespaced and multi-word commands.**
  * Muted players could bypass the private-message block with `/plugin:msg` (for example `/foundationx:msg`) or by typing the label in upper case. Labels are now matched without the namespace and case-insensitively, and entries with several words, such as `p msg`, match the start of the command. `t` is added to the default list for new configurations.

* **Proxy bridge security update.** Paper/Folia and Spigot stopped sending executable punishment messages over the legacy bridge channel. Update the backend and proxy JARs together. [Proxy Bridge upgrade notes](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/blob/main/CHANGELOG.md#120-r01-snapshot--2026-11-11)

* **DiscordSRV chat restrictions.** Active temporary and permanent MUTE penalties and JAIL penalties with chat restrictions now block Minecraft messages before DiscordSRV relays them. The hook uses the existing active-punishment rules and unsubscribes on disable or reload. The hook applies to messages originating in Minecraft.

* **Identity configuration on upgrade and first startup.**
  * Resolves a missing or blank `identity.realm` from the existing database binding. On an unbound database, offline and explicitly trusted-proxy installations seed it from the configured `server` scope, which defaults to `network`. Standalone online mode retains the `online` default.
  * Shared databases keep their realm across backend scopes and restarts. Conflicting explicit realms and incompatible online/offline domains are rejected. Proxy trust still requires explicit configuration. Existing UUIDs and punishment history are preserved.
  * Version 171 files with a blank realm also start without manual edits. Read-only preflight allows automatically resolved realms and reports invalid explicit settings before migration or reload teardown. Regression tests cover legacy and migrated files, shared realms, UUID preservation, scope fallback and identity conflicts.

* **IP privacy and jail settings.**
  * Fixed `/history` bypassing IP privacy, protected-player settings and operator restrictions on Paper/Folia and Spigot. Removed the default OP grant of `punisherx.view_ip` so explicit permission checks work. Permission-provider and group grants remain supported.
  * Redacted BANIP identifiers in ban lists, punishment panels and native Paper details, as well as sender and broadcast placeholders for IP unbans and IP-ban failure reports. The policy also protects an address shared with a known protected player.
  * Saving panel settings invalidates open plugin inventories so IP details from the prior policy are cleared. Setting a jail location preserves the configured radius.

* **GUI compatibility, reload and player heads.**
  * Restored Spigot recognition of Minecraft `26.3` and `26.3.0` and parity with the shared GUI helpers. Tests cover supported versions, reload protection and cross-module version and template parity.
  * Fixed `/panel` losing click handling and inventory protection after reload. Reload preserves Triumph GUI's one-time listeners and SyntaxCore lifecycle listeners, invalidates old callbacks and closes only plugin menus. Listener, service and repeating-task cleanup now uses the active database handler after reinitialization.
  * Fixed Mojang profile lookups and replaced direct skull owners and name-based GUI profiles with shared, cached skin binding for online and offline players, administrators, report targets, active punishments, bans and jail entries. Lookups are asynchronous and use default heads for missing textures. Late updates preserve item descriptions and skip obsolete menus. An architecture check covers both server editions.

* **Template escalation and punishment commands.**
  * Template preview now uses the same counter as `/punish`, excluding undone entries and unrelated templates with the same reason. History shows who reversed a punishment and when.
  * Panel Undo reverses the selected event and its escalation contribution atomically, preserves audited history and rejects stale selections. A multi-IP template ban is reversed as one event.
  * Changed the bundled Spigot `AltAccountAbuse` third escalation step from `90d` to a permanent ban to match Paper. Existing server-defined templates are preserved.
  * Fixed the missing `<warn_no>` value in warning messages, broadcasts and GUI actions on Paper/Folia and Spigot.
  * On Paper/Folia, `/punish` and `/punish <player>` show configured, localized usage to authorized senders. On Paper/Folia and Spigot, template suggestions match case-insensitively, escape names that require quotes, and suggest configured levels and unused flags.

* **Punishment data and database recovery.**
  * Failed `/banip` writes no longer create permanent vanilla IP bans. Direct and template IP bans record history only for persisted addresses. Partial failures report saved and failed addresses separately, with follow-up actions reserved for successful operations.
  * Expiry cleanup removes the expired record by ID, preserving newer active punishments of the same type. Fixed pagination for tied timestamps and corrected row-count and server-scope checks when deleting punishments or editing history reasons.
  * Player data and report or decision deletions now use transactions to prevent partial cleanup and orphaned records.
  * Improved database startup error reporting and cleanup. Failed schema initialization leaves the database unavailable, and punishment checks skip it until it is ready.

* **Message compatibility.** Fixed Spigot Adventure 5 component conversion while preserving text, colors, hover text and clickable commands. Improved kick and ban disconnect formatting across bundled translations.

## [1.8.0] - 2026-10-08

PunisherX takes a major step forward in everyday moderation: a native Spigot edition, a complete report workflow, faster access to punishment templates, and safer configuration handling. This update brings together the changes on `main` since 1.7.2.

### Functional changes:

* **Added a native Spigot edition.** PunisherX now has a dedicated Spigot implementation with its own command registration, scheduler and library loader, alongside the Paper/Folia edition.
* **Expanded player reports into a complete moderation workflow.** Players can submit reports through `/report`, a GUI, or a native Paper form. Staff can browse open reports, inspect details, resolve or reject them with a reason, and review previous decisions through `/reports`.
* Added persistent report decisions, including the handling administrator, explanation and time. Servers sharing the same database can access the same reports and their history.
* Added protection against reporting yourself, invalid reasons and duplicate open reports against the same player. The number of open reports per reporter is configurable through `reports.max-open-per-reporter` (default: `3`).
* Added separate permissions for reading reports and handling decisions: `punisherx.see.reports` and `punisherx.manage.reports`.
* **Added native dialogs on Paper 1.21.7+.** Report submission and management, punishment lists in `/banlist`, `/history` and `/check`, and reason editing through `/change-reason` can use the native interface. Older Paper versions and Spigot retain inventory or chat interfaces; dialogs can be disabled in the configuration.
* **Expanded the `/panel` moderation interface.** Added player search, more detailed punishment browsing and permission checks for player actions.
* Added quick punishments from `punish-templates.yml` directly in the player GUI, including a preview of the next escalation level based on punishment history.
* Added a live GUI editor for punishment duration and reason presets. Administrators can add, edit and remove presets without manually editing `config.yml`; changes are saved for future use.
* Improved the offline player list: players known to the server are included even without an IP cache entry, the newest records are selected, and recently active players appear first by default.
* Added logout location tracking. The panel can display the position captured when a player disconnects, with saved locations retained across server restarts.
* Added configurable command aliases and improved command suggestions to match the entered text and relevant player lists.
* Added Korean language resources for punishment and report messages.
* Extended the recognized Minecraft versions to include **26.2** and **26.3**.

### Configuration and language safety:

* **Added `/prx validate` and `/punisherx validate`.** Administrators can check configuration and language YAML files without changing them.
* Added validation before startup and `/prx reload`. If a checked YAML file is invalid, reload stops before dismantling the working plugin instance, and the invalid files are reported.
* Missing language keys now use bundled defaults in memory instead of rewriting the administrator's language file.
* Invalid language YAML at startup can fall back to the bundled translation. The original file is preserved, with a timestamped safety copy under `lang/backups/`.
* Disabled the old language version migration mechanism to avoid automatic rewriting of custom translations.

### Technical changes:

* Reorganized Paper and Spigot into separate Gradle modules with selectable builds. Both server modules target Java 21.
* Replaced the previous inventory GUI implementation with **Triumph GUI** in both server editions.
* Added player-aware scheduling for GUI updates and interactions, improving compatibility with Folia's region threading model.
* Added a controlled `OFFLINE UUID -> PREMIUM UUID` migration service on Paper for integration with AuthGatewayX. It covers punishments, punishment history, reports, bridge targets, IP cache and jail cache, with migration journals, backups and rollback support.
* Added namespaced world keys to jail and unjail locations while retaining compatibility with existing world names and older jail cache entries.
* Improved database schema checks, including SQLite column detection and PostgreSQL handling for server-scoped punishments.
* Added library diagnostics and runtime dependency checks, and improved runtime library loading.
* Updated FastStats integration and added migration of its configuration.
* Centralized dependency versions in a Gradle version catalog and updated Kotlin, Gradle, platform APIs and runtime libraries.
* Expanded automated coverage for bundled translations, world compatibility, scheduling, UUID migration and logout location persistence, with CI checks for MessageHandler integration.
* Added English and Polish administrator guides, plus documentation for reports, UUID migration and language safety.

### Bug fixes:

* **Fixed stale player cache data after repeated logins.** Existing UUID/IP entries now refresh instead of retaining the original visit date.
* Fixed `/cache` selecting older player entries instead of the latest available records.
* Fixed missing offline players and unavailable last logout locations in the moderation panel.
* Fixed unsafe reload behavior when configuration files contain invalid YAML, and made Paper shutdown safe after startup validation fails.
* Fixed language fallback initialization on Paper and Spigot, and Spigot component conversion in validation messages.
* Corrected UUID handling in ban and jail list interfaces.
* Improved multiline kick messages and resolved an Adventure library version conflict.
* Adjusted chat listener priority and cancellation handling for better interaction with other chat plugins.
* Improved GeoIP license-key validation and database preparation error handling, with contributions from **@d0ddn**.
* Improved SQLite schema queries based on work by **@d0ddn**.
* Improved Discord webhook delivery diagnostics and added punishment start and end times to embed fields.

## [1.7.2] - 2026-04-11
## Changelog
### Functional changes:
* Added support for Minecraft 26.1.2
* A new revolutionary statistics system, FastStats, has been added

## [1.7.1] - 2026-04-10
* Added backward compatibility with Java and Minecraft

## [1.7.0] - 2026-04-06
## Changelog
### Functional changes:
* Added support for Minecraft 26.1-26.1.1
* Requires Java 25 or higher

### Technical changes:
* Added FoliaRunnable class
* Refactored VersionChecker to use SemanticVersion for supported versions and add unit tests
* Updated broadcastUnban method to include command sender name
* Experimental elements will now remain only in developer versions to avoid confusing users.
    * ~~Added support for DscBridgeAPI (experimental)~~
    * ~~The moderation panel's functionality has been expanded~~
    * ~~Added support for allowed roles and channels~~
    * ~~Move DscBridge slash/embed template settings to config~~
    * ~~Minor fixes + DscBridgeAPI version update~~
* Updated all dependencies and libraries

### Bug fixes:
* HOTFIX: Resolve Folia thread safety issues for chunk access **by @technot80**
    * Fixes IllegalStateException when loading chunks on non-main thread.
* HOTFIX: Avoid global scheduler hop in Folia join handling
* FIX: Fixed Folia async scheduling
* FIX: Fixed duplicate PlaceholderAPI hook log
* FIX: Fixed annoying no loading messages notifications for GUI
* Minor fixes and updates



## [1.6.2] - 2026-03-09
### Technical changes:
* Added support for the new version numbering system for Minecraft.
* Updated all dependencies and libraries

### Bug fixes:
* Fixed duplicate player unban messages
* Resolved Folia thread safety issues for chunk access by @technot80
* Avoid global scheduler hop in Folia join handling
* 

## [1.6.1] - 2026-01-30
### Functional changes
* Added 2 new placeholders `punishment_history_list` and `active_punishments_list`
* Added support for /reload and /minecraft:reload commands
* Added customization for Discord Webhook ([#62](https://github.com/SyntaxDevTeam/PunisherX/issues/62))
```YAML
# Discord webhook settings.
webhook:
  discord:
    enabled: false
    url: "YOUR_WEBHOOK_URL_HERE"
    username: ""
    avatar-url: "" # URL, Minecraft nick/UUID (mc-heads), or base64 PNG data
    colors:
      # Accepts integers (Discord decimal), hex with #/0x, or common names like red/orange/blue/black/white.
      ban: 9447935
      mute: 15158332
      warn: 16753920
      kick: 16776960
      jail: 9447935
      default: 8421504
    embed:
      title: "Event Title"
      description: "Administrator {operator} {type} {player} for {reason} for {time}"
      url: "https://example.com"
      timestamp: "" # ISO-8601 or "now" for current time
      thumbnail-url: "" # URL, Minecraft nick/UUID, or base64 PNG data
      image-url: "" # URL, Minecraft nick/UUID, or base64 PNG data
      author:
        name: "Author Name"
        icon-url: "" # URL, Minecraft nick/UUID, or base64 PNG data
      footer:
        text: "Footer text"
        icon-url: "" # URL, Minecraft nick/UUID, or base64 PNG data
      fields:
        - name: "Player"
          value: "{player}"
          inline: true
        - name: "Operator"
          value: "{operator}"
          inline: true
        - name: "Type"
          value: "{type}"
          inline: true
        - name: "Reason"
          value: "{reason}"
          inline: false
        - name: "Time"
          value: "{time}"
          inline: true
        - name: "ID"
          value: "{id}"
          inline: true
```
* Added basics placeholders to Discord webhooks
* Added penalty ID to notification message
* Added server-scoped punishment filtering - full support
```YAML
# If your server is on a server network, such as Velocity,
# set the mode name to associate any penalties issued with that specific server.
# This means that a penalty received on a server like Survival will not be applied to games like SkyBlock, etc.
# The default setting is "network" and means that the penalty received will apply to all servers on the network.
server: "network"
```

### Technical changes:
* Added LeavesMC support
* Added the ability to restore cache entries for jail from the database.
* Added backup for MC-Head without access
* Refactor duplicated code in command files
* Added protection against unfinished database connection
* Fixed `addPunishment` argument in DatabaseHandler
* Updated all dependencies and libraries

### Bug fixes:
* **HOTFIX: Fixed jail system unjailing issue ([#65](https://github.com/SyntaxDevTeam/PunisherX/issues/65))**
* **HOTFIX: Fixed warning limit configuration ([#66](https://github.com/SyntaxDevTeam/PunisherX/issues/66))**
* **HOTFIX: Fixed IllegalStateException error**
* HOTFIX: Fixed unexpected error on `/prx reload`
* HOTFIX: Fixed issue with command re-registration after `/prx reload`
* HOTFIX: Fixed `/prx reload` command on Folia
* HOTFIX: Fixed webhook<->permissions correlations
* Fixed argument suggestions for punishes commands
* Fixed permission key for panel command access
### Experimental:
* Access to experimental commands has been completely removed until further work is done.

## [1.6.0] - 2025-12-08
### Functional changes:
- [x] Added full support for Minecraft 1.21.11.
- [x] Extended configuration for releasing players after a sentence.
    * `/setspawn` was replaced with `/setunjail` to avoid conflicts with EssentialsX, FoliEssentials, and similar plugins.
    * `config.yml` now lets you choose one of five spawn modes:
      1. `unjail` – coordinates defined in `unjail_location` (via `/setunjail`).
      2. `last_location` – the player position before receiving the punishment.
      3. `bed` – the player's last bed.
      4. `essx` – spawn point from EssentialsX/FoliEssentials (`/setspawn`).
      5. `world` – the default world spawn (`/setworldspawn`).
    * New configuration layout:
      ```YAML
      unjail:
          unjail_location:
              world: "world"
              x: 0.0
              y: 64.0
              z: 0.0
              yaw: 0.0
              pitch: 0.0
          spawn_type_select:
              set: unjail
      ```
- [x] Expanded automatic actions that can run when a punishment ends.
  - `/warn` now executes commands based on the warning count:
    ```YAML
    actions:
      kicked:
      - "eco take {player} 1000"
      mute:
      - "eco take {player} 500"
      warn:
        count:
          3:  "kick {player} You have received your 3rd warning."
          4:  "ban {player} 30m You have received your 4th warning."
          5:  "ban {player} 5h You have received your 5th warning."
          6:  "ban {player} 7d You have received your 6th warning."
          7:  "ban {player} 30d You have received your {warn_no}th warning."
          10: "ban {player} You have received your 10th warning."
    ```
- [x] Added an action-bar countdown for active punishments (mute/jail) with configurable settings:
    ```YAML
    notifications:
      punishment_bar:
        # Show the countdown in the action bar.
        enabled: true
        # Update frequency (20 ticks = 1 second).
        period_ticks: 20
    ```
- [x] Protected `ModernLoginListener.onPreLogin` from overwriting whitelist decisions.
- [x] Improved compatibility with Folia forks.
- [x] Added a new language file translated by Not QauT (https://github.com/vQauT).
- [x] Moved heavy operations off the main thread:
  - GeoIP lookups are now async.
  - `PunishmentChecker` performs async queries.
  - Folia reload runs in an async task.
- [x] Added new API methods.
- [x] Introduced a diagnostic command.
- [x] Version 1.6.0 debuts an automatic `config.yml` migration system:
  - The plugin checks the config version on startup and upgrades it if needed.
  - Custom administrator values are preserved.
  - Missing options are added with defaults, and deprecated ones are removed.
  - **Note:** a backup of the original config is created automatically before any change.

### Technical changes:
- [x] `DatabaseHandler` now targets SyntaxCore 1.2.5-SNAPSHOT.
  - Supports asynchronous database operations.
  - Improved error handling and logging.
  - Optimized queries to reduce overhead.
  - Added MSSQL support.
- [x] Added a server-type detection utility.
- [x] Migrated to the standalone `pl.syntaxdevteam:messageHandler` component.
- [x] Centralized the warning system into a dedicated class.
- [x] Implemented shared platform components and a safe teleport service.
- [x] Extracted material logic into its own class.
- [x] Punishment commands now rely on placeholders and execute configured actions.
- [x] Libraries and dependencies updated to the latest versions.

### Bug fixes:
- [x] **HOTFIX:** fixed argument suggestions for all commands.
- [x] **HOTFIX:** corrected the usage message for `/setunjail`.
- [x] **HOTFIX:** resolved teleport logic issues and unsafe destination handling.
- [x] **HOTFIX:** removed a critical `/whitelist` issue (duplicate `event.allow()` in `ModernLoginListener`).
- [x] **HOTFIX:** repaired H2 database connections.
- [x] **HOTFIX:** fixed a bug that removed a mute too early.
- [x] Eliminated an occasional unknown registry key error.
- [x] Fixed sporadic plugin library loading problems.
- [x] Removed duplicate entries for online/offline players in the GUI.
- [x] Corrected IP and geolocation displays.
- [x] Solved Folia vs. Paper API dependency conflicts.
- [x] Fixed `UninitializedPropertyAccessException` during reload.

### Experimental (testing phase):
- [x] Added a graphical interface for managing punishments (kick, ban, mute, etc.).
    - Data is loaded asynchronously to avoid GUI-induced lag.
    - Includes a player nickname search.
    - Supports sorting by online/offline/punishment status.

## [1.5.2] - 2025-11-07
### Changes:
* HOTFIX: Fixed critical error loading plugin libraries
* HOTFIX: Fixed a major whitelist conflict bug
    * Added additional security measures in ModernLoginListener.onPreLogin in case of overriding whitelist decisions
* Fixed logic errors for teleportation
    * Corrections have been made for further development for 1.6.0

## [1.5.1] - 2025-10-09

### Changes:
* Added support for 1.21.10
* Libraries and dependencies updated to the latest versions.


## [1.5.0] - 2025-10-04

### Functional changes:
- [x] **Added support for the latest version 1.21.9**
    * Added version compatibility management
    * Added appropriate checks and methods to maintain compatibility between Minecraft versions 1.20.6 and 1.21.9
- [x] **Updated placeholder formatting in language files (messages_xx.yml)** Changed from `{}` to `<>`
    - Twice the messaging performance by using the built-in TagResolver for the MiniMessage format
    - **Attention!** Due to the use of the MiniMessage format for Placeholders, it is necessary to work with the previous version of the language files.

      After starting the server, the following commands are required:
        * `/langfix` - for a quick update to the new version of the messages_xx.yml file
        * `/prx reload` or restart the server to reload the correct placeholders
        * You can also skip the previous steps and simply delete the `lang` folder from the PunisherX directory. The plugin will generate a default file with the latest version.
      > Using `/prx reload` does not guarantee reloading messages downloaded "permanently" at plugin startup

      > Never use `/reload` commands to attempt to reload a plugin. This can cause serious performance issues for the plugin and the entire server.
- [x] Added "all" argument for use instead of player name in `/kick` command to kick all players at once.
- [x] The config.yml file has been rebuilt to be more intuitive and adapted to the latest improvements.
- [x] Added the ability to set an alias for the setspawn command
- [x] Full integration with the getSmartMessage method providing greater flexibility in notification settings for kick, mute, ban, jail, etc. commands.

  Usage example in messages_en.yml:
    ```YAML
   broadcast: "<dark_gray>Player <gray><player></gray> was jailed for <gray><reason></gray> for <gray><time></gray></dark_gray>"
    ```
  lub
    ```YAML
       broadcast:
          - "<dark_gray>*************** Your Server Name *************** </dark_gray>"
          - ""
          - "<red>   Player <white><player></white> was jailed</red>"
          - "   Reason: <white><reason></white>"
          - "   Duration: <white><time></white>"
          - ""
          - "<dark_gray>*************************************************** </dark_gray>"
    ```
- [x] Restored functionality for "auto-download"
    * Added search for the latest version in several locations.
    * Added the ability to set where to search for and download the latest plugin version.

  New settings structure in config.yml:
  ```YAML
  update:
    check-for-updates: true
    auto-download: false
    hangar: true
    github: true
    modrinth: true 
  ```
- [x] Player cache data can now be stored in the database.
    - Settings have been added to config.
  ```YAML
  playerCache:
    # Choose where player IP information is stored: "file" or "database"
    storage: "file"
  ```
- [x] Improved handling of teleporting to and from prison.
    - Added a check to ensure the destination is safe, and the entire process is fully asynchronous.
- [x] Added support for UK, IT and PT languages

### Technical changes:
- [x] Redesigned `/banip` command handling logic (improved performance and efficiency)
- [x] Added plugin initialization in a separate class to improve code clarity and performance
- [x] Improved plugin reload logic for the `/prx reload` command
- [x] Refactored PlayerJoinEvent handling and minor corrections
- [x] Optimized login checks with asynchronous UUID cache
- [x] Improved handling of teleporting to and from prison.
    - Added a check to ensure the destination is safe, and the entire process is fully asynchronous.
- [x] Refactored UUIDManager usage to Paper/Bukkit
- [x] HOTFIX: "Failed to decrypt data" error
- [x] HOTFIX: `/prx checkupdates` command not working
- [x] HOTFIX: Fixed teleportation logic in jail commands
- [x] HOTFIX: Fixed teleportation after jail sentence
- [x] HOTFIX: Fixed a critical bug that blocked penalty escalations after using `/warn`
- [x] FIXED: "The player had access to commands despite his prison sentence."
- [x] FIXED: Fixed duplicate player exit messages on UNJAIL
- [x] Updated all dependencies and libraries to their latest versions
- [x] Many minor and major code fixes to improve plugin performance.

### Other changes:
* Update actions/checkout action to v5 by @renovate[bot] in [#39](https://github.com/SyntaxDevTeam/PunisherX/pull/39)
* Update dependency gradle to v9 by @renovate[bot] in [#40](https://github.com/SyntaxDevTeam/PunisherX/pull/40)
* Update gradle/actions action to v5 by @renovate[bot] in [#42](https://github.com/SyntaxDevTeam/PunisherX/pull/42)

### In testing phase (experimental – full functionality in a future version):
- [x] Added GUI for managing players and punishments (kick, ban, mute, etc.
    - Asynchronous data downloads minimize latency.
    - Ability to search for players by nickname.
    - Ability to sort players (online, offline, banned, muted, etc.).
- [x] The DatabaseHandler class has been adapted to use the latest version of the SyntaxCore 1.2.5-SNAPSHOT authoring library.
    - Added support for asynchronous database operations to minimize server lag.
    - Improved error handling and logging for better debugging and maintenance.
    - Optimized database queries for better performance and efficiency.
    - Added support MSSQL database type
- [x] Added migrateDatabase method
    * **(Highly experimental)** Added the ability to migrate from one database type to another `prx migrateDatabase <from> <to>`. Supported types: `sqlite`, `mysql`, `mariadb`, `postgresql`, `mssql`

      Example:
      ```LOG
      /prx migrateDatabase sqlite mysql
      ```

## [1.4.3] - 2025-07-19
## Technical changes:
* Added support for version 1.21.8
* Added support for Folia to JAIL related methods
* Improved the permissions system and eliminated minor bugs
* Updated dependencies and libraries

## [1.4.2-HOTFIX] - 2025-07-16
**HOTFIX**: Typo in permission logic for banip command

## [1.4.2-SNAPSHOT] - 2025-07-10
## Functional changes
* Added support for version 1.21.7
* Added Russian translation (thanks to [marat2509](https://github.com/marat2509))
* Changed message for muted players (remaining penalty time)
```YAML
mute:
  mute_info_message: "<red>You're trying to speak but you're still muted for {time}</red>"
```

## Technical changes:
* **HOTFIX**: Tightening the permissions system
    * Fixed a logical error with permission checking
* Improved logic when failing to ban a player
* Added support for version 1.21.7
    * Listener registration based on the appropriate server version for backward compatibility
    * Added methods to check the minimum server version
    * Dropped PlayerLoginEvent usage for servers from 1.21.7
* Added information about support or lack thereof for a given server version

## [1.4.1] - 2025-06-24
* Added support for version 1.21.6
* Fixed a logical error in permissions checking.
* Updated libraries and dependencies

## [1.4.0] - 2025-06-06
### Functional Changes:
* Added support for version 1.21.5
* Updated information about available commands (`/prx help`)
* Added NL language. Thanks to _**LegacyHeaven**_
* Added ability to set up a Webhook for Discord

Config e.g.:
```YAML
webhook:
  discord:
    enabled: false
    url: "YOUR_WEBHOOK_URL_HERE"
```
* Added PunisherXAPI version 1.0-Beta - more info in [Wiki](https://github.com/SyntaxDevTeam/PunisherX/wiki/API)
* Added placeholders for mute, warn and jail penalty times
    * From now on, the following placeholders are available:
        * `%prx_mute_remaining_time%`
        * `%prx_warn_remaining_time%`
        * `%prx_jail_remaining_time%`
        * `%prx_total_active_punishments%`
        * `%prx_total_punishments%`

    * Additionally, in the language file in the placeholders category, you can set any format in which they will be displayed.

For example:
```YAML
placeholders:
  mute_remaining_time: "<gray>Muted until: <gold>"
  warn_remaining_time: "<gray>Warning valid until: <gold>"
  jail_remaining_time: "<gray>Jail time remaining: <gold>"
  total_punishments: "<gray>Total punishments: <gold>"
  total_active_punishments: "<gray>Total active punishments: <gold>"
```
* Corrected the syntax of the /setjail command which now looks like this: `/setjail <radius>`

Include this in your language file so that it looks correct, e.g.:
```YAML
setjail:
  usage: "Correct usage is: <gold>/setjail <radius></gold>"
```
* Teleporting the player on login when offline "jail" has expired
    * Teleportation location to be set in config file
* Added `/setspawn` command for more convenient respawn location setting after serving a prison sentence
* Added information about the new version in the chat
* All libraries, dependencies, and Kotlin and Gradle themselves have been updated to the latest versions

### Fixed:
* Fixed the problem with the error Integer value is too big for SQLite
* Hotfix for removing active warnings
* Hotfix: [Issue Closes #34](https://github.com/SyntaxDevTeam/PunisherX/issues/34)

### Technical changes:
* Changed maximumPoolSize settings for MySQL connections
* Added helper methods for setting spawn location after prison sentence
* Replacing ConcurrentHashMap with the efficient and optimal Caffeine cache library
* Added centralized class to manage all permissions in the plugin - change of permission system
    * From now on, the plugin switches to permissions according to the `plugin.type.type.parameter` standard, e.g. `punisherx.cmd.ban`
    * Backward compatibility has been ensured with simultaneous information about the need to update permissions on your server
* Added getSmartMessage method to handle multi-line messages for Broadcast

For example::
```YAML
jail:
  broadcast: "<dark_gray>Player <gray>{player}</gray> has been jailed for <gray>{reason}</gray> for <gray>{time}</gray></dark_gray>"
    # Alternatively, you can use the message format below if you wish to further emphasize this message
    # broadcast:
    #- "<dark_gray>*************** Your Server Name *************** </dark_gray>"
    #- ""
    #- "<red>   Player <white>{player}</white> has been locked up</red>"
    #- "   Reason: <white>{reason}</white>"
    #- "   Duration: <white>{time}</white>"
    #- ""
  #- "<dark_gray>*************************************************** </dark_gray>"
```

## [1.3.3-HOTFIX] - 2025-03-12
### Functional Changes:
HOTFIX Missing entries entries in language files.

## [1.3.3] - 2025-03-11
### Functional Changes:
* **Hotfix incorrectly generated UUID**
* Added new command `/banlist` (perm: `punisherx.banlist`)
* Rebuilding the unban command logic and improving specific messages
* Update all necessary libraries
* Added CommandLogger class
* Updated kotlin and gradle versions
* Updated all dependencies and classes to their latest versions for greater stability and performance.


## [1.3.2] - 2025-02-02
### Functional Changes:

* Significantly improved error handling for GeoIP checking
* Geolocation display logic has been improved
* Added several helper methods to handle different types of formatting
* Added full conversion of text formatting to MiniMessage
* Added missing entries in lang file
* Improved internal messaging
* Fixed issue with displaying results in console in check and history command
* **Moved the responsibility of handling Minimessage formatting to a plugin**
* Minor fixes + added more debug logs


## [1.3.1-SNAPSHOT] - 2025-02-02
### Functional Changes:
* Hotfix for all errors related to missing entries in the language file for commands.
* Significantly improved permission handling for commands and their auto-completion.
* **Downgrade config file synchronization method while critical bug is resolved**
* Numerous performance improvements.
* Added several missing minor entries in the language file.
* Various bug fixes, both minor and major

### Technical Changes:
Update all dependency


## [1.3.0] - 2024-12-23
### Functional Changes:
* New command: `/jail <player> (time) <reason>` - Allows administrators to jail a player in a specified location in the config.yml for a set duration.
    * Utilized cache system for player checks (performance improvement)
    * Minimized database connections (performance improvement)
* New command: `/unjail <player>` - Counterpart to the `jail` command. Instantly releases a player from jail, teleporting them to "World Spawn".
* New command: `/setjail radius <radius>` - Sets the jail area with a specified radius. Simply stand at the desired location and use the command to designate the jail area. This simplifies the process, avoiding tedious config settings.
* Added `--force` argument for `ban`, `jail`, `mute` commands to provide additional security. Just add it at the end of the command, e.g., `/ban player reason --force`, to execute the command even on `OP` or with `bypass` permission in case of server abuse.

### Folia server support
* Chunk loading before teleportation as per Folia documentation
* Asynchronous teleportation as per Folia documentation for all cases related to `jail` and `unjail` commands.

### Purpur server support
* Resolved occasional class conflicts between the plugin and Purpur engine in the plugin update system.

### Fixed
* Resolved minor issues related to the punishment system to enhance stability.
* Simulated and fixed all potential issues where players were not correctly teleported to the jail location under various circumstances.
* Simulated and resolved issues with detecting if a jailed player left the designated area to ensure the system's functionality.

### Technical Changes:
* Significantly reduced cache memory usage required for the plugin while improving performance.
    * Improved code structure for better performance and maintenance.
    * Implemented DRY principle for all classes.
    * Reduced the number of single-use variables to almost zero.
* Updated dependency gradle to v8.12.


## [1.2.2] - 2024-12-15
### Added
- Ability to publish on Hangar using Gradle for faster plugin update releases.
- Changelog support.

### Fixed
- Minor bug fixes in the punishment system.

### In Progress
- Work is underway on new command `/jail`. Stay tuned for updates in future releases!

## [1.2.1] - 2024-12-14
### Functional Changes:
- (**New!**) Added automatic completion of missing entries in the language file. From now on, any new entries in the messages.yml file will be added automatically.
- (New!) Added automatic completion of missing entries in the config.yml file. From now on, any new entries in the configuration file will be added automatically.
- Added compatibility with Minecraft version **1.21.4**.
- Various bug fixes, both minor and major.

### Fixes
- Fixed a major issue with SQLite handling. The database file locking error [SQLITE_BUSY] has been resolved.
- Fixed minor initialization bugs.

### Technical Changes:
- Improved event handling logic to avoid potential conflicts and streamline logging.
- Improved the structure and clarity of the main plugin class.
- Changed to dependency gradleup to 9.0.0-beta4
- Updated all librarieses version

## [1.2.0] - 2024-12-04
### Functional Changes:
- Database support has been rewritten. Significant performance improvement!
    - The following database types are now supported: MariaDB/MySQL, SQLite, H2, PostgreSQL
- Added new command `/clearall <player>`
- Added suggestions to command arguments
- Updated comments in config file
- Change the display style for some commands to be more user-friendly
- Improved UUID reading class
    - Added alternative API
- Improved the logs to make them more understandable

### Fixes:
- HOTFIX: Resolve conflicts in AsyncChatEvent handling between plugins
- Various bug fixes, both minor and major

### Additions:
- Added logging of blocked player messages with Mute
- Added appropriate messages in the language file.
    - **Very important! Remove your language file from the plugin folder in the lang directory or add the missing entry. You can find it here**

### Technical Changes:
- Dependency management has been reorganized
- Changed to dependency gradleup to 9.0.0-beta2
- Update plugin org.jetbrains.kotlin.jvmto v2.1.0
- Updated all libraries to the latest versions
- Directory reorganization adapted to SyntaxDevTeam standards
- Move part of the logic inside the classes
- Separate classes into individual files

## [1.1.1] - 2024-10-26
### Fix
- Hotfix classpath to loader!

### Update
- Update dependency org.mariadb.jdbc:mariadb-java-client to v3.5.0
- Update dependency org.yaml:snakeyaml to v2.3

## [1.1.0] - 2024-10-25
### Changes and improvements:
- Very likely compatibility with versions 1.21.2/3
- Significant weight reduction
- Loader usage (Maven Library Resolver)
- Minor corrections to the version display command
- Reorganization of packages
- Added compatibility with Leaves (fork of Paper)
- Hotfix "java.lang.NoSuchMethodError: 'java.nio.file.attribute.FileTime org.apache.commons.io.file.attribute.FileTimes.fromUnixTime(long)'" error
- Replaced dependencies org.apache.commons to org.apache.ant
- Change obsolete json-simple to Gson
- Updated all dependencies
- Updated dependency gradle to v8.10.2
- Latest Kotlin 2.1.0-Beta2 used

## [1.0.0] - 2024-09-15
### Release
- Full release 1.0
