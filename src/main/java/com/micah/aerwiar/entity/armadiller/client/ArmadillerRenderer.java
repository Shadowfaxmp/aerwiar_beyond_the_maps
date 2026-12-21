package com.micah.aerwiar.entity.armadiller.client;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.armadiller.Armadiller;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class ArmadillerRenderer extends GeoEntityRenderer<Armadiller> {
    public ArmadillerRenderer(EntityRendererProvider.Context context) {
        super(context, new ArmadillerModel());
        shadowRadius = 0.23F;
    }
}

@SuppressWarnings("deprecation") // GeckoLib 4 still requires both single-argument resource methods.
final class ArmadillerModel extends GeoModel<Armadiller> {
    private static final ResourceLocation MODEL = resource("geo/skreean_armadiller.geo.json");
    private static final ResourceLocation SKIN = resource("textures/entity/skreean_armadiller.png");
    private static final ResourceLocation CLIPS = resource("animations/skreean_armadiller.animation.json");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
    }

    @Override public ResourceLocation getModelResource(Armadiller mob) { return MODEL; }
    @Override public ResourceLocation getTextureResource(Armadiller mob) { return SKIN; }
    @Override public ResourceLocation getAnimationResource(Armadiller mob) { return CLIPS; }
}
