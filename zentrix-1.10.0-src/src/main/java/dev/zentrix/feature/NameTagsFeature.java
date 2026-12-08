package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Colors;
import dev.zentrix.ui.Draw;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3fc;

public final class NameTagsFeature {
   private static final double MAX_DIST_SQ = 16384.0;
   private static final String[] HP_TABLE = new String[401];
   private static final String[] DIST_TABLE = new String[129];
   private static final StringBuilder SB = new StringBuilder(16);
   private static final java.util.Map<Integer, String> NAME_CACHE = new java.util.HashMap<>(64);

   private NameTagsFeature() {
   }

   public static void renderHud(DrawContext ctx, MinecraftClient mc, int scaledW, int scaledH) {
      if (!PanicFeature.isActive() && Modules.NAME_TAGS.on() && mc.world != null && mc.player != null) {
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
            float pt = mc.getRenderTickCounter().getTickProgress(false);
            boolean showHp = Modules.NT_HEALTH.value;
            boolean showDist = Modules.NT_DISTANCE.value;
            boolean showHands = Modules.NT_HANDS.value;
            boolean showSelf = Modules.NT_SELF.value;
            boolean thirdPerson = camera.isThirdPerson();
            float userScale = Modules.NT_SCALE.value;
            boolean hasFriends = !UiState.friends().isEmpty();
            float prevScale = Draw.S;
            // Lock Draw.S to 1.0F and use continuous GPU matrix scaling -> ZERO quantization jitter when walking!
            Draw.setScale(1.0F);
            Draw.origin(0.0F, 0.0F);
            Matrix3x2fStack mats = ctx.getMatrices();

            for (PlayerEntity p : mc.world.getPlayers()) {
               if (p.isAlive() && !p.isSpectator() && !AntiBotFeature.isBot(p) && (p != mc.player || showSelf && thirdPerson)) {
                  // Match Minecraft's own PlayerEntityRenderer interpolation (lastRenderX/Y/Z) for butter-smooth tracking
                  double px = MathHelper.lerp(pt, p.lastRenderX, p.getX());
                  double py = MathHelper.lerp(pt, p.lastRenderY, p.getY()) + p.getHeight() + 0.30;
                  double pz = MathHelper.lerp(pt, p.lastRenderZ, p.getZ());
                  double rx = px - cam.x;
                  double ry = py - cam.y;
                  double rz = pz - cam.z;
                  double distSq = rx * rx + ry * ry + rz * rz;
                  if (!(distSq > MAX_DIST_SQ)) {
                     double depth = rx * fwd.x() + ry * fwd.y() + rz * fwd.z();
                     if (!(depth <= 0.12)) {
                        double invDepth = 1.0 / depth;
                        double rightComp = -(rx * lft.x() + ry * lft.y() + rz * lft.z());
                        double upComp = rx * up.x() + ry * up.y() + rz * up.z();
                        double ndcX = rightComp * invDepth * invTanAspect;
                        double ndcY = upComp * invDepth * invTan;
                        if (!(Math.abs(ndcX) > 1.25) && !(Math.abs(ndcY) > 1.25)) {
                           float screenX = (float)((ndcX * 0.5 + 0.5) * scaledW);
                           float screenY = (float)((0.5 - ndcY * 0.5) * scaledH);
                           double dist = Math.sqrt(distSq);
                           float tagScale = MathHelper.clamp(
                              (float)(0.62 * userScale / Math.pow(Math.max(3.5, dist) * 0.16666666666666666, 0.28)),
                              0.40F * userScale,
                              0.78F * userScale
                           );
                           int pid = p.getId();
                           String name = NAME_CACHE.get(pid);
                           if (name == null) {
                              if (NAME_CACHE.size() > 160) {
                                 NAME_CACHE.clear();
                              }
                              name = Draw.sanitize(p.getName().getString());
                              NAME_CACHE.put(pid, name);
                           }
                           if (!name.isEmpty()) {
                              boolean friend = hasFriends && UiState.hasFriend(name);
                              String hpStr = null;
                              int hpCol = Theme.TEXT;
                              if (showHp) {
                                 float hp = Math.max(0.0F, p.getHealth());
                                 float abs = Math.max(0.0F, p.getAbsorptionAmount());
                                 float maxHp = Math.max(1.0F, p.getMaxHealth());
                                 float frac = MathHelper.clamp(hp / maxHp, 0.0F, 1.0F);
                                 hpCol = abs > 0.5F
                                    ? -340971
                                    : (frac > 0.5F ? Colors.lerp(-278748, -11870592, (frac - 0.5F) * 2.0F) : Colors.lerp(-495247, -278748, frac * 2.0F));
                                 int tenths = Math.round((hp + abs) * 10.0F);
                                 if (tenths >= 0 && tenths < HP_TABLE.length) {
                                    hpStr = HP_TABLE[tenths];
                                 } else {
                                    SB.setLength(0);
                                    SB.append(tenths / 10).append('.').append(tenths % 10);
                                    hpStr = SB.toString();
                                 }
                              }

                              String distStr = null;
                              if (showDist && p != mc.player) {
                                 int m = Math.round((float)dist);
                                 if (m >= 0 && m < DIST_TABLE.length) {
                                    distStr = DIST_TABLE[m];
                                 } else {
                                    SB.setLength(0);
                                    SB.append(m).append('m');
                                    distStr = SB.toString();
                                 }
                              }

                              // Compact badge metrics
                              float padX = 4.5F;
                              float h = 13.5F;
                              float dotSpace = friend ? 6.5F : 0.0F;
                              float nameW = Draw.width(name, true);
                              float hpW = hpStr != null ? Draw.widthTabular(hpStr, true) + 5.0F : 0.0F;
                              float distW = distStr != null ? Draw.widthTabular(distStr, false) + 4.5F : 0.0F;
                              float w = padX * 2.0F + dotSpace + nameW + hpW + distW;

                              mats.pushMatrix();
                              mats.translate(screenX, screenY);
                              mats.scale(tagScale, tagScale);

                              float x = -w * 0.5F;
                              float y = -h;
                              int border = friend
                                 ? -11870592
                                 : (p.hurtTime > 0 ? Colors.lerp(Theme.CARD_BORDER, -47795, Math.min(1.0F, p.hurtTime * 0.1F)) : Theme.CARD_BORDER);
                              Theme.box(x, y, w, h, 3.5F, 1.0F, border, Theme.PANEL);
                              Draw.fill(
                                 x + 3.5F, y + 1.0F, Math.max(0.0F, w - 7.0F), 0.7F, Colors.withAlpha(friend ? -11870592 : Theme.GLOW, UiState.light ? 30 : 34)
                              );

                              float cx = x + padX;
                              float ty = y + (h - 9.0F) * 0.5F;
                              if (friend) {
                                 Draw.circle(cx + 1.8F, y + h * 0.5F, 1.8F, -11870592);
                                 cx += dotSpace;
                              }

                              Draw.text(name, cx, ty, friend ? -11870592 : Theme.TEXT, true);
                              cx += nameW;
                              if (hpStr != null) {
                                 cx += 5.0F;
                                 Draw.textTabular(hpStr, cx, ty, hpCol, true);
                                 cx += Draw.widthTabular(hpStr, true);
                              }

                              if (distStr != null) {
                                 cx += 4.5F;
                                 Draw.textTabular(distStr, cx, ty, Theme.TEXT_MUTED, false);
                              }

                              // Left (offhand) & Right (mainhand) held items cleanly displayed right above the compact tag
                              if (showHands) {
                                 ItemStack off = p.getOffHandStack();
                                 ItemStack main = p.getMainHandStack();
                                 boolean hasOff = off != null && !off.isEmpty();
                                 boolean hasMain = main != null && !main.isEmpty();
                                 if (hasOff || hasMain) {
                                    int count = (hasOff ? 1 : 0) + (hasMain ? 1 : 0);
                                    float slot = 14.0F;
                                    float gap = 2.5F;
                                    float totalW = count * slot + (count - 1) * gap;
                                    float ix = -totalW * 0.5F;
                                    float iy = y - slot - 2.5F;

                                    if (hasOff) {
                                       drawHandSlot(ctx, mats, off, ix, iy, slot);
                                       ix += slot + gap;
                                    }

                                    if (hasMain) {
                                       drawHandSlot(ctx, mats, main, ix, iy, slot);
                                    }
                                 }
                              }

                              mats.popMatrix();
                           }
                        }
                     }
                  }
               }
            }

            Draw.setScale(prevScale);
         }
      }
   }

   private static void drawHandSlot(DrawContext ctx, Matrix3x2fStack mats, ItemStack stack, float x, float y, float size) {
      Theme.box(x, y, size, size, 3.0F, 0.85F, Theme.CARD_BORDER, Theme.PANEL);
      float itemScale = (size - 2.5F) / 16.0F;
      mats.pushMatrix();
      mats.translate(x + 1.25F, y + 1.25F);
      mats.scale(itemScale, itemScale);
      ctx.drawItem(stack, 0, 0);
      mats.popMatrix();
   }

   static {
      for (int i = 0; i < HP_TABLE.length; i++) {
         HP_TABLE[i] = i / 10 + "." + i % 10;
      }

      for (int i = 0; i < DIST_TABLE.length; i++) {
         DIST_TABLE[i] = i + "m";
      }
   }
}
