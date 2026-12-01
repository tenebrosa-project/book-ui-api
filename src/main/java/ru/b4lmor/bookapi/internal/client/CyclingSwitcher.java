package ru.b4lmor.bookapi.internal.client;

import org.jetbrains.annotations.Nullable;
import ru.b4lmor.bookapi.api.client.InventoryPage;
import ru.b4lmor.bookapi.api.client.PageSwitcher;

import java.util.List;

/** ПКМ: следующая страница, Shift+ПКМ: предыдущая (по кругу). */
final class CyclingSwitcher implements PageSwitcher {
    static final PageSwitcher INSTANCE = new CyclingSwitcher();

    @Nullable
    @Override
    public InventoryPage select(List<InventoryPage> available, InventoryPage current, boolean backwards) {
        if (available.size() < 2) return null;
        int i = available.indexOf(current);
        int n = available.size();
        return available.get(((i < 0 ? 0 : i) + (backwards ? n - 1 : 1)) % n);
    }
}
