package pl.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class VisualsClient implements ClientModInitializer {
    // Ustawienia: zmien i zbuduj ponownie
    private static final int COLOR = 0x00D9FF;      // kolor RGB
    private static final int SEGMENTS = 48;
    private static final long RING_MS = 700;

    private record Ring(Vec3 pos, long start) {}

    private final List<Ring> rings = new ArrayList<>();
    private boolean wasOnGround;
    private Vec3 lastPos = Vec3.ZERO;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.END_EXTRACTION.register(context -> renderWorld());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("visuals", "hud"),
                (graphics, delta) -> renderHud(graphics));
    }

    private void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            rings.clear();
            wasOnGround = false;
            return;
        }
        if (wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0) {
            rings.add(new Ring(lastPos.add(0, 0.05, 0), System.currentTimeMillis()));
        }
        wasOnGround = p.onGround();
        lastPos = p.position();
    }

    private void renderWorld() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;

        try (var ignored = mc.levelRenderer.collectPerFrameGizmos()) {
            long now = System.currentTimeMillis();
            rings.removeIf(r -> now - r.start() > RING_MS);
            for (Ring r : rings) {
                float t = (now - r.start()) / (float) RING_MS;
                int argb = ((int) (255 * (1 - t)) << 24) | COLOR;
                circle(r.pos(), 0.2 + t * 1.3, argb, 3f);
            }

            if (!mc.options.getCameraType().isFirstPerson() && !p.isInvisible()) {
                chinaHat(p, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
            }
        }
    }

    private void chinaHat(LocalPlayer p, float partialTick) {
        Vec3 base = p.getPosition(partialTick).add(0, p.getBbHeight() + 0.05, 0);
        Vec3 top = base.add(0, 0.28, 0);
        double radius = 0.6;
        for (int i = 0; i < SEGMENTS; i++) {
            double a = Mth.TWO_PI * i / SEGMENTS;
            Vec3 edge = base.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Gizmos.line(top, edge, 0x99000000 | COLOR, 2f);
        }
        circle(base, radius, 0xFF000000 | COLOR, 3f);
    }

    private void circle(Vec3 center, double radius, int argb, float width) {
        Vec3 prev = center.add(radius, 0, 0);
        for (int i = 1; i <= SEGMENTS; i++) {
            double a = Mth.TWO_PI * i / SEGMENTS;
            Vec3 next = center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Gizmos.line(prev, next, argb, width);
            prev = next;
        }
    }

    private void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui) return;

        text(g, "FPS: " + mc.getFps(), 5, 5);
        text(g, String.format("XYZ: %.1f / %.1f / %.1f", p.getX(), p.getY(), p.getZ()), 5, 16);

        key(g, "W", mc.options.keyUp, 27, 30, 20);
        key(g, "A", mc.options.keyLeft, 5, 52, 20);
        key(g, "S", mc.options.keyDown, 27, 52, 20);
        key(g, "D", mc.options.keyRight, 49, 52, 20);
        key(g, "SPACJA", mc.options.keyJump, 5, 74, 64);
    }

    private void text(GuiGraphics g, String s, int x, int y) {
        g.drawString(Minecraft.getInstance().font, s, x, y, 0xFF000000 | COLOR, true);
    }

    private void key(GuiGraphics g, String label, KeyMapping key, int x, int y, int w) {
        boolean down = key.isDown();
        g.fill(x, y, x + w, y + 20, down ? (0xCC000000 | COLOR) : 0x80000000);
        int tx = x + (w - Minecraft.getInstance().font.width(label)) / 2;
        g.drawString(Minecraft.getInstance().font, label, tx, y + 6, 0xFFFFFFFF, true);
    }
}
