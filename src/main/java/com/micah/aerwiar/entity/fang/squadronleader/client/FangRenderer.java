package com.micah.aerwiar.entity.fang.squadronleader.client;

import com.micah.aerwiar.entity.fang.client.SpearRenderer;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.fang.squadronleader.FangSquadronLeader;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

public final class FangRenderer extends GeoEntityRenderer<FangSquadronLeader> {
    private final ItemRenderer items;
    private final ItemStack sword = new ItemStack(Items.IRON_SWORD);

    public FangRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        items = context.getItemRenderer();
        shadowRadius = 0.8F;
    }

    @Override
    public void applyRenderLayersForBone(PoseStack pose, FangSquadronLeader mob, GeoBone bone, RenderType type,
                                         MultiBufferSource buffers, VertexConsumer buffer, float partial,
                                         int light, int overlay) {
        super.applyRenderLayersForBone(pose, mob, bone, type, buffers, buffer, partial, light, overlay);
        if (!"sword_grip".equals(bone.getName()) || !mob.isAlive() || mob.isInvisible()) return;
        pose.pushPose();
        RenderUtil.translateToPivotPoint(pose, bone);
        if (mob.holdingSpear()) {
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            SpearRenderer.draw(pose, buffers, light);
        } else if (mob.holdingSword()) {
            // Align the sprite diagonal with the blade axis and pin the hilt to the grip.
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.ZP.rotationDegrees(45));
            pose.scale(1.65F, 1.65F, 1.65F);
            pose.translate(0.29, 0.29, 0);
            items.renderStatic(sword, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, mob.level(), mob.getId());
        }
        pose.popPose();
    }

    @Override protected float getDeathMaxRotation(FangSquadronLeader mob) { return 0; }

    @SuppressWarnings("deprecation")
    private static final class Model extends GeoModel<FangSquadronLeader> {
        private static final ResourceLocation MODEL = resource("geo/big_fang.geo.json");
        private static final ResourceLocation SKIN = resource("textures/entity/big_fang.png");
        private static final ResourceLocation CLIPS = resource("animations/big_fang.animation.json");

        private static ResourceLocation resource(String path) {
            return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
        }

        @Override public ResourceLocation getModelResource(FangSquadronLeader mob) { return MODEL; }
        @Override public ResourceLocation getTextureResource(FangSquadronLeader mob) { return SKIN; }
        @Override public ResourceLocation getAnimationResource(FangSquadronLeader mob) { return CLIPS; }
    }
}
