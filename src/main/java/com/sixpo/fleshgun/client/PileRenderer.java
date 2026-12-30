package com.sixpo.fleshgun.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sixpo.fleshgun.MeatPile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

public class PileRenderer extends EntityRenderer<MeatPile> {
    public PileRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(MeatPile pile, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        float t = pile.tickCount + partial;
        float size = Math.max(1.1f, pile.victimWidth() * 1.9f);
        float pulse = 1 + 0.05f * Mth.sin(t * 0.3f);
        float since = t - pile.shakeTick();
        float shake = pile.shakeTick() > 0 && since < 10 ? Mth.sin(t * 4) * 0.08f * (1 - since / 10) : 0;
        float grow = Math.min(1, t / 6);                       // splats out when it lands

        pose.pushPose();
        pose.translate(shake, 0, 0);
        pose.scale(size * pulse * grow, grow * (2 - pulse), size * pulse * grow);
        pose.translate(-0.5, 0, -0.5);
        GunRenderer.draw(GunRenderer.part("pile"), ItemStack.EMPTY, pose, buffer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();

        if (pile.isVehicle()) {                                // strands wrap whoever is stuck
            float w = Math.max(0.9f, pile.victimWidth() * 1.6f);
            pose.pushPose();
            pose.translate(shake, 0, 0);
            pose.scale(w * (2 - pulse), pile.victimHeight() * 0.75f * pulse, w * (2 - pulse));
            pose.translate(-0.5, 0, -0.5);
            GunRenderer.draw(GunRenderer.part("strands"), ItemStack.EMPTY, pose, buffer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        super.render(pile, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(MeatPile pile) { return InventoryMenu.BLOCK_ATLAS; }
}
