package ru.b4lmor.bookapi.internal.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    public static final ModConfigSpec SPEC;
    /** E открывает последнюю SCREEN-страницу (по умолчанию включено). */
    public static final ModConfigSpec.BooleanValue REMEMBER_LAST_PAGE;
    /** Полностью отключить ванильную книгу рецептов (кнопки и панели рецептов нет). */
    public static final ModConfigSpec.BooleanValue DISABLE_RECIPE_BOOK;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        DISABLE_RECIPE_BOOK = b.comment("Completely disable the vanilla recipe book (no button, no panel)")
                .define("disableRecipeBook", false);
        REMEMBER_LAST_PAGE = b.comment("Remember the last full-screen page and open it with the inventory key (E)")
                .define("rememberLastPage", true);
        SPEC = b.build();
    }

    private ClientConfig() {}
}
