package com.example.minichaos.network;

import com.example.minichaos.registry.ModItems;
import com.example.minichaos.ultimate.UltimateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record StartUltimatePacket() {
    public static void encode(StartUltimatePacket msg, FriendlyByteBuf buf) {
    }

    public static StartUltimatePacket decode(FriendlyByteBuf buf) {
        return new StartUltimatePacket();
    }

    public static void handle(StartUltimatePacket msg,
                              Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null
                    && player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) {
                UltimateManager.begin(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
