package com.kairovisuals.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class KairoVisualsClient implements ClientModInitializer {

    // Включенные модули
    public static boolean watermarkEnabled = true;
    public static boolean keystrokesEnabled = true;
    public static boolean targetHudEnabled = true;
    public static boolean armorHudEnabled = true;
    public static boolean customCrosshairEnabled = true;
    public static boolean fullBrightEnabled = true;
    public static boolean jumpCirclesEnabled = true;
    public static boolean chinaHatEnabled = true;
    public static boolean trailsEnabled = true;
    public static boolean customSkyEnabled = true;
    public static boolean vividColorEnabled = true;

    // Темы интерфейса: 0 = Cyan, 1 = Amethyst, 2 = Crimson, 3 = RGB
    public static int themeIndex = 0;
    public static final String[] THEME_NAMES = {"Cyan Neon", "Amethyst", "Crimson PvP", "RGB Rainbow"};

    // Режимы неба: 0 = Neon Space, 1 = Cyber Sunset, 2 = Northern Aurora
    public static int skyIndex = 0;
    public static final String[] SKY_NAMES = {"Neon Space", "Cyber Sunset", "Aurora"};

    private static KeyMapping guiKey;
    private static LivingEntity lastTarget = null;
    private static long lastHitTime = 0;
    private static boolean wasOnGround = true;

    private static final List<JumpCircle> circles = new ArrayList<>();
    private static final List<TrailPoint> trailPoints = new ArrayList<>();
    private static final List<StarPoint> stars = new ArrayList<>();

    public static class JumpCircle {
        public final double x, y, z;
        public final long spawnTime;

        public JumpCircle(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.spawnTime = System.currentTimeMillis();
        }
    }

    public static class TrailPoint {
        public final double x, y, z;
        public final long time;

        public TrailPoint(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.time = System.currentTimeMillis();
        }
    }

    public static class StarPoint {
        public final float x, y, z, size;

        public StarPoint(float x, float y, float z, float size) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
        }
    }

    static {
        // Генерируем 250 красивых звезд на небесной сфере один раз при запуске
        Random rand = new Random(42);
        for (int i = 0; i < 250; i++) {
            double theta = rand.nextDouble() * 2.0 * Math.PI;
            double phi = rand.nextDouble() * 0.45 * Math.PI; // Верхняя полусфера
            float dist = 95.0f;
            float sx = (float) (dist * Math.cos(phi) * Math.cos(theta));
            float sy = (float) (dist * Math.sin(phi)) + 15.0f;
            float sz = (float) (dist * Math.cos(phi) * Math.sin(theta));
            stars.add(new StarPoint(sx, sy, sz, 0.35f + rand.nextFloat() * 0.45f));
        }
    }

    public static int getThemeColor() {
        return switch (themeIndex) {
            case 1 -> 0xFFB84DFF; // Amethyst
            case 2 -> 0xFFFF2A55; // Crimson
            case 3 -> {
                float hue = (System.currentTimeMillis() % 3000L) / 3000.0f;
                yield 0xFF000000 | Color.HSBtoRGB(hue, 0.85f, 1.0f);
            }
            default -> 0xFF00E5FF; // Cyan Neon
        };
    }

    @Override
    public void onInitializeClient() {
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Открыть KairoVisuals GUI",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "KairoVisuals"
        ));

        // Подменяем главное меню Minecraft на наше KairoTitleScreen
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen && !(screen instanceof KairoTitleScreen)) {
                client.setScreen(new KairoTitleScreen());
            }
        });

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

                boolean onGround = client.player.onGround();
                if (jumpCirclesEnabled && wasOnGround && !onGround && client.player.getDeltaMovement().y > 0) {
                    circles.add(new JumpCircle(client.player.getX(), client.player.getY() + 0.05, client.player.getZ()));
                }
                wasOnGround = onGround;

                if (trailsEnabled) {
                    if (trailPoints.isEmpty() || client.player.position().distanceToSqr(
                            trailPoints.get(trailPoints.size() - 1).x,
                            trailPoints.get(trailPoints.size() - 1).y,
                            trailPoints.get(trailPoints.size() - 1).z) > 0.02) {
                        trailPoints.add(new TrailPoint(client.player.getX(), client.player.getY() + 0.25, client.player.getZ()));
                    }
                } else {
                    trailPoints.clear();
                }
            }
        });

        HudRenderCallback.EVENT.register(this::onHudRender);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(this::onWorldRender);
    }

    // 3D КОСМЕТИКА И КАСТОМНОЕ НЕБО
    private void onWorldRender(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        Vec3 camPos = context.camera().getPosition();
        PoseStack poseStack = context.matrixStack();
        if (poseStack == null) return;

        int themeColor = getThemeColor();
        float r = ((themeColor >> 16) & 0xFF) / 255.0f;
        float g = ((themeColor >> 8) & 0xFF) / 255.0f;
        float b = (themeColor & 0xFF) / 255.0f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        long now = System.currentTimeMillis();

        // 0. CUSTOM SKY (Красивый купол неба, звезды и сияние)
        if (customSkyEnabled) {
            poseStack.pushPose();
            Matrix4f skyMatrix = poseStack.last().pose();

            // Рисуем неоновый градиентный купол вокруг игрока
            float topR = 0.05f, topG = 0.04f, topB = 0.16f, topA = 0.55f;
            float botR = r * 0.6f, botG = g * 0.6f, botB = b * 0.8f, botA = 0.35f;

            if (skyIndex == 1) { // Cyber Sunset
                topR = 0.15f; topG = 0.05f; topB = 0.28f; topA = 0.55f;
                botR = 1.0f; botG = 0.25f; botB = 0.55f; botA = 0.45f;
            } else if (skyIndex == 2) { // Aurora
                topR = 0.02f; topG = 0.12f; topB = 0.18f; topA = 0.50f;
                botR = 0.0f; botG = 0.95f; botB = 0.65f; botA = 0.40f;
            }

            BufferBuilder dome = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            int skySegs = 36;
            float skyRadius = 110.0f;
            for (int i = 0; i <= skySegs; i++) {
                double ang = (2.0 * Math.PI * i) / skySegs;
                float cos = (float) Math.cos(ang);
                float sin = (float) Math.sin(ang);
                dome.addVertex(skyMatrix, cos * skyRadius, -10.0f, sin * skyRadius).setColor(botR, botG, botB, botA);
                dome.addVertex(skyMatrix, cos * (skyRadius * 0.35f), 85.0f, sin * (skyRadius * 0.35f)).setColor(topR, topG, topB, topA);
            }
            BufferUploader.drawWithShader(dome.buildOrThrow());

            // Звезды для режима Neon Space
            if (skyIndex == 0) {
                BufferBuilder starBuf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                for (int i = 0; i < stars.size(); i++) {
StarPoint s = stars.get(i);
float twinkle = 0.55f + 0.45f * (float) Math.sin((now / 450.0) + i);
float sz = s.size;
starBuf.addVertex(skyMatrix, s.x - sz, s.y, s.z - sz).setColor(1.0f, 1.0f, 1.0f, twinkle);
starBuf.addVertex(skyMatrix, s.x + sz, s.y, s.z - sz).setColor(r, g, b, twinkle);
starBuf.addVertex(skyMatrix, s.x + sz, s.y, s.z + sz).setColor(1.0f, 1.0f, 1.0f, twinkle);
starBuf.addVertex(skyMatrix, s.x - sz, s.y, s.z + sz).setColor(r, g, b, twinkle);
}
BufferUploader.drawWithShader(starBuf.buildOrThrow());
}
// Волны северного сияния для режима Aurora
if (skyIndex == 2) {
BufferBuilder aurora = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
for (int i = 0; i <= 40; i++) {
float t = (i / 40.0f) * 140.0f - 70.0f;
float waveZ = (float) Math.sin(i * 0.35 + now / 1200.0) * 18.0f - 35.0f;
float waveH = 12.0f + (float) Math.cos(i * 0.5 + now / 900.0) * 5.0f;
aurora.addVertex(skyMatrix, t, 48.0f, waveZ).setColor(0.0f, 1.0f, 0.7f, 0.55f);
aurora.addVertex(skyMatrix, t, 48.0f + waveH, waveZ + 4.0f).setColor(0.55f, 0.2f, 1.0f, 0.0f);
}
BufferUploader.drawWithShader(aurora.buildOrThrow());
}
poseStack.popPose();
}
// 1. JUMP CIRCLES
if (jumpCirclesEnabled && !circles.isEmpty()) {
Iterator it = circles.iterator();
while (it.hasNext()) {
JumpCircle c = it.next();
long age = now - c.spawnTime;
if (age > 1200) {
it.remove();
continue;
}
float progress = age / 1200.0f;
float radius = 0.3f + progress * 1.6f;
float alpha = 1.0f - progress;
poseStack.pushPose();
poseStack.translate(c.x - camPos.x, c.y - camPos.y, c.z - camPos.z);
Matrix4f matrix = poseStack.last().pose();
BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
int segments = 48;
for (int i = 0; i <= segments; i++) {
double angle = (2.0 * Math.PI * i) / segments;
float cos = (float) Math.cos(angle);
float sin = (float) Math.sin(angle);
buffer.addVertex(matrix, cos * (radius - 0.08f), 0, sin * (radius - 0.08f)).setColor(r, g, b, 0.0f);
buffer.addVertex(matrix, cos * radius, 0, sin * radius).setColor(r, g, b, alpha * 0.85f);
}
BufferUploader.drawWithShader(buffer.buildOrThrow());
poseStack.popPose();
}
}
// 2. NEON TRAILS
if (trailsEnabled && trailPoints.size() > 1) {
trailPoints.removeIf(p -> now - p.time > 900);
if (trailPoints.size() > 1) {
poseStack.pushPose();
poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
Matrix4f matrix = poseStack.last().pose();
BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
for (TrailPoint p : trailPoints) {
float alpha = 1.0f - ((now - p.time) / 900.0f);
buffer.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, alpha * 0.8f);
buffer.addVertex(matrix, (float) p.x, (float) (p.y + 0.45f), (float) p.z).setColor(r, g, b, 0.0f);
}
BufferUploader.drawWithShader(buffer.buildOrThrow());
poseStack.popPose();
}
}
// 3. CHINA HAT
if (chinaHatEnabled && !client.options.getCameraType().isFirstPerson()) {
float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
double px = client.player.xo + (client.player.getX() - client.player.xo) * partialTick;
double py = client.player.yo + (client.player.getY() - client.player.yo) * partialTick + client.player.getBbHeight() + 0.12;
double pz = client.player.zo + (client.player.getZ() - client.player.zo) * partialTick;
poseStack.pushPose();
poseStack.translate(px - camPos.x, py - camPos.y, pz - camPos.z);
Matrix4f matrix = poseStack.last().pose();
BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
buffer.addVertex(matrix, 0, 0.25f, 0).setColor(r, g, b, 0.8f);
int segments = 36;
float hatRadius = 0.55f;
for (int i = 0; i <= segments; i++) {
double angle = (2.0 * Math.PI * i) / segments;
buffer.addVertex(matrix, (float) Math.cos(angle) * hatRadius, 0, (float) Math.sin(angle) * hatRadius)
.setColor(r, g, b, 0.25f);
}
BufferUploader.drawWithShader(buffer.buildOrThrow());
poseStack.popPose();
}
RenderSystem.enableCull();
RenderSystem.disableBlend();
}
// 2D ИНТЕРФЕЙС (HUD) И УЛУЧШЕНИЕ КАРТИНКИ
private void onHudRender(GuiGraphics graphics, DeltaTracker deltaTracker) {
Minecraft client = Minecraft.getInstance();
if (client.player == null || client.options.hideGui) return;
int accent = getThemeColor();
int screenW = client.getWindow().getGuiScaledWidth();
int screenH = client.getWindow().getGuiScaledHeight();
// Мягкая цветокоррекция (сочность картинки + легкая виньетка по краям)
if (vividColorEnabled) {
int tint = (accent & 0x00FFFFFF) | 0x0A000000;
graphics.fill(0, 0, screenW, screenH, tint);
}
// 1. WATERMARK HUD
if (watermarkEnabled) {
String title = "⚡ KAIRO VISUALS 3.0";
String stats = "FPS: " + client.getFps() + " | XYZ: " + (int) client.player.getX() + ", " + (int) client.player.getY() + ", " + (int) client.player.getZ();
int w = Math.max(client.font.width(title), client.font.width(stats)) + 16;
graphics.fill(8, 8, 8 + w, 35, 0xB0101018);
graphics.fill(8, 8, 8 + w, 10, accent);
graphics.drawString(client.font, title, 15, 14, accent, true);
graphics.drawString(client.font, stats, 15, 24, 0xFFFFFFFF, true);
}
// 2. KEYSTROKES
if (keystrokesEnabled) {
int startX = 10;
int startY = 46;
drawKey(graphics, client, "W", startX + 22, startY, 20, 20, client.options.keyUp.isDown(), accent);
drawKey(graphics, client, "A", startX, startY + 22, 20, 20, client.options.keyLeft.isDown(), accent);
drawKey(graphics, client, "S", startX + 22, startY + 22, 20, 20, client.options.keyDown.isDown(), accent);
drawKey(graphics, client, "D", startX + 44, startY + 22, 20, 20, client.options.keyRight.isDown(), accent);
drawKey(graphics, client, "SPACE", startX, startY + 44, 64, 16, client.options.keyJump.isDown(), accent);
}
// 3. CUSTOM CROSSHAIR
if (customCrosshairEnabled && client.options.getCameraType().isFirstPerson()) {
int cx = screenW / 2;
int cy = screenH / 2;
int crossColor = (client.crosshairPickEntity instanceof LivingEntity) ? 0xFFFF2A55 : accent;
graphics.fill(cx - 5, cy, cx - 2, cy + 1, crossColor);
graphics.fill(cx + 3, cy, cx + 6, cy + 1, crossColor);
graphics.fill(cx, cy - 5, cx + 1, cy - 2, crossColor);
graphics.fill(cx, cy + 3, cx + 1, cy + 6, crossColor);
}
// 4. ARMOR HUD
if (armorHudEnabled && !client.player.isCreative() && !client.player.isSpectator()) {
int xOffset = screenW / 2 + 12;
int yOffset = screenH - 56;
for (ItemStack armor : client.player.getInventory().armor) {
if (!armor.isEmpty()) {
graphics.renderItem(armor, xOffset, yOffset);
graphics.renderItemDecorations(client.font, armor, xOffset, yOffset);
xOffset += 18;
}
}
}
// 5. TARGET HUD
if (targetHudEnabled && lastTarget != null && lastTarget.isAlive() && (System.currentTimeMillis() - lastHitTime < 4000)) {
int boxX = screenW / 2 + 18;
int boxY = screenH / 2 + 18;
graphics.fill(boxX, boxY, boxX + 125, boxY + 38, 0xC012121A);
graphics.fill(boxX, boxY, boxX + 125, boxY + 2, accent);
String name = lastTarget.getName().getString();
float hp = Math.max(0, lastTarget.getHealth());
float maxHp = Math.max(1, lastTarget.getMaxHealth());
int barWidth = (int) ((hp / maxHp) * 115);
graphics.drawString(client.font, name, boxX + 5, boxY + 6, 0xFFFFFFFF, true);
graphics.drawString(client.font, String.format("HP: %.1f", hp), boxX + 5, boxY + 17, 0xFFFF5577, true);
graphics.fill(boxX + 5, boxY + 29, boxX + 120, boxY + 33, 0xFF252530);
graphics.fill(boxX + 5, boxY + 29, boxX + 5 + barWidth, boxY + 33, accent);
}
}
private void drawKey(GuiGraphics graphics, Minecraft client, String label, int x, int y, int w, int h, boolean pressed, int accent) {
int bg = pressed ? (accent & 0x00FFFFFF) | 0xD0000000 : 0xA0101018;
int textCol = pressed ? 0xFF000000 : 0xFFFFFFFF;
graphics.fill(x, y, x + w, y + h, bg);
int textX = x + (w - client.font.width(label)) / 2;
int textY = y + (h - 8) / 2;
graphics.drawString(client.font, label, textX, textY, textCol, !pressed);
}
// КАСТОМНОЕ ГЛАВНОЕ МЕНЮ MINECRAFT
public static class KairoTitleScreen extends Screen {
public KairoTitleScreen() {
super(Component.literal("KairoVisuals Title"));
}
@Override
public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
graphics.fillGradient(0, 0, this.width, this.height, 0xFF090A12, 0xFF161A2E);
int accent = getThemeColor();
int cx = this.width / 2;
int cy = this.height / 2 - 48;
graphics.fill(cx - 115, cy - 38, cx + 115, cy + 130, 0xD810111A);
graphics.fill(cx - 115, cy - 38, cx + 115, cy - 36, accent);
String logo = "⚡ KAIRO VISUALS 3.0";
String sub = "CUSTOM SKY • COSMETICS • PVP HUD";
graphics.drawString(this.font, logo, cx - this.font.width(logo) / 2, cy - 24, accent, true);
graphics.drawString(this.font, sub, cx - this.font.width(sub) / 2, cy - 11, 0xFF8892B0, true);
drawMenuBtn(graphics, "Одиночная игра", cx - 95, cy + 12, 190, 22, mouseX, mouseY, accent);
drawMenuBtn(graphics, "Сетевая игра", cx - 95, cy + 39, 190, 22, mouseX, mouseY, accent);
drawMenuBtn(graphics, "Настройки", cx - 95, cy + 66, 92, 22, mouseX, mouseY, accent);
drawMenuBtn(graphics, "Выйти", cx + 3, cy + 66, 92, 22, mouseX, mouseY, accent);
drawMenuBtn(graphics, "Тема: " + THEME_NAMES[themeIndex], cx - 95, cy + 95, 190, 20, mouseX, mouseY, accent);
}
private void drawMenuBtn(GuiGraphics graphics, String text, int x, int y, int w, int h, int mx, int my, int accent) {
boolean hovered = mx >= x && mx <= x + w && my >= y && my <= y + h;
graphics.fill(x, y, x + w, y + h, hovered ? ((accent & 0x00FFFFFF) | 0x55000000) : 0x35FFFFFF);
if (hovered) {
graphics.fill(x, y, x + 2, y + h, accent);
}
graphics.drawString(this.font, text, x + (w - this.font.width(text)) / 2, y + (h - 8) / 2, hovered ? accent : 0xFFFFFFFF, true);
}
@Override
public boolean mouseClicked(double mouseX, double mouseY, int button) {
int cx = this.width / 2;
int cy = this.height / 2 - 48;
if (isHover(mouseX, mouseY, cx - 95, cy + 12, 190, 22)) {
this.minecraft.setScreen(new SelectWorldScreen(this));
} else if (isHover(mouseX, mouseY, cx - 95, cy + 39, 190, 22)) {
this.minecraft.setScreen(new JoinMultiplayerScreen(this));
} else if (isHover(mouseX, mouseY, cx - 95, cy + 66, 92, 22)) {
this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
} else if (isHover(mouseX, mouseY, cx + 3, cy + 66, 92, 22)) {
this.minecraft.stop();
} else if (isHover(mouseX, mouseY, cx - 95, cy + 95, 190, 20)) {
themeIndex = (themeIndex + 1) % THEME_NAMES.length;
}
return super.mouseClicked(mouseX, mouseY, button);
}
private boolean isHover(double mx, double my, int x, int y, int w, int h) {
return mx >= x && mx <= x + w && my >= y && my <= y + h;
}
}
// ДВУХКОЛОНОЧНЫЙ CLICK GUI (НА ПРАВЫЙ SHIFT)
public static class KairoClickGui extends Screen {
protected KairoClickGui() {
super(Component.literal("KairoVisuals 3.0 GUI"));
}
@Override
public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
this.renderBackground(graphics, mouseX, mouseY, delta);
int accent = getThemeColor();
int cx = this.width / 2 - 190;
int cy = this.height / 2 - 95;
// Широкое красивое окно в 2 колонки (380x195)
graphics.fill(cx, cy, cx + 380, cy + 195, 0xEA101018);
graphics.fill(cx, cy, cx + 380, cy + 24, accent);
graphics.drawString(this.font, "⚡ KAIRO VISUALS 3.0 — ПАНЕЛЬ УПРАВЛЕНИЯ", cx + 80, cy + 8, 0xFF000000, false);
// Левая колонка: Интерфейс (HUD)
graphics.drawString(this.font, "ИНТЕРФЕЙС (HUD)", cx + 14, cy + 32, 0xFF8892B0, true);
drawToggle(graphics, "Watermark HUD", watermarkEnabled, cx + 12, cy + 45, 172, accent);
drawToggle(graphics, "Keystrokes", keystrokesEnabled, cx + 12, cy + 68, 172, accent);
drawToggle(graphics, "Target HUD", targetHudEnabled, cx + 12, cy + 91, 172, accent);
drawToggle(graphics, "Armor HUD", armorHudEnabled, cx + 12, cy + 114, 172, accent);
drawToggle(graphics, "PvP Crosshair", customCrosshairEnabled, cx + 12, cy + 137, 172, accent);
// Правая колонка: 3D Косметика и Мир
graphics.drawString(this.font, "КОСМЕТИКА И МИР", cx + 198, cy + 32, 0xFF8892B0, true);
drawToggle(graphics, "Jump Circles", jumpCirclesEnabled, cx + 196, cy + 45, 172, accent);
drawToggle(graphics, "China Hat (3D)", chinaHatEnabled, cx + 196, cy + 68, 172, accent);
drawToggle(graphics, "Neon Trails", trailsEnabled, cx + 196, cy + 91, 172, accent);
drawToggle(graphics, "Custom Sky", customSkyEnabled, cx + 196, cy + 114, 172, accent);
drawToggle(graphics, "Vivid Colors", vividColorEnabled, cx + 196, cy + 137, 172, accent);
// Нижняя панель выбора Темы и Неба
graphics.fill(cx + 12, cy + 164, cx + 184, cy + 184, 0x40FFFFFF);
graphics.drawString(this.font, "Тема: " + THEME_NAMES[themeIndex], cx + 18, cy + 170, accent, true);
graphics.fill(cx + 196, cy + 164, cx + 368, cy + 184, 0x40FFFFFF);
graphics.drawString(this.font, "Небо: " + SKY_NAMES[skyIndex], cx + 202, cy + 170, accent, true);
}
private void drawToggle(GuiGraphics graphics, String name, boolean state, int x, int y, int w, int accent) {
graphics.fill(x, y, x + w, y + 19, state ? ((accent & 0x00FFFFFF) | 0x40000000) : 0x30FFFFFF);
graphics.drawString(this.font, name, x + 8, y + 6, state ? accent : 0xFFCCCCCC, true);
graphics.drawString(this.font, state ? "ON" : "OFF", x + w - 24, y + 6, state ? 0xFF00FF88 : 0xFFFF4444, true);
}
@Override
public boolean mouseClicked(double mouseX, double mouseY, int button) {
int cx = this.width / 2 - 190;
int cy = this.height / 2 - 95;
// Левая колонка кликов
if (mouseX >= cx + 12 && mouseX <= cx + 184) {
if (mouseY >= cy + 45 && mouseY <= cy + 64) watermarkEnabled = !watermarkEnabled;
if (mouseY >= cy + 68 && mouseY <= cy + 87) keystrokesEnabled = !keystrokesEnabled;
if (mouseY >= cy + 91 && mouseY <= cy + 110) targetHudEnabled = !targetHudEnabled;
if (mouseY >= cy + 114 && mouseY <= cy + 133) armorHudEnabled = !armorHudEnabled;
if (mouseY >= cy + 137 && mouseY <= cy + 156) customCrosshairEnabled = !customCrosshairEnabled;
if (mouseY >= cy + 164 && mouseY <= cy + 184) themeIndex = (themeIndex + 1) % THEME_NAMES.length;
}
// Правая колонка кликов
if (mouseX >= cx + 196 && mouseX <= cx + 368) {
if (mouseY >= cy + 45 && mouseY <= cy + 64) jumpCirclesEnabled = !jumpCirclesEnabled;
if (mouseY >= cy + 68 && mouseY <= cy + 87) chinaHatEnabled = !chinaHatEnabled;
if (mouseY >= cy + 91 && mouseY <= cy + 110) trailsEnabled = !trailsEnabled;
if (mouseY >= cy + 114 && mouseY <= cy + 133) customSkyEnabled = !customSkyEnabled;
if (mouseY >= cy + 137 && mouseY <= cy + 156) vividColorEnabled = !vividColorEnabled;
if (mouseY >= cy + 164 && mouseY <= cy + 184) skyIndex = (skyIndex + 1) % SKY_NAMES.length;
}
return super.mouseClicked(mouseX, mouseY, button);
}
@Override
public boolean isPauseScreen() {
return false;
}
}
}
