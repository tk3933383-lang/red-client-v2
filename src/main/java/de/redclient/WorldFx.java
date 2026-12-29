package de.redclient;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;
import java.util.*;

public class WorldFx {
    public static final String[] NAMES = {"Rot", "Orange", "Gelb", "Weiß", "Pink"};
    private static final float[][] RGB = {{1, .1f, .1f}, {1, .5f, 0}, {1, .9f, 0}, {1, 1, 1}, {1, .3f, .7f}};

    private record Mark(Vec3d pos, long time) {}
    private static final Deque<Mark> trail = new ArrayDeque<>(), jumps = new ArrayDeque<>(), beams = new ArrayDeque<>();
    private static final Map<LivingEntity, Long> hit = new HashMap<>();
    private static boolean wasOnGround;

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, result) -> {
            if (world.isClient() && entity instanceof LivingEntity l) hit.put(l, System.currentTimeMillis());
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(WorldFx::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(WorldFx::render);
    }

    private static void tick(MinecraftClient c) {
        var p = c.player;
        if (p == null) { trail.clear(); jumps.clear(); beams.clear(); hit.clear(); return; }
        long now = System.currentTimeMillis();
        if (wasOnGround && !p.isOnGround() && p.getVelocity().y > 0) jumps.add(new Mark(p.getEntityPos(), now));
        wasOnGround = p.isOnGround();
        if (trail.isEmpty() || trail.peekLast().pos().squaredDistanceTo(p.getEntityPos()) > .04)
            trail.add(new Mark(p.getEntityPos(), now));
        trail.removeIf(m -> now - m.time() > 1500);
        jumps.removeIf(m -> now - m.time() > 800);
        beams.removeIf(m -> now - m.time() > 1500);
        hit.entrySet().removeIf(e -> {
            if (e.getKey().isDead()) { beams.add(new Mark(e.getKey().getEntityPos(), now)); return true; }
            return now - e.getValue() > 5000;
        });
    }

    private static void render(WorldRenderContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || ctx.consumers() == null) return;
        Config cfg = RedClient.config;
        MatrixStack m = ctx.matrices();
        Vec3d cam = c.gameRenderer.getCamera().getCameraPos();
        VertexConsumer v = ctx.consumers().getBuffer(RenderLayers.lines());
        float delta = c.getRenderTickCounter().getTickProgress(false);
        long now = System.currentTimeMillis();
        m.push();
        m.translate(-cam.x, -cam.y, -cam.z);

        if (cfg.on("hitbox")) {
            float[] k = RGB[Math.floorMod(cfg.hitboxColor, RGB.length)];
            for (var e : c.world.getEntities()) {
                if (e == c.player || !(e instanceof LivingEntity) || e.isInvisible()) continue;
                var box = e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getEntityPos()));
                // 12 Kanten: jede verbindet zwei Ecken, die sich in einer Achse unterscheiden
                for (int i = 0; i < 8; i++)
                    for (int bit = 1; bit < 8; bit <<= 1)
                        if ((i & bit) == 0) line(m, v, corner(box, i), corner(box, i | bit), k);
            }
        }
        if (cfg.on("trail")) {
            Vec3d last = null;
            for (Mark t : trail) {
                Vec3d pos = t.pos().add(0, .1, 0);
                if (last != null && last.squaredDistanceTo(pos) < 9) line(m, v, last, pos, RGB[0]);
                last = pos;
            }
        }
        if (cfg.on("jump")) for (Mark j : jumps) {
            double r = .3 + (now - j.time()) / 600.0;
            Vec3d last = j.pos().add(r, .05, 0);
            for (int i = 1; i <= 32; i++) {
                double a = i * Math.PI / 16;
                Vec3d next = j.pos().add(Math.cos(a) * r, .05, Math.sin(a) * r);
                line(m, v, last, next, RGB[0]);
                last = next;
            }
        }
        if (cfg.on("kill")) for (Mark b : beams) {
            float[] k = RGB[Math.floorMod(cfg.killColor, RGB.length)];
            for (int i = 0; i < 9; i++) {
                Vec3d base = b.pos().add((i % 3 - 1) * .08, 0, (i / 3 - 1) * .08);
                line(m, v, base, base.add(0, 20, 0), k);
            }
        }
        m.pop();
    }

    private static Vec3d corner(Box b, int i) {
        return new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY,
                (i & 4) == 0 ? b.minZ : b.maxZ);
    }

    private static void line(MatrixStack m, VertexConsumer v, Vec3d a, Vec3d b, float[] k) {
        var entry = m.peek();
        Vec3d n = b.subtract(a).normalize();
        for (Vec3d p : new Vec3d[]{a, b})
            v.vertex(entry, (float) p.x, (float) p.y, (float) p.z).color(k[0], k[1], k[2], 1f)
             .normal(entry, (float) n.x, (float) n.y, (float) n.z).lineWidth(2f);
    }
}
