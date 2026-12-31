package com.example.minichaos.network;

import com.example.minichaos.client.ClientAbilityState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record AbilityMenuStatePacket(int selectedId, int[] cooldowns) {
    private static final int ABILITY_COUNT = com.example.minichaos.ability.AbilitySelectionManager.ABILITY_COUNT;
    public static void encode(AbilityMenuStatePacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.selectedId());
        for (int i = 0; i < ABILITY_COUNT; i++) {
            buf.writeVarInt(msg.cooldowns() != null && i < msg.cooldowns().length
                    ? Math.max(0, msg.cooldowns()[i]) : 0);
        }
    }
    public static AbilityMenuStatePacket decode(FriendlyByteBuf buf) {
        int selected = buf.readInt();
        int[] cooldowns = new int[ABILITY_COUNT];
        for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = buf.readVarInt();
        return new AbilityMenuStatePacket(selected, cooldowns);
    }
    public static void handle(AbilityMenuStatePacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAbilityState.applyServerState(msg.selectedId(), msg.cooldowns())));
        ctx.setPacketHandled(true);
    }
}
