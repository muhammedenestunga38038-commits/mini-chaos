package com.example.minichaos.network;

import com.example.minichaos.MiniChaos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    // Protocol 15 carries the expanded six-phase Hollow Purple stage values (0..5).
    private static final String PROTOCOL = "17";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MiniChaos.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static int id = 0;

    public static void register() {
        CHANNEL.registerMessage(id++, RequestAbilityMenuStatePacket.class,
                RequestAbilityMenuStatePacket::encode, RequestAbilityMenuStatePacket::decode,
                RequestAbilityMenuStatePacket::handle);
        CHANNEL.registerMessage(id++, SelectAbilityPacket.class,
                SelectAbilityPacket::encode, SelectAbilityPacket::decode, SelectAbilityPacket::handle);
        CHANNEL.registerMessage(id++, ActivateSelectedAbilityPacket.class,
                ActivateSelectedAbilityPacket::encode, ActivateSelectedAbilityPacket::decode,
                ActivateSelectedAbilityPacket::handle);
        CHANNEL.registerMessage(id++, AbilityMenuStatePacket.class,
                AbilityMenuStatePacket::encode, AbilityMenuStatePacket::decode, AbilityMenuStatePacket::handle);
        CHANNEL.registerMessage(id++, AtomicFxPacket.class,
                AtomicFxPacket::encode, AtomicFxPacket::decode, AtomicFxPacket::handle);
        CHANNEL.registerMessage(id++, HollowPurpleFxPacket.class,
                HollowPurpleFxPacket::encode, HollowPurpleFxPacket::decode, HollowPurpleFxPacket::handle);
        CHANNEL.registerMessage(id++, UnlimitedBladeWorksFxPacket.class,
                UnlimitedBladeWorksFxPacket::encode, UnlimitedBladeWorksFxPacket::decode, UnlimitedBladeWorksFxPacket::handle);
        CHANNEL.registerMessage(id++, UnlimitedBladeWorksSwordPacket.class,
                UnlimitedBladeWorksSwordPacket::encode, UnlimitedBladeWorksSwordPacket::decode, UnlimitedBladeWorksSwordPacket::handle);
        CHANNEL.registerMessage(id++, TengaiFxPacket.class,
                TengaiFxPacket::encode, TengaiFxPacket::decode, TengaiFxPacket::handle);
        CHANNEL.registerMessage(id++, PhoenixFxPacket.class,
                PhoenixFxPacket::encode, PhoenixFxPacket::decode, PhoenixFxPacket::handle);
    }

    private ModNetwork() {}
}
