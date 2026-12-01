package ru.b4lmor.bookapi.api.client.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import ru.b4lmor.bookapi.BookUIAPI;

/** Фон в стиле книги рецептов (кастомная текстура без лупы поиска). */
public final class BookBackground {
    public static final int WIDTH = 147, HEIGHT = 166;
    private static final ResourceLocation TEX = BookUIAPI.id("textures/gui/recipe_book_clear.png");

    private BookBackground() {}

    public static void render(GuiGraphics g, int x, int y) {
        g.blit(TEX, x, y, 1, 1, WIDTH, HEIGHT);
    }
}
