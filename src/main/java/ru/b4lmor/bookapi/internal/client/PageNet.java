package ru.b4lmor.bookapi.internal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import ru.b4lmor.bookapi.internal.net.SwitchPagePayload;
import ru.b4lmor.bookapi.internal.server.PageServer;

/** Клиентская сторона смены экрана. Экран меняется прямым setScreen без промежуточного null: курсор не прыгает. */
final class PageNet {
    private PageNet() {}

    static void requestPage(ResourceLocation id) {
        PacketDistributor.sendToServer(new SwitchPagePayload(id));
    }

    /** SCREEN-страница -> ванильный инвентарь. Курсор переносим сами, сервер делает то же со своей стороны. */
    static void goToInventory() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        PacketDistributor.sendToServer(new SwitchPagePayload(PageServer.INVENTORY));

        ItemStack carried = p.containerMenu.getCarried();
        p.containerMenu.setCarried(ItemStack.EMPTY);
        p.containerMenu = p.inventoryMenu;
        p.inventoryMenu.setCarried(carried);

        PageState.suppressAutoOnce = true;
        mc.setScreen(new InventoryScreen(p));
    }
}
