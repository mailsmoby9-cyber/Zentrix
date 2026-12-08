package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

public final class AutoShieldFeature {
   private static boolean forcingShield = false;
   private static int holdTicks = 0;

   private AutoShieldFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AutoShieldFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.AUTO_SHIELD.on() && mc.player != null && mc.world != null && mc.currentScreen == null) {
         ClientPlayerEntity player = mc.player;
         boolean hasShield = player.getOffHandStack().isOf(Items.SHIELD) || player.getMainHandStack().isOf(Items.SHIELD);
         if (hasShield && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
            double range = Modules.SH_RANGE.value;
            double rangeSq = range * range;
            boolean threat = false;

            for (PlayerEntity other : mc.world.getPlayers()) {
               if (other != player
                  && other.isAlive()
                  && !other.isSpectator()
                  && !UiState.hasFriend(other.getName().getString())
                  && !(player.squaredDistanceTo(other) > rangeSq)
                  && other.handSwinging
                  && other.handSwingTicks <= 4) {
                  Vec3d look = other.getRotationVec(1.0F);
                  Vec3d toMe = player.getEyePos().subtract(other.getEyePos()).normalize();
                  if (look.dotProduct(toMe) > 0.65) {
                     threat = true;
                     break;
                  }
               }
            }

            if (!threat && Modules.SH_ARROWS.value) {
               for (Entity e : mc.world.getEntities()) {
                  if (e instanceof PersistentProjectileEntity proj && !(proj.getVelocity().lengthSquared() < 0.04)) {
                     double dSq = player.squaredDistanceTo(proj);
                     if (!(dSq > 144.0)) {
                        Vec3d toMe = player.getEyePos().subtract(proj.getEntityPos());
                        double dot = toMe.normalize().dotProduct(proj.getVelocity().normalize());
                        if (dot > 0.9) {
                           threat = true;
                           break;
                        }
                     }
                  }
               }
            }

            if (threat) {
               holdTicks = 6;
            }

            if (holdTicks > 0) {
               holdTicks--;
               mc.options.useKey.setPressed(true);
               forcingShield = true;
            } else {
               release(mc);
            }
         } else {
            release(mc);
         }
      } else {
         release(mc);
      }
   }

   private static void release(MinecraftClient mc) {
      holdTicks = 0;
      if (forcingShield && mc != null && mc.options != null) {
         mc.options.useKey.setPressed(TriggerBotFeature.isPhysicallyPressed(mc, mc.options.useKey));
         forcingShield = false;
      }
   }
}
