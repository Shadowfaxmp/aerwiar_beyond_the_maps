package com.micah.aerwiar.entity.ponkfin.client;

import com.micah.aerwiar.Aerwiar;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import com.micah.aerwiar.entity.ponkfin.Ponkfin;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class PonkfinRenderer extends GeoEntityRenderer<Ponkfin> {
    public PonkfinRenderer(EntityRendererProvider.Context context) {
        super(context, new PonkfinModel());
        shadowRadius = 0.4F;
    }

}

@SuppressWarnings("deprecation") // GeckoLib 4 still requires both single-argument resource methods.
final class PonkfinModel extends GeoModel<Ponkfin> {
    private static final ResourceLocation MODEL = resource("geo/ponkfin.geo.json");
    private static final ResourceLocation SKIN = resource("textures/entity/ponkfin.png");
    private static final ResourceLocation CLIPS = resource("animations/ponkfin.animation.json");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
    }

    @Override public ResourceLocation getModelResource(Ponkfin mob) { return MODEL; }
    @Override public ResourceLocation getTextureResource(Ponkfin mob) { return SKIN; }
    @Override public ResourceLocation getAnimationResource(Ponkfin mob) { return CLIPS; }
}
