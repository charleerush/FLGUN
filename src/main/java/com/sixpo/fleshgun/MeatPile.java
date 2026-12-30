package com.sixpo.fleshgun;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

/** Holds one victim as its passenger. Trapped players escape through skill checks. */
public class MeatPile extends Entity {
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(MeatPile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(MeatPile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SHAKE = SynchedEntityData.defineId(MeatPile.class, EntityDataSerializers.INT);

    private static final int WAIT_LIFE = 200, MOB_LIFE = 160, PLAYER_LIFE = 400, OWNER_ARM = 40;
    private static final int CHECK_PERIOD = 26, WARN = 10, GRACE = 40;
    private static final float ZONE = 46, GREAT = 12, GOOD_GAIN = 25, GREAT_GAIN = 40, FAIL_LOSS = 15;

    private UUID owner;
    private int life = WAIT_LIFE, nextCheck = 20, checkId, deadline;
    private float zoneStart, progress;
    private boolean occupied;
    public boolean releasing;

    public MeatPile(EntityType<? extends MeatPile> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData() {
        entityData.define(WIDTH, 0.9f);
        entityData.define(HEIGHT, 1.0f);
        entityData.define(SHAKE, 0);
    }

    public float victimWidth() { return entityData.get(WIDTH); }
    public float victimHeight() { return entityData.get(HEIGHT); }
    public int shakeTick() { return entityData.get(SHAKE); }

    static boolean canTrap(LivingEntity owner, LivingEntity v) {
        if (!v.isAlive() || v.isSpectator() || v.getMaxHealth() > 100 || v.getVehicle() instanceof MeatPile) return false;
        if (owner != v && owner instanceof Player a && v instanceof Player b && !a.canHarmPlayer(b)) return false;
        if (v instanceof TamableAnimal pet && owner != null && pet.getOwnerUUID() != null
                && pet.getOwnerUUID().equals(owner.getUUID())) return false;
        return true;
    }

    static MeatPile spawn(ServerLevel level, LivingEntity owner, Vec3 at) {
        MeatPile pile = new MeatPile(FleshGun.MEAT_PILE.get(), level);
        pile.setPos(at.x, at.y, at.z);
        pile.owner = owner == null ? null : owner.getUUID();
        level.addFreshEntity(pile);
        return pile;
    }

    static boolean trap(ServerLevel level, LivingEntity owner, LivingEntity v) {
        MeatPile pile = spawn(level, owner, v.position());
        if (pile.hold(v)) return true;
        pile.discard();
        return false;
    }

    private boolean hold(LivingEntity v) {
        v.stopRiding();
        entityData.set(WIDTH, v.getBbWidth());
        entityData.set(HEIGHT, v.getBbHeight());
        if (!v.startRiding(this, true)) return false;
        occupied = true;
        life = tickCount + (v instanceof Player ? PLAYER_LIFE : MOB_LIFE);
        nextCheck = tickCount + 20;
        progress = 0;
        sound(FleshGun.SQUISH.get(), 1);
        return true;
    }

    public void release() {
        releasing = true;
        for (Entity e : getPassengers()) {
            if (e instanceof ServerPlayer p) Net.sendTo(p, new Net.SkillEnd());
        }
        ejectPassengers();
        sound(FleshGun.FREE.get(), 1);
        burst(40);
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount >= life) {
            release();
            return;
        }
        if (!onGround()) {
            setDeltaMovement(0, Math.max(getDeltaMovement().y - 0.08, -1), 0);
            move(MoverType.SELF, getDeltaMovement());
        }
        Entity rider = getFirstPassenger();
        if (rider == null) {
            if (occupied) { discard(); return; }          // the victim died or was removed
            LivingEntity caster = owner != null && level.getEntity(owner) instanceof LivingEntity l ? l : null;
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.2),
                    v -> canTrap(caster, v))) {
                if (v.getUUID().equals(owner) && tickCount < OWNER_ARM) continue;
                if (hold(v)) break;
            }
            return;
        }
        if (!(rider instanceof LivingEntity victim)) return;
        if (tickCount % 20 == 0) {
            Entity caster = owner == null ? null : level.getEntity(owner);
            victim.hurt(caster instanceof Player p ? damageSources().playerAttack(p) : damageSources().generic(), 2);
            sound(FleshGun.SQUISH.get(), 0.9f + random.nextFloat() * 0.2f);
            burst(8);
        }
        if (victim instanceof ServerPlayer p && victim.isAlive()) skillChecks(p);
    }

    private void skillChecks(ServerPlayer p) {
        if (deadline > 0) {
            if (tickCount > deadline) resolve(p, -1);
        } else if (tickCount >= nextCheck) {
            checkId = random.nextInt(Integer.MAX_VALUE);
            zoneStart = 110 + random.nextFloat() * 180;
            deadline = tickCount + WARN + CHECK_PERIOD + GRACE;
            p.playNotifySound(FleshGun.WARN.get(), SoundSource.PLAYERS, 1, 1);
            Net.sendTo(p, new Net.SkillStart(checkId, zoneStart, ZONE, GREAT, CHECK_PERIOD, WARN, progress));
        }
    }

    /** angle is where the needle stopped, in degrees; negative means missed. */
    void press(ServerPlayer p, int id, float angle) {
        if (deadline > 0 && id == checkId) resolve(p, angle);
    }

    private void resolve(ServerPlayer p, float angle) {
        deadline = 0;
        nextCheck = tickCount + 15 + random.nextInt(16);
        int result = angle >= zoneStart && angle <= zoneStart + ZONE ? (angle <= zoneStart + GREAT ? 2 : 1) : 0;
        if (result == 0) {
            progress = Math.max(0, progress - FAIL_LOSS);
            p.hurt(damageSources().generic(), 2);
            entityData.set(SHAKE, tickCount);
            burst(20);
        } else {
            progress += result == 2 ? GREAT_GAIN : GOOD_GAIN;
        }
        SoundEvent s = result == 2 ? FleshGun.GREAT.get() : result == 1 ? FleshGun.GOOD.get() : FleshGun.FAIL.get();
        p.playNotifySound(s, SoundSource.PLAYERS, 1, 1);
        Net.sendTo(p, new Net.SkillResult(result, Math.min(100, progress)));
        if (progress >= 100) release();
    }

    private void sound(SoundEvent s, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), s, SoundSource.PLAYERS, 0.9f, pitch);
    }

    private void burst(int n) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(net.minecraft.world.item.Items.BEEF)),
                    getX(), getY() + 0.4, getZ(), n, 0.35, 0.25, 0.35, 0.08);
        }
    }

    @Override
    public boolean shouldRiderSit() { return false; }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (hasPassenger(passenger)) move.accept(passenger, getX(), getY(), getZ());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return position(); }

    /** A pile loaded from disk just lets its victim go on the next tick. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) { life = 0; }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
