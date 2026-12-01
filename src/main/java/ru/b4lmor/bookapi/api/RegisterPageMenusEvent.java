package ru.b4lmor.bookapi.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;
import ru.b4lmor.bookapi.BookUIAPI;

import java.util.Map;
import java.util.function.Function;

/**
 * Серверная часть SCREEN-страниц (событие на шине мода, вызывается на обеих сторонах, лениво - при первом запросе).
 * <p>
 * Клиентская часть страницы ({@code InventoryPage}) регистрируется отдельно и только на клиенте;
 * здесь сервер узнаёт, какое меню открывать по id страницы.
 * <pre>{@code
 * @SubscribeEvent
 * static void onRegister(RegisterPageMenusEvent e) {
 *     e.register(MyPage.ID, player -> new SimpleMenuProvider(
 *             (id, inv, p) -> new MyMenu(id, inv), Component.literal("My page")));
 * }
 * }</pre>
 * Фабрика вызывается на сервере в момент запроса игрока; вернув {@code null}, она отклоняет запрос
 * (например, нет прав). Меню должно использовать слоты инвентаря игрока из {@code Inventory},
 * а не копии. Предмет на курсоре ядро переносит само: не нужно трогать {@code setCarried}.
 */
public final class RegisterPageMenusEvent extends Event implements IModBusEvent {
    private final Map<ResourceLocation, Function<ServerPlayer, MenuProvider>> menus;

    public RegisterPageMenusEvent(Map<ResourceLocation, Function<ServerPlayer, MenuProvider>> menus) {
        this.menus = menus;
    }

    public void register(ResourceLocation pageId, Function<ServerPlayer, MenuProvider> factory) {
        if (menus.putIfAbsent(pageId, factory) != null) {
            BookUIAPI.LOGGER.error("[bookuiapi] page menu '{}' is already registered, ignoring duplicate", pageId);
        }
    }
}
