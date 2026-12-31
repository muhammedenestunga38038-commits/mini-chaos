package com.example.minichaos.network;

import com.example.minichaos.ability.AbilitySelectionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SelectAbilityPacket(int abilityId) {
    public static void encode(SelectAbilityPacket msg, FriendlyByteBuf buf) { buf.writeInt(msg.abilityId); }
    public static SelectAbilityPacket decode(FriendlyByteBuf buf) { return new SelectAbilityPacket(buf.readInt()); }
    public static void handle(SelectAbilityPacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) AbilitySelectionManager.select(player, msg.abilityId());
        });
        ctx.setPacketHandled(true);
    }
}
