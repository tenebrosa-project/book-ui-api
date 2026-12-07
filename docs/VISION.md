# Book UI API — Vision

## Vision

Book UI API is a small NeoForge library mod for Minecraft 1.21.1 that turns the vanilla recipe book button into a
page switcher. It gives other mods a safe, consistent way to add inventory-side pages without replacing the whole
inventory screen or fighting over the same button.

The mod is infrastructure, not a feature pack: it provides the switching UX, layout/input handling, and a clean
client/server API. Actual pages (stats, custom inventories, guides, etc.) are delivered by other mods.

## Main Features

- **Recipe book as a page switcher** — LMB opens/closes the active page, RMB/Shift+RMB cycles pages. Vanilla
  recipe book behavior is preserved when no extra pages are present.
- **PANEL pages** — custom client-side UI rendered in the recipe book area (147×166), with inventory shift in
  normal windows and overlay behavior in narrow windows.
- **SCREEN pages** — full inventory replacement backed by a real `MenuType`/menu/screen pair, with safe
  server-validated switching and carried-item preservation.
- **Developer-friendly API** — simple registration events (`RegisterInventoryPagesEvent` on client,
  `RegisterPageMenusEvent` on common/server), page metadata (id, icon, title, priority, availability), and a
  panel lifecycle with resize-safe state.
- **UI utilities** — deferred tooltips (rendered above slots), custom button tooltips, scroll/grid/icon/entity
  helper widgets, and sensible keyboard/click handling.
- **Player options** — client config to disable the vanilla recipe book (`disableRecipeBook`) and reopen the last
  SCREEN page with E (`rememberLastPage`).

User stories and acceptance criteria live in [`docs/USER_STORIES.md`](docs/USER_STORIES.md).
