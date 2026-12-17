package com.micah.aerwiar.entity.rockroach.client;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.rockroach.GargonRockroach;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

public final class RockroachRenderer extends GeoEntityRenderer<GargonRockroach> {
    private final ItemRenderer items;
    private final WeakHashMap<GargonRockroach, Float> lastEatTime = new WeakHashMap<>();

    public RockroachRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        items = context.getItemRenderer();
        shadowRadius = 0.8F;
    }

    @Override
    public void applyRenderLayersForBone(PoseStack pose, GargonRockroach mob, GeoBone bone, RenderType type,
                                         MultiBufferSource buffers, VertexConsumer buffer, float partial,
                                         int light, int overlay) {
        super.applyRenderLayersForBone(pose, mob, bone, type, buffers, buffer, partial, light, overlay);
        if (!"mandibles".equals(bone.getName()) || !mob.isAlive() || mob.isInvisible()
                || mob.mouthFood().isEmpty() || mob.duration() <= 0) return;

        // Seconds in the two-second eat clip, independent of the configured bite duration.
        float time = 2 * (mob.actionAge() + partial) / mob.duration();
        Float previous = lastEatTime.put(mob, time);
        float scale = 0.42F * Mth.clamp((1.75F - time) / 0.5F, 0, 1);
        if (scale <= 0) return;

        pose.pushPose();
        // The bone pose still uses model coordinates. Center the bite between the two tips.
        pose.translate(0, 7.6 / 16, -22.2 / 16);
        if (previous != null && (previous < 0.55F && time >= 0.55F
                || previous < 0.89F && time >= 0.89F || previous < 1.25F && time >= 1.25F)) {
            spawnCrumbs(pose, mob, partial);
        }
        pose.mulPose(Axis.XP.rotationDegrees(55));
        pose.scale(scale, scale, scale);
        items.renderStatic(mob.mouthFood(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, mob.level(), mob.getId());
        pose.popPose();
    }

    private void spawnCrumbs(PoseStack pose, GargonRockroach mob, float partial) {
        var offset = RenderUtil.invertAndMultiplyMatrices(pose.last().pose(), entityRenderTranslations)
                .getTranslation(new Vector3f());
        var mouth = mob.getPosition(partial).add(offset.x, offset.y, offset.z);
        var crumbs = new ItemParticleOption(ParticleTypes.ITEM, mob.mouthFood());
        var random = mob.getRandom();
        for (int i = 0; i < 5; i++) {
            mob.level().addParticle(crumbs, mouth.x, mouth.y, mouth.z,
                    random.triangle(0, 0.12), random.nextDouble() * 0.09, random.triangle(0, 0.12));
        }
    }

    @SuppressWarnings("deprecation")
    private static final class Model extends GeoModel<GargonRockroach> {
        private static final ResourceLocation MODEL = resource("geo/gargan_rockroach.geo.json");
        private static final ResourceLocation SKIN = resource("textures/entity/gargan_rockroach.png");
        private static final ResourceLocation CLIPS = resource("animations/gargan_rockroach.animation.json");

        private static ResourceLocation resource(String path) {
            return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
        }

        @Override public ResourceLocation getModelResource(GargonRockroach mob) { return MODEL; }
        @Override public ResourceLocation getTextureResource(GargonRockroach mob) { return SKIN; }
        @Override public ResourceLocation getAnimationResource(GargonRockroach mob) { return CLIPS; }
    }
}
