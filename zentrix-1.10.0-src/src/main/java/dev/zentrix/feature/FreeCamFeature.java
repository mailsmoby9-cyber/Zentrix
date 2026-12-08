package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class FreeCamFeature {
   private static boolean active = false;
   private static double prevX;
   private static double prevY;
   private static double prevZ;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static float savedYaw;
   private static float savedPitch;
   private static float camYaw;
   private static float camPitch;

   private FreeCamFeature() {
   }

   public static void init() {
      ClientTickEvents.START_CLIENT_TICK.register(FreeCamFeature::onTick);
   }

   public static boolean isActive() {
      return active && Modules.FREE_CAM.on();
   }

   public static double lerpedX(float pt) {
      return MathHelper.lerp(pt, prevX, camX);
   }

   public static double lerpedY(float pt) {
      return MathHelper.lerp(pt, prevY, camY);
   }

   public static double lerpedZ(float pt) {
      return MathHelper.lerp(pt, prevZ, camZ);
   }

   public static float yaw() {
      return camYaw;
   }

   public static float pitch() {
      return camPitch;
   }

   private static void onTick(MinecraftClient mc) {
      if (mc.player == null || mc.world == null) {
         active = false;
      } else if (!Modules.FREE_CAM.on()) {
         if (active) {
            mc.player.setYaw(savedYaw);
            mc.player.setPitch(savedPitch);
            active = false;
         }
      } else if (!active) {
         active = true;
         Vec3d eye = mc.player.getEyePos();
         prevX = camX = eye.x;
         prevY = camY = eye.y;
         prevZ = camZ = eye.z;
         savedYaw = camYaw = mc.player.getYaw();
         savedPitch = camPitch = mc.player.getPitch();
      } else {
         float dYaw = MathHelper.wrapDegrees(mc.player.getYaw() - savedYaw);
         float dPitch = mc.player.getPitch() - savedPitch;
         if (Math.abs(dYaw) > 1.0E-4F || Math.abs(dPitch) > 1.0E-4F) {
            camYaw = MathHelper.wrapDegrees(camYaw + dYaw);
            camPitch = MathHelper.clamp(camPitch + dPitch, -89.5F, 89.5F);
            mc.player.setYaw(savedYaw);
            mc.player.setPitch(savedPitch);
         }

         prevX = camX;
         prevY = camY;
         prevZ = camZ;
         if (mc.currentScreen == null) {
            double spd = Modules.FC_SPEED.value;
            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.sprintKey)) {
               spd *= 1.85;
            }

            double fwd = 0.0;
            double strafe = 0.0;
            double vert = 0.0;
            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.forwardKey)) {
               fwd++;
            }

            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.backKey)) {
               fwd--;
            }

            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.rightKey)) {
               strafe++;
            }

            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.leftKey)) {
               strafe--;
            }

            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.jumpKey)) {
               vert++;
            }

            if (TriggerBotFeature.isPhysicallyPressed(mc, mc.options.sneakKey)) {
               vert--;
            }

            double radYaw = Math.toRadians(camYaw);
            double sinY = Math.sin(radYaw);
            double cosY = Math.cos(radYaw);
            double mx = -sinY * fwd - cosY * strafe;
            double mz = cosY * fwd - sinY * strafe;
            double horizLen = Math.hypot(mx, mz);
            if (horizLen > 1.0E-4) {
               mx = mx / horizLen * spd;
               mz = mz / horizLen * spd;
            }

            camX += mx;
            camY += vert * spd;
            camZ += mz;
            mc.options.forwardKey.setPressed(false);
            mc.options.backKey.setPressed(false);
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
            mc.options.jumpKey.setPressed(false);
            mc.options.sneakKey.setPressed(false);
         }
      }
   }
}
