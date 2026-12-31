package com.example.minichaos.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * Stationary damage-testing target. Vanilla caps health at 1024, so Doomy keeps its own
 * 500,000 HP pool and subtracts exactly what the normal damage pipeline would have removed.
 */
public class DoomyEntity extends Mob {
    public static final float MAX_POOL = 500_000.0F;
    private float pool = MAX_POOL;
    private float total;
    private float last;
    private int hits;
    private int breakHits;
    private long lastBreakHit;

    public DoomyEntity(EntityType<? extends DoomyEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setPersistenceRequired();
        setCustomNameVisible(true);
        updateName();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1024.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    /** Commands and the void still work normally, so the dummy can always be removed. */
    public static boolean bypasses(DamageSource source) {
        return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD);
    }

    /** Called with the final damage amount (after armour, resistance and other mods' changes). */
    public void record(float amount) {
        if (amount <= 0.0F || !Float.isFinite(amount)) return;
        last = amount;
        total += amount;
        hits++;
        pool -= amount;
        if (pool <= 0.0F) pool = MAX_POOL; // stays available for the next test
        updateName();
    }

    /**
     * Melee with an empty hand or an axe dismantles the dummy in two hits. Abilities and other
     * weapons are damage tests and never break it. Survival drops the egg; creative does not.
     */
    public void dismantle(Player player) {
        if (level().isClientSide || isRemoved()) return;
        long now = level().getGameTime();
        breakHits = now - lastBreakHit <= 60 ? breakHits + 1 : 1;
        lastBreakHit = now;
        hurtTime = hurtDuration = 8;
        playSound(breakHits >= 2 ? net.minecraft.sounds.SoundEvents.ARMOR_STAND_BREAK
                : net.minecraft.sounds.SoundEvents.ARMOR_STAND_HIT, 1.0F, 1.0F);
        level().broadcastEntityEvent(this, (byte) 2); // shudder on clients
        if (breakHits < 2) return;
        discard(); // removed first, so a second hit in the same tick cannot drop twice
        if (!player.getAbilities().instabuild) {
            spawnAtLocation(new net.minecraft.world.item.ItemStack(
                    com.example.minichaos.registry.ModItems.DOOMY_SPAWN_EGG.get()), 0.6F);
        }
    }

    private void resetMeter() {
        pool = MAX_POOL;
        total = 0.0F;
        last = 0.0F;
        hits = 0;
        updateName();
    }

    private void updateName() {
        setCustomName(Component.literal(String.format(Locale.ROOT, "Doomy  %,.0f / %,.0f", pool, MAX_POOL))
                .withStyle(ChatFormatting.RED)
                .append(Component.literal(String.format(Locale.ROOT, "  | son %,.1f  toplam %,.1f  (%d)", last, total, hits))
                        .withStyle(ChatFormatting.YELLOW)));
    }

    /** Empty hand: reset the meter. Sneak + empty hand in creative: remove the dummy. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!level().isClientSide) {
            if (player.isShiftKeyDown() && player.getAbilities().instabuild) discard();
            else resetMeter();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(net.minecraft.world.entity.Entity other) {}
    @Override public void knockback(double strength, double x, double z) {}
    @Override public void travel(Vec3 input) {}

    @Override
    public void move(MoverType type, Vec3 movement) {
        // Completely stationary: no pistons, explosions or ability knock-ups move it.
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("DoomyPool", pool);
        tag.putFloat("DoomyTotal", total);
        tag.putFloat("DoomyLast", last);
        tag.putInt("DoomyHits", hits);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DoomyPool")) {
            pool = tag.getFloat("DoomyPool");
            total = tag.getFloat("DoomyTotal");
            last = tag.getFloat("DoomyLast");
            hits = tag.getInt("DoomyHits");
        }
        updateName();
    }
}
