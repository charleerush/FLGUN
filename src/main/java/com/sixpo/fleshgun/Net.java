package com.sixpo.fleshgun;

import com.sixpo.fleshgun.client.SkillCheck;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class Net {
    public record Action(boolean lob) {}
    public record SkillPress(int id, float angle) {}
    public record SkillStart(int id, float zoneStart, float zone, float great, int period, int warn, float progress) {}
    public record SkillResult(int result, float progress) {}
    public record SkillEnd() {}

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            FleshGun.rl("main"), () -> "1", "1"::equals, "1"::equals);

    static void register() {
        CHANNEL.messageBuilder(Action.class, 0)
                .encoder((m, b) -> b.writeBoolean(m.lob()))
                .decoder(b -> new Action(b.readBoolean()))
                .consumerMainThread((m, ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p == null || p.isSpectator()) return;
                    ItemStack stack = p.getMainHandItem();
                    if (!(stack.getItem() instanceof GunItem)) return;
                    if (m.lob()) GunItem.lob(p, stack);
                    else GunItem.startReload(p, stack);
                }).add();
        CHANNEL.messageBuilder(SkillPress.class, 1)
                .encoder((m, b) -> { b.writeInt(m.id()); b.writeFloat(m.angle()); })
                .decoder(b -> new SkillPress(b.readInt(), b.readFloat()))
                .consumerMainThread((m, ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null && p.getVehicle() instanceof MeatPile pile) pile.press(p, m.id(), m.angle());
                }).add();
        CHANNEL.messageBuilder(SkillStart.class, 2)
                .encoder((m, b) -> {
                    b.writeInt(m.id()); b.writeFloat(m.zoneStart()); b.writeFloat(m.zone()); b.writeFloat(m.great());
                    b.writeInt(m.period()); b.writeInt(m.warn()); b.writeFloat(m.progress());
                })
                .decoder(b -> new SkillStart(b.readInt(), b.readFloat(), b.readFloat(), b.readFloat(),
                        b.readInt(), b.readInt(), b.readFloat()))
                .consumerMainThread((m, ctx) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SkillCheck.start(m)))
                .add();
        CHANNEL.messageBuilder(SkillResult.class, 3)
                .encoder((m, b) -> { b.writeInt(m.result()); b.writeFloat(m.progress()); })
                .decoder(b -> new SkillResult(b.readInt(), b.readFloat()))
                .consumerMainThread((m, ctx) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SkillCheck.result(m)))
                .add();
        CHANNEL.messageBuilder(SkillEnd.class, 4)
                .encoder((m, b) -> {})
                .decoder(b -> new SkillEnd())
                .consumerMainThread((m, ctx) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SkillCheck.clear()))
                .add();
    }

    static void sendTo(ServerPlayer p, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), message);
    }
}
