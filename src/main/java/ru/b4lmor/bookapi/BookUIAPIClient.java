package ru.b4lmor.bookapi;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import ru.b4lmor.bookapi.internal.client.ClientConfig;

/** Клиентская точка входа (на dedicated-сервере не загружается). */
@Mod(value = BookUIAPI.MODID, dist = Dist.CLIENT)
public final class BookUIAPIClient {
    public BookUIAPIClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }
}
