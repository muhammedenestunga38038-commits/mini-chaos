package com.example.minichaos.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class ChaosOrbItem extends Item {
    private static final int COOLDOWN_TICKS = 60;

    public ChaosOrbItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && !player.getCooldowns().isOnCooldown(this)) {
            ServerLevel serverLevel = (ServerLevel) level;
            int ability = ThreadLocalRandom.current().nextInt(5);

            switch (ability) {
                case 0 -> {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
                    announce(player, "speed");
                    burst(serverLevel, player, ParticleTypes.ELECTRIC_SPARK, 18, 0.8);
                }
                case 1 -> {
                    player.addEffect(new MobEffectInstance(MobEffects.JUMP, 200, 0));
                    announce(player, "jump");
                    burst(serverLevel, player, ParticleTypes.HAPPY_VILLAGER, 18, 0.8);
                }
                case 2 -> {
                    player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 0));
                    announce(player, "levitation");
                    burst(serverLevel, player, ParticleTypes.PORTAL, 24, 1.0);
                }
                case 3 -> {
                    announce(player, "magic_burst");
                    magicBurst(serverLevel, player);
                }
                case 4 -> {
                    announce(player, "fireworks");
                    fireworks(serverLevel, player);
                }
                default -> throw new IllegalStateException("Unexpected ability index: " + ability);
            }

            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void announce(Player player, String abilityKey) {
        player.displayClientMessage(
                Component.translatable("message.mini_chaos.ability." + abilityKey)
                        .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mini_chaos.chaos_orb.description")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.mini_chaos.chaos_orb.abilities")
                .withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("tooltip.mini_chaos.chaos_orb.ultimate")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    private static void burst(ServerLevel level, Player player,
                              net.minecraft.core.particles.SimpleParticleType particle,
                              int count, double spread) {
        Vec3 pos = player.position().add(0, player.getBbHeight() * 0.55, 0);
        level.sendParticles(particle, pos.x, pos.y, pos.z, count,
                spread, spread, spread, 0.04);
    }

    private static void magicBurst(ServerLevel level, Player player) {
        Vec3 pos = player.position().add(0, 0.9, 0);
        level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z,
                65, 1.15, 0.9, 1.15, 0.35);
        level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y, pos.z,
                35, 0.9, 0.75, 0.9, 0.08);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
                18, 0.7, 0.7, 0.7, 0.025);
    }

    private static void fireworks(ServerLevel level, Player player) {
        Vec3 center = player.position().add(0, 0.8, 0);
        // Several small visual-only bursts; no explosive entity and no damage.
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.65 + ring * 0.45;
            for (int i = 0; i < 12; i++) {
                double angle = (Math.PI * 2.0 * i) / 12.0 + ring * 0.22;
                double x = center.x + Math.cos(angle) * radius;
                double z = center.z + Math.sin(angle) * radius;
                double y = center.y + 0.35 * Math.sin(angle * 2.0) + ring * 0.25;
                level.sendParticles(ParticleTypes.FIREWORK, x, y, z,
                        3, 0.08, 0.08, 0.08, 0.02);
                level.sendParticles(ParticleTypes.END_ROD, x, y, z,
                        1, 0.03, 0.03, 0.03, 0.01);
            }
        }
    }
}
