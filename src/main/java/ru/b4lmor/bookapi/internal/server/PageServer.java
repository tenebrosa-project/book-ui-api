package ru.b4lmor.bookapi.internal.server;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import ru.b4lmor.bookapi.BookUIAPI;
import ru.b4lmor.bookapi.api.RegisterPageMenusEvent;
import ru.b4lmor.bookapi.internal.net.SwitchPagePayload;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Серверная сторона смены страницы.
 * <p>
 * Порядок (важен, см. docs/DECISIONS.md):
 * 1) снять предмет с курсора текущего меню (иначе {@code removed()} вернёт его в инвентарь, и курсор "опустеет");
 * 2) освободить текущее меню без пакета закрытия клиенту ({@code doCloseContainer}), иначе клиент
 *    сделает {@code setScreen(null)} и курсор мыши прыгнет в центр окна;
 * 3) сетка крафта ванильного меню: {@code inventoryMenu.removed()} возвращает предметы игроку;
 * 4) открыть меню страницы и положить в него снятый предмет (внутри {@code createMenu}, до {@code initMenu},
 *    поэтому он уходит клиенту в том же пакете содержимого).
 */
public final class PageServer {
    public static final ResourceLocation INVENTORY = BookUIAPI.id("inventory");

    private static final Map<ResourceLocation, Function<ServerPlayer, MenuProvider>> MENUS = new HashMap<>();
    /** Меню страниц, которые открыли мы (главный поток сервера). Сравнение по ссылке. */
    private static final Map<UUID, AbstractContainerMenu> PAGE_MENUS = new HashMap<>();
    private static boolean loaded;

    private PageServer() {}

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        ModLoader.postEvent(new RegisterPageMenusEvent(MENUS));
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        PAGE_MENUS.remove(e.getEntity().getUUID());
    }

    public static void handle(SwitchPagePayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        ensureLoaded();

        // креатив: книги рецептов нет, страницы не поддерживаются
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;

        AbstractContainerMenu current = player.containerMenu;
        boolean inInventory = current == player.inventoryMenu;
        boolean inPage = current == PAGE_MENUS.get(player.getUUID());
        if (!inInventory && !inPage) return; // открыт чужой контейнер (сундук и т.п.) - игнор

        boolean toInventory = payload.target().equals(INVENTORY);
        MenuProvider provider = null;
        if (toInventory) {
            if (!inPage) return;
        } else {
            Function<ServerPlayer, MenuProvider> factory = MENUS.get(payload.target());
            if (factory == null) {
                BookUIAPI.LOGGER.debug("[bookuiapi] {} asked for unknown page {}", player.getGameProfile().getName(), payload.target());
                return;
            }
            provider = factory.apply(player);
            if (provider == null) return;
        }

        // 1) курсор
        ItemStack carried = current.getCarried();
        current.setCarried(ItemStack.EMPTY);

        // 2) освобождаем текущее меню без пакета закрытия
        if (inPage) {
            player.doCloseContainer();
            PAGE_MENUS.remove(player.getUUID());
        }
        // 3) сетка крафта 2x2 ванильного меню -> игроку (ванильное removed() это и делает)
        player.inventoryMenu.removed(player);

        if (toInventory) {
            player.inventoryMenu.setCarried(carried);
            player.inventoryMenu.sendAllDataToRemote();
            return;
        }

        // 4) открываем меню страницы; carried кладём в созданное меню до initMenu()
        final ItemStack stash = carried;
        final MenuProvider inner = provider;
        MenuProvider wrapped = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return inner.getDisplayName();
            }

            @Nullable
            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                AbstractContainerMenu m = inner.createMenu(id, inv, p);
                if (m != null) m.setCarried(stash);
                return m;
            }

            // NeoForge: не слать клиенту закрытие предыдущего контейнера (без этого курсор прыгает)
            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                return false;
            }
        };

        boolean opened = player.openMenu(wrapped).isPresent();
        if (opened) {
            PAGE_MENUS.put(player.getUUID(), player.containerMenu);
            // клиентский inventoryMenu (id 0) мог остаться со старой сеткой крафта / курсором: пересинхронизируем
            player.inventoryMenu.sendAllDataToRemote();
        } else {
            // не открылось: возвращаем курсор туда, где он был (мы уже в inventoryMenu)
            player.containerMenu.setCarried(stash);
            player.containerMenu.sendAllDataToRemote();
        }
    }
}
