package com.sixpo.fleshgun;

import com.sixpo.fleshgun.client.ClientHooks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class GunItem extends Item {
    public static final int CAPACITY = 2, PELLETS = 9, FIRE_DELAY = 7, RELOAD_TICKS = 32, LOB_DELAY = 100;
    public static final float PELLET_DAMAGE = 2.5f, SPREAD_DEGREES = 6f, PELLET_SPEED = 2.6f;

    public GunItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    // ---- stored state ----
    public static int ammo(ItemStack s) {
        return s.hasTag() && s.getTag().contains("Ammo") ? s.getTag().getInt("Ammo") : CAPACITY;
    }

    public static boolean reloading(ItemStack s) { return s.hasTag() && s.getTag().contains("ReloadEnd"); }

    public static List<Attachment> attachments(ItemStack s) {
        List<Attachment> list = new ArrayList<>();
        if (s.hasTag()) {
            CompoundTag att = s.getTag().getCompound("Att");
            for (Attachment.Slot slot : Attachment.Slot.values()) {
                Attachment a = Attachment.byId(att.getString(slot.name()));
                if (a != null) list.add(a);
            }
        }
        return list;
    }

    public static boolean has(ItemStack s, Attachment a) { return attachments(s).contains(a); }

    public static float recoil(ItemStack s) {
        float r = 1;
        for (Attachment a : attachments(s)) r *= a.recoil;
        return r;
    }

    // ---- firing ----
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || reloading(stack) || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (ammo(stack) <= 0) {
            if (player instanceof ServerPlayer sp) startReload(sp, stack);
            return InteractionResultHolder.consume(stack);
        }
        player.getCooldowns().addCooldown(this, FIRE_DELAY);
        if (level.isClientSide) {
            ClientHooks.kick(5f * recoil(stack));
        } else {
            fire((ServerLevel) level, player, stack);
        }
        return InteractionResultHolder.consume(stack);
    }

    private static void fire(ServerLevel level, Player player, ItemStack stack) {
        float spreadX = SPREAD_DEGREES, spreadY = SPREAD_DEGREES, damage = PELLET_DAMAGE, speed = PELLET_SPEED;
        int pellets = PELLETS;
        for (Attachment a : attachments(stack)) {
            spreadX *= a.spreadX;
            spreadY *= a.spreadY;
            damage *= a.damage;
            speed *= a.speed;
            pellets += a.pellets;
        }
        Vec3 look = player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        Vec3 up = right.cross(look).normalize();
        for (int i = 0; i < pellets; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2, r = Math.sqrt(level.random.nextDouble());
            Vec3 dir = look
                    .add(right.scale(Math.cos(angle) * r * Math.tan(Math.toRadians(spreadX))))
                    .add(up.scale(Math.sin(angle) * r * Math.tan(Math.toRadians(spreadY))));
            BoneShard shard = new BoneShard(level, player, damage, has(stack, Attachment.WATCHER_EYE));
            shard.shoot(dir.x, dir.y, dir.z, speed, 0);
            level.addFreshEntity(shard);
        }
        Vec3 muzzle = muzzle(player);
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 10, 0.05, 0.05, 0.05, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.1, 0.1, 0.1, 0.02);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0f, 0.03f), 1.4f),
                muzzle.x, muzzle.y, muzzle.z, 14, 0.2, 0.2, 0.2, 0);
        level.sendParticles(ParticleTypes.CRIT, muzzle.x, muzzle.y, muzzle.z, 16, 0.15, 0.15, 0.15, 0.5);

        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt("Ammo", ammo(stack) - 1);
        tag.putLong("FiredAt", level.getGameTime());
        sound(player, FleshGun.FIRE.get(), 0.95f + level.random.nextFloat() * 0.1f);
    }

    private static Vec3 muzzle(Player p) {
        Vec3 right = Vec3.directionFromRotation(0, p.getYRot() + 90);
        return p.getEyePosition().add(p.getLookAngle().scale(1.1)).add(right.scale(0.25)).add(0, -0.25, 0);
    }

    // ---- reloading ----
    private static int count(Player p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        for (ItemStack s : p.getInventory().offhand) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static void take(Player p, Item item, int n) {
        for (var list : List.of(p.getInventory().items, p.getInventory().offhand)) {
            for (ItemStack s : list) {
                if (n <= 0) return;
                if (!s.is(item)) continue;
                int used = Math.min(n, s.getCount());
                s.shrink(used);
                n -= used;
            }
        }
    }

    static void startReload(ServerPlayer p, ItemStack stack) {
        if (reloading(stack) || ammo(stack) >= CAPACITY) return;
        if (!p.getAbilities().instabuild && count(p, FleshGun.SHELL.get()) == 0) {
            sound(p, FleshGun.DRY.get(), 1);
            return;
        }
        float time = RELOAD_TICKS;
        for (Attachment a : attachments(stack)) time *= a.reload;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putLong("ReloadEnd", p.level().getGameTime() + (int) time);
        tag.putInt("ReloadTime", (int) time);
        sound(p, FleshGun.OPEN.get(), 1);
    }

    private static void cancelReload(ItemStack stack) {
        if (stack.hasTag()) {
            stack.getTag().remove("ReloadEnd");
            stack.getTag().remove("ReloadTime");
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !reloading(stack) || !(entity instanceof ServerPlayer p)) return;
        if (p.getMainHandItem() != stack) {
            cancelReload(stack);
            return;
        }
        long left = stack.getTag().getLong("ReloadEnd") - level.getGameTime();
        int total = stack.getTag().getInt("ReloadTime");
        if (left == total / 2) sound(p, FleshGun.LOAD.get(), 1);
        if (left > 0) return;
        int need = CAPACITY - ammo(stack);
        if (!p.getAbilities().instabuild) {
            need = Math.min(need, count(p, FleshGun.SHELL.get()));
            take(p, FleshGun.SHELL.get(), need);
        }
        stack.getTag().putInt("Ammo", ammo(stack) + need);
        cancelReload(stack);
        sound(p, FleshGun.CLOSE.get(), 1);
    }

    // ---- meat lob ----
    static void lob(ServerPlayer p, ItemStack stack) {
        if (!has(stack, Attachment.MEAT_LOBBER) || reloading(stack)) return;
        long now = p.level().getGameTime();
        if (stack.getOrCreateTag().getLong("LobReady") > now) return;
        if (!p.getAbilities().instabuild) {
            if (count(p, FleshGun.LOB_ROUND.get()) == 0) {
                sound(p, FleshGun.DRY.get(), 0.8f);
                return;
            }
            take(p, FleshGun.LOB_ROUND.get(), 1);
        }
        stack.getTag().putLong("LobReady", now + LOB_DELAY);
        stack.getTag().putLong("FiredAt", now);
        MeatLob lob = new MeatLob(p.level(), p);
        lob.shootFromRotation(p, p.getXRot() - 8, p.getYRot(), 0, 1.2f, 0.5f);
        p.level().addFreshEntity(lob);
        sound(p, FleshGun.LOB.get(), 1);
    }

    // ---- attaching in the inventory ----
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack gun, ItemStack other, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (other.getItem() instanceof AttachmentItem item) {
            CompoundTag att = gun.getOrCreateTag().getCompound("Att");
            Attachment old = Attachment.byId(att.getString(item.type.slot.name()));
            att.putString(item.type.slot.name(), item.type.id());
            gun.getTag().put("Att", att);
            cancelReload(gun);
            other.shrink(1);
            if (old != null) cursor.set(new ItemStack(itemFor(old)));
            player.playSound(FleshGun.ATTACH.get(), 1, 1.1f);
            slot.setChanged();
            return true;
        }
        List<Attachment> fitted = attachments(gun);
        if (!other.isEmpty() || fitted.isEmpty()) return false;
        Attachment last = fitted.get(fitted.size() - 1);
        gun.getTag().getCompound("Att").remove(last.slot.name());
        cancelReload(gun);
        cursor.set(new ItemStack(itemFor(last)));
        player.playSound(FleshGun.ATTACH.get(), 1, 0.8f);
        slot.setChanged();
        return true;
    }

    private static Item itemFor(Attachment a) {
        return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(FleshGun.rl(a.id()));
    }

    // ---- misc ----
    private static void sound(Player p, SoundEvent s, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, 1, pitch);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean slotChanged) {
        return slotChanged || !from.is(to.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.fleshgun.ammo", ammo(stack)).withStyle(ChatFormatting.RED));
        for (Attachment a : attachments(stack)) {
            tips.add(Component.literal("+ ").append(Component.translatable("item.fleshgun." + a.id()))
                    .withStyle(ChatFormatting.GOLD));
        }
        tips.add(Component.translatable("tooltip.fleshgun.gun").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(ClientHooks.extensions());
    }
}
