# Book UI API — Developer Guide

NeoForge 1.21.1 (Java 21). Turns the vanilla recipe book button into a page switcher so your mod can
add inventory pages without patching vanilla screens.

- LMB on the button opens/closes the active page; RMB / Shift+RMB cycles pages.
- Vanilla recipe book stays available by default.
- The library is infrastructure: you bring the page, the button/icon/tooltip/cycle/resize behavior is
  handled for you.

**Changelog:** [CHANGELOG.md](CHANGELOG.md). Full reference: [docs/API.md](docs/API.md).

## How to depend on it

CurseForge / Modrinth: install `bookuiapi` and require it:

```toml
# neoforge.mods.toml of your mod
[[dependencies.my_mod]]
modId="bookuiapi"
mandatory=true
versionRange="[1.0.2,)"
ordering=NONE
side=BOTH
```

Public API: `ru.b4lmor.bookapi.api` (common/server) and `ru.b4lmor.bookapi.api.client` (client).
`ru.b4lmor.bookapi.internal.*` is not API.

## Two page kinds

| | PANEL | SCREEN |
|---|---|---|
| What it is | Your UI in the recipe book area (147×166) next to the inventory | Full inventory replacement (your menu + screen) |
| Sides | Client-only | Client + server |
| Use when | List, grid, preview, stats — fits beside the inventory | You need a real `AbstractContainerMenu` / custom screen |

Availability: PANEL works on screens that implement `RecipeUpdateListener` (inventory, crafting table,
furnace, smoker, blast furnace). SCREEN works in the regular `InventoryScreen` and on its own screen.
Creative inventory is not supported.

## PANEL page

### 1. Register the page (client MOD bus)

```java
@EventBusSubscriber(modid = MyMod.MODID, value = Dist.CLIENT)
public final class MyPages {
    @SubscribeEvent
    static void pages(RegisterInventoryPagesEvent e) {
        e.register(new BestiaryPage());
    }
}
```

`RegisterInventoryPagesEvent` is an `IModBusEvent` — do not pass `bus = ...`.

### 2. Implement InventoryPage

```java
public final class BestiaryPage implements InventoryPage {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mymod", "bestiary");

    @Override public ResourceLocation id() { return ID; }
    @Override public Component title() { return Component.translatable("mymod.bestiary"); }

    @Override public PageIcon icon() {
        return PageIcon.texture(
            ResourceLocation.fromNamespaceAndPath("mymod", "textures/gui/pages/bestiary.png"),
            ResourceLocation.fromNamespaceAndPath("mymod", "textures/gui/pages/bestiary_hovered.png"));
    }

    @Override public PageKind kind() { return PageKind.PANEL; }

    // Only the regular inventory. Omit this to show on crafting table/furnace screens too.
    @Override public boolean supports(AbstractContainerScreen<?> s) { return s instanceof InventoryScreen; }

    @Override public PagePanel createPanel(PageContext ctx) { return new BestiaryPanel(); }
    @Override public int priority() { return 100; } // Recipes is always first
}
```

Notes:

- `id()` must be unique. A duplicate is logged and ignored (first registration wins).
- `supports(screen)` is called often — keep it cheap.
- `icon()`: `PageIcon.texture(normal, hovered)` — 20×18 PNG. `PageIcon.sprite(normal, hovered)` — GUI
  sprite (path without `textures/` and `.png`, e.g. `minecraft:recipe_book/button`).
- `buttonTooltip()` (default `null`): `null` = `title()` + navigation hints; `List.of()` = no tooltip;
  non-empty list = exactly your lines. The tooltip is shown only while the mouse is over the button.

```java
@Override
public List<Component> buttonTooltip() {
    return List.of(
        Component.translatable("mymod.bestiary"),
        Component.translatable("mymod.bestiary.hint").withStyle(ChatFormatting.GRAY));
}
```

### 3. Implement PagePanel

```java
public final class BestiaryPanel extends PagePanel {
    // State lives outside the panel: the panel is recreated on every screen resize.
    private static final class State { double scroll; String selected = ""; }

    private State st;
    private ScrollArea area;

    @Override
    protected void init() {
        st = ctx().state(State.class, State::new); // one instance per page+type, kept until world exit
        area = new ScrollArea(ctx().x() + 9, ctx().y() + 22, 129, 134);
        area.setOffset(st.scroll);
        area.setContentHeight(600);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float pt) {
        st.scroll = area.offset();
        var font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("mymod.bestiary"),
                ctx().x() + 11, ctx().y() + 8, 0x404040, false);

        area.begin(g);
        int top = area.y() - area.offset();
        // draw content shifted by top / -area.offset()
        g.drawString(font, "Wolf", area.x() + 2, top + 2, 0x404040, false);
        area.end(g);

        // Tooltips: ALWAYS via ctx().tooltip(...). Never render tooltip directly from the panel.
        if (isMouseOverEntry(mx, my)) {
            ctx().tooltip(List.of(Component.literal("Wolf"), Component.literal("neutral").withStyle(ChatFormatting.GRAY)));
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

Rules:

- **Resize-safe state**: panel fields are lost on resize. Keep scroll/query/selection in
  `ctx().state(MyState.class, MyState::new)`.
- **Tooltips**: use `ctx().tooltip(lines)` / `ctx().tooltip(itemStack)` / `ctx().tooltip(g -> ...)`.
  They are rendered in `ScreenEvent.Render.Post` (above slots and durability bars). Direct
  `renderTooltip` from a panel renders under slots.
- **Children**: add with `addChild(widget)`, clear with `clearChildren()`. Do not mutate the list.
- **Clicks/scroll** inside the panel are consumed so the carried item is not dropped.
- **Keyboard**: captured only while an `EditBox` has focus (E and hotbar digits don't reach the screen).
  Esc always passes through. Override `capturesKeyboard()` to change this.
- **Background**: drawn by the core (recipe-book style). Override `drawsBackground()` to return `false`
  to draw your own.
- **Narrow window** (`< 379` px): `ctx().narrow()` is `true` and the panel overlays the inventory
  instead of shifting it.

`PageContext` gives you: `screen()`, `x()/y()/width()/height()` (147×166 frame), `narrow()`,
`tooltip(...)`, `state(type, factory)`.

## Built-in widgets

`ru.b4lmor.bookapi.api.client.widgets`:

- **`ScrollArea`** — vertical scroll with scrollbar/wheel/drag. Call `begin(g)`, draw content shifted by
  `-offset()`, call `end(g)`. Forward mouse events (see example). Not a child widget.
- **`PagedGrid<T>`** — paged grid with recipe-book slots, prev/next arrows, wheel and per-cell tooltips.
  Not a child widget; call `render`/`mouseClicked`/`mouseScrolled` from the panel.
  ```java
  PagedGrid<ItemStack> grid = new PagedGrid<>(ctx(), x, y, cols, rows, cell,
          (g, stack, gx, gy, size) -> g.renderItem(stack, gx + 1, gy + 1),
          stack -> open(stack),
          stack -> Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
  ```
- **`IconButton`** — GUI-sprite button with tooltip (`addChild(...)`).
- **`EntityPreview`** — renders a living entity inside a rectangle.
- **`BookBackground`** — the 147×166 recipe-book background (`render(g, x, y)`).

## SCREEN page

Full inventory replacement. Requires four parts.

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
    public static final ResourceLocation PAGE_ID = ResourceLocation.fromNamespaceAndPath(MyMod.MODID, "my_page");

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

SCREEN rules:

- `id()` must match the server registration.
- The menu must use the player's **real** `Inventory` slots, not copies. The core moves the carried
  item itself — do not touch `setCarried`.
- On its own screen the core places the button: LMB returns to inventory, RMB/Shift+RMB cycles.
- The server ignores requests when the player is dead/creative/spectator, a foreign container is open,
  the page is unknown, or the factory returns `null`.
- Not available in creative.

## Client config

`config/bookuiapi-client.toml` (created on first launch):

```toml
disableRecipeBook = false   # hide the vanilla recipe book button/panel completely
rememberLastPage = true     # E reopens the last SCREEN page
```

`disableRecipeBook` only removes the recipe book; PANEL pages still work on recipe-book-capable screens.
If no pages exist, the button just disappears. `rememberLastPage` reopens the last SCREEN page with E
(the inventory frame is hidden for up to 1.5 s while waiting for the server; refusal keeps you in the
inventory). Existing config files keep their old values — delete or edit manually.

## Common mistakes

- Importing `api.client.*` from common/server code — not allowed (split client and common).
- Forgetting `MENUS.register(modBus)` — `Trying to access unbound value`.
- `id()` mismatch between client and server, or `ownsScreen` not matching the actual screen.
- Storing state in panel fields — lost on resize; use `ctx().state(...)`.
- Rendering tooltips directly from a panel — they render under slots; use `ctx().tooltip(...)`.
- Menu built from inventory copies — dupes/desync; use real `Inventory` slots.
- Heavy logic in `supports()` — it's called while computing available pages.

## Limits

- Creative inventory: not supported.
- PANEL: only on `RecipeUpdateListener` screens. SCREEN: only in regular inventory and on its own screen.
- One page per `id` (duplicates logged, first wins).
- Open state and last page are not persisted across game restarts.
- Only the cycle switcher exists; there is no public page-selection menu API yet.

## More

- [docs/API.md](docs/API.md) — full reference (all methods and edge cases)
- [docs/USER_STORIES.md](docs/USER_STORIES.md) — behavior and acceptance criteria
- [docs/VISION.md](docs/VISION.md) — project scope
