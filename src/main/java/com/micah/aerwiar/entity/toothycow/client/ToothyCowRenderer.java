package com.micah.aerwiar.entity.toothycow.client;

import com.micah.aerwiar.entity.toothycow.ToothyCow;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class ToothyCowRenderer extends GeoEntityRenderer<ToothyCow> {
    public ToothyCowRenderer(EntityRendererProvider.Context context) {
        super(context, new ToothyCowModel());
        shadowRadius = 0.62F;
    }
}
