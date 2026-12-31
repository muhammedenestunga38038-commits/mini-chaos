package com.example.minichaos.network;

import com.example.minichaos.ability.AbilitySelectionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ActivateSelectedAbilityPacket() {
    public static void encode(ActivateSelectedAbilityPacket msg, FriendlyByteBuf buf) {}
    public static ActivateSelectedAbilityPacket decode(FriendlyByteBuf buf) { return new ActivateSelectedAbilityPacket(); }
    public static void handle(ActivateSelectedAbilityPacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) AbilitySelectionManager.activateSelected(player);
        });
        ctx.setPacketHandled(true);
    }
}
