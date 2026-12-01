package ru.b4lmor.bookapi;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import ru.b4lmor.bookapi.internal.net.Net;
import ru.b4lmor.bookapi.internal.server.PageServer;

/**
 * Точка входа (клиент + сервер). Единственное место, где живёт modid:
 * для переименования поменяй {@link #MODID}, {@code mod_id} в gradle.properties и пакет.
 */
@Mod(BookUIAPI.MODID)
public final class BookUIAPI {
    public static final String MODID = "bookuiapi";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public BookUIAPI(IEventBus modBus) {
        modBus.addListener(Net::onRegisterPayloads);
        NeoForge.EVENT_BUS.addListener(PageServer::onLoggedOut);
    }
}
