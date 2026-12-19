package com.example.minichaos.client;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.RequestAbilityMenuStatePacket;
import net.minecraft.client.Minecraft;

public final class ClientAbilityMenu {
    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen instanceof AbilityMenuScreen) return;
        int playerId = minecraft.player.getId();
        if (AtomicVfx.active().containsKey(playerId) || HollowPurpleVfx.isActive(playerId)
                || UnlimitedBladeWorksVfx.isActive(playerId)) return;
        minecraft.setScreen(new AbilityMenuScreen());
        ModNetwork.CHANNEL.sendToServer(new RequestAbilityMenuStatePacket());
    }

    private ClientAbilityMenu() {}
}
