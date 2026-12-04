---
name: book-ui-api
description: Guide for creating new menus/pages with Book UI API (PANEL and SCREEN), registration, widgets, and common pitfalls.
---

# Book UI API — Creating Menus/Pages

Use this skill when working with this repository’s API: adding new pages to the switcher opened by the recipe book button in the inventory.

## When to Use

- You need to add a new side panel (PANEL) in the inventory or screens that have a recipe book.
- You need to open a separate screen/menu from a page button (SCREEN).
- You need to understand API constraints (client/server split, resize, tooltips, focus, narrow mode).

## Core Model

- **Recipes** — the built-in vanilla page; enabled by default (`disableRecipeBook=false`). If there are no other pages, behavior stays fully vanilla.
- **PANEL** (`PageKind.PANEL`) — a panel to the left of the inventory, rendered over the recipe-book area. Client-side.
- **SCREEN** (`PageKind.SCREEN`) — replaces the screen/menu. Requires both sides: a client page + server menu registration.
- Book UI API itself is infrastructure; feature pages (stats, no-crafting inventory, etc.) are added by separate mods.
- Creative inventory is not supported.

Key classes:
- `ru.b4lmor.bookapi.api.client.InventoryPage` — page.
- `ru.b4lmor.bookapi.api.client.RegisterInventoryPagesEvent` — page registration, MOD bus, **client only**, fired lazily.
- `ru.b4lmor.bookapi.api.RegisterPageMenusEvent` — SCREEN menu registration, MOD bus, both sides.
- `ru.b4lmor.bookapi.api.client.PagePanel` — panel base class.
- `ru.b4lmor.bookapi.api.client.PageContext` — geometry/screen/deferred tooltips/state.

## Built-in Client Config

`config/bookuiapi-client.toml` (created on first launch):

```toml
disableRecipeBook = false
rememberLastPage = true
```

`disableRecipeBook` removes the vanilla recipe book and its button entirely; `rememberLastPage` opens the last SCREEN page when E is pressed. Existing values in an already-created config file are not overwritten by new defaults — delete the file or edit it manually.

## 1. PANEL Page (Fast Path)

Use for UI that lives next to the inventory.

### Registration (client)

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

Important: `RegisterInventoryPagesEvent` is an `IModBusEvent`, so do not specify `bus = ...` (deprecated/unnecessary).

### `InventoryPage` Implementation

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
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mymod", "dictionary");

    @Override public ResourceLocation id() { return ID; }
    @Override public Component title() { return Component.translatable("mymod.page.dictionary"); }
    @Override public PageIcon icon() {
        // 20x18 PNG or sprite
        return PageIcon.texture(
            ResourceLocation.fromNamespaceAndPath("mymod", "textures/gui/pages/dictionary.png"),
            ResourceLocation.fromNamespaceAndPath("mymod", "textures/gui/pages/dictionary_hovered.png")
        );
    }
    @Override public PageKind kind() { return PageKind.PANEL; }

    // Limit to the regular inventory only:
    @Override public boolean supports(AbstractContainerScreen<?> screen) {
        return screen instanceof InventoryScreen;
    }

    @Override public PagePanel createPanel(PageContext ctx) {
        return new MyDictionaryPanel();
    }

    @Override public int priority() { return 100; } // Recipes is always first

    // Optional: custom tooltip on the page button (hover).
    // Default (null) = title + "left click: open / close" + "right click: next / shift+right: previous".
    // Return an empty list to disable the tooltip entirely.
    @Override public List<Component> buttonTooltip() {
        return List.of(
            Component.translatable("mymod.page.dictionary"),
            Component.translatable("mymod.page.dictionary.hint").withStyle(ChatFormatting.GRAY),
            Component.translatable("bookuiapi.hint.toggle").withStyle(ChatFormatting.GRAY));
    }
}
```

### `PagePanel` Implementation

```java
package com.example.mymod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.b4lmor.bookapi.api.client.PagePanel;
import ru.b4lmor.bookapi.api.client.widgets.ScrollArea;

import java.util.List;

public final class MyDictionaryPanel extends PagePanel {
    // State survives resize: the screen is recreated, and so is the panel.
    private static final class State {
        double scroll;
        String selected = "";
    }

    private State st;
    private ScrollArea area;

    @Override
    protected void init() {
        st = ctx().state(State.class, State::new);
        int x = ctx().x(), y = ctx().y();
        area = new ScrollArea(x + 9, y + 22, 129, 134);
        area.setOffset(st.scroll);
        area.setContentHeight(400); // actual content height
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float pt) {
        st.scroll = area.offset();
        var font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("mymod.page.dictionary"), ctx().x() + 11, ctx().y() + 8, 0x404040, false);

        area.begin(g);
        int y = area.y() - area.offset();
        // draw content, shifted by y
        g.drawString(font, "Entry", area.x() + 2, y + 2, 0x404040, false);
        area.end(g);

        // Tooltips ONLY through ctx().tooltip(...), not direct renderTooltip here.
        if (mx >= area.x() && mx < area.x() + area.viewportWidth() && my >= area.y() && my < area.y() + area.viewportHeight()) {
            // example: ctx().tooltip(List.of(Component.literal("Hint")));
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (area.mouseScrolled(mx, my, sy)) return true;
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (area.mouseClicked(mx, my, button)) return true;
        return super.mouseClicked(mx, my, button);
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

### PANEL Rules

- **State across resize**: the panel is recreated. Store scroll/query/selection in `ctx().state(MyState.class, MyState::new)`.
- **Tooltips**: use `ctx().tooltip(...)` / `ctx().tooltip(stack)`. The core renders them in `ScreenEvent.Render.Post`, above slots.
- **Button tooltip**: override `InventoryPage.buttonTooltip()` to replace the hover text on the page button. `null` (default) = `title()` + navigation hints; empty list = no tooltip.
- **Child widgets**: add via `addChild(...)`, clear via `clearChildren()`. Do not mutate the child list directly.
- **Background**: `BookBackground` (147x166, recipe book style) is drawn by default. You can override `drawsBackground()`.
- **Keyboard**: `capturesKeyboard()` is true by default when focus is in an `EditBox`. Esc always passes through. Do not manually intercept E/digits.
- **Clicks**: clicks inside the panel are consumed by base `PagePanel` so the carried item does not drop.
- **Narrow window**: when width < 379, the panel overlays the inventory; use `ctx().narrow()` for adaptive layout.

## 2. Built-in Widgets

Package `ru.b4lmor.bookapi.api.client.widgets`:

- `BookBackground` — recipe book background (`WIDTH=147, HEIGHT=166`).
- `ScrollArea` — scrolling. Call `begin(g)`, draw with `-area.offset()`, `end(g)`, and forward mouse events.
- `PagedGrid<T>` — paged grid with recipe-book slots, navigation, wheel, and tooltips. Not a widget; call its methods from the panel.
- `IconButton` — GUI-sprite button.
- `EntityPreview` — entity rendering in GUI.

For search, use a regular `EditBox` and filter during rebuild/render.

## 3. SCREEN Page (Separate Screen/Menu)

Use when you need a full inventory replacement (different `AbstractContainerMenu`/`AbstractContainerScreen`).

### Required Flow

1. **Common/server menu registration** via `RegisterPageMenusEvent` (MOD bus, both sides).
2. **Register `MenuType`** via `DeferredRegister` and attach it to the MOD bus.
3. **Client page** as `InventoryPage` with `kind()==SCREEN` and `ownsScreen(...)`.
4. **Client screen registration** via `RegisterMenuScreensEvent`.

### Common/Server Part

```java
@EventBusSubscriber(modid = MyMod.MODID)
public final class MyPageMenus {
    public static final ResourceLocation PAGE_ID = ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "my_page");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MyMod.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<MyMenu>> MY_MENU =
        MENUS.register("my_menu", () -> new MenuType<>(MyMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus); // important: otherwise unbound value
    }

    @SubscribeEvent
    static void onRegisterPageMenus(RegisterPageMenusEvent e) {
        e.register(PAGE_ID, player -> new SimpleMenuProvider(
            (id, inv, p) -> new MyMenu(id, inv),
            Component.translatable("mymod.page.my_page")
        ));
    }
}
```

In the mod constructor: `MyPageMenus.register(modEventBus);`

### Client Part

```java
@EventBusSubscriber(modid = MyMod.MODID, value = Dist.CLIENT)
public final class MyClientPages {
    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent e) {
        e.register(MyPageMenus.MY_MENU.get(), MyScreen::new);
    }
}
```

Page:

```java
public final class MyInventoryPage implements InventoryPage {
    @Override public ResourceLocation id() { return MyPageMenus.PAGE_ID; } // must match server id
    @Override public Component title() { return Component.translatable("mymod.page.my_page"); }
    @Override public PageIcon icon() { return PageIcon.texture(..., ...); }
    @Override public PageKind kind() { return PageKind.SCREEN; }
    @Override public boolean ownsScreen(AbstractContainerScreen<?> screen) { return screen instanceof MyScreen; }
}
```

### SCREEN Rules

- The menu must use slots from the real player `Inventory`, not copies.
- The core transfers the carried item itself; do not touch `setCarried` manually without a reason.
- `RegisterPageMenusEvent` is fired lazily; the factory may return `null` to deny access (no permission, etc.).
- SCREEN pages are available only in `InventoryScreen` and on their own screens; unavailable in creative.
- On its own SCREEN page, LMB on the button returns to the regular inventory.
- You can register the menu/screen unconditionally and gate page visibility in the cycle with a client config; the server does not need to know whether the page is enabled on the client.

## 4. Icons and Resources

- `PageIcon.texture(normal, hovered)` — 20x18 PNG, path `modid:textures/gui/...png`.
- `PageIcon.sprite(...)` — GUI sprite.
- Button generation/recoloring: `tools/recolor_button.py` (see script/README; tests require Pillow).

## 5. Common Mistakes

- **Importing client API in common code**: not allowed. Split `api.client` and server/common.
- **Forgot `MENUS.register(modBus)`**: `Trying to access unbound value` when opening the menu.
- **`ownsScreen` does not match**: the core cannot tell the screen belongs to the page.
- **State in panel fields**: lost on resize. Use `ctx().state(...)`.
- **Tooltip via direct `renderTooltip` from panel**: rendered under slots/layers. Use `ctx().tooltip(...)`.
- **Menu copies Inventory**: dupes/desync. Use slots from the real player inventory.
- **Different enable condition on client and server**: feature-gated SCREEN pages break.
- **Expensive logic in `supports()`**: called while determining available pages; keep it lightweight.

## 6. Quick Checklist Before PR

- [ ] Page is registered in the correct event and on the correct side.
- [ ] `id` is unique; for SCREEN it matches on client/server.
- [ ] `supports()`/`ownsScreen()` are correct.
- [ ] Resize does not lose state.
- [ ] Tooltips go through `ctx().tooltip(...)`.
- [ ] No `api.client.*` imports from common/server code.
- [ ] For SCREEN: `DeferredRegister` is attached, screen registered, menu uses real slots.
- [ ] Localization/icons/textures added.
- [ ] `./gradlew compileJava` or `./gradlew build` passes.
