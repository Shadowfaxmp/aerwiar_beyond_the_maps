package com.micah.aerwiar.entity.waxter.client;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.waxter.Waxter;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class WaxterRenderer extends GeoEntityRenderer<Waxter> {
    public WaxterRenderer(EntityRendererProvider.Context context) {
        super(context, new WaxterModel());
        shadowRadius = 0.23F;
    }
}

@SuppressWarnings("deprecation") // GeckoLib 4 still requires both single-argument resource methods.
final class WaxterModel extends GeoModel<Waxter> {
    private static final ResourceLocation MODEL = resource("geo/waxter.geo.json");
    private static final ResourceLocation SKIN = resource("textures/entity/waxter.png");
    private static final ResourceLocation CLIPS = resource("animations/waxter.animation.json");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
    }

    @Override public ResourceLocation getModelResource(Waxter mob) { return MODEL; }
    @Override public ResourceLocation getTextureResource(Waxter mob) { return SKIN; }
    @Override public ResourceLocation getAnimationResource(Waxter mob) { return CLIPS; }
}
