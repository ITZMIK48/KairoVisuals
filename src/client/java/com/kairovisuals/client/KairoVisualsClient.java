package com.kairovisuals.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

public class KairoVisualsClient implements ClientModInitializer {

    public static boolean watermarkEnabled = true;
    public static boolean keystrokesEnabled = true;
    public static boolean targetHudEnabled = true;
    public static boolean fullBrightEnabled = true;

    private static KeyMapping guiKey;
    private static LivingEntity lastTarget = null;
    private static long lastHitTime = 0;

    @Override
    public void onInitializeClient() {
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Открыть KairoVisuals GUI",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "KairoVisuals"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (guiKey.consumeClick()) {
                client.setScreen(new KairoClickGui());
            }
            if (client.player != null) {
                if (fullBrightEnabled) {
                    client.options.gamma().set(16.0);
                } else if (client.options.gamma().get() > 1.0) {
                    client.options.gamma().set(1.0);
                }
                if (client.crosshairPickEntity instanceof LivingEntity living && client.options.keyAttack.isDown()) {
                    lastTarget = living;
                    lastHitTime = System.currentTimeMillis();
                }
            }
        });

        HudRenderCallback.EVENT.register(this::onHudRender);
    }

    private void onHudRender(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui) return;

        // 1. WATERMARK HUD
        if (watermarkEnabled) {
            String title = "⚡ KAIRO VISUALS 1.0";
            String stats = "FPS: " + client.getFps() + " | XYZ: " + (int) client.player.getX() + ", " + (int) client.player.getY() + ", " + (int) client.player.getZ();
            int w = Math.max(client.font.width(title), client.font.width(stats)) + 14;
            graphics.fill(8, 8, 8 + w, 34, 0xA0101018);
            graphics.fill(8, 8, 8 + w, 10, 0xFF00E5FF);
            graphics.drawString(client.font, title, 14, 13, 0xFF00E5FF, true);
            graphics.drawString(client.font, stats, 14, 23, 0xFFFFFFFF, true);
        }

        // 2. KEYSTROKES (W A S D + SPACE)
        if (keystrokesEnabled) {
            int startX = 10;
            int startY = 45;
            drawKey(graphics, client, "W", startX + 22, startY, 20, 20, client.options.keyUp.isDown());
            drawKey(graphics, client, "A", startX, startY + 22, 20, 20, client.options.keyLeft.isDown());
            drawKey(graphics, client, "S", startX + 22, startY + 22, 20, 20, client.options.keyDown.isDown());
            drawKey(graphics, client, "D", startX + 44, startY + 22, 20, 20, client.options.keyRight.isDown());
            drawKey(graphics, client, "SPACE", startX, startY + 44, 64, 16, client.options.keyJump.isDown());
        }

        // 3. TARGET HUD
        if (targetHudEnabled && lastTarget != null && lastTarget.isAlive() && (System.currentTimeMillis() - lastHitTime < 4000)) {
            int screenW = client.getWindow().getGuiScaledWidth();
            int screenH = client.getWindow().getGuiScaledHeight();
            int boxX = screenW / 2 + 15;
            int boxY = screenH / 2 + 15;

            graphics.fill(boxX, boxY, boxX + 120, boxY + 36, 0xB012121A);
            graphics.fill(boxX, boxY, boxX + 120, boxY + 2, 0xFFFF2A55);

            String name = lastTarget.getName().getString();
            float hp = Math.max(0, lastTarget.getHealth());
            float maxHp = Math.max(1, lastTarget.getMaxHealth());
            int barWidth = (int) ((hp / maxHp) * 110);

            graphics.drawString(client.font, name, boxX + 5, boxY + 6, 0xFFFFFFFF, true);
            graphics.drawString(client.font, String.format("HP: %.1f", hp), boxX + 5, boxY + 17, 0xFFFF5577, true);
            graphics.fill(boxX + 5, boxY + 28, boxX + 115, boxY + 32, 0xFF331118);
            graphics.fill(boxX + 5, boxY + 28, boxX + 5 + barWidth, boxY + 32, 0xFFFF2A55);
        }
    }

    private void drawKey(GuiGraphics graphics, Minecraft client, String label, int x, int y, int w, int h, boolean pressed) {
        int bg = pressed ? 0xC000E5FF : 0x90101018;
        int textCol = pressed ? 0xFF000000 : 0xFFFFFFFF;
        graphics.fill(x, y, x + w, y + h, bg);
        int textX = x + (w - client.font.width(label)) / 2;
        int textY = y + (h - 8) / 2;
        graphics.drawString(client.font, label, textX, textY, textCol, !pressed);
    }

    public static class KairoClickGui extends Screen {
        protected KairoClickGui() {
            super(Component.literal("KairoVisuals GUI"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            this.renderBackground(graphics, mouseX, mouseY, delta);
            int cx = this.width / 2 - 80;
            int cy = this.height / 2 - 70;

            graphics.fill(cx, cy, cx + 160, cy + 145, 0xE0101018);
            graphics.fill(cx, cy, cx + 160, cy + 22, 0xFF00E5FF);
            graphics.drawString(this.font, "⚡ KAIRO VISUALS MENU", cx + 20, cy + 7, 0xFF000000, false);

            drawToggle(graphics, "Watermark HUD", watermarkEnabled, cx + 10, cy + 32);
            drawToggle(graphics, "Keystrokes (WASD)", keystrokesEnabled, cx + 10, cy + 58);
            drawToggle(graphics, "Target HUD (PvP)", targetHudEnabled, cx + 10, cy + 84);
            drawToggle(graphics, "FullBright (Яркость)", fullBrightEnabled, cx + 10, cy + 110);
        }

        private void drawToggle(GuiGraphics graphics, String name, boolean state, int x, int y) {
            graphics.fill(x, y, x + 140, y + 20, state ? 0x5000E5FF : 0x40FFFFFF);
            graphics.drawString(this.font, name, x + 6, y + 6, state ? 0xFF00E5FF : 0xFFCCCCCC, true);
            graphics.drawString(this.font, state ? "ON" : "OFF", x + 116, y + 6, state ? 0xFF00FF88 : 0xFFFF4444, true);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int cx = this.width / 2 - 80;
            int cy = this.height / 2 - 70;
            if (mouseX >= cx + 10 && mouseX <= cx + 150) {
                if (mouseY >= cy + 32 && mouseY <= cy + 52) watermarkEnabled = !watermarkEnabled;
                if (mouseY >= cy + 58 && mouseY <= cy + 78) keystrokesEnabled = !keystrokesEnabled;
                if (mouseY >= cy + 84 && mouseY <= cy + 104) targetHudEnabled = !targetHudEnabled;
                if (mouseY >= cy + 110 && mouseY <= cy + 130) fullBrightEnabled = !fullBrightEnabled;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}

