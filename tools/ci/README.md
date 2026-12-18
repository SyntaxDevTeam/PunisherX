# SyntaxDevTeam CI contract

The same contract applies to CleanerX, PunisherX, PunisherX-Proxy-Bridge, GraveDiggerX, LoginCoreX and PlotsX.

- Every branch push and pull request builds and verifies all distributable modules. Existing project-specific tests remain mandatory.
- If a module version contains `SNAPSHOT` (case-insensitive), every push of that version uses channel `snapshot`. No version bump, special commit message or manually created tag is required.
- All other versions use channel `dev`. CI never chooses channel `release`, including for versions without a suffix. Stable publishing and external portal distribution belong to miniPORTAL.
- Pull requests and manual workflow runs validate candidates without publishing them.
- Distribution names are `Plugin-Platform-Version[-Revision]-SNAPSHOT.jar`. Bridge artifacts use `PunisherXBridge-Platform-Version.jar`. Build identifiers are metadata, not modifications to the plugin version.

## Build and verification

`products.json` defines an exact Gradle project, distribution path, artifact name and supported-version source for each product. A missing distribution or unresolved version stops the pipeline. CI stages only the exact expected archive, never the largest/newest arbitrary JAR. `manifest.json` records its SHA-256, size, version and channel.

Snapshot candidates run on every explicitly declared primary Paper/Spigot version in `SUPPORTED_VERSIONS`. The original bytes are used on every runtime; CI does not silently recompile a different binary to make a compatibility test pass. This intentionally detects NMS binaries that cannot support their advertised version set (especially LoginCoreX). Such a failure must be resolved by version-specific distribution support or a corrected compatibility declaration before publication.

When a Paper descriptor declares `folia-supported: true`, the matrix additionally tests every declared Minecraft version for which Folia publishes a build. Folia has no distribution for every Minecraft patch; `coverage.json` records the actual required cells. No available overlapping Folia version is an error. Paper versions with no official distribution are listed in coverage.json under unavailable and excluded from published game_versions; CI never claims those cells passed. At least one real primary distribution is required. Spigot version endpoints can also be aliases: CI reads the Minecraft version from the official BuildData info.json at the commit returned by the version endpoint. Aliases are recorded as unavailable and excluded from published game_versions, while their actual versions are tested separately if declared. Unknown/new refs still require exact runtime testing; a wrong-version JAR is rejected. A failed available Paper/Spigot runtime blocks publishing instead of falling back to another version. A descriptor without Folia support is not silently advertised as Folia-compatible.

Velocity tests the API version in the version catalog. BungeeCord tests the current official successful Jenkins distribution and records the exact build/hash, since Jenkins does not offer a distribution per supported Minecraft version. These are proxy lifecycle tests, not a claim that every backend protocol or player handshake was tested.

Each disposable server/proxy loads a separate Java probe. It checks plugin enablement and initialized plugin-specific services (filter/API, punishment database/API, graves manager, plots API, authentication message handler, proxy authentication API or bridge database). It then stops cleanly and repeats the checks after a restart using the same data folder. PunisherX bridge jobs receive an isolated MySQL service. Servers bind localhost. LoginCoreX Paper uses its required standalone authentication mode (`online-mode=false`) only on the disposable localhost fixture; other runtimes retain online authentication. No production service or player data is used.

This is the first SyntaxLab lifecycle/compatibility gate. It complements, rather than replaces, existing unit, database and protocol tests. It does not simulate real premium logins, players, inventory GUIs, complete punishment flows or the optional two-player PlotsX acceptance harness. The PlotsX acceptance artifacts continue to compile in the existing verification stage.

Runtime failures, unavailable distributions, missing probes, timeouts, classloader errors and unclean shutdowns block publication. Logs and JSON reports are uploaded even on failure. Local tests: `python3 -m unittest discover -s tools/ci -p 'test_*.py' -v`.

## Local verification before pushing

Use Python 3.11 or newer. The script discovers installed JDKs from `JAVA_HOME`, `PATH`, `/usr/lib/jvm` and IntelliJ's `~/.jdks`. It selects JDK 25 for Gradle and Minecraft 26+, and JDK 21 for older server tests. Set `JAVA_HOME_25_X64` or `JAVA_HOME_21_X64` to select a specific installation. The port 25565 on localhost must be free for the server tests.

```bash
# Build and test both distributions, stage the tested JARs and plan the live matrix.
python3 tools/ci/local.py

# Also test startup, shutdown and restart on selected servers.
python3 tools/ci/local.py --runtime paper 26.4.1 --runtime spigot 26.4.1

# Run the full snapshot matrix sequentially.
python3 tools/ci/local.py --all
```

The command uses the GitHub workflow's Gradle tasks, matrix planner and runtime probe. It reads the current working tree and prints a fresh temporary directory for the candidate JARs, coverage report and runtime logs. It requires internet access to resolve dependencies and query official servers. Publishing and the separate MessageHandler source-integration workflow run on GitHub.

## Permission catalog

A product may set `permission_catalog` in `products.json` (the file written by the Gradle task `generatePermissionCatalog`, plugin `pl.syntaxdevteam.permission-catalog`). `stage` copies it from the tested build into the product's `dist` directory, requires schema 1 or 2 and the same `version` as the JAR, and records its SHA-256; only one product per portal project may carry a catalog. `publish` sends it after the JAR to `/api/v2/builds/ci/{project}/permissions` with the same token, after rechecking the hash. The catalog feeds the role generator on SyntaxDevTeam.pl. PunisherX: `docs/permission-catalog.md`.

## Publication

Publication waits for the entire snapshot matrix (if present) and every existing verification step. It downloads the staged candidates and rechecks their hashes; there is no rebuild between runtime testing and upload. Build Explorer continues to use `BUILD_CI_TOKEN` and `/api/v2/builds/ci/{project}`.

A snapshot build creates a GitHub prerelease tagged `snapshot-{run_number}-{commit_sha_prefix}`, with GitHub-generated release notes and the original candidate JARs, SHA256SUMS, manifest and coverage matrix. A rerun resumes the same tag. GitHub's token needs `contents: write` only in the publication job. No token is provided to PR execution. Build Explorer and GitHub are separate external systems: a failure between their uploads may require rerunning the publication job; there is no cross-service transaction.

Minecraft versions before 26 run on Java 21; Minecraft 26+ and proxies run on Java 25. BuildTools likewise uses the Java version required by its target revision. Downloads use official PaperMC Fill v3, Spigot BuildTools and BungeeCord Jenkins sources. PaperMC downloads are checked against the supplied SHA-256. Exact server build identities are retained in each runtime report.
