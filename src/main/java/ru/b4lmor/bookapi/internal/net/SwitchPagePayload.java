package ru.b4lmor.bookapi.internal.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ru.b4lmor.bookapi.BookUIAPI;

/** Клиент -> сервер: "открой страницу X" (или {@code bookuiapi:inventory} - вернуться в ванильный инвентарь). */
public record SwitchPagePayload(ResourceLocation target) implements CustomPacketPayload {
    public static final Type<SwitchPagePayload> TYPE = new Type<>(BookUIAPI.id("switch_page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwitchPagePayload> CODEC =
            StreamCodec.composite(ResourceLocation.STREAM_CODEC, SwitchPagePayload::target, SwitchPagePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
