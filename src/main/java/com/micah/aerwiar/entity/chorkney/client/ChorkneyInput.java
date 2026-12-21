package com.micah.aerwiar.entity.chorkney.client;

import com.micah.aerwiar.entity.chorkney.Chorkney;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class ChorkneyInput {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("hud/jump_bar_background");
    private static final ResourceLocation PROGRESS = ResourceLocation.withDefaultNamespace("hud/jump_bar_progress");
    private static int heldMountId = -1;

    // Send vanilla mount commands on press so even a one-tick tap registers in midair.
    public static void update(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        if (!(player.getControlledVehicle() instanceof Chorkney mount)) {
            heldMountId = -1;
            return;
        }
        boolean pressed = event.getInput().jumping;
        if (pressed != (heldMountId == mount.getId())) {
            player.connection.send(new ServerboundPlayerCommandPacket(player,
                    pressed ? Action.START_RIDING_JUMP : Action.STOP_RIDING_JUMP, pressed ? 100 : 0));
        }
        heldMountId = pressed ? mount.getId() : -1;
    }

    public static void renderBoost(RenderGuiLayerEvent.Pre event) {
        if (!VanillaGuiLayers.EXPERIENCE_BAR.equals(event.getName())) return;
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.getControlledVehicle() instanceof Chorkney mount)) return;
        event.setCanceled(true);
        var gui = event.getGuiGraphics();
        int x = gui.guiWidth() / 2 - 91;
        int y = gui.guiHeight() - 29;
        RenderSystem.enableBlend();
        gui.blitSprite(BACKGROUND, x, y, 182, 5);
        gui.blitSprite(PROGRESS, 182, 5, 0, 0, x, y, Math.round(182 * mount.boost()), 5);
        RenderSystem.disableBlend();
    }
}
