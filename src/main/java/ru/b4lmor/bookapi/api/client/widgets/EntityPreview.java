package ru.b4lmor.bookapi.api.client.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

/**
 * Рендер сущности в GUI (превью игрока/моба). Обёртка над
 * {@code InventoryScreen.renderEntityInInventoryFollowsMouse} с вписыванием в область.
 * {@code lookX/lookY} - "подставная" позиция мыши, куда смотрит модель.
 */
public final class EntityPreview {
    private EntityPreview() {}

    public static void render(GuiGraphics g, int x1, int y1, int x2, int y2, int padding, LivingEntity e, float lookX, float lookY) {
        float w = Math.max(e.getBbWidth(), 0.1f), h = Math.max(e.getBbHeight(), 0.1f);
        int scale = Math.max(1, (int) Math.min((x2 - x1 - padding) / w, (y2 - y1 - padding) / h));
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, scale, 0.0f, lookX, lookY, e);
    }
}
