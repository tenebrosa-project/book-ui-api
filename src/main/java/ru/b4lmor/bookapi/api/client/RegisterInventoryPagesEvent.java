package ru.b4lmor.bookapi.api.client;

import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

import java.util.function.Consumer;

/**
 * Регистрация страниц (шина мода, только клиент, вызывается лениво при первом открытии экрана).
 * <pre>{@code
 * @EventBusSubscriber(modid = "mymod", value = Dist.CLIENT)
 * public final class MyPages {
 *     @SubscribeEvent
 *     static void onRegister(RegisterInventoryPagesEvent e) { e.register(new MyPage()); }
 * }
 * }</pre>
 */
public final class RegisterInventoryPagesEvent extends Event implements IModBusEvent {
    private final Consumer<InventoryPage> sink;

    public RegisterInventoryPagesEvent(Consumer<InventoryPage> sink) {
        this.sink = sink;
    }

    public void register(InventoryPage page) {
        sink.accept(page);
    }
}
