# Changelog

All notable changes to Book UI API will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1/), and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html). Version-only suffixes (like `-1.21.1`) are the Minecraft
version on the jar file, not part of the semver version.

## [Unreleased]

## [1.0.2] - 2026-12-07

### Fixed

- Page button tooltip rendered only while the mouse is actually over the button (previously `isHoveredOrFocused()`
  kept the tooltip visible everywhere after the button got focus, e.g. after switching pages with RMB).
- Stale deferred tooltip cleared when attaching a new screen session.

## [1.0.1] - 2026-12-07

### Added

- Public API for custom page button tooltips: `InventoryPage.buttonTooltip()`. Defaults:
  - `null` — legacy default view (`title()` + "LMB: open / close" and "RMB / Shift+RMB" hints);
  - empty list — no tooltip;
  - otherwise the page fully controls the lines (navigation hints can be omitted/modified).
- `docs/API.md` — full usage guide (PANEL/SCREEN pages, widgets, tooltips, config, limits, checklist).
- `docs/VISION.md` — short mod vision and main features.
- `docs/USER_STORIES.md` — user stories with acceptance criteria.

### Changed

- Jar file name now carries the Minecraft version: `bookuiapi-<mod_version>-<minecraft_version>.jar`
  (e.g. `bookuiapi-1.0.1-1.21.1.jar`). `neoforge.mods.toml` version is still the plain `mod_version`.
- `PageButton` builds its hover tooltip from `buttonTooltip()` when present instead of always the legacy view.

### Documentation

- `README.md` links `docs/VISION.md`, `docs/USER_STORIES.md`, and `docs/API.md`.
- `AGENTS.md` documents `docs/API.md`.

## [1.0.0] - 2025-01-01

- Initial release: recipe book button page switcher (LMB toggle, RMB/Shift+RMB cycle), PANEL and SCREEN pages,
  client registration (`RegisterInventoryPagesEvent`), server menu registration (`RegisterPageMenusEvent`),
  deferred tooltips, built-in widgets (`BookBackground`, `ScrollArea`, `PagedGrid`, `IconButton`, `EntityPreview`),
  client config (`disableRecipeBook`, `rememberLastPage`). Feature pages (player statistics, no-crafting inventory)
  moved to separate mods.
