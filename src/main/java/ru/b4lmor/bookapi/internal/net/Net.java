package ru.b4lmor.bookapi.internal.net;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import ru.b4lmor.bookapi.internal.server.PageServer;

public final class Net {
    private Net() {}

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        // обработчик playToServer по умолчанию выполняется в главном потоке сервера
        event.registrar("1").playToServer(SwitchPagePayload.TYPE, SwitchPagePayload.CODEC, PageServer::handle);
    }
}
