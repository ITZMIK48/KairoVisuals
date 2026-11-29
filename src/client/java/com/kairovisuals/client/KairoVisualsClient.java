package com.kairovisuals.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class KairoVisualsClient implements ClientModInitializer {

    public static boolean watermarkEnabled = true;
    public static boolean keystrokesEnabled = true;
    public static boolean targetHudEnabled = true;
    public static boolean fullBrightEnabled = true;

    private static KeyBinding guiKey;
    private static LivingEntity lastTarget = null;
    private static long lastHitTime = 0;

    @Override
    public void onInitializeClient() {
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Открыть KairoVisuals GUI",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "KairoVisuals"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (guiKey.wasPressed()) {
                client.setScreen(new KairoClickGui());
            }
            if (client.player != null) {
                if (fullBrightEnabled) {
                    client.options.getGamma().setValue(16.0);
                } else if (client.options.getGamma().getValue() > 1.0) {
                    client.options.getGamma().setValue(1.0);
                }
                if (client.targetedEntity instanceof LivingEntity living && client.options.attackKey.isPressed()) {
                    lastTarget = living;
                    lastHitTime = System.currentTimeMillis();
                }
            }
        });

        HudRenderCallback.EVENT.register(this::onHudRender);
    }

    private void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;

        // 1. WATERMARK HUD
        if (watermarkEnabled) {
            String title = "⚡ KAIRO VISUALS 1.0";
            String stats = "FPS: " + client.getCurrentFps() + " | XYZ: " + (int)client.player.getX() + ", " + (int)client.player.getY() + ", " + (int)client.player.getZ();
            int w = Math.max(client.textRenderer.getWidth(title), client.textRenderer.getWidth(stats)) + 14;
            context.fill(8, 8, 8 + w, 34, 0xA0101018);
            context.fill(8, 8, 8 + w, 10, 0xFF00E5FF);
            context.drawTextWithShadow(client.textRenderer, title, 14, 13, 0xFF00E5FF);
            context.drawTextWithShadow(client.textRenderer, stats, 14, 23, 0xFFFFFFFF);
        }

        // 2. KEYSTROKES (W A S D + SPACE)
        if (keystrokesEnabled) {
            int startX = 10;
            int startY = 45;
            drawKey(context, client, "W", startX + 22, startY, 20, 20, client.options.forwardKey.isPressed());
            drawKey(context, client, "A", startX, startY + 22, 20, 20, client.options.leftKey.isPressed());
            drawKey(context, client, "S", startX + 22, startY + 22, 20, 20, client.options.backKey.isPressed());
            drawKey(context, client, "D", startX + 44, startY + 22, 20, 20, client.options.rightKey.isPressed());
            drawKey(context, client, "SPACE", startX, startY + 44, 64, 16, client.options.jumpKey.isPressed());
        }

        // 3. TARGET HUD
        if (targetHudEnabled && lastTarget != null && lastTarget.isAlive() && (System.currentTimeMillis() - lastHitTime < 4000)) {
            int screenW = client.getWindow().getScaledWidth();
            int screenH = client.getWindow().getScaledHeight();
            int boxX = screenW / 2 + 15;
            int boxY = screenH / 2 + 15;

            context.fill(boxX, boxY, boxX + 120, boxY + 36, 0xB012121A);
            context.fill(boxX, boxY, boxX + 120, boxY + 2, 0xFFFF2A55);

            String name = lastTarget.getName().getString();
            float hp = Math.max(0, lastTarget.getHealth());
            float maxHp = Math.max(1, lastTarget.getMaxHealth());
            int barWidth = (int) ((hp / maxHp) * 110);

            context.drawTextWithShadow(client.textRenderer, name, boxX + 5, boxY + 6, 0xFFFFFFFF);
            context.drawTextWithShadow(client.textRenderer, String.format("HP: %.1f", hp), boxX + 5, boxY + 17, 0xFFFF5577);
            context.fill(boxX + 5, boxY + 28, boxX + 115, boxY + 32, 0xFF331118);
            context.fill(boxX + 5, boxY + 28, boxX + 5 + barWidth, boxY + 32, 0xFFFF2A55);
        }
    }

    private void drawKey(DrawContext context, MinecraftClient client, String label, int x, int y, int w, int h, boolean pressed) {
        int bg = pressed ? 0xC000E5FF : 0x90101018;
        int textCol = pressed ? 0xFF000000 : 0xFFFFFFFF;
        context.fill(x, y, x + w, y + h, bg);
        int textX = x + (w - client.textRenderer.getWidth(label)) / 2;
        int textY = y + (h - 8) / 2;
        context.drawText(client.textRenderer, label, textX, textY, textCol, !pressed);
    }

    public static class KairoClickGui extends Screen {
        protected KairoClickGui() {
            super(Text.literal("KairoVisuals GUI"));
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            this.renderBackground(context, mouseX, mouseY, delta);
            int cx = this.width / 2 - 80;
            int cy = this.height / 2 - 70;

            context.fill(cx, cy, cx + 160, cy + 145, 0xE0101018);
            context.fill(cx, cy, cx + 160, cy + 22, 0xFF00E5FF);
            context.drawText(this.textRenderer, "⚡ KAIRO VISUALS MENU", cx + 20, cy + 7, 0xFF000000, false);

            drawToggle(context, "Watermark HUD", watermarkEnabled, cx + 10, cy + 32);
            drawToggle(context, "Keystrokes (WASD)", keystrokesEnabled, cx + 10, cy + 58);
            drawToggle(context, "Target HUD (PvP)", targetHudEnabled, cx + 10, cy + 84);
            drawToggle(context, "FullBright (Яркость)", fullBrightEnabled, cx + 10, cy + 110);
        }

        private void drawToggle(DrawContext context, String name, boolean state, int x, int y) {
            context.fill(x, y, x + 140, y + 20, state ? 0x5000E5FF : 0x40FFFFFF);
            context.drawTextWithShadow(this.textRenderer, name, x + 6, y + 6, state ? 0xFF00E5FF : 0xFFCCCCCC);
            context.drawTextWithShadow(this.textRenderer, state ? "ON" : "OFF", x + 116, y + 6, state ? 0xFF00FF88 : 0xFFFF4444);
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
        public boolean shouldPause() {
            return false;
        }
    }
}
