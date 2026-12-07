package ru.b4lmor.bookapi.internal.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;
import ru.b4lmor.bookapi.BookUIAPI;
import ru.b4lmor.bookapi.api.client.InventoryPage;
import ru.b4lmor.bookapi.api.client.PageContext;
import ru.b4lmor.bookapi.api.client.PageKind;
import ru.b4lmor.bookapi.api.client.PagePanel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Один экземпляр на каждую инициализацию экрана (ресайз создаёт новый). Всё долгоживущее лежит в {@link PageState}.
 * Два вида хостов: экран с ванильной книгой рецептов (подменяем её кнопку) и "свой" экран SCREEN-страницы.
 */
final class PageSession implements PageContext {
    @Nullable static PageSession current;

    final AbstractContainerScreen<?> screen;
    private final List<InventoryPage> pages;
    @Nullable private final InventoryPage owner;
    @Nullable private final ImageButton vanilla;
    @Nullable private final RecipeBookComponent book;
    private final boolean narrow;
    private final int dx;
    final PageButton button;
    final PanelHost host = new PanelHost(this);
    private InventoryPage active;
    @Nullable PagePanel panel;

    private PageSession(AbstractContainerScreen<?> screen, List<InventoryPage> pages, @Nullable InventoryPage owner,
                        @Nullable ImageButton vanilla, @Nullable RecipeBookComponent book,
                        int x, int y, int w, int h) {
        this.screen = screen;
        this.pages = pages;
        this.owner = owner;
        this.vanilla = vanilla;
        this.book = book;
        this.narrow = screen.width < 379;
        this.dx = vanilla != null ? vanilla.getX() - screen.getGuiLeft() : 0; // до любых наших сдвигов leftPos
        this.active = owner != null ? owner : pages.get(0);
        this.button = new PageButton(this, x, y, w, h);
    }

    @Nullable
    static PageSession of(Screen screen) {
        PageSession s = current;
        return s != null && s.screen == screen ? s : null;
    }

    // ------------------------------------------------------------------ подключение к экрану

    static void attach(ScreenEvent.Init.Post e, AbstractContainerScreen<?> screen) {
        current = null;
        PageState.tooltip = null;
        PageRegistry.ensureLoaded();
        if (Minecraft.getInstance().player == null) return;

        InventoryPage owner = PageRegistry.ownerOf(screen);
        if (owner != null) {                       // свой экран SCREEN-страницы
            List<InventoryPage> pages = PageRegistry.pagesForInventory();
            if (!pages.contains(owner)) {
                pages = new ArrayList<>(pages);
                pages.add(owner);
            }
            PageSession s = new PageSession(screen, pages, owner, null, null,
                    owner.buttonX(screen), owner.buttonY(screen), 20, 18);
            PageState.rememberedScreenPage = owner.id();
            e.addListener(s.button);
            current = s;
            return;
        }

        if (!(screen instanceof RecipeUpdateListener listener)) return;
        boolean noBook = ClientConfig.DISABLE_RECIPE_BOOK.get();
        List<InventoryPage> pages = PageRegistry.pagesFor(screen);
        if (!noBook && pages.size() < 2) return;   // без отключения книги: полностью ванильное поведение

        ImageButton v = findVanillaButton(e.getListenersList());
        if (v == null) {
            BookUIAPI.LOGGER.debug("[bookuiapi] vanilla recipe button not found on {}, leaving screen untouched", screen.getClass().getName());
            return;
        }
        if (pages.isEmpty()) {                      // книга отключена и страниц нет: просто убираем кнопку
            if (listener.getRecipeBookComponent().isVisible()) v.onPress(); // закрыть, если открылась из сохранённых настроек
            e.removeListener(v);
            return;
        }
        PageSession s = new PageSession(screen, pages, null, v, listener.getRecipeBookComponent(),
                v.getX(), v.getY(), v.getWidth(), v.getHeight());
        current = s;
        s.restore();
        e.removeListener(v);                       // кнопку не уничтожаем: ей вызывается onPress() для переключения книги
        e.addListener(s.button);                   // кнопка раньше хоста: клики по ней приоритетнее панели
        e.addListener(s.host);
        s.autoOpenRememberedPage();
    }

    /**
     * Ванильная кнопка: {@code ImageButton} 20x18. Если таких несколько (другие моды), берём точный класс
     * {@code ImageButton} (подклассы - чужие кнопки), иначе первую. Определение по спрайту невозможно без AT на приватное поле.
     */
    @Nullable
    private static ImageButton findVanillaButton(List<GuiEventListener> listeners) {
        ImageButton fallback = null;
        for (GuiEventListener l : listeners) {
            if (l instanceof ImageButton b && b.getWidth() == 20 && b.getHeight() == 18) {
                if (b.getClass() == ImageButton.class) return b;
                if (fallback == null) fallback = b;
            }
        }
        return fallback;
    }

    /** Восстановление состояния после (пере)создания экрана. */
    private void restore() {
        InventoryPage want = PageRegistry.byId(PageState.active);
        active = want != null && want.kind() == PageKind.PANEL && pages.contains(want) ? want : pages.get(0);
        if (isRecipes(active)) {
            PageState.open = book.isVisible();     // источник истины - ванильная книга
        } else {
            if (book.isVisible()) toggleVanilla(); // ванильная книга могла открыться из сохранённых настроек
            panel = newPanel(active);
            if (panel != null && PageState.open) panel.fireShown();
        }
        PageState.active = active.id();
        layout();
    }

    /** Опция "E открывает последнюю страницу": сначала обычный инвентарь, затем запрос; сервер откажет - останемся в инвентаре. */
    private void autoOpenRememberedPage() {
        if (!(screen instanceof InventoryScreen) || !ClientConfig.REMEMBER_LAST_PAGE.get()) return;
        if (PageState.autoAlreadyChecked(screen)) return;
        InventoryPage target = PageRegistry.byId(PageState.rememberedScreenPage);
        if (target == null || target.kind() != PageKind.SCREEN || !pages.contains(target)) return;
        PageState.hideScreen = screen;                       // скрываем кадр инвентаря до ответа (таймаут 1.5 с)
        PageState.hideUntilMs = Util.getMillis() + 1500;
        PageNet.requestPage(target.id());
    }

    // ------------------------------------------------------------------ состояние

    InventoryPage active() { return active; }

    private boolean isRecipes(InventoryPage p) { return p == PageRegistry.RECIPES; }

    boolean isOpen() { return isRecipes(active) ? book.isVisible() : PageState.open; }

    boolean panelVisible() { return panel != null && owner == null && !isRecipes(active) && PageState.open; }

    private void toggleVanilla() {
        vanilla.onPress(); // переключает книгу, сохраняет настройку и двигает ванильную кнопку/leftPos
    }

    @Nullable
    private PagePanel newPanel(InventoryPage page) {
        try {
            PagePanel p = page.createPanel(this);
            p.bind(this);
            return p;
        } catch (Exception ex) {
            BookUIAPI.LOGGER.error("[bookuiapi] page '{}' failed to create its panel", page.id(), ex);
            return null;
        }
    }

    /** Сдвиг инвентаря как RecipeBookComponent.updateScreenPosition; для "Рецептов" его делает сама ваниль. */
    private void layout() {
        if (owner != null || isRecipes(active)) return;
        boolean shift = PageState.open && !narrow;
        screen.leftPos = shift
                ? 177 + (screen.width - screen.getXSize() - 200) / 2
                : (screen.width - screen.getXSize()) / 2;
    }

    void syncButton(PageButton b) {
        if (owner != null) b.setPosition(owner.buttonX(screen), owner.buttonY(screen));
        else b.setPosition(screen.getGuiLeft() + dx, vanilla.getY());
    }

    // ------------------------------------------------------------------ действия кнопки

    void onLeftClick() {
        if (owner != null) {                       // на SCREEN-странице ЛКМ = вернуться в инвентарь
            PageState.rememberedScreenPage = null;
            PageNet.goToInventory();
            return;
        }
        setOpen(!isOpen());
    }

    private void setOpen(boolean open) {
        if (isRecipes(active)) {
            if (book.isVisible() != open) toggleVanilla();
            PageState.open = book.isVisible();
        } else if (panel != null && PageState.open != open) {
            PageState.open = open;
            if (open) panel.fireShown();
            else { panel.fireHidden(); host.clearFocus(); }
            layout();
        }
    }

    void onRightClick(boolean backwards) {
        InventoryPage next = CyclingSwitcher.INSTANCE.select(pages, active, backwards);
        if (next != null && next != active) switchTo(next);
    }

    private void switchTo(InventoryPage next) {
        if (next.kind() == PageKind.SCREEN) {      // меняет экран сервер; состояние не трогаем, пока он не ответит
            PageNet.requestPage(next.id());
            return;
        }
        if (owner != null) {                       // со своего экрана на панель/рецепты: через ванильный инвентарь
            PageState.active = next.id();
            PageState.rememberedScreenPage = null;
            PageNet.goToInventory();
            return;
        }
        boolean wasOpen = isOpen();                // открытое состояние переносим на новую страницу
        if (isRecipes(active)) {
            if (book.isVisible()) toggleVanilla();
        } else if (panel != null && PageState.open) {
            panel.fireHidden();
            host.clearFocus();
        }
        active = next;
        PageState.active = next.id();
        if (isRecipes(next)) {
            panel = null;
            if (wasOpen != book.isVisible()) toggleVanilla();
            PageState.open = book.isVisible();
        } else {
            panel = newPanel(next);
            PageState.open = wasOpen;
            if (wasOpen && panel != null) panel.fireShown();
        }
        layout();
    }

    // ------------------------------------------------------------------ PageContext

    @Override public AbstractContainerScreen<?> screen() { return screen; }
    @Override public int x() { return (screen.width - 147) / 2 - (narrow ? 0 : 86); }
    @Override public int y() { return (screen.height - 166) / 2; }
    @Override public int width() { return 147; }
    @Override public int height() { return 166; }
    @Override public boolean narrow() { return narrow; }

    @Override
    public void tooltip(List<? extends Component> lines) {
        PageState.tooltip = new PageState.Tip(lines, null);
    }

    @Override
    public void tooltip(ItemStack stack) {
        tooltip(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
    }

    @Override
    public void tooltip(Consumer<GuiGraphics> renderer) {
        PageState.tooltip = new PageState.Tip(null, renderer);
    }

    @Override
    public <T> T state(Class<T> type, Supplier<T> factory) {
        return PageState.pageState(active.id(), type, factory);
    }
}
