package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.Theme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public final class KillEffectFeature {
   private static final int CAP = 8;
   private static final int SEGS = 36;
   private static final float[] COS = new float[37];
   private static final float[] SIN = new float[37];
   private static final float[] RGB = new float[3];
   private static final double[] EX;
   private static final double[] EY;
   private static final double[] EZ;
   private static final long[] BIRTH;
   private static int head;
   private static int activeCount;
   private static int trackedId;
   private static double trackedX;
   private static double trackedY;
   private static double trackedZ;

   private KillEffectFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(KillEffectFeature::onTick);
   }

   public static boolean hasActive() {
      return activeCount > 0;
   }

   private static void onTick(MinecraftClient mc) {
      if ((Modules.KILL_EFFECT.on() || (Modules.HIT_SOUNDS.on() && Modules.HS_KILL_SOUND.value)) && mc.world != null && mc.player != null) {
         LivingEntity target = CombatTracker.active(mc, 6000000000L);
         if (target != null) {
            trackedId = target.getId();
            trackedX = target.getX();
            trackedY = target.getY();
            trackedZ = target.getZ();
            if (!target.isAlive() || target.getHealth() <= 0.0F) {
               if (Modules.KILL_EFFECT.on()) {
                  trigger(mc, trackedX, trackedY, trackedZ);
               }
               HitSoundsFeature.onKill();
               trackedId = -1;
            }
         } else if (trackedId >= 0) {
            Entity ent = mc.world.getEntityById(trackedId);
            if (ent == null || ent instanceof LivingEntity l && (!l.isAlive() || l.getHealth() <= 0.0F)) {
               if (Modules.KILL_EFFECT.on()) {
                  trigger(mc, trackedX, trackedY, trackedZ);
               }
               HitSoundsFeature.onKill();
            }

            trackedId = -1;
         }

         long now = System.nanoTime();
         int live = 0;

         for (int i = 0; i < 8; i++) {
            if (BIRTH[i] != 0L && now - BIRTH[i] < 950000000L) {
               live++;
            }
         }

         activeCount = live;
      } else {
         trackedId = -1;
         activeCount = 0;
      }
   }

   private static void trigger(MinecraftClient mc, double x, double y, double z) {
      CombatExtrasFeature.recordKill();
      int slot = head++ % 8;
      EX[slot] = x;
      EY[slot] = y;
      EZ[slot] = z;
      BIRTH[slot] = System.nanoTime();
      activeCount++;
      int style = Modules.KE_STYLE.index;
      if ((style == 1 || style == 2) && mc.player != null) {
         ParticlesFeature.spawnExternalBurst(x, y + 0.9, z, 22);
      }

      if (Modules.KE_SOUND.value && mc.getSoundManager() != null) {
         mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(Identifier.of("zentrix", "kill_confirm")), 1.05F, 0.75F));
      }
   }

   public static void emit(MinecraftClient mc, Vec3d cam) {
      int style = Modules.KE_STYLE.index;
      if (style != 1) {
         long now = System.nanoTime();
         float lifeNs = 9.0E8F;
         WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
         float r = RGB[0];
         float g = RGB[1];
         float b = RGB[2];

         for (int i = 0; i < 8; i++) {
            long born = BIRTH[i];
            if (born != 0L) {
               long age = now - born;
               if (age >= 0L && !((float)age >= 9.0E8F)) {
                  float t = (float)age / 9.0E8F;
                  float e = Ease.outExpo(t);
                  float alpha = (1.0F - t) * (1.0F - t * 0.4F);
                  float cx = (float)(EX[i] - cam.x);
                  float cy = (float)(EY[i] + 0.05 - cam.y);
                  float cz = (float)(EZ[i] - cam.z);
                  float rad = 0.25F + 2.6F * e;

                  for (int s = 0; s < 36; s++) {
                     float c0 = COS[s];
                     float s0 = SIN[s];
                     float c1 = COS[s + 1];
                     float s1 = SIN[s + 1];
                     WorldDraw3d.quad(
                        cx + c0 * Math.max(0.05F, rad - 0.14F),
                        cy,
                        cz + s0 * Math.max(0.05F, rad - 0.14F),
                        r,
                        g,
                        b,
                        0.0F,
                        cx + c0 * rad,
                        cy,
                        cz + s0 * rad,
                        r,
                        g,
                        b,
                        alpha * 0.85F,
                        cx + c1 * rad,
                        cy,
                        cz + s1 * rad,
                        r,
                        g,
                        b,
                        alpha * 0.85F,
                        cx + c1 * Math.max(0.05F, rad - 0.14F),
                        cy,
                        cz + s1 * Math.max(0.05F, rad - 0.14F),
                        r,
                        g,
                        b,
                        0.0F
                     );
                  }

                  float pRad = 0.35F * (1.0F - t * 0.65F);
                  float pH = 4.2F * e;

                  for (int s = 0; s < 36; s += 3) {
                     int ns = (s + 3) % 36;
                     float x0 = cx + COS[s] * pRad;
                     float z0 = cz + SIN[s] * pRad;
                     float x1 = cx + COS[ns] * pRad;
                     float z1 = cz + SIN[ns] * pRad;
                     WorldDraw3d.quad(
                        x0, cy, z0, r, g, b, alpha * 0.4F, x1, cy, z1, r, g, b, alpha * 0.4F, x1, cy + pH, z1, r, g, b, 0.0F, x0, cy + pH, z0, r, g, b, 0.0F
                     );
                  }
               }
            }
         }
      }
   }

   static {
      for (int i = 0; i <= 36; i++) {
         double a = i * (Math.PI * 2) / 36.0;
         COS[i] = (float)Math.cos(a);
         SIN[i] = (float)Math.sin(a);
      }

      EX = new double[8];
      EY = new double[8];
      EZ = new double[8];
      BIRTH = new long[8];
      head = 0;
      activeCount = 0;
      trackedId = -1;
   }
}
