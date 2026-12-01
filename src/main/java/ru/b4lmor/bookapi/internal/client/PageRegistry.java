package ru.b4lmor.bookapi.internal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModLoader;
import org.jetbrains.annotations.Nullable;
import ru.b4lmor.bookapi.BookUIAPI;
import ru.b4lmor.bookapi.api.client.InventoryPage;
import ru.b4lmor.bookapi.api.client.PageKind;
import ru.b4lmor.bookapi.api.client.RegisterInventoryPagesEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class PageRegistry {
    static final ResourceLocation RECIPES_ID = BookUIAPI.id("recipes");
    static final RecipesPage RECIPES = new RecipesPage();

    private static final Map<ResourceLocation, InventoryPage> PAGES = new LinkedHashMap<>();
    private static boolean loaded;
    @Nullable private static InventoryScreen probe;

    private PageRegistry() {}

    /** Лениво (главный поток, все моды уже загружены): встроенные страницы, затем событие для сторонних. */
    static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        add(RECIPES);
        ModLoader.postEvent(new RegisterInventoryPagesEvent(PageRegistry::add));
    }

    private static void add(InventoryPage p) {
        if (PAGES.putIfAbsent(p.id(), p) != null) {
            BookUIAPI.LOGGER.error("[bookuiapi] page '{}' is already registered, ignoring duplicate", p.id());
        }
    }

    @Nullable
    static InventoryPage byId(@Nullable ResourceLocation id) {
        return id == null ? null : PAGES.get(id);
    }

    private static List<InventoryPage> sorted(List<InventoryPage> list) {
        list.sort(Comparator.comparingInt(InventoryPage::priority).thenComparing(p -> p.id().toString()));
        return list;
    }

    /** Страницы, доступные на этом экране (первой всегда идут "Рецепты"). */
    static List<InventoryPage> pagesFor(AbstractContainerScreen<?> screen) {
        boolean creative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
        List<InventoryPage> out = new ArrayList<>();
        for (InventoryPage p : PAGES.values()) {
            if (p == RECIPES && ClientConfig.DISABLE_RECIPE_BOOK.get()) continue;
            boolean ok = p.kind() == PageKind.PANEL
                    ? screen instanceof RecipeUpdateListener && p.supports(screen)
                    : screen instanceof InventoryScreen && !creative && p.supports(screen);
            if (ok) out.add(p);
        }
        return sorted(out);
    }

    /** Список для "своих" экранов SCREEN-страниц: то, что доступно в обычном инвентаре. */
    static List<InventoryPage> pagesForInventory() {
        if (probe == null || Minecraft.getInstance().player == null) {
            if (Minecraft.getInstance().player == null) return List.of(RECIPES);
        }
        // пробный экземпляр нужен только как аргумент supports(); он не инициализируется и не рисуется
        if (probe == null) probe = new InventoryScreen(Minecraft.getInstance().player);
        return pagesFor(probe);
    }

    @Nullable
    static InventoryPage ownerOf(AbstractContainerScreen<?> screen) {
        for (InventoryPage p : PAGES.values()) {
            if (p.kind() == PageKind.SCREEN && p.ownsScreen(screen)) return p;
        }
        return null;
    }

    static void reset() {
        probe = null;
    }
}
