# User Stories & Acceptance Criteria

Every story follows the template **As … I want … so that …** and then its acceptance criteria
(`Given / When / Then`). Criteria describe the implemented behavior (see `docs/DECISIONS.md`,
`docs/TEST_CHECKLIST.md`).

---

## Player

### US-P1 — Page button is the recipe book button

As a player I want the familiar recipe book button to open/cycle extra pages so that I don't learn a new keybind or
UI layout.

- Given a screen with the recipe book button and no custom pages, when the session runs, then behavior is fully
  vanilla.
- Given the page is available on this screen, when I hover the button, then the active page's tooltip is shown above
  slots (default: title + LMB/RMB hints).
- Given two or more available pages, when I press RMB / Shift+RMB on the button, then pages cycle forward/backward
  cyclically, in `priority()` order (Recipes always first), both in normal and narrow (<379 px) windows.

### US-P2 — Items are never lost

As a player I want page switching to preserve carried items and grid contents so that nothing is lost or duplicated.

- Given an item on the cursor (or a filled 2x2 crafting grid, armor/offhand), when I switch to a SCREEN page or
  return to the inventory, then the carried item stays on the cursor, grid contents return to the player, and
  shift-click/equip/curse-of-binding behave like vanilla.
- Given the mouse is inside the panel, when I click or scroll there, then the click is consumed by the core (the
  carried item is not dropped) and forwarded to child widgets; outside the panel, clicks reach the screen normally.

### US-P3 — Option to hide the recipe book and reopen the last page

As a player I want the vanilla recipe book hidden or the last SCREEN page to reopen with E so that the inventory
fits how I play.

- Given `disableRecipeBook = true` and no custom pages, when a recipe-book screen opens, then the recipe book
  button is removed and the inventory is unaffected; PANEL pages still work on recipe-book-capable screens.
- Given `rememberLastPage = true` and the last session closed on a SCREEN page, when I press E in the inventory,
  then the regular inventory opens first and the page is requested from the server; on server refusal I stay in the
  inventory. The remembered page is not saved across game restarts.

## Mod Developer

### US-D1 — Register a PANEL page with a few classes

As a mod developer I want to add an inventory-side panel without patching vanilla screens so that my mod UI is safe
and consistent.

- Given a client-only subscriber registers an `InventoryPage` (kind PANEL) in `RegisterInventoryPagesEvent`, when a
  supported screen (RecipeUpdateListener) opens, then the page appears in the cycle; `supports(screen)` can limit
  screens, and a duplicate `id()` is rejected (first registration wins, error logged).
- Given the page stores scroll/selection in `ctx().state(...)`, when the screen is recreated on resize, then the
  state survives (panel fields do not).
- Given the mouse is inside the panel, when clicked or scrolled, then the core consumes the event (no dropped item),
  and tooltips from `ctx().tooltip(...)` render above slots.

### US-D2 — Custom button tooltip

As a mod developer I want to control the button hover text so that the tooltip explains my page's own interaction.

- Given `buttonTooltip()` returns a non-empty list, when the button is hovered, then exactly those lines are shown.
- Given it returns `null` (default), when hovered, then the legacy view (title + navigation hints) is used; an
  empty list shows no tooltip.

### US-D3 — SCREEN page: server menu + client page

As a mod developer I want a full-screen inventory replacement that is safe in multiplayer so that custom menus work
correctly on servers.

- Given the `MenuType` is registered via an attached `DeferredRegister` and a `MenuProvider` is registered under the
  page id in `RegisterPageMenusEvent`, when the player requests the page from the inventory, then the server opens
  the menu (factory may return `null` to deny, e.g. no permission), and the carried item is preserved.
- Given the client page has `kind() == SCREEN` with `ownsScreen(myScreen)` matching, when that screen opens, then the
  core places the button there (LMB returns to inventory, RMB cycles), using `buttonX/buttonY` if overridden.
- Given the id on the client does not match the server's, or the player is dead/creative/spectator, or a foreign
  container is open, when the request arrives, then the server ignores it and the player stays put.

### US-D4 — Menu uses real inventory slots

As a mod developer I want a documented, enforced rule for SCREEN menus so that item sync is correct.

- Given a menu built from the player's real `Inventory` slots, when items move or are carried, then they sync
  without duplication or loss. Copy-based menus are documented as forbidden (`setCarried` is handled by the core).
