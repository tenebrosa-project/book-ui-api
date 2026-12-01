package ru.b4lmor.bookapi.api.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Контекст панели: геометрия, экран-хозяин, отложенные тултипы и состояние, переживающее ресайз. */
public interface PageContext {
    AbstractContainerScreen<?> screen();

    /** Рамка панели (147x166, как книга рецептов). */
    int x();
    int y();
    int width();
    int height();

    /** true, если окно узкое (&lt;379) и панель перекрывает инвентарь вместо сдвига. */
    boolean narrow();

    /**
     * Отложить тултип: он нарисуется в {@code ScreenEvent.Render.Post}, поверх полосок прочности и счётчиков слотов.
     * Вызывай во время рендера панели; остаётся последний запрос кадра.
     */
    void tooltip(List<? extends Component> lines);

    /** Отложенный тултип предмета (ванильные строки). */
    void tooltip(ItemStack stack);

    /** Отложенная произвольная отрисовка (координаты мыши берёшь сам). */
    void tooltip(Consumer<GuiGraphics> renderer);

    /**
     * Состояние страницы вне экрана: один объект на тип и страницу, живёт до выхода из мира.
     * Экран пересоздаётся при ресайзе, поэтому поиск/прокрутку/выбор храни здесь.
     */
    <T> T state(Class<T> type, Supplier<T> factory);
}
