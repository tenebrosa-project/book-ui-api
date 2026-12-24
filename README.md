# Book UI API

[![Release](https://img.shields.io/github/v/release/tenebrosa-project/book-ui-api?label=version)](https://github.com/tenebrosa-project/book-ui-api/releases)
[![Build](https://github.com/tenebrosa-project/book-ui-api/actions/workflows/build.yml/badge.svg)](https://github.com/tenebrosa-project/book-ui-api/actions/workflows/build.yml)
[![License](https://img.shields.io/github/license/tenebrosa-project/book-ui-api)](LICENSE)
[![CurseForge](https://img.shields.io/badge/CurseForge-Download-orange?logo=curseforge)](https://www.curseforge.com/minecraft/mc-mods/book-ui-api)

A NeoForge library mod that turns the vanilla recipe book button into a page switcher, so other mods can add inventory pages without patching vanilla screens. It is infrastructure, not a feature pack: the switching UX, layout, input handling, and a clean client/server API are provided here, while the actual pages come from other mods.

[Changelog](CHANGELOG.md)

## Overview

The built-in `Recipes` page (`bookuiapi:recipes`) wraps the vanilla recipe book. If no other pages are registered, behavior stays fully vanilla.

Button controls:

- **LMB** — open/close the active page; on a SCREEN page's own screen, return to the inventory.
- **RMB** — next page; **Shift+RMB** — previous page.
- Cycle order is defined by `priority()` (lower first); `Recipes` is always first.

| | PANEL | SCREEN |
|---|---|---|
| What it is | Your UI in the recipe book area (147×166) next to the inventory | Full inventory replacement (your menu + screen) |
| Sides | Client-only | Client + server |
| Use when | List, grid, preview, stats — fits beside the inventory | You need a real `AbstractContainerMenu` / custom screen |

### Features

- Two page kinds: PANEL (inventory-side panel) and SCREEN (full menu/screen replacement).
- Simple registration events on the right side, with safe server validation for SCREEN pages.
- Deferred tooltips rendered above slots and durability bars, plus custom button tooltips.
- Resize-safe state, narrow-window support, and sensible click/keyboard handling.
- Built-in UI widgets: scroll area, paged grid, icon button, entity preview, book background.
- Client config to hide the vanilla recipe book and reopen the last SCREEN page with E.

## Requirements

- Minecraft `1.21.1`
- NeoForge `21.1.268+`
- No other mods are required.
- PANEL pages are client-side; SCREEN pages require the mod on both the client and the server.

## Configuration

Existing config files are not overwritten with new defaults — delete the file or edit it manually after an update.

### Client config

`config/bookuiapi-client.toml` (created on first launch):

```toml
disableRecipeBook = false
rememberLastPage = true
```

| Option | Default | Meaning |
| --- | --- | --- |
| `disableRecipeBook` | `false` | Hide the vanilla recipe book button and panel completely. PANEL pages still work on recipe-book-capable screens; if no pages exist, the button disappears. |
| `rememberLastPage` | `true` | Pressing E in the inventory reopens the last SCREEN page (the inventory frame is hidden for up to 1.5 s while waiting for the server; a refusal keeps you in the inventory). |

## API / For Mod Developers

Only the `ru.b4lmor.bookapi.api` (common/server) and `ru.b4lmor.bookapi.api.client` (client) packages are public API. Everything under `ru.b4lmor.bookapi.internal.*` is internal and may change without notice.

### Public API

Page model:

- **PANEL** (`PageKind.PANEL`) — a client-only panel in the recipe book area. Offered only on screens implementing `RecipeUpdateListener` (inventory, crafting table, furnace, smoker, blast furnace) and only if `supports(screen)` returns `true`.
- **SCREEN** (`PageKind.SCREEN`) — a full inventory replacement backed by a real `MenuType`/menu/screen pair. Offered only in the regular `InventoryScreen` and on its own screen.
- The creative inventory is not supported.

`InventoryPage` methods:

| Method | Purpose |
| --- | --- |
| `id()` | Unique id. For SCREEN it must match the id used in `RegisterPageMenusEvent`. |
| `title()` | Page name: first line of the default button tooltip and the button narration text. |
| `buttonTooltip()` | Custom button hover tooltip. `null` — default view (`title()` + LMB/RMB hints); empty list — no tooltip; otherwise exactly your lines. |
| `icon()` | 20×18 icon (`PageIcon.texture` or `PageIcon.sprite`). |
| `kind()` | `PANEL` or `SCREEN`. |
| `priority()` | Cycle order; lower comes first. |
| `supports(screen)` | Whether the page is available on this screen. Called often — keep it lightweight. |
| `createPanel(ctx)` | Creates the PANEL page's panel on every screen (re)init, including resize. |
| `ownsScreen(screen)` | SCREEN only: whether the page owns this screen. The core places the button on such screens. |
| `buttonX/Y(screen)` | SCREEN only: button position on the page's own screen. |

`PageContext` gives you `screen()`, `x()/y()/width()/height()` (147×166 frame), `narrow()`, `tooltip(...)`, and `state(type, factory)`:

| Method | Purpose |
| --- | --- |
| `screen()` | Host screen. |
| `x()`, `y()`, `width()`, `height()` | Panel bounds: 147×166 (same as the recipe book). |
| `narrow()` | `true` when the window is narrower than 379 px: the panel overlays the inventory, no shift. |
| `tooltip(List<? extends Component>)` | Deferred tooltip. Rendered in `ScreenEvent.Render.Post`, above slots and durability bars. |
| `tooltip(ItemStack)` | Deferred vanilla item tooltip. |
| `tooltip(Consumer<GuiGraphics>)` | Custom tooltip rendering (you handle mouse coordinates yourself). |
| `state(Class<T>, Supplier<T>)` | State object per page + type; lives until logout and survives resize. |

Only the last tooltip request per frame is kept. Call it while the panel is rendering.

Built-in widgets (`ru.b4lmor.bookapi.api.client.widgets`):

| Class | Description |
| --- | --- |
| `BookBackground` | Recipe book background (`WIDTH=147`, `HEIGHT=166`), `render(g, x, y)`. |
| `ScrollArea` | Vertical scrolling: viewport, scrollbar, wheel, dragging. Call `begin(g)`/`end(g)` and offset content by `-offset()`. |
| `PagedGrid<T>` | Paged grid with recipe-book slots, arrows, wheel, and cell tooltips. Not a child widget — the panel forwards events. |
| `IconButton` | GUI-sprite button (normal + hovered) with a tooltip. |
| `EntityPreview` | Renders an entity inside a GUI area (player/mob preview). |

`ScrollArea` and `PagedGrid` are not added via `addChild` — forward their events manually from the panel.

### Usage examples

**PANEL page — registration (client MOD bus):**

```java
@EventBusSubscriber(modid = MyMod.MODID, value = Dist.CLIENT)
public final class MyPages {
    @SubscribeEvent
    static void pages(RegisterInventoryPagesEvent e) {
        e.register(new BestiaryPage());
    }
}
```

**PANEL page — `InventoryPage`:**

```java
public final class BestiaryPage implements InventoryPage {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "bestiary");

    @Override public ResourceLocation id() { return ID; }
    @Override public Component title() { return Component.translatable("mymod.bestiary"); }

    @Override public PageIcon icon() {
        return PageIcon.texture(
            ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "textures/gui/pages/bestiary.png"),
            ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "textures/gui/pages/bestiary_hovered.png"));
    }

    @Override public PageKind kind() { return PageKind.PANEL; }

    // Only the regular inventory. Omit this to show on crafting table/furnace screens too.
    @Override public boolean supports(AbstractContainerScreen<?> s) { return s instanceof InventoryScreen; }

    @Override public PagePanel createPanel(PageContext ctx) { return new BestiaryPanel(); }
    @Override public int priority() { return 100; } // Recipes is always first
}
```

**Custom button tooltip** (`buttonTooltip()`): `null` = `title()` + navigation hints; `List.of()` = no tooltip; a non-empty list = exactly your lines. The tooltip is shown only while the mouse is over the button.

```java
@Override
public List<Component> buttonTooltip() {
    return List.of(
        Component.translatable("mymod.bestiary"),
        Component.translatable("mymod.bestiary.hint").withStyle(ChatFormatting.GRAY));
}
```

**PANEL page — `PagePanel`:** the core draws the background (147×166) and child widgets, consumes clicks/scroll inside the panel so the carried item is not dropped, replaces the child list instead of mutating it, and captures keyboard input (E, hotbar digits) only while `capturesKeyboard()` is true (by default when an `EditBox` has focus; Esc always passes through). Render order: background → `renderContent` → child widgets. The panel is recreated on every resize, so keep scroll/query/selection in `ctx().state(...)`.

```java
public final class BestiaryPanel extends PagePanel {
    private static final class State { double scroll; String selected = ""; }

    private State st;
    private ScrollArea area;

    @Override protected void init() {
        st = ctx().state(State.class, State::new); // one instance per page+type, kept until logout
        area = new ScrollArea(ctx().x() + 9, ctx().y() + 22, 129, 134);
        area.setOffset(st.scroll);
        area.setContentHeight(600);
    }

    @Override protected void renderContent(GuiGraphics g, int mx, int my, float pt) {
        st.scroll = area.offset();
        var font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("mymod.bestiary"),
                ctx().x() + 11, ctx().y() + 8, 0x404040, false);

        area.begin(g);
        int top = area.y() - area.offset();
        g.drawString(font, "Wolf", area.x() + 2, top + 2, 0x404040, false);
        area.end(g);

        // Tooltips: ALWAYS via ctx().tooltip(...). Never render tooltip directly from the panel.
        if (isMouseOverEntry(mx, my)) {
            ctx().tooltip(List.of(Component.literal("Wolf"),
                    Component.literal("neutral").withStyle(ChatFormatting.GRAY)));
        }
    }

    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return area.mouseScrolled(mx, my, sy) || super.mouseScrolled(mx, my, sx, sy);
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        return area.mouseClicked(mx, my, button) || super.mouseClicked(mx, my, button);
    }
    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return area.mouseDragged(mx, my, button) || super.mouseDragged(mx, my, button, dx, dy);
    }
    @Override public boolean mouseReleased(double mx, double my, int button) {
        return area.mouseReleased(button) || super.mouseReleased(mx, my, button);
    }
}
```

**`PagedGrid<T>`:**

```java
PagedGrid<ItemStack> grid = new PagedGrid<>(
        ctx(), gridX, gridY, 5, 4, 18,
        (g, stack, x, y, size) -> g.renderItem(stack, x + 1, y + 1),
        stack -> open(stack),
        stack -> Screen.getTooltipFromItem(Minecraft.getInstance(), stack));

grid.setItems(items);
grid.render(g, mx, my);
// forward mouseClicked / mouseScrolled from the panel
```

**SCREEN page — four parts:**

```java
// 1) Common: menu type (attach the DeferredRegister to the mod bus in your constructor)
public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, MyMod.MODID);
public static final DeferredHolder<MenuType<?>, MenuType<MyMenu>> MY_MENU =
        MENUS.register("my_menu", () -> new MenuType<>(MyMenu::new, FeatureFlags.DEFAULT_FLAGS));

public MyMod(IEventBus modBus) {
    MENUS.register(modBus); // without this: "Trying to access unbound value" when opening
}
```

```java
// 2) Common/server: page id -> MenuProvider (lazy, fired on the first request)
@EventBusSubscriber(modid = MyMod.MODID)
public final class MyPageMenus {
    public static final ResourceLocation PAGE_ID =
            ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "my_page");

    @SubscribeEvent
    static void menus(RegisterPageMenusEvent e) {
        e.register(PAGE_ID, player -> new SimpleMenuProvider(
            (id, inv, p) -> new MyMenu(id, inv),
            Component.translatable("mymod.my_page")));
        // return null from the factory to deny the request (e.g. no permission)
    }
}
```

```java
// 3) Client: screen
@EventBusSubscriber(modid = MyMod.MODID, value = Dist.CLIENT)
public final class MyScreens {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent e) {
        e.register(MyPageMenus.MY_MENU.get(), MyScreen::new);
    }
}
```

```java
// 4) Client: page
public final class MyPage implements InventoryPage {
    @Override public ResourceLocation id() { return MyPageMenus.PAGE_ID; } // MUST match server id
    @Override public Component title() { return Component.translatable("mymod.my_page"); }
    @Override public PageIcon icon() { /* texture or sprite */ }
    @Override public PageKind kind() { return PageKind.SCREEN; }
    @Override public boolean supports(AbstractContainerScreen<?> s) { return s instanceof InventoryScreen; }
    @Override public boolean ownsScreen(AbstractContainerScreen<?> s) { return s instanceof MyScreen; }
    // optional: buttonX/buttonY, buttonTooltip
}
```

**SCREEN rules:**

- The client page's `id()` must match the server registration.
- The menu must use the player's **real** `Inventory` slots, not copies. The core moves the carried item itself — do not touch `setCarried` without a reason.
- On its own screen, the core places the button: LMB returns to the inventory, RMB/Shift+RMB cycles.
- The server ignores requests when the player is dead/creative/spectator, a foreign container is open, the page is unknown, or the factory returns `null`.
- Closing with E/Esc works like vanilla; SCREEN pages are not available in creative.

**Icons and resources:** `PageIcon.texture(normalPng, hoveredPng)` expects 20×18 PNGs (`<modid>:textures/gui/pages/my.png`); `PageIcon.sprite(normalSprite, hoveredSprite)` uses GUI sprite paths without `textures/` and `.png` (e.g. `minecraft:recipe_book/button`). Add localization keys such as `<modid>.page.<name>` and `<modid>.page.<name>.hint` to your `lang` files.

### Events

| Event | Bus | Side | When it fires |
| --- | --- | --- | --- |
| `ru.b4lmor.bookapi.api.client.RegisterInventoryPagesEvent` | MOD | client | lazily, on the first screen init |
| `ru.b4lmor.bookapi.api.RegisterPageMenusEvent` | MOD | server | lazily, on the first SCREEN page request |

`RegisterInventoryPagesEvent` is an `IModBusEvent` — do not pass `bus = ...`.

## How it works

- Registration events fire lazily: pages on the first screen init, server menus on the first SCREEN page request.
- Page cycling uses `priority()`, with `Recipes` always first; page-switching carries the open state over to the new panel.
- The panel is recreated on every resize, so persistent state lives in `ctx().state(...)`.
- Regular window: with a panel open, the inventory shifts right like with the recipe book. Narrow window (<379 px): `ctx().narrow() == true`, the panel overlays the inventory and nothing shifts, while the button stays clickable.
- Tooltips from `ctx().tooltip(...)` are rendered in `ScreenEvent.Render.Post`, above slots and durability bars; direct `renderTooltip` from a panel would render under slots.

## Limitations & compatibility

- Creative inventory is not supported.
- PANEL pages are available only on screens implementing `RecipeUpdateListener`.
- SCREEN pages are available only in the regular `InventoryScreen` and on their own screens.
- One page per `id` (duplicates are logged and ignored, first registration wins).
- Active page and open state are not persisted across game restarts (reset on logout).
- Only the cycle switcher exists; there is no public API yet to replace it with a page-selection menu.

### Common mistakes

- Importing `api.client.*` from common/server code — not allowed; keep client and common split.
- Forgetting `MENUS.register(modBus)` — `Trying to access unbound value` when opening.
- `ownsScreen(...)` not matching the actual screen — the core cannot tell that the screen belongs to the page.
- Storing state in panel fields — lost on resize; use `ctx().state(...)`.
- Calling `renderTooltip` directly from a panel — renders under slots; use `ctx().tooltip(...)`.
- Menu built from inventory copies — dupes/desync; use real `Inventory` slots.
- Different enable conditions on client and server for a SCREEN page.
- Heavy logic in `supports(...)` — it is called whenever available pages are determined.

## License

MIT — see [LICENSE](LICENSE).
