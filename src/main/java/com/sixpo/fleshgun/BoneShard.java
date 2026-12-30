package com.sixpo.fleshgun;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.network.NetworkHooks;

public class BoneShard extends ThrowableItemProjectile {
    private float damage = GunItem.PELLET_DAMAGE;
    private boolean mark;

    public BoneShard(EntityType<? extends BoneShard> type, Level level) { super(type, level); }

    public BoneShard(Level level, LivingEntity owner, float damage, boolean mark) {
        super(FleshGun.BONE_SHARD.get(), owner, level);
        this.damage = damage;
        this.mark = mark;
    }

    @Override
    protected Item getDefaultItem() { return FleshGun.SHARD_ITEM.get(); }

    @Override
    protected float getGravity() { return 0.015f; }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 14) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        if (hit.getEntity() instanceof LivingEntity target) {
            target.invulnerableTime = 0;               // every shard in a blast counts
            if (target.hurt(damageSources().thrown(this, getOwner()), damage) && mark) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100));
            }
        } else {
            hit.getEntity().hurt(damageSources().thrown(this, getOwner()), damage);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(net.minecraft.world.item.Items.BONE)),
                    getX(), getY(), getZ(), 4, 0.05, 0.05, 0.05, 0.08);
            discard();
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
