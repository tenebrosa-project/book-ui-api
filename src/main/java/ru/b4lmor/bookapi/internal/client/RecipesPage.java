package ru.b4lmor.bookapi.internal.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import ru.b4lmor.bookapi.api.client.InventoryPage;
import ru.b4lmor.bookapi.api.client.PageIcon;
import ru.b4lmor.bookapi.api.client.PageKind;

/** Встроенная страница "Рецепты": обёртка над ванильной книгой (ядро вызывает ванильную кнопку, см. PageSession). */
final class RecipesPage implements InventoryPage {
    // имена спрайтов ванильные: recipe_book/button и recipe_book/button_highlighted
    private static final PageIcon ICON = PageIcon.sprite(
            ResourceLocation.withDefaultNamespace("recipe_book/button"),
            ResourceLocation.withDefaultNamespace("recipe_book/button_highlighted"));

    @Override public ResourceLocation id() { return PageRegistry.RECIPES_ID; }
    @Override public Component title() { return Component.translatable("bookuiapi.page.recipes"); }
    @Override public PageIcon icon() { return ICON; }
    @Override public PageKind kind() { return PageKind.PANEL; }
    @Override public int priority() { return Integer.MIN_VALUE; }
    @Override public boolean supports(AbstractContainerScreen<?> screen) { return screen instanceof RecipeUpdateListener; }
}
