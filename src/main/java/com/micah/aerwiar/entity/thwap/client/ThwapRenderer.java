package com.micah.aerwiar.entity.thwap.client;

import com.micah.aerwiar.Aerwiar;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import com.micah.aerwiar.entity.thwap.GardenThwap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public final class ThwapRenderer extends GeoEntityRenderer<GardenThwap> {
    public ThwapRenderer(EntityRendererProvider.Context context) {
        super(context, new GardenThwapModel());
        shadowRadius = 0.22F;
    }

    @Override public boolean shouldRender(GardenThwap mob, net.minecraft.client.renderer.culling.Frustum view,
                                          double x, double y, double z) {
        return mob.action() != GardenThwap.Action.HIDDEN && super.shouldRender(mob, view, x, y, z);
    }
}

@SuppressWarnings("deprecation") // GeckoLib 4 still requires both single-argument resource methods.
final class GardenThwapModel extends GeoModel<GardenThwap> {
    private static final ResourceLocation MODEL = resource("geo/garden_thwap.geo.json");
    private static final ResourceLocation SKIN = resource("textures/entity/garden_thwap.png");
    private static final ResourceLocation CLIPS = resource("animations/garden_thwap.animation.json");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
    }

    @Override public ResourceLocation getModelResource(GardenThwap mob) { return MODEL; }
    @Override public ResourceLocation getTextureResource(GardenThwap mob) { return SKIN; }
    @Override public ResourceLocation getAnimationResource(GardenThwap mob) { return CLIPS; }

    @Override
    public void setCustomAnimations(GardenThwap mob, long id, AnimationState<GardenThwap> frame) {
        if (mob.action() != GardenThwap.Action.PEEK) return;
        EntityModelData look = frame.getData(DataTickets.ENTITY_MODEL_DATA);
        float yaw = Mth.clamp(Mth.wrapDegrees(look.netHeadYaw()), -52, 52) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(look.headPitch(), -28, 24) * Mth.DEG_TO_RAD;
        float age = mob.age() + frame.getPartialTick();
        float weight = Mth.clamp(Math.min(age, mob.duration() - age) / 5F, 0F, 1F);
        // Peek clips only key head position, so adding to the previous rotation would accumulate each frame.
        getBone("head").ifPresent(head -> {
            head.setRotY(yaw * weight);
            head.setRotX(pitch * weight);
        });
    }
}
