package com.sixpo.fleshgun;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

public class MeatLob extends ThrowableItemProjectile {
    public MeatLob(EntityType<? extends MeatLob> type, Level level) { super(type, level); }

    public MeatLob(Level level, LivingEntity owner) { super(FleshGun.MEAT_LOB.get(), owner, level); }

    @Override
    protected Item getDefaultItem() { return FleshGun.LOB_ROUND.get(); }

    @Override
    protected float getGravity() { return 0.06f; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(net.minecraft.world.item.Items.BEEF)),
                    getX(), getY(), getZ(), 0, -0.05, 0);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        Vec3 at = hit.getLocation();
        level.playSound(null, at.x, at.y, at.z, FleshGun.SPLAT.get(), SoundSource.PLAYERS, 1.2f, 1);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(net.minecraft.world.item.Items.BEEF)),
                at.x, at.y + 0.3, at.z, 60, 0.6, 0.3, 0.6, 0.15);

        LivingEntity direct = hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity l ? l : null;
        int caught = 0;
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.2, 1.5, 2.2),
                v -> v != owner && MeatPile.canTrap(owner, v))) {
            if (caught >= 4) break;
            v.hurt(damageSources().thrown(this, owner), 4);
            if (v.isAlive() && MeatPile.trap(level, owner, v)) caught++;
        }
        if (direct != null && direct.isAlive() && MeatPile.canTrap(owner, direct) && MeatPile.trap(level, owner, direct)) {
            caught++;
        }
        if (caught == 0) {                              // leave a waiting pile on the ground
            Vec3 from = at.subtract(getDeltaMovement().normalize().scale(0.3));
            BlockHitResult floor = level.clip(new ClipContext(from, from.add(0, -12, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            MeatPile.spawn(level, owner, floor.getType() == HitResult.Type.MISS ? from : floor.getLocation());
        }
        discard();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
