package ru.sudarev.archedius;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Данные игрока для меню и подсветки (сервер → клиент). glide: сейчас планирует ли Архедиус. */
public record SyncPayload(ShardData data, boolean glide) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ArchediusMod.id("sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
            ShardData.STREAM_CODEC, SyncPayload::data,
            ByteBufCodecs.BOOL, SyncPayload::glide,
            SyncPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
