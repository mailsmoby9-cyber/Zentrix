package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 100% legit-feel Bow & Crossbow AimAssist:
 * - Calculates realistic ballistic drop + optional target velocity lead
 * - Uses smooth human S-curve damping + GCD mouse sensitivity quantization
 * - Integrates AntiBot & Friends filter
 */
public final class BowAimFeature {
   private static long lastFrameNs = 0L;
   private static float velYaw = 0.0F;
   private static float velPitch = 0.0F;
   private static double driftPhase = 0.0;

   private BowAimFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         if (PanicFeature.isActive() || !Modules.BOW_AIM.on() || mc.player == null) {
            reset();
         }
      });
   }

   private static void reset() {
      lastFrameNs = 0L;
      velYaw = 0.0F;
      velPitch = 0.0F;
   }

   public static void onFrame(MinecraftClient mc) {
      if (mc == null || PanicFeature.isActive() || !Modules.BOW_AIM.on() || mc.player == null || mc.world == null || mc.currentScreen != null) {
         reset();
         return;
      }

      ClientPlayerEntity player = mc.player;
      if (!player.isAlive() || player.isSpectator()) {
         reset();
         return;
      }

      float arrowSpeed = activeProjectileSpeed(player);
      if (arrowSpeed <= 0.1F) {
         velYaw *= 0.85F;
         velPitch *= 0.85F;
         lastFrameNs = System.nanoTime();
         return;
      }

      long now = System.nanoTime();
      if (lastFrameNs == 0L) {
         lastFrameNs = now;
         return;
      }

      float dt = Math.min(0.05F, Math.max(0.001F, (float)(now - lastFrameNs) / 1.0E9F));
      lastFrameNs = now;
      driftPhase += dt * 3.4;

      LivingEntity target = findTarget(mc, player);
      if (target == null) {
         velYaw *= 0.82F;
         velPitch *= 0.82F;
         return;
      }

      float pt = mc.getRenderTickCounter().getTickProgress(false);
      Vec3d eye = player.getCameraPosVec(pt);
      double tx = MathHelper.lerp(pt, target.lastX, target.getX());
      double ty = MathHelper.lerp(pt, target.lastY, target.getY()) + target.getHeight() * 0.58;
      double tz = MathHelper.lerp(pt, target.lastZ, target.getZ());

      double dist = eye.distanceTo(new Vec3d(tx, ty, tz));
      if (Modules.BA_PREDICT.value) {
         // Approximate flight ticks = distance / projectile speed (blocks per tick)
         double flightTicks = Math.min(35.0, dist / Math.max(0.6, arrowSpeed));
         double vx = target.getX() - target.lastX;
         double vy = target.getY() - target.lastY;
         double vz = target.getZ() - target.lastZ;
         // Gentle damping on vertical velocity prediction so jumps don't overshoot
         tx += vx * flightTicks * 0.92;
         ty += vy * flightTicks * 0.45;
         tz += vz * flightTicks * 0.92;
      }

      double dx = tx - eye.x;
      double dy = ty - eye.y;
      double dz = tz - eye.z;
      double horiz = Math.hypot(dx, dz);
      if (horiz < 0.2) {
         return;
      }

      // Ballistic pitch solution for Minecraft arrow gravity (g = 0.05 blocks/tick^2)
      double v = arrowSpeed;
      double g = 0.05;
      double v2 = v * v;
      double v4 = v2 * v2;
      double disc = v4 - g * (g * horiz * horiz + 2.0 * dy * v2);
      float targetPitch;
      if (disc > 0.0) {
         double tanTheta = (v2 - Math.sqrt(disc)) / (g * horiz);
         targetPitch = (float)(-Math.toDegrees(Math.atan(tanTheta)));
      } else {
         targetPitch = (float)(-Math.toDegrees(Math.atan2(dy, horiz)));
      }

      float targetYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

      // Subtle human micro-drift so the aim breathes naturally
      targetYaw += (float)(Math.sin(driftPhase) * 0.22);
      targetPitch += (float)(Math.cos(driftPhase * 0.83) * 0.16);
      targetPitch = MathHelper.clamp(targetPitch, -89.0F, 89.0F);

      float errYaw = MathHelper.wrapDegrees(targetYaw - player.getYaw());
      float errPitch = targetPitch - player.getPitch();

      float maxFov = Modules.BA_FOV.value;
      if (Math.hypot(errYaw, errPitch) > maxFov) {
         return;
      }

      // Legit smooth S-curve velocity + damping
      float speed = Modules.BA_SPEED.value;
      float smooth = Math.max(1.0F, Modules.BA_SMOOTH.value);
      float maxStep = (42.0F + speed * 26.0F) * dt;
      float blend = Math.min(1.0F, (11.5F - smooth * 0.85F) * dt);

      float wantYaw = MathHelper.clamp(errYaw * (0.28F + speed * 0.05F), -maxStep, maxStep);
      float wantPitch = MathHelper.clamp(errPitch * (0.26F + speed * 0.045F), -maxStep * 0.85F, maxStep * 0.85F);

      velYaw = MathHelper.lerp(blend, velYaw, wantYaw);
      velPitch = MathHelper.lerp(blend, velPitch, wantPitch);

      // GCD sensitivity quantization for authentic mouse-step deltas
      double sens = mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
      float gcd = (float)(sens * sens * sens * 1.2);
      if (gcd > 1.0E-4F) {
         float qYaw = Math.round(velYaw / gcd) * gcd;
         float qPitch = Math.round(velPitch / gcd) * gcd;
         if (Math.abs(qYaw) > 1.0E-4F || Math.abs(qPitch) > 1.0E-4F) {
            player.setYaw(player.getYaw() + qYaw);
            player.setPitch(MathHelper.clamp(player.getPitch() + qPitch, -90.0F, 90.0F));
         }
      }
   }

   private static float activeProjectileSpeed(ClientPlayerEntity player) {
      if (player.isUsingItem()) {
         ItemStack active = player.getActiveItem();
         if (active.getItem() instanceof BowItem) {
            int used = active.getMaxUseTime(player) - player.getItemUseTimeLeft();
            float pull = BowItem.getPullProgress(used);
            if (pull >= 0.15F) {
               return pull * 3.0F;
            }
         }
      }

      ItemStack main = player.getMainHandStack();
      if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) {
         return 3.15F;
      }

      ItemStack off = player.getOffHandStack();
      if (off.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(off)) {
         return 3.15F;
      }

      return 0.0F;
   }

   private static LivingEntity findTarget(MinecraftClient mc, ClientPlayerEntity player) {
      LivingEntity best = null;
      double bestScore = Double.MAX_VALUE;
      float maxFov = Modules.BA_FOV.value;
      Vec3d eye = player.getEyePos();

      List<Entity> list = mc.world.getOtherEntities(player, player.getBoundingBox().expand(64.0), e -> e instanceof LivingEntity);
      for (Entity e : list) {
         if (!(e instanceof LivingEntity living) || !living.isAlive() || living.isRemoved() || living.isSpectator()) {
            continue;
         }

         if (AntiBotFeature.isBot(living)) {
            continue;
         }

         if (living instanceof PlayerEntity pl && Modules.BA_FRIENDS.value && UiState.hasFriend(pl.getName().getString())) {
            continue;
         }

         // Prioritize players; allow mobs if no players match closely
         if (!(living instanceof PlayerEntity) && best instanceof PlayerEntity) {
            continue;
         }

         if (!player.canSee(living)) {
            continue;
         }

         double dx = living.getX() - eye.x;
         double dy = (living.getY() + living.getHeight() * 0.55) - eye.y;
         double dz = living.getZ() - eye.z;
         double dist = Math.hypot(Math.hypot(dx, dz), dy);
         if (dist < 1.5 || dist > 64.0) {
            continue;
         }

         float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
         float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
         double fov = Math.hypot(MathHelper.wrapDegrees(yaw - player.getYaw()), pitch - player.getPitch());
         if (fov > maxFov) {
            continue;
         }

         double score = fov + dist * 0.25 + (living instanceof PlayerEntity ? 0.0 : 25.0);
         if (score < bestScore) {
            bestScore = score;
            best = living;
         }
      }

      return best;
   }
}
