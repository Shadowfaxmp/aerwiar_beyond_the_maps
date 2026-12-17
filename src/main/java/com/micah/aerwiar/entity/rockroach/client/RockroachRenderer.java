package com.micah.aerwiar.entity.rockroach.client;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.rockroach.GargonRockroach;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class RockroachRenderer extends GeoEntityRenderer<GargonRockroach> {
    public RockroachRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.8F;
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
