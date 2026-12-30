package com.sixpo.fleshgun.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sixpo.fleshgun.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public class ClientHooks {
    static final KeyMapping RELOAD = new KeyMapping("key.fleshgun.reload",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.fleshgun");
    static final KeyMapping LOB = new KeyMapping("key.fleshgun.lob",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.fleshgun");

    /** Camera kick on firing. */
    public static void kick(float degrees) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) p.setXRot(Math.max(-90, p.getXRot() - degrees));
    }

    @Mod.EventBusSubscriber(modid = FleshGun.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(RELOAD);
            e.register(LOB);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(FleshGun.BONE_SHARD.get(), ThrownItemRenderer::new);
            e.registerEntityRenderer(FleshGun.MEAT_LOB.get(), ThrownItemRenderer::new);
            e.registerEntityRenderer(FleshGun.MEAT_PILE.get(), PileRenderer::new);
        }

        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional e) {
            for (String part : new String[]{"body", "barrels", "pile", "strands"}) e.register(GunRenderer.part(part));
            for (Attachment a : Attachment.values()) e.register(GunRenderer.part(a.id()));
            e.register(GunRenderer.SHELL);
        }

        @SubscribeEvent
        public static void overlay(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("skill_check", SkillCheck::draw);
        }
    }

    @Mod.EventBusSubscriber(modid = FleshGun.ID, value = Dist.CLIENT)
    public static class Input {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            boolean holding = mc.player != null && mc.player.getMainHandItem().is(FleshGun.GUN.get());
            while (RELOAD.consumeClick()) if (holding) Net.CHANNEL.sendToServer(new Net.Action(false));
            while (LOB.consumeClick()) if (holding) Net.CHANNEL.sendToServer(new Net.Action(true));
            SkillCheck.tick();
        }

        @SubscribeEvent
        public static void key(InputEvent.Key e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && e.getAction() == GLFW.GLFW_PRESS
                    && mc.options.keyJump.matches(e.getKey(), e.getScanCode())) {
                SkillCheck.press();
            }
        }

        /** Watcher Eye: sneak to zoom. */
        @SubscribeEvent
        public static void fov(ComputeFovModifierEvent e) {
            ItemStack s = e.getPlayer().getMainHandItem();
            if (e.getPlayer().isShiftKeyDown() && s.is(FleshGun.GUN.get()) && GunItem.has(s, Attachment.WATCHER_EYE)) {
                e.setNewFovModifier(e.getNewFovModifier() * 0.55f);
            }
        }
    }

    public static IClientItemExtensions extensions() {
        return new IClientItemExtensions() {
            private GunRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new GunRenderer();
                return renderer;
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return hand == InteractionHand.MAIN_HAND ? HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partial, float equip, float swing) {
                int i = arm == HumanoidArm.RIGHT ? 1 : -1;
                pose.translate(i * 0.56f, -0.52f - equip * 0.6f, -0.72f);
                float kick = GunRenderer.recoil(stack, partial) * GunItem.recoil(stack);
                pose.translate(0, 0.05f * kick, 0.18f * kick);
                pose.mulPose(Axis.XP.rotationDegrees(16 * kick));
                float p = GunRenderer.reload(stack, partial);
                if (p > 0) {                                  // roll the gun inward while it is open
                    float k = Mth.clamp(Mth.sin(p * Mth.PI) * 2, 0, 1);
                    pose.translate(-i * 0.12f * k, -0.03f * k, 0);
                    pose.mulPose(Axis.ZP.rotationDegrees(i * 22 * k));
                    pose.mulPose(Axis.XP.rotationDegrees(14 * k));
                }
                if (swing > 0) pose.translate(0, 0, -0.25f * Mth.sin(swing * Mth.PI));
                return true;
            }
        };
    }
}
