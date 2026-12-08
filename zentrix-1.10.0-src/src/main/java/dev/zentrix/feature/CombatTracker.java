package dev.zentrix.feature;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;

public final class CombatTracker {
   private static LivingEntity target;
   private static long lastHitNs;
   private static long targetSinceNs;

   private CombatTracker() {
   }

   public static void init() {
      AttackEntityCallback.EVENT.register((AttackEntityCallback)(player, world, hand, entity, hit) -> {
         if (world.isClient() && entity instanceof LivingEntity living && living != player) {
            onAttack(living);
         }

         return ActionResult.PASS;
      });
   }

   public static void onAttack(LivingEntity entity) {
      if (entity != null) {
         long now = System.nanoTime();
         if (entity != target) {
            target = entity;
            targetSinceNs = now;
         }

         lastHitNs = now;
         ParticlesFeature.onAttack(entity);
         MinecraftClient mc = MinecraftClient.getInstance();
         boolean crit = mc != null && mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 0.02F;
         HitMarkerFeature.onHit(crit);
         HitSoundsFeature.onHit(crit);
      }
   }

   public static void clear() {
      target = null;
      lastHitNs = 0L;
      targetSinceNs = 0L;
   }

   public static LivingEntity active(MinecraftClient mc, long keepNs) {
      LivingEntity t = target;
      if (t != null && mc.world != null) {
         long since = System.nanoTime() - lastHitNs;
         if (since <= keepNs && !t.isRemoved() && t.isAlive() && t.getEntityWorld() == mc.world) {
            return t;
         }

         target = null;
         return null;
      } else {
         return null;
      }
   }

   public static long lastHitNs() {
      return lastHitNs;
   }

   public static long targetSinceNs() {
      return targetSinceNs;
   }
}
