package ru.b4lmor.bookapi.api.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Иконка кнопки страницы (20x18) в обычном и hovered-варианте.
 * <ul>
 *   <li>{@link #sprite}: GUI-спрайт (путь без {@code textures/} и {@code .png}, напр. {@code minecraft:recipe_book/button});</li>
 *   <li>{@link #texture}: PNG ровно 20x18 (путь вида {@code modid:textures/gui/x.png}).</li>
 * </ul>
 * Готовые иконки можно получить скриптом {@code tools/recolor_button.py}.
 */
public record PageIcon(ResourceLocation normal, ResourceLocation hovered, boolean sprite) {
    public static PageIcon sprite(ResourceLocation normal, ResourceLocation hovered) {
        return new PageIcon(normal, hovered, true);
    }

    public static PageIcon texture(ResourceLocation normal, ResourceLocation hovered) {
        return new PageIcon(normal, hovered, false);
    }

    public void render(GuiGraphics g, int x, int y, int w, int h, boolean isHovered) {
        ResourceLocation rl = isHovered ? hovered : normal;
        if (sprite) g.blitSprite(rl, x, y, w, h);
        else g.blit(rl, x, y, 0, 0, w, h, w, h);
    }
}
