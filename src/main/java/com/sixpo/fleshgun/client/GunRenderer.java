package com.sixpo.fleshgun.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sixpo.fleshgun.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Assembles the gun from 3D parts so any mix of attachments shows up. */
public class GunRenderer extends BlockEntityWithoutLevelRenderer {
    static final ResourceLocation SHELL = FleshGun.rl("item/bone_shell");

    public GunRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    static ResourceLocation part(String name) { return FleshGun.rl("part/" + name); }

    static float now(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() + partial;
    }

    /** 1 right after a shot, fading to 0. */
    static float recoil(ItemStack s, float partial) {
        if (!s.hasTag() || !s.getTag().contains("FiredAt")) return 0;
        float age = now(partial) - s.getTag().getLong("FiredAt");
        return age < 0 || age > 6 ? 0 : 1 - age / 6;
    }

    /** 0 when idle, otherwise how far through the reload, up to 1. */
    static float reload(ItemStack s, float partial) {
        if (!GunItem.reloading(s)) return 0;
        float left = s.getTag().getLong("ReloadEnd") - now(partial);
        return Mth.clamp(1 - left / Math.max(1, s.getTag().getInt("ReloadTime")), 0, 1);
    }

    static void draw(ResourceLocation id, ItemStack stack, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(id), stack, light, overlay, pose, buffer);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        float partial = Minecraft.getInstance().getFrameTime();
        float p = reload(stack, partial);
        float open = p <= 0 ? 0 : p < 0.2f ? p / 0.2f : p > 0.8f ? (1 - p) / 0.2f : 1;

        Attachment choke = null, barrel = null;
        draw(part("body"), stack, pose, buffer, light, overlay);
        for (Attachment a : GunItem.attachments(stack)) {
            if (a.slot == Attachment.Slot.CHOKE) choke = a;
            else if (a.slot == Attachment.Slot.BARREL) barrel = a;
            else if (a.slot != Attachment.Slot.UNDER) draw(part(a.id()), stack, pose, buffer, light, overlay);
        }

        // barrels and everything on them hinge open
        pose.pushPose();
        pose.translate(0.5, 7 / 16f, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(-40 * open));
        pose.translate(-0.5, -7 / 16f, -0.5);
        draw(part(barrel == Attachment.STUMP_BARREL ? "stump_barrel" : "barrels"), stack, pose, buffer, light, overlay);
        float muzzle = -3;
        if (barrel == Attachment.SPINE_BARREL) {
            draw(part("spine_barrel"), stack, pose, buffer, light, overlay);
            muzzle = -11;
        } else if (barrel == Attachment.STUMP_BARREL) {
            muzzle = 2;
        }
        if (choke != null) {
            pose.pushPose();
            pose.translate(0, 0, (muzzle + 3) / 16f);
            draw(part(choke.id()), stack, pose, buffer, light, overlay);
            pose.popPose();
        }
        if (GunItem.has(stack, Attachment.MEAT_LOBBER)) draw(part("meat_lobber"), stack, pose, buffer, light, overlay);
        pose.popPose();

        if (p > 0.35f && p < 0.75f) {                       // two shells sliding into the breech
            float in = Mth.clamp((p - 0.35f) / 0.35f, 0, 1);
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                pose.translate((8 + side * 1.75) / 16, 10.5 / 16 + (1 - in) * 0.3, 7.0 / 16);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(0.35f, 0.35f, 0.35f);
                pose.translate(-0.5, -0.5, -0.5);
                draw(SHELL, stack, pose, buffer, light, overlay);
                pose.popPose();
            }
        }
    }
}
