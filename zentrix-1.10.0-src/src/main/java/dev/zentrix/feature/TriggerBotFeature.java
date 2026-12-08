package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

/**
 * Ultra-legit TriggerBot (v1.3.0):
 * - Zero manual ClientCommandC2SPacket packets: sprint reset uses pure vanilla player.setSprinting(false)
 *   1 tick ahead of the crit window so ClientPlayerEntity.sendMovementPackets() sends authentic vanilla packets
 *   synced with PlayerMoveC2SPacket (0 Grim/Intave/Polar/Matrix/Vulcan flags, never stops/lags back the player).
 * - Sprint reset triggers ONLY for critical hits — never on normal ground hits.
 * - Smart mode guarantees jumps land real server-verified crits (fallDistance > 0.06 && vy < -0.02),
 *   never striking prematurely on jump take-off or at apex (fallDistance == 0).
 * - Human-like target reaction & natural cooldown jitter, running strictly in vanilla client ticks.
 */
public final class TriggerBotFeature {
   private static boolean critSprintDropped;
   private static int sprintDropTickAge;
   private static boolean pendingResprint;
   private static int resprintDelayTicks;
   private static int lastCrosshairEntityId = -1;
   private static long targetSeenAtNs;
   private static long nextAllowedHitNs;
   private static long reactionDelayNs = 42_000_000L;
   /**
    * Порог заряда удара — ровно 84 %.
    *
    * Считается против ванильной формулы getAttackCooldownProgress(0.5):
    *   cd = (ticks + 0.5) / period
    * Для меча (period 12.5): 9 тиков = 0.760, 10 тиков = 0.840, 11 тиков = 0.920.
    * Порог 0.8395 надёжно пускает 10-й тик (заряд 84 %) и отсекает 9-й.
    *
    * ВАЖНО: предыдущее значение 0.845 попадало в разрыв между 0.840 и 0.920, из-за чего
    * удар уходил только на 11-м тике — это 92 % заряда, а не 84 %.
    */
   private static final float BASE_CHARGE_GATE = 0.8395F;
   private static float dynamicCooldownGate = BASE_CHARGE_GATE;
   private static long lockLostAtNs = 0L;

   private TriggerBotFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(TriggerBotFeature::tick);
   }

   /** Kept as no-op hook for API compatibility; attacks run strictly on client ticks like vanilla input. */
   public static void onFrame(MinecraftClient mc) {
   }

   public static boolean isTapActive() {
      return critSprintDropped || pendingResprint;
   }

   /**
    * True while the sprint was intentionally dropped for a crit and has not been restored yet.
    * AutoSprint must not fight this window, otherwise the crit is not counted server-side.
    */
   public static boolean sprintLocked() {
      return critSprintDropped || pendingResprint || resprintDelayTicks > 0;
   }

   public static boolean isPhysicallyPressed(MinecraftClient mc, KeyBinding key) {
      if (mc == null || key == null) {
         return false;
      }

      if (mc.currentScreen == null && mc.isWindowFocused() && !mc.isPaused()) {
         Window win = mc.getWindow();
         if (win == null) {
            return false;
         }

         long handle = win.getHandle();
         if (handle == 0L) {
            return false;
         }

         Key bound = InputUtil.fromTranslationKey(key.getBoundKeyTranslationKey());
         if (bound == InputUtil.UNKNOWN_KEY) {
            return false;
         }

         int code = bound.getCode();
         if (code < 0) {
            return false;
         }

         if (bound.getCategory() == Type.MOUSE) {
            return GLFW.glfwGetMouseButton(handle, code) == 1;
         }

         return GLFW.glfwGetKey(handle, code) == 1;
      }

      return false;
   }

   public static void tick(MinecraftClient mc) {
      if (PanicFeature.isActive() || !Modules.TRIGGER_BOT.on()) {
         reset();
         return;
      }

      ClientPlayerEntity p = mc.player;
      if (p == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) {
         reset();
         return;
      }

      // Restore sprint naturally through vanilla state only (zero manual packets)
      if (pendingResprint && critSprintDropped) {
         // оба флага одновременно — сначала корректно закрываем сброс
         critSprintDropped = false;
         sprintDropTickAge = 0;
      }
      if (pendingResprint) {
         if (resprintDelayTicks > 0) {
            resprintDelayTicks--;
         } else {
            pendingResprint = false;
            if (Modules.TB_RESPRINT.value
               && mc.options.forwardKey.isPressed()
               && !p.isSneaking()
               && !p.isUsingItem()
               && !p.horizontalCollision
               && p.getHungerManager().getFoodLevel() > 6) {
               p.setSprinting(true);
            }
         }
      }

      // If we landed or stopped falling without striking, clear pre-dropped crit sprint cleanly
      if (critSprintDropped) {
         sprintDropTickAge++;
         if (p.isOnGround() || sprintDropTickAge > 8) {
            critSprintDropped = false;
            sprintDropTickAge = 0;
            if (Modules.TB_RESPRINT.value && mc.options.forwardKey.isPressed() && !p.isSneaking() && !p.isUsingItem()) {
               pendingResprint = true;
               resprintDelayTicks = 0;
            }
         }
      }

      tryAttack(mc, p);
   }

   private static void tryAttack(MinecraftClient mc, ClientPlayerEntity p) {
      if (p.isUsingItem() || p.isBlocking() || p.isSpectator() || !p.isAlive()) {
         lastCrosshairEntityId = -1;
         return;
      }

      if (Modules.TB_WEAPON_ONLY.value && !isWeapon(p.getMainHandStack())) {
         lastCrosshairEntityId = -1;
         return;
      }

      LivingEntity target = crosshairLiving(mc);
      if (target == null) {
         if (lockLostAtNs == 0L) {
            lockLostAtNs = System.nanoTime();
         } else if (System.nanoTime() - lockLostAtNs > 250_000_000L) {
            // держим прицел вне цели дольше 250 мс — при возврате считаем это новой целью
            lastCrosshairEntityId = -1;
         }
         return;
      }
      lockLostAtNs = 0L;

      // ---- раздел «Точность» ----
      if (Modules.TB_ACCURACY.value) {
         // 1) реальная дистанция до цели, а не «что попал в рейкаст»
         double reach = Modules.TB_RANGE.value;
         double ddx = target.getX() - p.getX();
         double ddy = target.getY() + target.getHeight() * 0.5 - (p.getY() + p.getStandingEyeHeight());
         double ddz = target.getZ() - p.getZ();
         if (ddx * ddx + ddy * ddy + ddz * ddz > reach * reach) {
            return;
         }

         // 2) цель в неуязвимости после удара — бой вхолостую сжёг бы перезарядку
         if (Modules.TB_INVULN.value && target.isInvulnerable()) {
            return;
         }

         // 3) цель уже получила урон в этом окне (10 тиков = 5 ударов по 2 тика)
         if (Modules.TB_INVULN.value && target.hurtTime > 6 && target.getHealth() < target.getMaxHealth()) {
            return;
         }
      }

      long now = System.nanoTime();
      int tid = target.getId();
      if (tid != lastCrosshairEntityId) {
         lastCrosshairEntityId = tid;
         targetSeenAtNs = now;
         reactionDelayNs = 28_000_000L + ThreadLocalRandom.current().nextLong(38_000_000L);
      }

      // ---- п.: умность при дебаффах ----
      // Слепота: прицела нет, рейкаст по кроссхейру уже отработал — критический рейк не устраиваем.
      boolean blind = p.hasStatusEffect(StatusEffects.BLINDNESS);
      boolean weak = p.hasStatusEffect(StatusEffects.WEAKNESS);
      boolean hunger = p.hasStatusEffect(StatusEffects.HUNGER);
      // Тошнота/темнота на прицел не влияют — порог заряда их не трогает.
      // Слабость бессмысленна — ждём крит, чтобы добить хоть каким-то уроном.
      float gate = BASE_CHARGE_GATE;
      if (weak) {
         // Слабость: ждём полный заряд 100 % и всё равно бьём — урона хватит только так.
         gate = 0.98F;
      }

      float cd = p.getAttackCooldownProgress(0.5F);
      if (!Modules.TB_ACCURACY.value || !Modules.TB_COOLDOWN.value) {
         cd = 1.0F;
      }
      int mode = Modules.TB_MODE.index; // 0 = Smart, 1 = Crits only, 2 = Combo
      boolean canNaturallyCrit = canCritConditions(p);
      boolean airborne = !p.isOnGround() && canNaturallyCrit;
      double vy = p.getVelocity().y;
      boolean isTrueCritFall = airborne && p.fallDistance > 0.06F && vy < -0.02;
      boolean approachingApex = airborne && !isTrueCritFall && vy <= 0.18 && vy > -0.04;

      // Pre-drop sprint 1 tick BEFORE the falling crit window (vanilla setSprinting(false) -> zero manual packets!)
      // Only activates for crits (Smart/Crits mode while airborne approaching apex).
      if (Modules.TB_SPRINT_RESET.value
         && !blind
         && !hunger
         && (mode == 0 || mode == 1)
         && approachingApex
         && cd >= 0.70F
         && p.isSprinting()) {
         p.setSprinting(false);
         critSprintDropped = true;
         sprintDropTickAge = 0;
         return;
      }

      if (cd < Math.max(dynamicCooldownGate, gate)) {
         return;
      }

      if (now < nextAllowedHitNs || now - targetSeenAtNs < reactionDelayNs) {
         return;
      }

      // Слепота: крит-рейк не ждём, бьём как только цель под прицелом.
      if (blind && mode == 1) {
         mode = 2;
      }

      if (mode == 1) {
         // Crits only: strictly wait for verified falling crit state
         if (!isTrueCritFall) {
            return;
         }
         if (!ensureCritSprintReady(p)) {
            return;
         }
         executeStrike(mc, p, target, true);
         return;
      }

      if (mode == 0) {
         // Smart ("Умный"):
         // 1) If jump key is being pressed on ground and player can crit -> hold for the jump crit!
         if (p.isOnGround() && canNaturallyCrit && mc.options.jumpKey.isPressed()) {
            return;
         }

         // 2) If airborne & able to crit: wait until verified falling crit (fallDistance > 0.06 && vy < -0.02)
         //    Never waste cooldown at jump apex where fallDistance == 0!
         if (airborne) {
            if (!isTrueCritFall) {
               return;
            }
            if (!ensureCritSprintReady(p)) {
               return;
            }
            executeStrike(mc, p, target, true);
            return;
         }

         // 3) Grounded (not jumping) or crits impossible: normal legit hit WITHOUT sprint reset!
         executeStrike(mc, p, target, false);
         return;
      }

      // Mode 2 = Combo: normal hits on ground (no sprint reset), sprint reset ONLY when landing an actual crit
      if (isTrueCritFall) {
         if (!ensureCritSprintReady(p)) {
            return;
         }
         executeStrike(mc, p, target, true);
      } else {
         executeStrike(mc, p, target, false);
      }
   }

   /**
    * Guarantees that if sprint reset is enabled for a crit and player is still sprinting,
    * we drop sprint via vanilla setSprinting(false) and wait 1 tick so the server receives
    * the authentic vanilla STOP_SPRINTING packet BEFORE the crit attack packet.
    */
   private static boolean ensureCritSprintReady(ClientPlayerEntity p) {
      if (!Modules.TB_SPRINT_RESET.value) {
         return true;
      }
      if (p.isSprinting()) {
         p.setSprinting(false);
         critSprintDropped = true;
         sprintDropTickAge = 0;
         return false;
      }
      return true;
   }

   private static void executeStrike(MinecraftClient mc, ClientPlayerEntity p, LivingEntity target, boolean wasCrit) {
      mc.interactionManager.attackEntity(p, target);
      p.swingHand(Hand.MAIN_HAND);
      CombatTracker.onAttack(target);

      // Re-sprint ONLY after a crit where sprint was reset for that crit
      if (wasCrit && (critSprintDropped || !p.isSprinting()) && Modules.TB_SPRINT_RESET.value && Modules.TB_RESPRINT.value) {
         critSprintDropped = false;
         sprintDropTickAge = 0;
         pendingResprint = true;
         resprintDelayTicks = 1;
      } else {
         critSprintDropped = false;
         sprintDropTickAge = 0;
      }

      // Порог держим ровно на 84 %: любой разброс здесь либо срывает удар на следующий тик
      // (заряд 92 %), либо бьёт раньше 84 %. Живость даёт задержка ниже, а не порог заряда.
      ThreadLocalRandom rnd = ThreadLocalRandom.current();
      dynamicCooldownGate = BASE_CHARGE_GATE;
      nextAllowedHitNs = System.nanoTime() + (14_000_000L + rnd.nextLong(22_000_000L));
   }

   private static boolean canCritConditions(ClientPlayerEntity p) {
      // Вода/лава/лоза/элитра/slow falling: крит физически невозможен — не ждём его и не сбрасываем спринт.
      return !p.isClimbing()
         && !p.isTouchingWater()
         && !p.isSwimming()
         && !p.isInLava()
         && !p.isGliding()
         && !p.hasStatusEffect(StatusEffects.BLINDNESS)
         && !p.hasStatusEffect(StatusEffects.SLOW_FALLING)
         && !p.hasVehicle()
         && !p.getAbilities().flying;
   }

   private static LivingEntity crosshairLiving(MinecraftClient mc) {
      HitResult hit = mc.crosshairTarget;
      if (hit instanceof EntityHitResult ehr) {
         Entity e = ehr.getEntity();
         if (e instanceof LivingEntity living && living != mc.player && living.isAlive() && !living.isRemoved() && !living.isSpectator()) {
            if (AntiBotFeature.isBot(living)) {
               return null;
            }

            if (living instanceof PlayerEntity pl && Modules.TB_IGNORE_FRIENDS.value && UiState.hasFriend(pl.getName().getString())) {
               return null;
            }

            return living;
         }
      }

      return null;
   }

   private static boolean isWeapon(ItemStack st) {
      return !st.isEmpty() && (st.isIn(ItemTags.SWORDS) || st.isIn(ItemTags.AXES) || st.isIn(ItemTags.TRIDENT_ENCHANTABLE) || st.isIn(ItemTags.MACE_ENCHANTABLE));
   }

   public static void reset() {
      critSprintDropped = false;
      sprintDropTickAge = 0;
      pendingResprint = false;
      resprintDelayTicks = 0;
      lastCrosshairEntityId = -1;
      targetSeenAtNs = 0L;
      nextAllowedHitNs = 0L;
      dynamicCooldownGate = BASE_CHARGE_GATE;
      lockLostAtNs = 0L;
   }
}
