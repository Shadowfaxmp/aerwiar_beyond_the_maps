package com.micah.aerwiar.entity.toothycow.client;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.toothycow.CowState;
import com.micah.aerwiar.entity.toothycow.ToothyCow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

@SuppressWarnings("deprecation") // GeckoLib 4 still requires both single-argument resource methods.
final class ToothyCowModel extends GeoModel<ToothyCow> {
    private static final ResourceLocation MODEL = resource("geo/toothy_cow.geo.json");
    private static final ResourceLocation SKIN = resource("textures/entity/toothy_cow.png");
    private static final ResourceLocation CLIPS = resource("animations/toothy_cow.animation.json");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
    }

    @Override public ResourceLocation getModelResource(ToothyCow cow) { return MODEL; }
    @Override public ResourceLocation getTextureResource(ToothyCow cow) { return SKIN; }
    @Override public ResourceLocation getAnimationResource(ToothyCow cow) { return CLIPS; }

    @Override
    public void setCustomAnimations(ToothyCow cow, long id, AnimationState<ToothyCow> frame) {
        if (!cow.isAlive()) return;
        float warning = cow.state().warningPose(cow.stateAge() + frame.getPartialTick(), cow.actionTicks());
        if (cow.state() == CowState.CHARGE_TURN) {
            turn("neck", 0, -14 * Mth.DEG_TO_RAD);
            turn("head", 0, -26 * Mth.DEG_TO_RAD);
        } else if (cow.state() == CowState.CHARGE_WINDUP) {
            // Blend the last pawing keyframe into the lowered pose of the charge clip.
            turn("neck", 0, -7 * warning * Mth.DEG_TO_RAD);
            turn("head", 0, -26 * warning * Mth.DEG_TO_RAD);
        }
        if (!cow.state().tracksHead()) return;
        // GeckoLib provides interpolated angles in model space. Add them to the breathing/walking pose.
        EntityModelData look = frame.getData(DataTickets.ENTITY_MODEL_DATA);
        float yaw = Mth.clamp(Mth.wrapDegrees(look.netHeadYaw()), -52, 52) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(look.headPitch(), -28, 24) * Mth.DEG_TO_RAD;
        turn("neck", yaw * 0.3F, pitch * 0.4F + 10 * warning * Mth.DEG_TO_RAD);
        turn("head", yaw * 0.7F, pitch * 0.6F);
    }

    private void turn(String name, float yaw, float pitch) {
        getBone(name).ifPresent(bone -> {
            bone.setRotY(bone.getRotY() + yaw);
            bone.setRotX(bone.getRotX() + pitch);
        });
    }
}
