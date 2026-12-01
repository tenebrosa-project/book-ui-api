package ru.b4lmor.bookapi.internal.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Клиентское состояние вне экрана (экран пересоздаётся при ресайзе). Сбрасывается при выходе из мира. */
final class PageState {
    /** Активная страница на текущем экране (id). */
    static ResourceLocation active = PageRegistry.RECIPES_ID;
    /** Открыта ли панель (для Recipes источник истины - ванильная книга, поле синхронизируется при init). */
    static boolean open;
    /** Последняя открытая SCREEN-страница (для опции "E открывает последнюю страницу"). */
    @Nullable static ResourceLocation rememberedScreenPage;
    static boolean suppressAutoOnce;
    @Nullable private static WeakReference<Screen> autoChecked;
    /** Пока true, экран инвентаря не рисуется (ждём ответ сервера при автооткрытии страницы). */
    @Nullable static Screen hideScreen;
    static long hideUntilMs;

    private static final Map<ResourceLocation, Map<Class<?>, Object>> PAGE_STATE = new HashMap<>();

    record Tip(@Nullable List<? extends Component> lines, @Nullable Consumer<GuiGraphics> custom) {}
    @Nullable static Tip tooltip;

    private PageState() {}

    @SuppressWarnings("unchecked")
    static <T> T pageState(ResourceLocation page, Class<T> type, java.util.function.Supplier<T> factory) {
        return (T) PAGE_STATE.computeIfAbsent(page, k -> new HashMap<>()).computeIfAbsent(type, k -> factory.get());
    }

    /** true, если для этого экрана автопроверка уже выполнялась (или подавлена один раз). */
    static boolean autoAlreadyChecked(Screen s) {
        if (autoChecked != null && autoChecked.get() == s) return true;
        autoChecked = new WeakReference<>(s);
        if (suppressAutoOnce) {
            suppressAutoOnce = false;
            return true;
        }
        return false;
    }

    static void reset() {
        active = PageRegistry.RECIPES_ID;
        open = false;
        rememberedScreenPage = null;
        suppressAutoOnce = false;
        autoChecked = null;
        hideScreen = null;
        tooltip = null;
        PAGE_STATE.clear();
    }
}
