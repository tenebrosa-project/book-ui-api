# Book UI API — Usage Guide

The mod turns the vanilla recipe book button into a page switcher. Other mods add their pages through two events:

| Event | Bus | Side | When it fires |
|---|---|---|---|
| `ru.b4lmor.bookapi.api.client.RegisterInventoryPagesEvent` | MOD | client | lazily, on the first screen init |
| `ru.b4lmor.bookapi.api.RegisterPageMenusEvent` | MOD | server | lazily, on the first SCREEN page request |

Only the `ru.b4lmor.bookapi.api.*` packages are public API. Everything under `ru.b4lmor.bookapi.internal.*` is
internal and may change without notice.

Page model:

- **PANEL** (`PageKind.PANEL`) — a panel to the left of the inventory, in the recipe book area. Client-only.
- **SCREEN** (`PageKind.SCREEN`) — the page replaces the screen/menu. Requires a client page, a server-side
  `MenuProvider`, a `MenuType`, and a client screen.
- The built-in `Recipes` page (`bookuiapi:recipes`) wraps the vanilla recipe book. If no other pages are
  registered, behavior stays fully vanilla.

Button controls:

- **LMB** — open/close the panel; on its own SCREEN screen, return to the inventory.
- **RMB** — next page.
- **Shift+RMB** — previous page.
- Order is defined by `priority()` (lower first); `Recipes` is always first.

---

## 1. PANEL page

### Registration

`RegisterInventoryPagesEvent` is an `IModBusEvent`, so you must not pass `bus = ...`. The subscriber must be
client-side:

```java
package com.example.mymod.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ru.b4lmor.bookapi.api.client.RegisterInventoryPagesEvent;

@EventBusSubscriber(modid = "mymod", value = Dist.CLIENT)
public final class MyPages {
    private MyPages() {}

    @SubscribeEvent
    static void onRegisterPages(RegisterInventoryPagesEvent e) {
        e.register(new MyDictionaryPage());
    }
}
```

A duplicate `id()` is logged as an error; the first registration wins. The page instance is created once, so keep
long-lived state in `PageContext.state(...)`, not in the page object.

### `InventoryPage`

```java
public interface InventoryPage {
    ResourceLocation id();
    Component title();
    @Nullable List<Component> buttonTooltip();   // default: null
    PageIcon icon();
    PageKind kind();
    default int priority() { return 0; }
    default boolean supports(AbstractContainerScreen<?> screen) { return true; }
    default PagePanel createPanel(PageContext ctx) { throw new UnsupportedOperationException(); } // PANEL only
    default boolean ownsScreen(AbstractContainerScreen<?> screen) { return false; } // SCREEN only
    default int buttonX(AbstractContainerScreen<?> screen) { return screen.getGuiLeft() + 104; }
    default int buttonY(AbstractContainerScreen<?> screen) { return screen.height / 2 - 22; }
}
```

| Method | Purpose |
|---|---|
| `id()` | Unique id. For SCREEN it must match the id used in `RegisterPageMenusEvent`. |
| `title()` | Page name: first line of the default button tooltip and the button narration text. |
| `buttonTooltip()` | Full button hover tooltip. `null` — default view (`title()` + LMB/RMB hints), empty list — no tooltip. |
| `icon()` | 20×18 icon (`PageIcon.texture` or `PageIcon.sprite`). |
| `kind()` | `PANEL` or `SCREEN`. |
| `priority()` | Cycle order; lower comes first. |
| `supports(screen)` | Whether the page is available on this screen. Called often — keep it lightweight. |
| `createPanel(ctx)` | Creates the PANEL page's panel on every screen (re)init, including resize. |
| `ownsScreen(screen)` | SCREEN only: whether the page owns this screen. The core places the button on such screens. |
| `buttonX/Y(screen)` | SCREEN only: button position on the page's own screen. |

Availability:

- PANEL is offered only on screens implementing `RecipeUpdateListener` (inventory, crafting table, furnace, etc.)
  and only if `supports(screen)` returns `true`.
- SCREEN is offered only in the regular `InventoryScreen` (not creative) and only if `supports(screen)` returns
  `true`.
- The creative inventory is not supported.

### Page example

```java
package com.example.mymod.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import ru.b4lmor.bookapi.api.client.*;

import java.util.List;

public final class MyDictionaryPage implements InventoryPage {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("mymod", "dictionary");

    @Override public ResourceLocation id() { return ID; }

    @Override public Component title() {
        return Component.translatable("mymod.page.dictionary");
    }

    /** Optional: a custom button tooltip. Without an override: title() + navigation hints. */
    @Override public List<Component> buttonTooltip() {
        return List.of(
                Component.translatable("mymod.page.dictionary"),
                Component.translatable("mymod.page.dictionary.hint").withStyle(ChatFormatting.GRAY),
                Component.translatable("bookuiapi.hint.toggle").withStyle(ChatFormatting.GRAY));
    }

    @Override public PageIcon icon() {
        return PageIcon.texture(
                ResourceLocation.fromNamespaceAndPath("mymod", "textures/gui/pages/dictionary.png"),
                ResourceLocation.fromNamespaceAndPath("mymod", "textures/gui/pages/dictionary_hovered.png"));
    }

    @Override public PageKind kind() { return PageKind.PANEL; }

    /** Inventory only. Remove this method to make the page available on crafting tables/furnaces too. */
    @Override public boolean supports(AbstractContainerScreen<?> screen) {
        return screen instanceof InventoryScreen;
    }

    @Override public PagePanel createPanel(PageContext ctx) {
        return new MyDictionaryPanel();
    }

    @Override public int priority() { return 100; }
}
```

### `PagePanel`

Base class for panels. The core:

- draws the book background (147×166) and child widgets;
- consumes clicks and scrolling inside the panel (so the carried item is not dropped);
- keeps keys (E, hotbar digits) away from the screen while `capturesKeyboard()` is true, except Esc;
- clears focus from removed widgets;
- replaces the child list instead of mutating it.

```java
public abstract class PagePanel {
    protected final PageContext ctx();

    protected void init();                                  // create widgets via addChild(...)
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick);
    protected void onShown();
    protected void onHidden();

    protected boolean drawsBackground();                    // true by default
    protected boolean capturesKeyboard();                   // default: an EditBox has focus
    protected final <T extends GuiEventListener> T addChild(T widget);
    protected final void clearChildren();
}
```

Render order: background → `renderContent` → child widgets. The panel is created anew on every screen reinit
(resize), so keep state (search query, scroll, selection) in `ctx().state(...)`.

```java
package com.example.mymod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.b4lmor.bookapi.api.client.PagePanel;
import ru.b4lmor.bookapi.api.client.widgets.ScrollArea;

import java.util.List;

public final class MyDictionaryPanel extends PagePanel {
    private static final class State {
        double scroll;
        String selected = "";
    }

    private State st;
    private ScrollArea area;

    @Override
    protected void init() {
        st = ctx().state(State.class, State::new);
        area = new ScrollArea(ctx().x() + 9, ctx().y() + 22, 129, 134);
        area.setOffset(st.scroll);
        area.setContentHeight(400); // actual content height
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float pt) {
        st.scroll = area.offset();
        var font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("mymod.page.dictionary"),
                ctx().x() + 11, ctx().y() + 8, 0x404040, false);

        area.begin(g);
        int top = area.y() - area.offset();
        g.drawString(font, "Entry", area.x() + 2, top + 2, 0x404040, false);
        area.end(g);

        // Tooltips: use ctx().tooltip(...) only; otherwise they render under slots.
        if (mx >= area.x() && mx < area.x() + area.viewportWidth()
                && my >= area.y() && my < area.y() + area.viewportHeight()) {
            ctx().tooltip(List.of(Component.literal("Hint")));
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return area.mouseScrolled(mx, my, sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return area.mouseClicked(mx, my, button) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return area.mouseDragged(mx, my, button) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return area.mouseReleased(button) || super.mouseReleased(mx, my, button);
    }
}
```

### `PageContext`

| Method | Purpose |
|---|---|
| `screen()` | Host screen. |
| `x()`, `y()`, `width()`, `height()` | Panel bounds: 147×166 (same as the recipe book). |
| `narrow()` | `true` when the window is narrower than 379 px: the panel overlays the inventory, no shift. |
| `tooltip(List<? extends Component>)` | Deferred tooltip. Rendered in `ScreenEvent.Render.Post`, above slots and durability bars. |
| `tooltip(ItemStack)` | Deferred vanilla item tooltip. |
| `tooltip(Consumer<GuiGraphics>)` | Custom tooltip rendering (you handle mouse coordinates yourself). |
| `state(Class<T>, Supplier<T>)` | State object per page + type; lives until logout and survives resize. |

Only the last tooltip request per frame is kept. Call it while the panel is rendering.

---

## 2. Built-in widgets

Package `ru.b4lmor.bookapi.api.client.widgets`.

| Class | Description |
|---|---|
| `BookBackground` | Recipe book background (`WIDTH=147`, `HEIGHT=166`), `render(g, x, y)`. |
| `ScrollArea` | Vertical scrolling: viewport, scrollbar, wheel, dragging. Call `begin(g)`/`end(g)` and offset content by `-offset()`. |
| `PagedGrid<T>` | Paged grid with recipe-book slots, arrows, wheel, and cell tooltips. Not a widget — the panel forwards events. |
| `IconButton` | GUI-sprite button (normal + hovered) with a tooltip. |
| `EntityPreview` | Renders an entity inside a GUI area (player/mob preview). |

`ScrollArea` and `PagedGrid` are not added via `addChild` — forward their events manually from the panel.

`PagedGrid`:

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

---

## 3. Page button tooltips

The default tooltip is `title()` plus two gray hints (`bookuiapi.hint.toggle`, `bookuiapi.hint.switch`).

Override:

```java
@Override
public List<Component> buttonTooltip() {
    return List.of(
            Component.translatable("mymod.page.stats"),
            Component.translatable("mymod.page.stats.hint").withStyle(ChatFormatting.GRAY),
            Component.translatable("bookuiapi.hint.toggle").withStyle(ChatFormatting.GRAY));
}
```

- `null` (default) — the default view.
- Empty list — no tooltip.
- Full control: you can drop the navigation hints, add line breaks, etc.
- The tooltip renders above slots. Inside the panel, use `ctx().tooltip(...)` for content tooltips rather than
  calling `GuiGraphics.renderTooltip` directly.

---

## 4. SCREEN page

A SCREEN page replaces the inventory screen. It needs four parts:

1. `MenuType` via `DeferredRegister` (common code).
2. Server-side `MenuProvider` registration in `RegisterPageMenusEvent`.
3. A client `InventoryPage` with `kind() == SCREEN` and `ownsScreen(...)`.
4. Client screen registration via `RegisterMenuScreensEvent`.

### Common/server part

```java
package com.example.mymod;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ru.b4lmor.bookapi.api.RegisterPageMenusEvent;

@EventBusSubscriber(modid = MyMod.MODID)
public final class MyPageMenus {
    public static final ResourceLocation PAGE_ID =
            ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "my_page");

    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MyMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<MyMenu>> MY_MENU =
            MENUS.register("my_menu", () -> new MenuType<>(MyMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** Call from the mod constructor. */
    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }

    @SubscribeEvent
    static void onRegisterPageMenus(RegisterPageMenusEvent e) {
        e.register(PAGE_ID, player -> new SimpleMenuProvider(
                (id, inv, p) -> new MyMenu(id, inv),
                Component.translatable("mymod.page.my_page")));
    }
}
```

`RegisterPageMenusEvent` fires lazily on the server on the first request. The factory receives a `ServerPlayer` and
may return `null` to deny the request (e.g. no permission).

### Client page and screen

```java
@EventBusSubscriber(modid = MyMod.MODID, value = Dist.CLIENT)
public final class MyClientPages {
    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent e) {
        e.register(MyPageMenus.MY_MENU.get(), MyScreen::new);
    }
}
```

```java
public final class MyInventoryPage implements InventoryPage {
    @Override public ResourceLocation id() { return MyPageMenus.PAGE_ID; } // matches the server id
    @Override public Component title() { return Component.translatable("mymod.page.my_page"); }
    @Override public PageIcon icon() {
        return PageIcon.texture(
                ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "textures/gui/pages/my_page.png"),
                ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "textures/gui/pages/my_page_hovered.png"));
    }
    @Override public PageKind kind() { return PageKind.SCREEN; }
    @Override public boolean supports(AbstractContainerScreen<?> screen) {
        return screen instanceof InventoryScreen;
    }
    @Override public boolean ownsScreen(AbstractContainerScreen<?> screen) {
        return screen instanceof MyScreen;
    }
    // Optional: buttonX/buttonY, buttonTooltip
}
```

### SCREEN rules

- The client page's `id()` must match the id registered in `RegisterPageMenusEvent`.
- The menu must use the player's **real** `Inventory` slots, not copies.
- The core moves the carried item itself; do not touch `setCarried` without a reason.
- On its own screen, LMB on the button returns to the regular inventory; RMB/Shift+RMB cycle pages.
- Closing with E/Esc works like vanilla.
- The server rejects the request if the player is dead, in creative/spectator, has a foreign container open, or if
  the page is unknown / the factory returns `null`.
- `rememberLastPage=true`: pressing E in the inventory first opens the regular inventory and then requests the last
  SCREEN page (the inventory frame is hidden for up to 1.5 s). If the server refuses, the player stays in the
  inventory.
- SCREEN pages are not available in creative.

This repository has no built-in SCREEN pages: the minimal four-part example is above, and the menu/screen are
written as regular vanilla/NeoForge `AbstractContainerMenu` and `AbstractContainerScreen`.

---

## 5. Icons and resources

```java
// PNG exactly 20x18: modid:textures/gui/pages/my.png
PageIcon.texture(normalPng, hoveredPng);

// GUI sprite: path without textures/ and .png, e.g. minecraft:recipe_book/button
PageIcon.sprite(normalSprite, hoveredSprite);
```

The `tools/recolor_button.py` script helps recolor the default book icon (requires Pillow). Icons for third-party
pages are the mod's responsibility.

Localization: keys such as `mymod.page.my_page` and `mymod.page.my_page.hint` in your `lang/en_us.json` and
`lang/ru_ru.json`.

---

## 6. Window and input behavior

- **Resize**: the screen and panel are recreated. Scroll/search/selection must live in `ctx().state(...)`.
- **Regular window**: with the panel open, the inventory shifts right, just like with the recipe book.
- **Narrow window (<379 px)**: `ctx().narrow() == true`, the panel overlays the inventory and nothing shifts. The
  button stays clickable.
- **Clicks inside the panel** are consumed — the carried item is not dropped.
- **Keyboard**: while `capturesKeyboard() == true` (by default, an `EditBox` has focus), E and hotbar digits do not
  reach the screen. Esc always passes through.
- **Page switching** carries the open state over: if the panel was open, the new panel opens too. For `Recipes`,
  the vanilla book is the source of truth.

---

## 7. Client config

`config/bookuiapi-client.toml` is created on first launch:

```toml
disableRecipeBook = false
rememberLastPage = true
```

- `disableRecipeBook` — completely remove the vanilla recipe book (button and panel). If no custom pages are
  registered, the button disappears; PANEL pages keep working on recipe-book-capable screens.
- `rememberLastPage` — E opens the last SCREEN page.

An existing file is not overwritten with new defaults: delete it or edit it manually.

---

## 8. Limitations

- The creative inventory is not supported.
- PANEL pages are available only on screens with `RecipeUpdateListener`.
- SCREEN pages are available only in the regular inventory and on their own screens.
- The active page and open state are not persisted across game launches (reset on logout).
- `PageSwitcher` is an internal switching strategy; there is no public API yet to replace the cycle with a
  selection menu.
- One `id` — one page. Duplicates are logged and ignored.

---

## 9. Common mistakes

- **Importing `api.client.*` from common/server code.** Not allowed: common code must not pull in client classes.
- **Forgetting `MENUS.register(modBus)`.** Opening the menu fails with `Trying to access unbound value`.
- **`ownsScreen(...)` not matching the actual screen.** The core cannot tell that the screen belongs to the page.
- **State in panel fields.** Lost on resize — use `ctx().state(...)`.
- **Calling `renderTooltip` directly from a panel.** The tooltip ends up under slots. Use `ctx().tooltip(...)`.
- **Copying the inventory into the menu.** Item duplication and desync. Use slots from the real `Inventory`.
- **Different enable conditions on client and server.** A feature-gated SCREEN page will break.
- **Heavy logic in `supports(...)`.** It is called whenever available pages are determined.

---

## 10. Pre-release checklist

- [ ] The page is registered in the right event and on the right side.
- [ ] `id` is unique; for SCREEN it matches on client and server.
- [ ] `supports()` / `ownsScreen()` are correct.
- [ ] Resize does not lose state.
- [ ] Content tooltips go through `ctx().tooltip(...)`; custom button tooltips go through `buttonTooltip()`.
- [ ] Common code does not import `api.client.*`.
- [ ] For SCREEN: the `DeferredRegister` is attached to the bus, the screen is registered, and the menu uses real
      slots.
- [ ] Localization and icons are added.
- [ ] `./gradlew build` passes; behavior verified against `docs/USER_STORIES.md` acceptance criteria.
