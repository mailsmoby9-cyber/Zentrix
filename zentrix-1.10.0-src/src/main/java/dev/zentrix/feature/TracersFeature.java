package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3fc;

public final class TracersFeature {
   private static final double MAX_DIST_SQ = 14400.0;
   private static final float[] RGB = new float[3];

   private TracersFeature() {
   }

   public static void emit(MinecraftClient mc, Vec3d cam, float pt) {
      boolean showPlayers = Modules.TR_PLAYERS.value;
      boolean showMobs = Modules.TR_MOBS.value;
      boolean showFriends = Modules.TR_FRIENDS.value;
      if (showPlayers || showMobs) {
         Vector3fc fwd = mc.gameRenderer.getCamera().getHorizontalPlane();
         float sx = fwd.x() * 0.45F;
         float sy = fwd.y() * 0.45F;
         float sz = fwd.z() * 0.45F;
         boolean hasFriends = !UiState.friends().isEmpty();

         for (Entity e : !showMobs ? mc.world.getPlayers() : mc.world.getEntities()) {
            if (e != mc.player && e.isAlive() && !e.isSpectator()) {
               boolean isPlayer = e instanceof PlayerEntity;
               boolean isMob = !isPlayer && showMobs && e instanceof Monster;
               if ((!isPlayer || showPlayers) && (isPlayer || isMob)) {
                  boolean friend = isPlayer && hasFriends && UiState.hasFriend(e.getName().getString());
                  if (!friend || showFriends) {
                     double ex = MathHelper.lerp(pt, e.lastX, e.getX()) - cam.x;
                     double ey = MathHelper.lerp(pt, e.lastY, e.getY()) + e.getHeight() * 0.5 - cam.y;
                     double ez = MathHelper.lerp(pt, e.lastZ, e.getZ()) - cam.z;
                     double distSq = ex * ex + ey * ey + ez * ez;
                     if (!(distSq < 0.25) && !(distSq > 14400.0)) {
                        int col = friend ? -11870592 : (isPlayer ? Theme.ACCENT_A : Theme.ACCENT_B);
                        WorldDraw3d.themeRgb(col, RGB);
                        float dist = (float)Math.sqrt(distSq);
                        float alpha = MathHelper.clamp(0.85F - dist * 0.0068965517F, 0.2F, 0.8F);
                        float w = MathHelper.clamp(0.0022F + dist * 1.8E-4F, 0.0022F, 0.012F);
                        WorldDraw3d.line(sx, sy, sz, (float)ex, (float)ey, (float)ez, w, RGB[0], RGB[1], RGB[2], alpha * 0.35F, alpha);
                     }
                  }
               }
            }
         }
      }
   }
}
