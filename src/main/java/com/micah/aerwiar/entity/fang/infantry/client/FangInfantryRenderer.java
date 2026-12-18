package com.micah.aerwiar.entity.fang.infantry.client;

import com.micah.aerwiar.entity.fang.client.SpearRenderer;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.fang.infantry.Fang;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

public final class FangInfantryRenderer extends GeoEntityRenderer<Fang> {
    private final ItemRenderer items;
    private final ItemStack sword = new ItemStack(Items.IRON_SWORD);
    private final ItemStack axe = new ItemStack(Items.IRON_AXE);
    private final ItemStack bow = new ItemStack(Items.BOW);

    public FangInfantryRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        items = context.getItemRenderer();
        shadowRadius = 0.45F;
    }

    @Override
    public void applyRenderLayersForBone(PoseStack pose, Fang mob, GeoBone bone, RenderType type,
                                         MultiBufferSource buffers, VertexConsumer buffer, float partial,
                                         int light, int overlay) {
        super.applyRenderLayersForBone(pose, mob, bone, type, buffers, buffer, partial, light, overlay);
        if (mob.eatingLoaf()) {
            if ("right_hand_attachment".equals(bone.getName()) && mob.isAlive() && !mob.isInvisible()) {
                pose.pushPose();
                RenderUtil.translateToPivotPoint(pose, bone);
                pose.scale(0.55F, 0.55F, 0.55F);
                items.renderStatic(mob.getOffhandItem(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                        pose, buffers, mob.level(), mob.getId());
                pose.popPose();
            }
            return;
        }
        var role = mob.role();
        String grip = role == Fang.Role.BOW ? "left_hand_attachment" : "right_hand_attachment";
        if (!grip.equals(bone.getName()) || !mob.isAlive() || mob.isInvisible() || !mob.weaponVisible()) return;
        pose.pushPose();
        RenderUtil.translateToPivotPoint(pose, bone);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        if (role == Fang.Role.SPEAR) {
            SpearRenderer.draw(pose, buffers, light);
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(role == Fang.Role.AXE ? -90 : 90));
            pose.mulPose(Axis.ZP.rotationDegrees(role == Fang.Role.BOW ? -45 : 45));
            pose.scale(1.25F, 1.25F, 1.25F);
            if (role != Fang.Role.BOW) pose.translate(0.29, 0.29, 0);
            ItemStack item = role == Fang.Role.BOW ? bow : role == Fang.Role.AXE ? axe : sword;
            items.renderStatic(item, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, mob.level(), mob.getId());
        }
        pose.popPose();
    }

    @SuppressWarnings("deprecation")
    private static final class Model extends GeoModel<Fang> {
        private static final ResourceLocation MODEL = resource("geo/fang.geo.json");
        private static final ResourceLocation CLIPS = resource("animations/fang.animation.json");
        private static final ResourceLocation[] SKINS = {
                resource("textures/entity/fang_olive.png"), resource("textures/entity/fang_forest.png"),
                resource("textures/entity/fang_pale.png"), resource("textures/entity/fang_umber.png")
        };
        private static final String[][] ARMOR = {
                {"helmet_light", "helmet_medium", "helmet_heavy"},
                {"chest_light", "chest_medium", "chest_heavy"},
                {"left_shoulder_light", "left_shoulder_medium", "left_shoulder_heavy"},
                {"right_shoulder_light", "right_shoulder_medium", "right_shoulder_heavy"},
                {"left_wrist_wrap", "left_bracer", "left_gauntlet"},
                {"right_wrist_wrap", "right_bracer", "right_gauntlet"},
                {"left_shin_wrap", "left_shin_guard", "left_greave"},
                {"right_shin_wrap", "right_shin_guard", "right_greave"}
        };
        private static final String[] EXTRAS = {"insignia", "waist_armor", "cape", "scabbard",
                "pouch_small", "pouch_large", "shoulder_strap", "back_straps"};

        private static ResourceLocation resource(String path) {
            return ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, path);
        }

        @Override public ResourceLocation getModelResource(Fang mob) { return MODEL; }
        @Override public ResourceLocation getAnimationResource(Fang mob) { return CLIPS; }
        @Override public ResourceLocation getTextureResource(Fang mob) {
            return SKINS[(int)mob.getUUID().getLeastSignificantBits() & 3];
        }

        @Override
        public void setCustomAnimations(Fang mob, long id, AnimationState<Fang> state) {
            // UUID low bits are random, persisted and sent to every tracking client.
            // Two bits per slot give equal odds for none/light/medium/heavy.
            long bits = mob.getUUID().getLeastSignificantBits() >>> 2;
            for (int i = 0; i < ARMOR.length; i++) {
                int choice = (int)bits & 3;
                for (int tier = 1; tier <= 3; tier++) {
                    getAnimationProcessor().getBone(ARMOR[i][tier - 1]).setHidden(choice != tier);
                }
                if (i < 2 || i % 2 == 1) bits >>>= 2; // paired limbs share a roll
            }
            for (String name : EXTRAS) {
                getAnimationProcessor().getBone(name).setHidden((bits & 1) == 0);
                bits >>>= 1;
            }
        }
    }
}
