package com.example.minichaos.network;

import com.example.minichaos.MiniChaos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MiniChaos.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static int id = 0;

    public static void register() {
        CHANNEL.registerMessage(id++, StartUltimatePacket.class,
                StartUltimatePacket::encode, StartUltimatePacket::decode, StartUltimatePacket::handle);
        CHANNEL.registerMessage(id++, UltimateFxPacket.class,
                UltimateFxPacket::encode, UltimateFxPacket::decode, UltimateFxPacket::handle);
    }

    private ModNetwork() {}
}
