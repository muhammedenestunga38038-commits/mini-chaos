package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.HollowPurpleFxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.ability.AbilityTargeting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.Map;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 35-second Hollow Purple cinematic. The server owns damage and terrain changes;
 * clients render only the synchronized visual presentation.
 */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleManager {
    private static final int TOTAL=700; // 35 seconds
    private static final int[] STAGE_END={280,420,560,700};
    // A forward cylindrical corridor, intentionally smaller than Cosmic Atomic's crater.
    private static final double BEAM_LENGTH = 66.0D;
    private static final double BEAM_HALF_WIDTH = 13.0D;
    private static final double BEAM_HALF_HEIGHT = 9.5D;
    private static final int IMPACT_DELAY_TICKS = 52; // Let the beam visibly reach full range before impact.
    private static final int TERRAIN_MAX_BLOCKS = 65_000;
    private static final int TERRAIN_BLOCKS_PER_TICK = 900;
    private static final float MAX_BLOCK_HARDNESS = 50.0F;
    private static final List<BlockPos> BEAM_OFFSETS = buildBeamOffsets();
    private static final Map<UUID,State> ACTIVE=new ConcurrentHashMap<>();
    private static final class State {
        final Vec3 origin; final float yaw,pitch; final ResourceKey<Level> dimension;
        final Vec3 forward, right, up;
        int elapsed; int stage;
        boolean impactApplied;
        final Set<UUID> hitTargets = new HashSet<>();
        BlockPos terrainOrigin; int terrainCursor;
        State(ServerPlayer p){
            origin=p.position(); yaw=p.getYRot(); pitch=p.getXRot(); dimension=p.level().dimension();
            double yawRadians=Math.toRadians(yaw), pitchRadians=Math.toRadians(pitch);
            forward=new Vec3(-Math.sin(yawRadians)*Math.cos(pitchRadians),-Math.sin(pitchRadians),Math.cos(yawRadians)*Math.cos(pitchRadians)).normalize();
            right=new Vec3(Math.cos(yawRadians),0,Math.sin(yawRadians)).normalize();
            up=forward.cross(right).normalize();
        }
    }
    public static boolean begin(ServerPlayer p){
        if(!p.getMainHandItem().is(ModItems.CHAOS_ORB.get())||ACTIVE.containsKey(p.getUUID())||AtomicManager.isActive(p.getUUID())||UnlimitedBladeWorksManager.isActive(p.getUUID()))return false;
        State s=new State(p);ACTIVE.put(p.getUUID(),s);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("§b✦ HOLLOW PURPLE — CONVERGENCE"),true);
        play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_CHARGE.get(),1.25F,0.96F);sync(p,s);return true;
    }
    public static boolean isActive(UUID id){return ACTIVE.containsKey(id);}
    @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||e.player.level().isClientSide||!(e.player instanceof ServerPlayer p))return;
        State s=ACTIVE.get(p.getUUID());if(s==null)return;
        if(!p.isAlive()||p.isRemoved()||!p.level().dimension().equals(s.dimension)||!p.getMainHandItem().is(ModItems.CHAOS_ORB.get())){finish(p,s);return;}
        p.setPos(s.origin.x,s.origin.y,s.origin.z);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.setSprinting(false);p.setYRot(s.yaw);p.setXRot(s.pitch);p.yRotO=s.yaw;p.xRotO=s.pitch;p.hurtMarked=true;
        s.elapsed++;int next=s.elapsed<STAGE_END[0]?0:s.elapsed<STAGE_END[1]?1:s.elapsed<STAGE_END[2]?2:3;
        if(next!=s.stage){s.stage=next;
            if(next==1)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_PEAK.get(),1.45F,1.0F);
            if(next==2)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_FIRE.get(),1.55F,0.92F);
            if(next==3)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_FADE.get(),0.95F,0.9F);
            sync(p,s);
        }
        // Three deliberate energy surges punctuate the long convergence instead of one flat loop.
        if (s.stage == 0 && s.elapsed == 58) play((ServerLevel)p.level(), s.origin, ModSounds.HOLLOW_BLUE.get(), 1.05F, 0.96F);
        if (s.stage == 0 && s.elapsed == 136) play((ServerLevel)p.level(), s.origin, ModSounds.HOLLOW_RED.get(), 1.05F, 0.92F);
        if (s.stage == 0 && s.elapsed == 244) play((ServerLevel)p.level(), s.origin, ModSounds.HOLLOW_MERGE.get(), 1.18F, 0.88F);
        if(s.stage==0&&(s.elapsed==72||s.elapsed==154||s.elapsed==236))
            play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_PULSE.get(),0.82F,0.92F+(s.elapsed/236.0F)*0.12F);
        // The beam has time to extend across the arena before the actual impact is resolved.
        int projectionAge=s.elapsed-STAGE_END[1];
        if(s.stage==2&&!s.impactApplied&&projectionAge>=IMPACT_DELAY_TICKS){
            Vec3 impact=applyHollowPurple((ServerLevel)p.level(),p,s);
            s.impactApplied=true;
            play((ServerLevel)p.level(),impact,ModSounds.HOLLOW_IMPACT.get(),1.38F,0.84F);
            // A second, softer low-frequency layer at the caster keeps the shockwave audible at long range.
            play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_SHOCKWAVE.get(),0.92F,0.96F);
        }
        if(s.terrainOrigin!=null) processTerrainBatch((ServerLevel)p.level(),s);
        if(s.elapsed>=TOTAL){finish(p,s);return;}
        if(s.elapsed%5==0)sync(p,s);
    }
    /** Apply one forward beam hit. Targets outside the beam corridor are unaffected. */
    private static Vec3 applyHollowPurple(ServerLevel level, ServerPlayer owner, State s) {
        Vec3 beamStart=s.origin.add(0,1.48D,0).add(s.forward.scale(1.82D));
        Vec3 beamEnd=beamStart.add(s.forward.scale(BEAM_LENGTH));
        AABB bounds=new AABB(beamStart,beamEnd).inflate(BEAM_HALF_WIDTH+2.0D,BEAM_HALF_HEIGHT+2.0D,BEAM_HALF_WIDTH+2.0D);
        for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,bounds,
                e -> AbilityTargeting.canDamage(owner, e))) {
            if (s.hitTargets.contains(target.getUUID())) continue;
            Vec3 relative=target.position().add(0,target.getBbHeight()*0.5D,0).subtract(beamStart);
            double along=relative.dot(s.forward);
            double side=Math.abs(relative.dot(s.right));
            double vertical=Math.abs(relative.dot(s.up));
            if(along<0||along>BEAM_LENGTH||side>BEAM_HALF_WIDTH+target.getBbWidth()*0.5D
                    ||vertical>BEAM_HALF_HEIGHT+target.getBbHeight()*0.5D) continue;
            // One instantaneous full-damage hit per eligible living target for this cast; no damage-over-time.
            if (!s.hitTargets.add(target.getUUID())) continue;
            target.hurt(level.damageSources().playerAttack(owner), MiniChaosConfig.HOLLOW_DAMAGE.get().floatValue());
            target.setDeltaMovement(target.getDeltaMovement().add(s.forward.scale(1.05D)).add(0,0.24D,0));
            target.hurtMarked=true;
        }
        // Keep the beam terrain effect configurable for shared worlds and servers.
        if (MiniChaosConfig.HOLLOW_TERRAIN_ENABLED.get()) {
            s.terrainOrigin=BlockPos.containing(beamStart);
            s.terrainCursor=0;
        }
        return beamEnd;
    }

    /** Precomputed cylinder along local +Z; rotate it to the caster's facing during processing. */
    private static List<BlockPos> buildBeamOffsets() {
        // A broad, rounded beam corridor plus a terminal spherical impact cap.
        java.util.Set<BlockPos> unique = new HashSet<>();
        int length=(int)BEAM_LENGTH;
        int width=(int)Math.ceil(BEAM_HALF_WIDTH);
        int height=(int)Math.ceil(BEAM_HALF_HEIGHT);
        for(int z=0;z<=length;z++) {
            double endBulge = z > length - 9 ? 1.0D + .10D * (z - (length - 9)) / 9.0D : 1.0D;
            for(int y=-height;y<=height;y++) for(int x=-width;x<=width;x++) {
                double ellipse=(x*x)/(BEAM_HALF_WIDTH*BEAM_HALF_WIDTH*endBulge*endBulge)
                        +(y*y)/(BEAM_HALF_HEIGHT*BEAM_HALF_HEIGHT*endBulge*endBulge);
                if(ellipse<=1.0D) unique.add(new BlockPos(x,y,z));
            }
        }
        int capRadius=10;
        for(int z=length-capRadius;z<=length+capRadius;z++) {
            for(int y=-capRadius;y<=capRadius;y++) for(int x=-capRadius;x<=capRadius;x++) {
                int dz=z-length;
                if(x*x+y*y+dz*dz<=capRadius*capRadius) unique.add(new BlockPos(x,y,z));
            }
        }
        List<BlockPos> offsets=new ArrayList<>(unique);
        offsets.sort(Comparator.comparingInt((BlockPos pos) -> pos.getZ())
                .thenComparingInt(pos -> pos.getX() * pos.getX() + pos.getY() * pos.getY()));
        return List.copyOf(offsets);
    }

    /** Remove a bounded number of blocks per tick and suppress drops to avoid item-entity floods. */
    private static void processTerrainBatch(ServerLevel level,State s) {
        if(s.terrainOrigin==null||s.terrainCursor>=TERRAIN_MAX_BLOCKS||s.terrainCursor>=BEAM_OFFSETS.size()) return;
        int processed=0;
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        final int baseX=s.terrainOrigin.getX(), baseY=s.terrainOrigin.getY(), baseZ=s.terrainOrigin.getZ();
        while(processed<TERRAIN_BLOCKS_PER_TICK&&s.terrainCursor<TERRAIN_MAX_BLOCKS&&s.terrainCursor<BEAM_OFFSETS.size()) {
            BlockPos offset=BEAM_OFFSETS.get(s.terrainCursor++); processed++;
            int dx=offset.getX(),dy=offset.getY(),dz=offset.getZ();
            double radial = (dx*dx)/(BEAM_HALF_WIDTH*BEAM_HALF_WIDTH)
                    + (dy*dy)/(BEAM_HALF_HEIGHT*BEAM_HALF_HEIGHT);
            double edge = smooth((radial - .20D) / .80D);
            long noise = (long)(dx * 73428767L) ^ (long)(dy * 912931L) ^ (long)(dz * 438289L);
            noise = (noise ^ (noise >>> 33)) * 0xff51afd7ed558ccdL;
            noise = (noise ^ (noise >>> 33)) * 0xc4ceb9fe1a85ec53L;
            noise ^= noise >>> 33;
            double sample = (noise & 0x7fffffffL) / (double)0x7fffffffL;
            // The hot centre clears completely; the outer beam breaks into a visibly thinning fringe.
            double removalChance = 1.0D - edge * .78D;
            if (sample > removalChance) continue;
            Vec3 rotated=s.right.scale(dx).add(s.up.scale(dy)).add(s.forward.scale(dz));
            pos.set(baseX+(int)Math.round(rotated.x),baseY+(int)Math.round(rotated.y),baseZ+(int)Math.round(rotated.z));
            if(pos.getY()<level.getMinBuildHeight()||pos.getY()>=level.getMaxBuildHeight()
                    ||!level.getWorldBorder().isWithinBounds(pos)||!level.hasChunkAt(pos)) continue;
            BlockState state=level.getBlockState(pos);
            if(state.isAir()||state.hasBlockEntity()||level.getBlockEntity(pos)!=null) continue;
            float hardness=state.getDestroySpeed(level,pos);
            if(hardness<0.0F||hardness>MAX_BLOCK_HARDNESS) continue;
            // Direct state replacement: no drops, no loot calculation, no mobGriefing dependency.
            // UPDATE_CLIENTS synchronizes the removal without a costly neighbor-update cascade.
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
    }

    private static double smooth(double value) {
        double t = Math.max(0.0D, Math.min(1.0D, value));
        return t * t * (3.0D - 2.0D * t);
    }

    private static void sync(ServerPlayer p,State s){
        int stageStart = s.stage == 0 ? 0 : s.stage == 1 ? STAGE_END[0] : s.stage == 2 ? STAGE_END[1] : STAGE_END[2];
        HollowPurpleFxPacket packet=new HollowPurpleFxPacket(p.getId(),s.stage,s.origin.x,s.origin.y,s.origin.z,s.yaw,s.pitch,s.elapsed-stageStart);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),packet);
    }
    private static void finish(ServerPlayer p,State s){if(ACTIVE.remove(p.getUUID(),s)){ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new HollowPurpleFxPacket(p.getId(),-1,s.origin.x,s.origin.y,s.origin.z,s.yaw,s.pitch,s.elapsed));}}
    private static void play(ServerLevel l,Vec3 p,net.minecraft.sounds.SoundEvent sound,float volume,float pitch){l.playSound(null,p.x,p.y,p.z,sound,net.minecraft.sounds.SoundSource.PLAYERS,volume,pitch);}
    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        } else {
            ACTIVE.remove(e.getEntity().getUUID());
        }
    }
    @SubscribeEvent public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p){State s=ACTIVE.get(p.getUUID());if(s!=null)finish(p,s);}}
    private HollowPurpleManager(){}
}
