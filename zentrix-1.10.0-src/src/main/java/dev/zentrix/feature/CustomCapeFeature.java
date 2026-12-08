package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Renders a sleek animated theme-colored Cape or Angel Wings on the player (in 3rd person) and friends.
 */
public final class CustomCapeFeature {
   private static final float[] RGB_A = new float[3];
   private static final float[] RGB_B = new float[3];

   private CustomCapeFeature() {
   }

   public static void emit(MinecraftClient mc, Vec3d cam, float pt) {
      if (PanicFeature.isActive() || !Modules.CUSTOM_CAPE.on() || mc.world == null || mc.player == null) {
         return;
      }

      boolean wings = Modules.CAPE_STYLE.index == 1;
      if (mc.gameRenderer.getCamera().isThirdPerson()) {
         drawFor(mc.player, cam, pt, wings, Theme.ACCENT_A, Theme.ACCENT_B);
      }

      if (Modules.CAPE_FRIENDS.value && !UiState.friends().isEmpty()) {
         for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player
               && p.isAlive()
               && !p.isSpectator()
               && !AntiBotFeature.isBot(p)
               && UiState.hasFriend(p.getName().getString())
               && mc.player.squaredDistanceTo(p) <= 4096.0) {
               drawFor(p, cam, pt, wings, 0xFFDCDCDC, 0xFF8A8A8A);
            }
         }
      }
   }

   private static void drawFor(PlayerEntity p, Vec3d cam, float pt, boolean wings, int colA, int colB) {
      double px = MathHelper.lerp(pt, p.lastX, p.getX());
      double py = MathHelper.lerp(pt, p.lastY, p.getY());
      double pz = MathHelper.lerp(pt, p.lastZ, p.getZ());
      float bodyYaw = MathHelper.lerpAngleDegrees(pt, p.lastBodyYaw, p.bodyYaw);
      float yawRad = (float)Math.toRadians(bodyYaw);

      // Minecraft body forward = (-sin, +cos), back = (+sin, -cos), right = (-cos, -sin)
      float bx = MathHelper.sin(yawRad);
      float bz = -MathHelper.cos(yawRad);
      float rx = -MathHelper.cos(yawRad);
      float rz = -MathHelper.sin(yawRad);

      float shoulderY = (float)(py + (p.isSneaking() ? 1.18 : 1.38) - cam.y);
      float ox = (float)(px - cam.x) + bx * 0.16F;
      float oz = (float)(pz - cam.z) + bz * 0.16F;

      double horizSpeed = Math.hypot(p.getX() - p.lastX, p.getZ() - p.lastZ);
      float time = (p.age + pt) * 0.14F;

      WorldDraw3d.themeRgb(colA, RGB_A);
      WorldDraw3d.themeRgb(colB, RGB_B);
      float ar = RGB_A[0];
      float ag = RGB_A[1];
      float ab = RGB_A[2];
      float br = RGB_B[0];
      float bg = RGB_B[1];
      float bb = RGB_B[2];

      if (!wings) {
         // Animated flowing cloth cape with 4 vertical segments
         int segs = 4;
         float halfW = 0.28F;
         float segH = 0.24F;
         float swayBase = (float)Math.min(0.65, 0.12 + horizSpeed * 2.2) + (p.isSneaking() ? 0.18F : 0.0F);
         float px0 = ox, py0 = shoulderY, pz0 = oz;

         for (int i = 0; i < segs; i++) {
            float f0 = (float)i / segs;
            float f1 = (float)(i + 1) / segs;
            float wave = MathHelper.sin(time * 1.4F - f1 * 2.2F) * 0.045F * f1;
            float backOff = (swayBase * f1 * f1 * 0.65F) + wave;
            float ny = shoulderY - segH * (i + 1) * (1.0F - swayBase * 0.18F);
            float nx = ox + bx * backOff;
            float nz = oz + bz * backOff;

            float w0 = halfW * (1.0F + f0 * 0.08F);
            float w1 = halfW * (1.0F + f1 * 0.08F);

            float lx0 = px0 - rx * w0, lz0 = pz0 - rz * w0;
            float rrx0 = px0 + rx * w0, rrz0 = pz0 + rz * w0;
            float lx1 = nx - rx * w1, lz1 = nz - rz * w1;
            float rrx1 = nx + rx * w1, rrz1 = nz + rz * w1;

            float cr0 = MathHelper.lerp(f0, ar, br);
            float cg0 = MathHelper.lerp(f0, ag, bg);
            float cb0 = MathHelper.lerp(f0, ab, bb);
            float cr1 = MathHelper.lerp(f1, ar, br);
            float cg1 = MathHelper.lerp(f1, ag, bg);
            float cb1 = MathHelper.lerp(f1, ab, bb);

            WorldDraw3d.quad(lx0, py0, lz0, cr0, cg0, cb0, 0.72F, rrx0, py0, rrz0, cr0, cg0, cb0, 0.72F, rrx1, ny, rrz1, cr1, cg1, cb1, 0.62F, lx1, ny, lz1, cr1, cg1, cb1, 0.62F);
            WorldDraw3d.line(lx0, py0, lz0, lx1, ny, lz1, 0.008F, ar, ag, ab, 0.9F, 0.9F);
            WorldDraw3d.line(rrx0, py0, rrz0, rrx1, ny, rrz1, 0.008F, ar, ag, ab, 0.9F, 0.9F);
            if (i == segs - 1) {
               WorldDraw3d.line(lx1, ny, lz1, rrx1, ny, rrz1, 0.009F, br, bg, bb, 0.95F, 0.95F);
            }

            px0 = nx;
            py0 = ny;
            pz0 = nz;
         }
      } else {
         // Stylized symmetrical angel wings gently flapping behind shoulders
         float flap = 0.25F + MathHelper.sin(time * 1.1F) * 0.16F + (float)Math.min(0.25, horizSpeed * 0.8);
         for (int side = -1; side <= 1; side += 2) {
            float sx = rx * side;
            float sz = rz * side;
            float rootX = ox + sx * 0.10F;
            float rootY = shoulderY - 0.06F;
            float rootZ = oz + sz * 0.10F;

            // Mid-joint & outer wingtip
            float midX = rootX + sx * 0.52F + bx * (0.14F + flap * 0.22F);
            float midY = rootY + 0.26F + flap * 0.12F;
            float midZ = rootZ + sz * 0.52F + bz * (0.14F + flap * 0.22F);

            float tipX = rootX + sx * 1.02F + bx * (0.34F + flap * 0.42F);
            float tipY = rootY + 0.08F - flap * 0.08F;
            float tipZ = rootZ + sz * 1.02F + bz * (0.34F + flap * 0.42F);

            float lowMidX = rootX + sx * 0.48F + bx * (0.18F + flap * 0.18F);
            float lowMidY = rootY - 0.36F;
            float lowMidZ = rootZ + sz * 0.48F + bz * (0.18F + flap * 0.18F);

            float botX = rootX + sx * 0.12F + bx * 0.06F;
            float botY = rootY - 0.48F;
            float botZ = rootZ + sz * 0.12F + bz * 0.06F;

            // Inner wing panel
            WorldDraw3d.quad(rootX, rootY, rootZ, ar, ag, ab, 0.55F, midX, midY, midZ, ar, ag, ab, 0.48F, lowMidX, lowMidY, lowMidZ, br, bg, bb, 0.30F, botX, botY, botZ, br, bg, bb, 0.35F);
            // Outer wing feather panel
            WorldDraw3d.quad(midX, midY, midZ, ar, ag, ab, 0.48F, tipX, tipY, tipZ, br, bg, bb, 0.22F, lowMidX, lowMidY, lowMidZ, br, bg, bb, 0.30F, lowMidX, lowMidY, lowMidZ, br, bg, bb, 0.30F);

            // Glowing wing outline ribs
            WorldDraw3d.line(rootX, rootY, rootZ, midX, midY, midZ, 0.011F, ar, ag, ab, 0.92F, 0.92F);
            WorldDraw3d.line(midX, midY, midZ, tipX, tipY, tipZ, 0.0095F, ar, ag, ab, 0.88F, 0.55F);
            WorldDraw3d.line(tipX, tipY, tipZ, lowMidX, lowMidY, lowMidZ, 0.008F, br, bg, bb, 0.72F, 0.72F);
            WorldDraw3d.line(lowMidX, lowMidY, lowMidZ, botX, botY, botZ, 0.008F, br, bg, bb, 0.72F, 0.72F);
         }
      }
   }
}
