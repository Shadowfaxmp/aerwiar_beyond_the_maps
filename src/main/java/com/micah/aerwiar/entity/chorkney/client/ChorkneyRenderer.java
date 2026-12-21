package com.micah.aerwiar.entity.chorkney.client;

import com.micah.aerwiar.Aerwiar;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import com.micah.aerwiar.entity.chorkney.Chorkney;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class ChorkneyRenderer extends GeoEntityRenderer<Chorkney> {
    public ChorkneyRenderer(EntityRendererProvider.Context context) {
        super(context, new ChorkneyModel());
        shadowRadius = 0.75F;
    }

}

@SuppressWarnings("deprecation") // GeckoLib 4 still requires both single-argument resource methods.
final class ChorkneyModel extends GeoModel<Chorkney> {
    private static final ResourceLocation MODEL = resource("geo/chorkney.geo.json");
    private static final ResourceLocation SKIN = resource("textures/entity/chorkney.png");
    private static final ResourceLocation CLIPS = resource("animations/chorkney.animation.json");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
    }

    @Override public ResourceLocation getModelResource(Chorkney mob) { return MODEL; }
    @Override public ResourceLocation getTextureResource(Chorkney mob) { return SKIN; }
    @Override public ResourceLocation getAnimationResource(Chorkney mob) { return CLIPS; }

    @Override public void setCustomAnimations(Chorkney mob, long id, AnimationState<Chorkney> state) {
        boolean hidden = !mob.isSaddled();
        var bones = getAnimationProcessor();
        bones.getBone("saddle").setHidden(hidden);
        bones.getBone("bridle").setHidden(hidden);
        bones.getBone("left_rein").setHidden(hidden);
        bones.getBone("right_rein").setHidden(hidden);
    }
}
