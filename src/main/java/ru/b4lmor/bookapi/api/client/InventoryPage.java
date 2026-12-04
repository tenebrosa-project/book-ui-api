package ru.b4lmor.bookapi.api.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Страница инвентаря (клиентская сторона). Регистрируется в {@link RegisterInventoryPagesEvent}
 * (событие на шине мода, только клиент): подписчик должен быть клиентским ({@code value = Dist.CLIENT}).
 * <p>
 * Почему интерфейс клиентский: он ссылается на клиентские классы экранов, а серверу нужен лишь id страницы
 * и меню ({@code RegisterPageMenusEvent}).
 * <p>
 * Креатив: книги рецептов в креативном инвентаре нет, страницы там не поддерживаются.
 */
public interface InventoryPage {
    /** Уникальный id (дубликат логируется как ошибка и игнорируется). Для SCREEN совпадает с id в RegisterPageMenusEvent. */
    ResourceLocation id();

    /** Название страницы: первая строка стандартного тултипа кнопки (см. {@link #buttonTooltip()}). */
    Component title();

    /**
     * Строки тултипа кнопки при наведении. {@code null} (по умолчанию) — стандартный вид:
     * {@link #title()} плюс подсказки "ЛКМ: открыть / закрыть" и "ПКМ: следующая, Shift+ПКМ: предыдущая".
     * Пустой список — тултипа нет. Список читается в том же кадре, поэтому менять его после возврата не нужно.
     */
    @Nullable
    default List<Component> buttonTooltip() { return null; }

    PageIcon icon();

    PageKind kind();

    /** Порядок в цикле переключения (меньше = раньше; встроенные "Рецепты" всегда первые). */
    default int priority() { return 0; }

    /**
     * Доступна ли страница на этом экране. PANEL-страницы предлагаются только на экранах с книгой рецептов
     * ({@code RecipeUpdateListener}); SCREEN-страницы только в {@code InventoryScreen} и на своих экранах.
     * Для проверки "только в инвентаре": {@code screen instanceof InventoryScreen}.
     */
    default boolean supports(AbstractContainerScreen<?> screen) { return true; }

    /** PANEL: создать панель. Вызывается при каждом (пере)создании экрана (ресайз), состояние держи в {@link PageContext#state}. */
    default PagePanel createPanel(PageContext ctx) {
        throw new UnsupportedOperationException("createPanel is only for PANEL pages: " + id());
    }

    /**
     * SCREEN: принадлежит ли страница этому экрану. На таких экранах ядро само ставит кнопку переключателя.
     * Экран должен быть зарегистрирован обычным {@code RegisterMenuScreensEvent}.
     */
    default boolean ownsScreen(AbstractContainerScreen<?> screen) { return false; }

    /** SCREEN: позиция кнопки на своём экране (по умолчанию как в инвентаре: leftPos+104, height/2-22). */
    default int buttonX(AbstractContainerScreen<?> screen) { return screen.getGuiLeft() + 104; }

    default int buttonY(AbstractContainerScreen<?> screen) { return screen.height / 2 - 22; }
}
