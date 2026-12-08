package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class CombatExtrasFeature {
   private static final Deque<Long> LMB_CLICKS = new ArrayDeque<>(32);
   private static final Deque<Long> RMB_CLICKS = new ArrayDeque<>(32);
   private static boolean prevLmb = false;
   private static boolean prevRmb = false;
   private static final long SESSION_START_MS = System.currentTimeMillis();
   private static int sessionKills = 0;
   private static int sessionDeaths = 0;
   private static boolean wasDead = false;
   private static int comboCount = 0;
   private static long lastHitMs = 0L;
   private static int lastHitTargetId = -1;
   private static long nextClickMs = 0L;
   private static int wtapResetTicks = 0;
   private static boolean wtapRestoreSprint = false;

   private CombatExtrasFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(CombatExtrasFeature::onTick);
   }

   public static boolean isWeapon(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      } else if (!stack.isIn(ItemTags.SWORDS) && !stack.isIn(ItemTags.AXES)) {
         Item it = stack.getItem();
         String id = it.toString();
         return id.contains("sword") || id.contains("axe") || id.contains("trident") || id.contains("mace");
      } else {
         return true;
      }
   }

   public static void onPlayerAttack(MinecraftClient mc, Entity target) {
      if (mc.player != null && target instanceof LivingEntity) {
         long now = System.currentTimeMillis();
         if (target.getId() == lastHitTargetId && now - lastHitMs < 3500L) {
            comboCount++;
         } else {
            comboCount = 1;
            lastHitTargetId = target.getId();
         }

         lastHitMs = now;
         if (Modules.CRITICALS.on()
            && mc.player.isOnGround()
            && !mc.player.isSubmergedInWater()
            && !mc.player.isClimbing()
            && !mc.player.hasVehicle()
            && (!Modules.CRIT_WEAPONS.value || isWeapon(mc.player.getMainHandStack()))) {
            // Крит через подскок: сервер видит обычную физику игрока, а не «телепорт на 0.0625
            // и сразу обратно», который ловит любой античит по паре позиционных пакетов в один тик.
            Vec3d v = mc.player.getVelocity();
            mc.player.setVelocity(v.x, 0.12, v.z);
            mc.player.fallDistance = 0.1F;
         }

         if (Modules.W_TAP.on() && mc.player.isSprinting()) {
            int chance = Math.round(Modules.WT_CHANCE.value);
            if (chance >= 100 || ThreadLocalRandom.current().nextInt(100) < chance) {
               mc.player.setSprinting(false);
               wtapResetTicks = Math.max(1, Math.round(Modules.WT_DURATION.value));
               wtapRestoreSprint = true;
            }
         }
      }
   }

   public static void recordKill() {
      sessionKills++;
   }

   public static void onPlayerDamaged() {
      comboCount = 0;
   }

   public static int lmbCps() {
      pruneCps();
      return LMB_CLICKS.size();
   }

   public static int rmbCps() {
      pruneCps();
      return RMB_CLICKS.size();
   }

   public static int combo() {
      if (System.currentTimeMillis() - lastHitMs > 3800L) {
         comboCount = 0;
      }

      return comboCount;
   }

   public static int kills() {
      return sessionKills;
   }

   public static int deaths() {
      return sessionDeaths;
   }

   public static long sessionSeconds() {
      return Math.max(0L, (System.currentTimeMillis() - SESSION_START_MS) / 1000L);
   }

   private static void pruneCps() {
      long cutoff = System.currentTimeMillis() - 1000L;

      while (!LMB_CLICKS.isEmpty() && LMB_CLICKS.peekFirst() < cutoff) {
         LMB_CLICKS.pollFirst();
      }

      while (!RMB_CLICKS.isEmpty() && RMB_CLICKS.peekFirst() < cutoff) {
         RMB_CLICKS.pollFirst();
      }
   }

   private static void onTick(MinecraftClient mc) {
      long now = System.currentTimeMillis();
      if (mc.getWindow() != null) {
         long win = mc.getWindow().getHandle();
         boolean lmb = GLFW.glfwGetMouseButton(win, 0) == 1;
         boolean rmb = GLFW.glfwGetMouseButton(win, 1) == 1;
         if (lmb && !prevLmb) {
            LMB_CLICKS.addLast(now);
         }

         if (rmb && !prevRmb) {
            RMB_CLICKS.addLast(now);
         }

         prevLmb = lmb;
         prevRmb = rmb;
         pruneCps();
      }

      if (mc.player != null && mc.world != null) {
         if (mc.player.hurtTime == mc.player.maxHurtTime && mc.player.hurtTime > 0) {
            onPlayerDamaged();
         }

         boolean dead = mc.player.isDead() || mc.player.getHealth() <= 0.0F;
         if (dead && !wasDead) {
            sessionDeaths++;
            comboCount = 0;
         }

         wasDead = dead;
         if (wtapResetTicks > 0) {
            wtapResetTicks--;
            if (wtapResetTicks == 0 && wtapRestoreSprint) {
               wtapRestoreSprint = false;
               if (mc.options.forwardKey.isPressed() && !mc.player.isSneaking()) {
                  mc.player.setSprinting(true);
               }
            }
         }

         tickAutoClicker(mc, now);
      } else {
         wasDead = false;
      }
   }

   private static void tickAutoClicker(MinecraftClient mc, long now) {
      if (Modules.AUTO_CLICKER.on() && mc.currentScreen == null && mc.interactionManager != null) {
         if (mc.options.attackKey.isPressed()) {
            if (!Modules.AC_WEAPONS_ONLY.value || isWeapon(mc.player.getMainHandStack())) {
               if (!Modules.AC_BREAK_BLOCKS.value || !(mc.crosshairTarget instanceof BlockHitResult bhr && bhr.getType() == Type.BLOCK)) {
                  if (now >= nextClickMs) {
                     float minCps = Math.min(Modules.AC_MIN_CPS.value, Modules.AC_MAX_CPS.value);
                     float maxCps = Math.max(Modules.AC_MIN_CPS.value, Modules.AC_MAX_CPS.value);
                     double cps = minCps + ThreadLocalRandom.current().nextDouble() * Math.max(0.5, maxCps - minCps);
                     long delay = Math.max(45L, Math.round(1000.0 / Math.max(1.0, cps)));
                     nextClickMs = now + delay;
                     if (mc.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() != null) {
                        mc.interactionManager.attackEntity(mc.player, ehr.getEntity());
                     }

                     mc.player.swingHand(Hand.MAIN_HAND);
                     LMB_CLICKS.addLast(now);
                  }
               }
            }
         }
      }
   }
}
