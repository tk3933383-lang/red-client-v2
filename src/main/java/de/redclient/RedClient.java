package de.redclient;

import de.redclient.mixin.OverlayAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.util.Identifier;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.item.Items;

public class RedClient implements ClientModInitializer {
    public static Config config;
    public static KeyBinding zoom;
    private static KeyBinding menu;
    public static final Deque<Long> clicks = new ArrayDeque<>();

    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("redclient", "main"));

    private static KeyBinding key(String name, InputUtil.Type type, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.redclient." + name, type, code, CATEGORY));
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        menu = key("menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_6);
        zoom = key("zoom", InputUtil.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_5);

        ClientLifecycleEvents.CLIENT_STARTED.register(c -> applyHitColor());

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            while (menu.wasPressed()) c.setScreen(new MenuScreen());
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(ClientCommandManager.literal("fpsboost").executes(ctx -> {
                config.noParticles = !config.noParticles;
                config.save();
                ctx.getSource().sendFeedback(Text.literal("FPS Boost: " + (config.noParticles ? "AN" : "AUS")));
                return 1;
            })));

        WorldFx.register();

        HudElementRegistry.addLast(Identifier.of("redclient", "hud"), (ctx, tick) -> drawHud(ctx));
    }

    private static final long START = System.currentTimeMillis();

    private static void drawHud(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.options.hudHidden || c.getDebugHud().shouldShowDebugHud()) return;
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();

        List<String> lines = new ArrayList<>();
        if (config.on("fps")) lines.add("FPS: " + c.getCurrentFps());
        if (config.on("ping") && c.getNetworkHandler() != null) {
            var entry = c.getNetworkHandler().getPlayerListEntry(c.player.getUuid());
            if (entry != null) lines.add("Ping: " + entry.getLatency() + " ms");
        }
        if (config.on("cps")) lines.add("CPS: " + clicks.size());
        if (config.on("coords")) lines.add("XYZ: " + c.player.getBlockPos().toShortString());
        if (config.on("clock")) {
            long min = (now - START) / 60000;
            lines.add(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + " | " + min + " min");
        }
        if (config.on("ram")) {
            Runtime r = Runtime.getRuntime();
            lines.add("RAM: " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB");
        }
        if (config.on("totems")) lines.add("Totems: " + c.player.getInventory().count(Items.TOTEM_OF_UNDYING));
        if (config.on("potions")) for (var e : c.player.getStatusEffects()) {
            String time = e.isInfinite() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60);
            lines.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + " - " + time);
        }
        int y = 5;
        for (String line : lines) { box(ctx, c, line, 6, y); y += 13; }

        if (config.on("armor")) {
            int ay = h - 90;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var stack = c.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                ctx.drawItem(stack, w - 22, ay);
                if (stack.isDamageable())
                    box(ctx, c, "" + (stack.getMaxDamage() - stack.getDamage()), w - 50, ay + 4);
                ay += 18;
            }
        }
        if (config.on("keys")) {
            var o = c.options;
            int x = w - 62;
            cap(ctx, c, "W", x + 20, 5, 18, o.forwardKey.isPressed());
            cap(ctx, c, "A", x, 25, 18, o.leftKey.isPressed());
            cap(ctx, c, "S", x + 20, 25, 18, o.backKey.isPressed());
            cap(ctx, c, "D", x + 40, 25, 18, o.rightKey.isPressed());
            cap(ctx, c, "LMB", x, 45, 28, o.attackKey.isPressed());
            cap(ctx, c, "RMB", x + 30, 45, 28, o.useKey.isPressed());
        }
        if (config.on("crosshair") && c.options.getPerspective().isFirstPerson()) {
            ctx.fill(w / 2 - 5, h / 2, w / 2 + 4, h / 2 + 1, 0xFFFF2020);
            ctx.fill(w / 2 - 1, h / 2 - 4, w / 2, h / 2 + 5, 0xFFFF2020);
        }
    }

    private static void box(DrawContext ctx, MinecraftClient c, String text, int x, int y) {
        ctx.fill(x - 2, y - 2, x + 2 + c.textRenderer.getWidth(text), y + 10, 0x90000000);
        ctx.drawTextWithShadow(c.textRenderer, text, x, y, 0xFFFF4040);
    }

    private static void cap(DrawContext ctx, MinecraftClient c, String text, int x, int y, int w, boolean down) {
        ctx.fill(x, y, x + w, y + 18, down ? 0xFFD02020 : 0x90000000);
        ctx.drawCenteredTextWithShadow(c.textRenderer, text, x + w / 2, y + 5, 0xFFFFFFFF);
    }

    public static void applyHitColor() {
        var overlay = MinecraftClient.getInstance().gameRenderer.getOverlayTexture();
        NativeImageBackedTexture tex = ((OverlayAccessor) overlay).redclient$getTexture();
        NativeImage img = tex.getImage();
        if (img == null) return;
        // kleineres Alpha = kräftigeres Rot
        int color = config.on("hit") ? 0x66FF0000 : 0xB2FF0000;
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 16; x++) img.setColorArgb(x, y, color);
        tex.upload();
    }
}
