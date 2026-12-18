package com.micah.aerwiar.entity.fang.client;

import com.micah.aerwiar.entity.fang.FangSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class SpearRenderer extends EntityRenderer<FangSpear> {
    private static final ResourceLocation METAL = ResourceLocation.withDefaultNamespace("textures/block/iron_block.png");
    private static final ModelPart SHAFT = bake(CubeListBuilder.create().texOffs(0, 0)
            .addBox(-0.75F, -14, -0.75F, 1.5F, 33, 1.5F));
    private static final ModelPart BANDS = bake(CubeListBuilder.create().texOffs(0, 0)
            .addBox(-1, -15, -1, 2, 3, 2).addBox(-1, 18, -1, 2, 2, 2));
    private static final ModelPart TIP = bake(CubeListBuilder.create().texOffs(0, 0)
            .addBox(-2, -18, -0.6F, 4, 3, 1.2F).addBox(-1.25F, -21, -0.5F, 2.5F, 3, 1)
            .addBox(-0.5F, -24, -0.5F, 1, 3, 1));

    private static ModelPart bake(CubeListBuilder cubes) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("part", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 40).bakeRoot();
    }

    public SpearRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(FangSpear spear) { return METAL; }

    public static void draw(PoseStack pose, MultiBufferSource buffers, int light) {
        var vertices = buffers.getBuffer(RenderType.entitySolid(METAL));
        SHAFT.render(pose, vertices, light, OverlayTexture.NO_OVERLAY, 0xff72432b);
        BANDS.render(pose, vertices, light, OverlayTexture.NO_OVERLAY, 0xffd99b41);
        TIP.render(pose, vertices, light, OverlayTexture.NO_OVERLAY, 0xffe0eeee);
    }

    @Override
    public void render(FangSpear spear, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, spear.yRotO, spear.getYRot()) - 90));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, spear.xRotO, spear.getXRot()) + 90));
        pose.translate(0, 1.25, 0);
        draw(pose, buffers, light);
        pose.popPose();
        super.render(spear, yaw, partial, pose, buffers, light);
    }
}
