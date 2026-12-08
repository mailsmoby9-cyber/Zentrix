package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Colors;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3fc;

public final class EspFeature {
   private static final double MAX_DIST_SQ = 9216.0;
   private static final float[] RGB = new float[3];

   private EspFeature() {
   }

   /** 0 = Chams, 1 = Box, 2 = Both. Раньше «Both» считался как Box в одних местах и как Chams в других. */
   public static boolean boxStyle() {
      return Modules.ESP_STYLE.index >= 1;
   }

   /** Chams нужны при стиле Chams и Both. */
   public static boolean chamsStyle() {
      return Modules.ESP_STYLE.index == 0 || Modules.ESP_STYLE.index == 2;
   }

   public static boolean needsBoxes() {
      return Modules.ESP.on() && ((Modules.ESP_PLAYERS.value && boxStyle()) || Modules.ESP_MOBS.value || Modules.ESP_ITEMS.value);
   }

   public static void emit(MinecraftClient mc, Vec3d cam, float pt) {
      boolean showPlayers = Modules.ESP_PLAYERS.value && boxStyle();
      boolean showMobs = Modules.ESP_MOBS.value;
      boolean showItems = Modules.ESP_ITEMS.value;
      if (!showPlayers && !showMobs && !showItems) {
         return;
      }
      if (showPlayers || showMobs || showItems) {
         boolean showFill = Modules.ESP_FILL.value;
         boolean showHp = Modules.ESP_HEALTH.value;
         Camera camera = mc.gameRenderer.getCamera();
         Vector3fc fwd = camera.getHorizontalPlane();
         float fx = fwd.x();
         float fy = fwd.y();
         float fz = fwd.z();
         Vector3fc rightVec = camera.getDiagonalPlane();
         float rxDir = -rightVec.x();
         float rzDir = -rightVec.z();
         float rLen = (float)Math.hypot(rxDir, rzDir);
         if (rLen > 1.0E-4F) {
            rxDir /= rLen;
            rzDir /= rLen;
         } else {
            rxDir = 1.0F;
            rzDir = 0.0F;
         }

         for (Entity e : !showMobs && !showItems ? mc.world.getPlayers() : mc.world.getEntities()) {
            if (e != mc.player && e.isAlive() && !e.isSpectator() && !AntiBotFeature.isBot(e)) {
               boolean isPlayer = e instanceof PlayerEntity;
               boolean isMob = !isPlayer && showMobs && e instanceof Monster;
               boolean isItem = !isPlayer && !isMob && showItems && e instanceof ItemEntity;
               if ((!isPlayer || showPlayers) && (isPlayer || isMob || isItem)) {
                  double ex = MathHelper.lerp(pt, e.lastX, e.getX());
                  double ey = MathHelper.lerp(pt, e.lastY, e.getY());
                  double ez = MathHelper.lerp(pt, e.lastZ, e.getZ());
                  double dx = ex - cam.x;
                  double dy = ey - cam.y;
                  double dz = ez - cam.z;
                  double distSq = dx * dx + dy * dy + dz * dz;
                  if (!(distSq > 9216.0)) {
                     double depth = dx * fx + (dy + e.getHeight() * 0.5) * fy + dz * fz;
                     if (!(depth < -1.8)) {
                        Box bb = e.getBoundingBox();
                        double ox = ex - e.getX();
                        double oy = ey - e.getY();
                        double oz = ez - e.getZ();
                        float x0 = (float)(bb.minX + ox - cam.x);
                        float y0 = (float)(bb.minY + oy - cam.y);
                        float z0 = (float)(bb.minZ + oz - cam.z);
                        float x1 = (float)(bb.maxX + ox - cam.x);
                        float y1 = (float)(bb.maxY + oy - cam.y);
                        float z1 = (float)(bb.maxZ + oz - cam.z);
                        int col;
                        if (isPlayer) {
                           PlayerEntity p = (PlayerEntity)e;
                           boolean friend = UiState.hasFriend(p.getName().getString());
                           col = friend ? -11870592 : Theme.ACCENT_A;
                           if (p.hurtTime > 0) {
                              col = Colors.lerp(col, -47795, Math.min(1.0F, p.hurtTime * 0.1F) * 0.85F);
                           }
                        } else if (isMob) {
                           LivingEntity liv = (LivingEntity)e;
                           col = Theme.ACCENT_B;
                           if (liv.hurtTime > 0) {
                              col = Colors.lerp(col, -47795, Math.min(1.0F, liv.hurtTime * 0.1F) * 0.85F);
                           }
                        } else {
                           col = Colors.lerp(Theme.ACCENT_A, Theme.ACCENT_B, 0.35F);
                        }

                        WorldDraw3d.themeRgb(col, RGB);
                        float r = RGB[0];
                        float g = RGB[1];
                        float b = RGB[2];
                        float dist = (float)Math.sqrt(distSq);
                        float distFade = MathHelper.clamp(1.15F - dist * 0.010416667F, 0.25F, 1.0F);
                        float lineW = MathHelper.clamp(0.0055F + dist * 7.5E-4F, 0.0055F, 0.032F);
                        float edgeA = (isItem ? 0.72F : 0.86F) * distFade;
                        if (showFill) {
                           float fillA = (UiState.light ? 0.1F : 0.11F) * distFade;
                           drawBoxFill(x0, y0, z0, x1, y1, z1, r, g, b, fillA);
                        }

                        drawBoxEdges(x0, y0, z0, x1, y1, z1, lineW, r, g, b, edgeA);
                        if (showHp && e instanceof LivingEntity liv && (isPlayer || isMob)) {
                           float hp = MathHelper.clamp(liv.getHealth() / Math.max(1.0F, liv.getMaxHealth()), 0.0F, 1.0F);
                           float cx = (x0 + x1) * 0.5F;
                           float cz = (z0 + z1) * 0.5F;
                           float halfRad = Math.max(x1 - x0, z1 - z0) * 0.5F + 0.16F;
                           float bx = cx - rxDir * halfRad;
                           float bz = cz - rzDir * halfRad;
                           float barW = MathHelper.clamp(0.015F + dist * 0.0012F, 0.015F, 0.055F);
                           float barH = y1 - y0;
                           WorldDraw3d.line(bx, y0, bz, bx, y1, bz, barW, 0.06F, 0.07F, 0.09F, 0.65F * distFade, 0.65F * distFade);
                           int hpCol = hp > 0.5F ? Colors.lerp(-278748, -11870592, (hp - 0.5F) * 2.0F) : Colors.lerp(-495247, -278748, hp * 2.0F);
                           WorldDraw3d.themeRgb(hpCol, RGB);
                           WorldDraw3d.line(bx, y0, bz, bx, y0 + barH * hp, bz, barW * 0.72F, RGB[0], RGB[1], RGB[2], 0.95F * distFade, 0.95F * distFade);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void drawBoxEdges(float x0, float y0, float z0, float x1, float y1, float z1, float w, float r, float g, float b, float a) {
      WorldDraw3d.line(x0, y0, z0, x1, y0, z0, w, r, g, b, a, a);
      WorldDraw3d.line(x1, y0, z0, x1, y0, z1, w, r, g, b, a, a);
      WorldDraw3d.line(x1, y0, z1, x0, y0, z1, w, r, g, b, a, a);
      WorldDraw3d.line(x0, y0, z1, x0, y0, z0, w, r, g, b, a, a);
      WorldDraw3d.line(x0, y1, z0, x1, y1, z0, w, r, g, b, a, a);
      WorldDraw3d.line(x1, y1, z0, x1, y1, z1, w, r, g, b, a, a);
      WorldDraw3d.line(x1, y1, z1, x0, y1, z1, w, r, g, b, a, a);
      WorldDraw3d.line(x0, y1, z1, x0, y1, z0, w, r, g, b, a, a);
      WorldDraw3d.line(x0, y0, z0, x0, y1, z0, w, r, g, b, a, a);
      WorldDraw3d.line(x1, y0, z0, x1, y1, z0, w, r, g, b, a, a);
      WorldDraw3d.line(x1, y0, z1, x1, y1, z1, w, r, g, b, a, a);
      WorldDraw3d.line(x0, y0, z1, x0, y1, z1, w, r, g, b, a, a);
   }

   private static void drawBoxFill(float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
      WorldDraw3d.quad(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, a);
      WorldDraw3d.quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
      WorldDraw3d.quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
      WorldDraw3d.quad(x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
      WorldDraw3d.quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
      WorldDraw3d.quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);
   }
}
