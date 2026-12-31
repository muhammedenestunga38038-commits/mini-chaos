package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-authored spawn/removal state for a real UBW sword projectile. */
public record UnlimitedBladeWorksSwordPacket(int ownerEntityId, int projectileId, boolean remove,
                                             double x, double y, double z,
                                             double vx, double vy, double vz, int modelStyle,
                                             int sourceMonumentIndex) {
    public static void encode(UnlimitedBladeWorksSwordPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.ownerEntityId);
        buffer.writeVarInt(packet.projectileId);
        buffer.writeBoolean(packet.remove);
        buffer.writeDouble(packet.x);
        buffer.writeDouble(packet.y);
        buffer.writeDouble(packet.z);
        buffer.writeDouble(packet.vx);
        buffer.writeDouble(packet.vy);
        buffer.writeDouble(packet.vz);
        buffer.writeVarInt(packet.modelStyle);
        buffer.writeVarInt(packet.sourceMonumentIndex);
    }

    public static UnlimitedBladeWorksSwordPacket decode(FriendlyByteBuf buffer) {
        return new UnlimitedBladeWorksSwordPacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(),
                buffer.readVarInt());
    }

    public static void handle(UnlimitedBladeWorksSwordPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.example.minichaos.client.UnlimitedBladeWorksVfx.updateSword(
                        packet.ownerEntityId(), packet.projectileId(), packet.remove(),
                        packet.x(), packet.y(), packet.z(), packet.vx(), packet.vy(), packet.vz(),
                        packet.modelStyle(), packet.sourceMonumentIndex())));
        context.setPacketHandled(true);
    }
}
