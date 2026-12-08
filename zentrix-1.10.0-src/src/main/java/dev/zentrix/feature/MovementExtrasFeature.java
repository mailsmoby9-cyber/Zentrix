package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.OnGroundOnly;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class MovementExtrasFeature {
   private static int noFallTick;
   private static int eagleHoldTicks = 0;
   private static boolean eagleSneaking = false;

   private MovementExtrasFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(MovementExtrasFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (mc.player == null || mc.world == null) {
         eagleHoldTicks = 0;
         eagleSneaking = false;
      } else if (!FreeCamFeature.isActive()) {
         ClientPlayerEntity p = mc.player;
         if (Modules.SPIDER.on() && p.horizontalCollision && !p.isClimbing() && !p.isSubmergedInWater()) {
            Vec3d v = p.getVelocity();
            float climb = Modules.SPIDER_SPEED.value;
            if (v.y < climb) {
               p.setVelocity(v.x, climb, v.z);
            }
         }

         if (Modules.FAST_LADDER.on() && p.isClimbing() && !p.isSneaking()) {
            boolean moving = p.forwardSpeed > 0.01F || mc.options.jumpKey.isPressed();
            if (moving) {
               Vec3d v = p.getVelocity();
               float spd = Modules.LADDER_SPEED.value;
               if (v.y < spd) {
                  p.setVelocity(v.x, spd, v.z);
               }
            }
         }

         if (Modules.EAGLE.on() && mc.currentScreen == null) {
            boolean holdingBlock = !Modules.EG_BLOCKS_ONLY.value
               || p.getMainHandStack().getItem() instanceof BlockItem
               || p.getOffHandStack().getItem() instanceof BlockItem;
            boolean onEdge = holdingBlock && p.isOnGround() && isOverAir(mc, p.getX(), p.getY(), p.getZ(), 0.22);
            if (onEdge) {
               eagleHoldTicks = Math.max(1, Math.round(Modules.EG_DELAY.value) + 1);
               eagleSneaking = true;
               mc.options.sneakKey.setPressed(true);
            } else if (eagleHoldTicks > 0) {
               eagleHoldTicks--;
               if (eagleHoldTicks == 0 && eagleSneaking) {
                  eagleSneaking = false;
                  mc.options.sneakKey.setPressed(false);
               }
            }
         } else if (eagleSneaking) {
            eagleSneaking = false;
            eagleHoldTicks = 0;
            mc.options.sneakKey.setPressed(false);
         }

         if (Modules.PARKOUR.on() && mc.currentScreen == null && p.isOnGround() && !p.isSneaking()) {
            boolean moving = mc.options.forwardKey.isPressed()
               || mc.options.backKey.isPressed()
               || mc.options.leftKey.isPressed()
               || mc.options.rightKey.isPressed();
            if (moving) {
               Vec3d v = p.getVelocity();
               if (isOverAir(mc, p.getX() + v.x * 1.15, p.getY(), p.getZ() + v.z * 1.15, 0.1) && !isOverAir(mc, p.getX(), p.getY(), p.getZ(), 0.05)) {
                  p.jump();
               }
            }
         }

         if (Modules.AIR_STRAFE.on() && !p.isOnGround() && !p.isSubmergedInWater() && !p.isClimbing() && !p.getAbilities().flying) {
            float fwd = (mc.options.forwardKey.isPressed() ? 1.0F : 0.0F) - (mc.options.backKey.isPressed() ? 1.0F : 0.0F);
            float str = (mc.options.leftKey.isPressed() ? 1.0F : 0.0F) - (mc.options.rightKey.isPressed() ? 1.0F : 0.0F);
            if (fwd != 0.0F || str != 0.0F) {
               Vec3d v = p.getVelocity();
               double speed = Math.hypot(v.x, v.z);
               if (speed > 0.08) {
                  double yawRad = Math.toRadians(p.getYaw());
                  double sin = Math.sin(yawRad);
                  double cos = Math.cos(yawRad);
                  double mx = -sin * fwd + cos * str;
                  double mz = cos * fwd + sin * str;
                  double len = Math.hypot(mx, mz);
                  if (len > 1.0E-4) {
                     mx = mx / len * speed;
                     mz = mz / len * speed;
                     double blend = Modules.STR_STRENGTH.value;
                     double nx = v.x + (mx - v.x) * blend;
                     double nz = v.z + (mz - v.z) * blend;
                     p.setVelocity(nx, v.y, nz);
                  }
               }
            }
         }

         if (Modules.NO_FALL.on()
            && !p.isOnGround()
            && !p.isSubmergedInWater()
            && !p.getAbilities().flying
            && p.fallDistance >= Modules.NF_DIST.value
            && p.getVelocity().y < -0.35) {
            // Один пакет на 2 тика, а не каждый: ванильный клиент и так шлёт OnGround
            // в своём стеке движения, лишний дубль только шумит.
            if ((noFallTick++ & 1) == 0) {
               ClientPlayNetworkHandler nh = mc.getNetworkHandler();
               if (nh != null) {
                  nh.sendPacket(new OnGroundOnly(true, false));
               }
            }
         }
      }
   }

   private static boolean isOverAir(MinecraftClient mc, double x, double y, double z, double margin) {
      double by = y - 0.15;
      BlockPos p1 = BlockPos.ofFloored(x - margin, by, z - margin);
      BlockPos p2 = BlockPos.ofFloored(x + margin, by, z - margin);
      BlockPos p3 = BlockPos.ofFloored(x - margin, by, z + margin);
      BlockPos p4 = BlockPos.ofFloored(x + margin, by, z + margin);
      return mc.world.getBlockState(p1).getCollisionShape(mc.world, p1).isEmpty()
         && mc.world.getBlockState(p2).getCollisionShape(mc.world, p2).isEmpty()
         && mc.world.getBlockState(p3).getCollisionShape(mc.world, p3).isEmpty()
         && mc.world.getBlockState(p4).getCollisionShape(mc.world, p4).isEmpty();
   }
}
