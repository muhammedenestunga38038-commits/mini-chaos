package com.example.minichaos.network;

import com.example.minichaos.ability.AbilitySelectionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RequestAbilityMenuStatePacket() {
    public static void encode(RequestAbilityMenuStatePacket msg, FriendlyByteBuf buf) {}
    public static RequestAbilityMenuStatePacket decode(FriendlyByteBuf buf) { return new RequestAbilityMenuStatePacket(); }
    public static void handle(RequestAbilityMenuStatePacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) AbilitySelectionManager.requestState(player);
        });
        ctx.setPacketHandled(true);
    }
}
