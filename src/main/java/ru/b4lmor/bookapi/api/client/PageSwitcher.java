package ru.b4lmor.bookapi.api.client;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Стратегия выбора страницы по ПКМ. Сейчас единственная реализация - цикл (ПКМ вперёд, Shift+ПКМ назад);
 * позже её можно заменить меню выбора, не трогая остальное ядро.
 */
public interface PageSwitcher {
    /**
     * @param available доступные на этом экране страницы в порядке показа (всегда содержит {@code current})
     * @return страница, которую нужно активировать, или {@code null} - ничего не менять
     */
    @Nullable
    InventoryPage select(List<InventoryPage> available, InventoryPage current, boolean backwards);
}
