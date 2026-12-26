# Changelog

All notable PinnacleStats changes are documented here. Historical entries are based on the published GitHub release notes and repository release history.

## 1.1.2

### Changed

- Prepared Paper 26.4 compatibility while retaining the Paper 26.3 API baseline and Java 25. (#53)
- Added a Paper 26.3 compile check and updated version metadata and compatibility documentation. (#53)
- Prepared Beta 1 for Paper 26.4.1 with expanded statistics parsing, save-order, and prerelease package regression checks and updated setup documentation. (#56)

### Fixed

- Save online players before the configured final statistics refresh during orderly server shutdown; avoid stale final exports when the required save cannot run or fails. (#56)
- Refresh departing players by UUID after quit processing so name overrides do not prevent updates. (#56)

### Dependencies

- Updated the Paper API development pin to `26.4.1.build.90-beta` for Beta 1; final stable API update remains pending. (#53, #56)
- Updated `gradle-wrapper` from `9.8.2` to `9.9.3` via Dependabot (#52).

## 1.1.1

### Changed

- Added managed export cleanup so obsolete player files are pruned without deleting unrelated files (#13).
- Bounded API worker threads and request/response time, and shut down the API executor on stop or reload (#14).
- Rejected malformed, oversized, and excessively nested JSON input (#15).

### Dependencies

- Updated `gradle-wrapper` from `9.8.0` to `9.8.2` via Dependabot (#44).

## 1.1.0

### Fixed

- Corrected API diagnostics so health is unhealthy before the first successful refresh and after refresh errors, malformed UUID lookup routes return HTTP 400 instead of 500, and invalid critical configuration is rejected with actionable diagnostics for blank paths, colliding player aliases, and GitHub placeholder values ([#16](https://github.com/mccreeper1318/PinnacleStats/issues/16)).
- Re-snapshotted plugin settings for each refresh batch as it is dequeued so refresh requests queued after `/pstats reload` use the newly reloaded configuration even when an existing worker is still draining earlier work; automatic export remains paired with the settings snapshot used by the last successful batch.

### Changed

- Updated PinnacleStats for Paper 26.3 compatibility.
- Updated the plugin API declaration to Paper 26.3.
- Updated the project and packaged plugin version to 1.1.0.
- Updated user-facing documentation for Paper 26.3 and Java 25 requirements.
- Verified the existing listener-registration ABI and supported vanilla statistics JSON categories remain compatible with Paper 26.3 beta.
- Migrated `/pstats` from the obsolete Bukkit command executor/completer path to Paper 26.3 `BasicCommand` registration while preserving subcommands, permissions, and tab completion ([#35](https://github.com/mccreeper1318/pinnaclestats/issues/35)).
- Updated the release workflow to build published prereleases from their tag version, including versions such as `1.1.0-beta.1`, while keeping normal development builds on the configured project version.

### Dependencies

- Updated `io.papermc.paper:paper-api` from `26.2.build.121-stable` to `26.3.build.178-stable`.
- Updated `actions/setup-java` from `5` to `6` via Dependabot ([#28](https://github.com/mccreeper1318/pinnaclestats/pull/28)).
- Updated `gradle-wrapper` from `9.7.1` to `9.8.0` via Dependabot ([#41](https://github.com/mccreeper1318/pinnaclestats/pull/41)).

## 1.0.13

### Fixed

- Preserved each player's last-known-good cached profile when that player's statistics file temporarily fails to read or parse during a full refresh, while still updating successfully parsed profiles and reporting the failed-file count through status and logs.
- Removed obsolete cached name mappings during single-player refreshes so username or configured override changes immediately replace the old identity without duplicating the same UUID in lookups or exports ([#6](https://github.com/mccreeper1318/PinnacleStats/issues/6)).
- Persisted resolved UUID-to-name mappings in the plugin data folder so historical players retain username-based lookups and exports across server restarts, while configured overrides and current `usercache.json` names continue to take precedence ([#7](https://github.com/mccreeper1318/PinnacleStats/issues/7)).
- Wrote local export JSON through same-directory temporary files and atomic replacement where supported, preserving previous live files on failed writes, cleaning temporary files, and publishing `index.json` only after player files are ready ([#8](https://github.com/mccreeper1318/PinnacleStats/issues/8)).
- Retried the complete GitHub publishing transaction when a concurrent branch update causes a ref conflict, rebuilding from the latest branch head without force-pushing and returning a bounded failure if the branch keeps changing ([#9](https://github.com/mccreeper1318/PinnacleStats/issues/9)).
- Recognized GitHub rate-limited `403` responses without retrying authentication or permission failures, honored `Retry-After` first and `X-RateLimit-Reset` for primary limits, and kept retry counts and delays bounded ([#10](https://github.com/mccreeper1318/PinnacleStats/issues/10)).
- Published reloaded settings safely and captured one immutable configuration snapshot per refresh, export, publish, and shutdown operation so in-flight work cannot mix configuration generations while subsequently started work sees the reload ([#11](https://github.com/mccreeper1318/PinnacleStats/issues/11)).

### Changed

- Updated the project and packaged plugin version to 1.0.13.
- Made build and release artifacts reproducible and verifiable by explicitly targeting Java 25, enabling deterministic JAR output, validating plugin metadata and the listener registration ABI in CI, checking byte-for-byte rebuilds, validating the Gradle wrapper distribution, and attaching release files from the already verified CI artifact instead of rebuilding a second copy ([#12](https://github.com/mccreeper1318/PinnacleStats/issues/12)).

### Dependencies

- Pinned `io.papermc.paper:paper-api` from the floating `26.2.build.+` selector to `26.2.build.121-stable`.
- Updated `actions/checkout` from `5` to `7`
- Updated `actions/upload-artifact` from `4` to `7`
- Updated `gradle/actions` from `4` to `6`
- Updated `gradle-wrapper` from `9.3.0` to `9.7.1`
- Updated `org.junit:junit-bom` from `5.13.4` to `6.1.3`

## 1.0.11

### Fixed

- Deferred player-quit refresh submission until the following server tick so Paper can finish saving the departing player's statistics before asynchronous file reads begin ([#2](https://github.com/mccreeper1318/PinnacleStats/issues/2)).
- Replaced the separately mutated name and UUID cache maps with one immutable atomic snapshot, preventing readers from observing cleared, partial, or mismatched cache generations ([#3](https://github.com/mccreeper1318/PinnacleStats/issues/3)).
- Serialized automatic, manual, scheduled, player-quit, and shutdown refresh/export/publish operations through one coordinator, and coalesced redundant refresh requests ([#4](https://github.com/mccreeper1318/PinnacleStats/issues/4)).

### Changed

- Consolidated the repository into one authoritative root Gradle project and production source tree, preserving the 1.0.9 GitHub retry handling and the 1.0.10 Paper listener-registration fix ([#1](https://github.com/mccreeper1318/PinnacleStats/issues/1)).
- Updated the project and packaged plugin version to 1.0.11.
- Replaced server-specific package metadata, URLs, comments, and configuration examples with neutral distribution defaults.
- Changed the Java package namespace to `io.github.mccreeper1318.pinnaclestats`.
- Reworked the README into a server-owner guide covering installation, configuration, commands, exports, the optional API, and GitHub publishing.

### Added

- Added automated Java 25 build and test checks for every pushed branch and pull request.
- Added automatic release builds that attach the versioned plugin JAR and a SHA-256 checksum when a GitHub release is published.
- Added unit coverage for refresh-request coalescing and worker scheduling.
- Added a beginner-friendly step-by-step guide for installation, GitHub Pages, externally hosted static sites, and the optional HTTP API.

## 1.0.10

### Fixed

- Fixed startup failure on newer Paper 26.2 builds caused by compiling listener registration against the wrong PluginManager method signature.

### Notes

- No configuration changes were required between 1.0.8 and 1.0.10.

## 1.0.9

### Added

- Added retry handling and delays for temporary GitHub failures, including HTTP 429, 500, 502, 503, and 504 responses.

### Changed

- Improved GitHub 503/Unicorn error messages so temporary GitHub availability or overload is clearer.

## 1.0.8

### Fixed

- Fixed GitHub publishing so all stat JSON changes are sent in one commit instead of one commit per file.
- Moved /pstats export and /pstats publish work off the main server thread, preventing server lag during GitHub network calls.

### Changed

- Changed /pstats export to local export only.
- Changed /pstats publish to export locally and then publish to GitHub.
- Scheduled and player-quit refreshes no longer publish unless explicitly enabled.
- Stale UUID-named files are cleaned from assets/player-stats/players/ as part of the same batch commit.

### Added

- Added github.publish-after-refresh, defaulting to false.

## 1.0.7

### Fixed

- Replaced the unavailable 26.2-R0.1-SNAPSHOT Paper dependency with the Paper 26.2 build-based coordinate.

### Changed

- Kept the Java 25 toolchain and updated plugin metadata to 1.0.7.
- No gameplay, export, GitHub publishing, or profile JSON behavior changed from 1.0.6.

## 1.0.6

### Changed

- Updated the project and Gradle toolchain to Java 25 for Paper 26.2.
- Updated packaged plugin metadata to 1.0.6 while retaining 1.0.5 functionality, player-name overrides, and UUID filename cleanup.

## 1.0.5

### Added

- Added the preferred player-name-overrides configuration while retaining legacy players.aliases support.

### Changed

- Kept UUID lookup files under players-by-uuid/, but stopped publishing UUID-named files into the website-facing players/ directory.
- Added cleanup of stale UUID-named files from local and GitHub players/ export folders.

## 1.0.4

### Added

- Added configurable statistics-folder support and the correct default server path, world/players/stats.
- Updated /pstats status to show the effective statistics folder.

### Fixed

- Fixed exports that created only index.json without player statistic files.

## 1.0.3

### Fixed

- Rebuilt the plugin to fix a startup crash caused by an incorrect FileConfiguration build mismatch.
- Fixed plugin startup disablement and restored /pstats command availability.
- Improved Paper server compatibility.

## 1.0.2

### Fixed

- Fixed the plugin.yml API version configuration that prevented the plugin from loading.
- Improved Paper 26.2 loading reliability.

## 1.0.1

### Added

- Added local JSON export and optional GitHub publishing for GitHub Pages.
- Added generated index.json, player-name JSON files, and UUID lookup files.

### Changed

- Made static JSON publishing the recommended setup and disabled the live API by default.
- Kept deaths and player kills enabled for public display.

## 1.0.0

### Added

- Initial plugin release.
- Added Minecraft player-stat file reading and profile-friendly JSON output.
- Added API endpoints for health checks, player lists, and player lookup.
- Added playtime, deaths, mob kills, player kills, travel, jumps, mined-block, used-item, and crafted-item statistics.
- Added /pstats commands for status, refresh, export, reload, and publishing preparation.
