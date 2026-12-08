package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Colors;
import dev.zentrix.ui.Draw;
import dev.zentrix.ui.Theme;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3fc;

public final class Waypoints3dFeature {
   private static final float[] RGB = new float[3];

   private Waypoints3dFeature() {
   }

   private static String currentDim(MinecraftClient mc) {
      return mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
   }

   public static void emit(MinecraftClient mc, Vec3d cam) {
      if (Modules.WAYPOINTS_3D.on() && Modules.WP_BEAM.value && mc.world != null) {
         List<UiState.Waypoint> list = UiState.waypoints();
         if (!list.isEmpty()) {
            String dim = currentDim(mc);
            WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
            float r = RGB[0];
            float g = RGB[1];
            float b = RGB[2];

            for (UiState.Waypoint wp : list) {
               if (wp.dim().isEmpty() || wp.dim().equals(dim)) {
                  double wx = wp.x() + 0.5;
                  double wy = wp.y();
                  double wz = wp.z() + 0.5;
                  double dx = wx - cam.x;
                  double dz = wz - cam.z;
                  if (!(dx * dx + dz * dz > 262144.0)) {
                     float x0 = (float)(wx - 0.14 - cam.x);
                     float x1 = (float)(wx + 0.14 - cam.x);
                     float z0 = (float)(wz - 0.14 - cam.z);
                     float z1 = (float)(wz + 0.14 - cam.z);
                     float y0 = (float)(wy - cam.y);
                     float y1 = (float)(Math.min(wy + 64.0, 320.0) - cam.y);
                     WorldDraw3d.quad(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, 0.16F);
                     WorldDraw3d.quad(x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, r, g, b, 0.16F);
                     WorldDraw3d.quad(x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, r, g, b, 0.16F);
                     WorldDraw3d.quad(x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, 0.16F);
                     float bx = (float)(wx - cam.x);
                     float bz = (float)(wz - cam.z);
                     float rad = 0.55F;
                     float yr = y0 + 0.06F;
                     float hw = 0.025F;
                     WorldDraw3d.line(bx, yr, bz - rad, bx + rad, yr, bz, hw, r, g, b, 0.85F, 0.85F);
                     WorldDraw3d.line(bx + rad, yr, bz, bx, yr, bz + rad, hw, r, g, b, 0.85F, 0.85F);
                     WorldDraw3d.line(bx, yr, bz + rad, bx - rad, yr, bz, hw, r, g, b, 0.85F, 0.85F);
                     WorldDraw3d.line(bx - rad, yr, bz, bx, yr, bz - rad, hw, r, g, b, 0.85F, 0.85F);
                  }
               }
            }
         }
      }
   }

   public static void renderHud(MinecraftClient mc, int scaledW, int scaledH) {
      if (Modules.WAYPOINTS_3D.on() && mc.world != null && mc.player != null) {
         List<UiState.Waypoint> list = UiState.waypoints();
         if (!list.isEmpty()) {
            Camera camera = mc.gameRenderer.getCamera();
            if (camera != null && camera.isReady()) {
               Vec3d cam = camera.getCameraPos();
               Vector3fc fwd = camera.getHorizontalPlane();
               Vector3fc up = camera.getVerticalPlane();
               Vector3fc lft = camera.getDiagonalPlane();
               double fovDeg = MathHelper.clamp(ZoomFeature.lastWorldFov(), 5.0, 170.0);
               double tanHalfFov = Math.tan(Math.toRadians(fovDeg * 0.5));
               double aspect = Modules.ASPECT_RATIO.on()
                  ? Modules.AR_RATIO.value
                  : mc.getWindow().getFramebufferWidth() / Math.max(1.0, mc.getWindow().getFramebufferHeight());
               double invTanAspect = 1.0 / (tanHalfFov * aspect);
               double invTan = 1.0 / tanHalfFov;
               String dim = currentDim(mc);
               boolean showDist = Modules.WP_DISTANCE.value;
               float prevS = Draw.S;

               for (UiState.Waypoint wp : list) {
                  if (wp.dim().isEmpty() || wp.dim().equals(dim)) {
                     double rx = wp.x() + 0.5 - cam.x;
                     double ry = wp.y() + 1.6 - cam.y;
                     double rz = wp.z() + 0.5 - cam.z;
                     double dist = Math.sqrt(rx * rx + ry * ry + rz * rz);
                     if (!(dist < 1.5) && !(dist > 2000.0)) {
                        double depth = rx * fwd.x() + ry * fwd.y() + rz * fwd.z();
                        if (!(depth <= 0.15)) {
                           double invDepth = 1.0 / depth;
                           double rightComp = -(rx * lft.x() + ry * lft.y() + rz * lft.z());
                           double upComp = rx * up.x() + ry * up.y() + rz * up.z();
                           double ndcX = rightComp * invDepth * invTanAspect;
                           double ndcY = upComp * invDepth * invTan;
                           if (!(Math.abs(ndcX) > 1.15) && !(Math.abs(ndcY) > 1.15)) {
                              float sx = (float)((ndcX * 0.5 + 0.5) * scaledW);
                              float sy = (float)((0.5 - ndcY * 0.5) * scaledH);
                              Draw.setScale(0.72F);
                              float dx = sx / Draw.S;
                              float dy = sy / Draw.S;
                              String name = wp.name();
                              String distStr = showDist ? " " + Math.round(dist) + "m" : "";
                              float pad = 7.0F;
                              float nw = Draw.width(name, true);
                              float dw = showDist ? Draw.widthTabular(distStr, false) : 0.0F;
                              float bw = pad * 2.0F + 8.0F + nw + dw;
                              float bh = 18.0F;
                              float bx = dx - bw * 0.5F;
                              float by = dy - bh * 0.5F;
                              Theme.box(bx, by, bw, bh, 4.0F, 1.2F, Colors.withAlpha(Theme.ACCENT_A, 204), Colors.withAlpha(Theme.PANEL, 216));
                              Draw.circle(bx + pad + 2.0F, by + bh * 0.5F, 2.3F, Theme.ACCENT_A);
                              Draw.text(name, bx + pad + 8.0F, by + (bh - 9.0F) * 0.5F, Theme.TEXT, true);
                              if (showDist) {
                                 Draw.textTabular(distStr, bx + pad + 8.0F + nw, by + (bh - 9.0F) * 0.5F, Theme.TEXT_MUTED, false);
                              }
                           }
                        }
                     }
                  }
               }

               Draw.setScale(prevS);
            }
         }
      }
   }
}
