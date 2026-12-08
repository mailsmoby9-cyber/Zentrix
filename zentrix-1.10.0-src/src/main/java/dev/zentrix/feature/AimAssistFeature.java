package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

/**
 * Ultra-legit, ultra-optimized AimAssist (v1.3.0):
 * - Target scan & line-of-sight raycasts throttled to ticks (zero per-frame entity scan overhead)
 * - Natural human reaction delay & smooth ramp-in on new target acquisition
 * - Exact mouse-sensitivity GCD quantization with residual sub-step accumulator
 * - Fitts-law velocity profile + organic micro-hand drift -> indistinguishable from skilled manual aim
 */
public final class AimAssistFeature {
   /** Дистанция работы: значение из настройки Range (по умолчанию 4.2 блока). */
   private static double range() {
      return Modules.AA_RANGE.value;
   }

   private static double rangeSq() {
      double r = range();
      return r * r;
   }
   // Зона удержания: внутри неё не дёргаем прицел вообще (п.4).
   private static final float YAW_DEADZONE_DEG = 2.2F;
   private static final float PITCH_DEADZONE_DEG = 3.0F;
   // Потолки шага за кадр (п.13, п.10: pitch = yaw / 3.2).
   private static final float MAX_STEP_YAW_DEG = 22.0F;
   private static final float MAX_STEP_PITCH_DEG = 7.0F;
   // За этой границей доворот не делаем: игрок явно смотрит не туда (п.19).
   private static final float BLIND_YAW_DEG = 65.0F;
   // Недовод: наводимся чуть-чуть мимо, чтобы движение было человеческим (п.16).
   private static final float UNDERSHOOT_DEG = 0.35F;
   // «Липкость» цели и гистерезис смены (п.7, п.8).
   private static final double STICKY_SCORE = 0.72;
   private static final long STICKY_LOCK_NS = 280_000_000L;
   // Заморозка после своей же атаки (п.12).
   private static final long ATTACK_FREEZE_NS = 100_000_000L;

   private static long lastFrameNs = 0L;
   private static int lockedTargetId = -1;
   private static LivingEntity cachedTarget = null;
   private static boolean cachedFeetVis = false;
   private static boolean cachedBodyVis = false;
   private static boolean cachedHeadVis = false;

   private static long targetAcquiredNs = 0L;
   private static long acquireReactionNs = 55_000_000L;
   private static double smoothedTargetY = Double.NaN;
   private static float intYaw = 0.0F;
   private static float prevErrYaw = 0.0F;
   private static float velYaw = 0.0F;
   private static float velPitch = 0.0F;
   private static float lastYaw = Float.NaN;
   private static float lastPitch = Float.NaN;
   private static double gcdRemYaw = 0.0;
   private static double gcdRemPitch = 0.0;
   private static double phase = 0.0;
   private static int holdFrames = 0;          // кадров в зоне удержания
   private static int counterYawTicks = 0;     // тиков игрок тянет против (п.11)
   private static float prevStepYaw = 0.0F;    // для ограничения рывка (п.14)
   private static int frameCounter = 0;        // пропуск 1 из 50 кадров (п.18)
   private static long freezeUntilNs = 0L;     // заморозка после атаки (п.12)
   private static long stickyUntilNs = 0L;     // удержание цели (п.8)

   private AimAssistFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AimAssistFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (PanicFeature.isActive() || !Modules.AIM_ASSIST.on() || mc.player == null || mc.world == null || mc.currentScreen != null) {
         reset();
         return;
      }

      ClientPlayerEntity player = mc.player;
      if (!player.isAlive() || player.isSpectator() || player.isUsingItem()
         || (Modules.AA_WEAPON_ONLY.value && !CombatExtrasFeature.isWeapon(player.getMainHandStack()))) {
         cachedTarget = null;
         return;
      }

      double eyeX = player.getX();
      double eyeY = player.getY() + player.getStandingEyeHeight();
      double eyeZ = player.getZ();
      Vec3d look = player.getRotationVec(1.0F);
      LivingEntity picked = pickTarget(mc, player, eyeX, eyeY, eyeZ, look.x, look.y, look.z);
      cachedTarget = picked;

      if (picked != null) {
         double tx = picked.getX();
         double ty = picked.getY();
         double tz = picked.getZ();
         float h = Math.max(0.45F, picked.getHeight());
         cachedBodyVis = hasLineOfSight(mc, player, eyeX, eyeY, eyeZ, tx, ty + h * 0.54, tz);
         if (cachedBodyVis) {
            // Body is visible: feet/head can only matter when the body ray is blocked,
            // so skip those two raycasts entirely on the common path.
            cachedFeetVis = true;
            cachedHeadVis = true;
         } else {
            cachedFeetVis = hasLineOfSight(mc, player, eyeX, eyeY, eyeZ, tx, ty + h * 0.22, tz);
            cachedHeadVis = cachedFeetVis
               && hasLineOfSight(mc, player, eyeX, eyeY, eyeZ, tx, ty + Math.min(h * 0.84, picked.getEyeHeight(picked.getPose()) - 0.04), tz);
         }

         if (picked.getId() != lockedTargetId) {
            boolean relockSoon = System.nanoTime() < stickyUntilNs && lockedTargetId != -1;
            lockedTargetId = picked.getId();
            stickyUntilNs = System.nanoTime() + STICKY_LOCK_NS;
            targetAcquiredNs = System.nanoTime();
            // п.20: реакция зависит от угла — по цели сбоку «замечаем» дольше.
            double aDx = picked.getX() - eyeX;
            double aDz = picked.getZ() - eyeZ;
            double aDy = picked.getY() + picked.getHeight() * 0.54 - eyeY;
            double aLen = Math.sqrt(aDx * aDx + aDy * aDy + aDz * aDz);
            double aCos = aLen < 1.0E-4 ? 1.0 : (aDx * look.x + aDy * look.y + aDz * look.z) / aLen;
            double angleDeg = Math.toDegrees(Math.acos(MathHelper.clamp(aCos, -1.0, 1.0)));
            long reactMs = (long)MathHelper.clamp(120.0 + angleDeg * 8.0, 120.0, 260.0);
            acquireReactionNs = reactMs * 1_000_000L + ThreadLocalRandom.current().nextLong(18_000_000L);
            holdFrames = 0;
            counterYawTicks = 0;
            prevStepYaw = 0.0F;
            smoothedTargetY = Double.NaN;
            intYaw = 0.0F;
            prevErrYaw = 0.0F;
            velPitch *= 0.25F;
            gcdRemYaw = 0.0;
            gcdRemPitch = 0.0;
         }
      } else {
         // п.8: цель пропала из кадра, но 280 мс держим за ней «фокус» — иначе прицел скачет.
         if (System.nanoTime() > stickyUntilNs) {
            lockedTargetId = -1;
            smoothedTargetY = Double.NaN;
         }
      }
   }

   /** Пинг до сервера в мс (0, если недоступен). Нужен для компенсации запаздывания (п.2). */
   private static int pingMs(MinecraftClient mc) {
      try {
         if (mc.getNetworkHandler() == null || mc.player == null) {
            return 0;
         }
         var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
         return entry == null ? 0 : Math.max(0, Math.min(250, entry.getLatency()));
      } catch (Throwable ignored) {
         return 0;
      }
   }

   private static void reset() {
      lockedTargetId = -1;
      cachedTarget = null;
      cachedFeetVis = false;
      cachedBodyVis = false;
      cachedHeadVis = false;
      smoothedTargetY = Double.NaN;
      intYaw = 0.0F;
      prevErrYaw = 0.0F;
      velPitch = 0.0F;
      velYaw = 0.0F;
      lastPitch = Float.NaN;
      lastYaw = Float.NaN;
      gcdRemYaw = 0.0;
      gcdRemPitch = 0.0;
      lastFrameNs = 0L;
      holdFrames = 0;
      counterYawTicks = 0;
      prevStepYaw = 0.0F;
      freezeUntilNs = 0L;
      stickyUntilNs = 0L;
   }

   public static void onFrame(MinecraftClient mc) {
      if (mc == null || PanicFeature.isActive() || !Modules.AIM_ASSIST.on() || mc.player == null || mc.world == null || mc.currentScreen != null) {
         lastFrameNs = 0L;
         return;
      }

      ClientPlayerEntity player = mc.player;
      LivingEntity target = cachedTarget;
      if (target == null || !target.isAlive() || target.isRemoved() || !player.isAlive() || player.isSpectator() || player.isUsingItem()) {
         dampen();
         lastFrameNs = System.nanoTime();
         return;
      }

      if (!cachedFeetVis && !cachedBodyVis && !cachedHeadVis) {
         dampen();
         lastFrameNs = System.nanoTime();
         return;
      }

      // п.9: не помогаем, когда нам сбивают прицел отдачей, когда мы блокируем и когда цель неуязвима.
      if (player.hurtTime > 6 || player.isBlocking() || target.isInvulnerable()) {
         dampen();
         lastFrameNs = System.nanoTime();
         return;
      }

      // п.12: 100 мс после собственного удара прицел не двигаем — иначе вторая атака промахивается.
      if (player.handSwinging && player.handSwingTicks <= 2) {
         freezeUntilNs = System.nanoTime() + ATTACK_FREEZE_NS;
      }
      if (System.nanoTime() < freezeUntilNs) {
         return;
      }

      long now = System.nanoTime();
      if (lastFrameNs == 0L) {
         lastFrameNs = now;
         lastYaw = player.getYaw();
         lastPitch = player.getPitch();
         return;
      }

      float dt = Math.min(0.05F, Math.max(0.001F, (float)(now - lastFrameNs) / 1.0E9F));
      lastFrameNs = now;

      // Natural human reaction window + gentle 140ms ramp-in after spotting a new target
      long elapsedSinceAcquire = now - targetAcquiredNs;
      if (elapsedSinceAcquire < acquireReactionNs) {
         lastYaw = player.getYaw();
         lastPitch = player.getPitch();
         return;
      }
      float rampIn = MathHelper.clamp((float)(elapsedSinceAcquire - acquireReactionNs) / 140_000_000.0F, 0.15F, 1.0F);

      phase += dt * 2.4;
      float curYaw = player.getYaw();
      float curPitch = player.getPitch();
      float userTurnYaw = Float.isNaN(lastYaw) ? 0.0F : MathHelper.wrapDegrees(curYaw - lastYaw);
      float userTurnPitch = Float.isNaN(lastPitch) ? 0.0F : curPitch - lastPitch;
      lastYaw = curYaw;
      lastPitch = curPitch;

      float pt = mc.getRenderTickCounter().getTickProgress(false);
      double eyeX = MathHelper.lerp(pt, player.lastX, player.getX());
      double eyeY = MathHelper.lerp(pt, player.lastY, player.getY()) + player.getStandingEyeHeight();
      double eyeZ = MathHelper.lerp(pt, player.lastZ, player.getZ());

      double tx = MathHelper.lerp(pt, target.lastX, target.getX());
      double ty = MathHelper.lerp(pt, target.lastY, target.getY());
      double tz = MathHelper.lerp(pt, target.lastZ, target.getZ());
      Vec3d vel = target.getVelocity();

      double dxCenter = tx - eyeX;
      double dzCenter = tz - eyeZ;
      double horizSq = dxCenter * dxCenter + dzCenter * dzCenter;
      if (horizSq < 0.008 || horizSq > rangeSq() * 1.25) {
         dampen();
         return;
      }
      double horiz = Math.sqrt(horizSq);

      // п.1: упреждение растёт с дистанцией (0.5–3.0 тика) — иначе на 30 блоках всегда отстаём.
      // п.2: плюс компенсация пинга — за ping/2 цель успевает уехать на vel * (ping/2).
      double leadTicks = MathHelper.clamp(horiz / 4.2, 0.5, 3.0);
      int ping = pingMs(mc);
      double leadSeconds = leadTicks / 20.0 + Math.min(ping, 250) / 2000.0;
      tx += vel.x * leadSeconds;
      tz += vel.z * leadSeconds;
      ty += vel.y * leadSeconds * 0.35;
      dxCenter = tx - eyeX;
      dzCenter = tz - eyeZ;

      // Цель — центр реального хитбокса (getBoundingBox), туда же, куда попадает ванильный удар.
      Box bb = target.getBoundingBox();
      double centerY = (bb.minY + bb.maxY) * 0.5;
      // п.3: держимся на 0.02 внутрь хитбокса, чтобы край не «соскальзывал».
      double minBoxY = bb.minY + 0.02;
      double maxBoxY = bb.maxY - 0.02;
      double clampedPitchRad = Math.toRadians(MathHelper.clamp(-curPitch, -82.0F, 82.0F));
      double rayY = eyeY + horiz * Math.tan(clampedPitchRad);
      boolean pitchInHitbox = rayY >= minBoxY && rayY <= maxBoxY;
      double desiredY = MathHelper.clamp(centerY, minBoxY + 0.02, maxBoxY - 0.02);

      if (Double.isNaN(smoothedTargetY)) {
         smoothedTargetY = desiredY;
      } else {
         smoothedTargetY += (desiredY - smoothedTargetY) * Math.min(1.0, dt * 4.8);
      }

      float centerYaw = (float)(Math.toDegrees(Math.atan2(dzCenter, dxCenter)) - 90.0);
      // ровно в центр: без смещения вбок и без человеческого «дрожания» — иначе промах по краю
      float errYaw = MathHelper.wrapDegrees(centerYaw - curYaw);
      // п.19: если цель почти за спиной, доворот бесполезен и выглядит как чит — не трогаем.
      if (Math.abs(errYaw) > BLIND_YAW_DEG) {
         dampen();
         return;
      }
      float desiredPitch = (float)(-Math.toDegrees(Math.atan2(smoothedTargetY - eyeY, horiz)));
      float errPitch = MathHelper.clamp(desiredPitch, -88.0F, 88.0F) - curPitch;
      if (pitchInHitbox && cachedBodyVis) {
         errPitch = 0.0F;
      }
      // «Vertical zone»: выключено — вертикаль не трогаем вообще (только горизонт).
      if (!Modules.AA_VERTICAL.value) {
         errPitch = 0.0F;
      }

      // п.11: если игрок сам тянет мышь в ту же сторону — подмешиваемся, если против — отпускаем.
      if (Math.abs(userTurnYaw) > 0.6F && Math.signum(userTurnYaw) != Math.signum(errYaw)) {
         counterYawTicks = Math.min(4, counterYawTicks + 1);
      } else if (Math.abs(userTurnYaw) > 0.6F) {
         counterYawTicks = Math.max(0, counterYawTicks - 1);
      }
      boolean fightingYaw = (counterYawTicks >= 2 && Math.abs(userTurnYaw) > 1.0F)
         || (Math.abs(userTurnYaw) > 2.5F && Math.signum(userTurnYaw) != Math.signum(errYaw));
      boolean fightingPitch = Math.abs(userTurnPitch) > 1.4F && Math.signum(userTurnPitch) != Math.signum(errPitch);

      float speedNorm = MathHelper.clamp((Modules.AA_SPEED.value - 1.0F) / 149.0F, 0.0F, 1.0F);
      boolean snapMode = Modules.AA_SPEED.value >= 40.0F;
      float smoothNorm = (Modules.AA_SMOOTHNESS.value - 1.0F) / 9.0F;
      // «Smart»: выключено — работаем как чистый ПИД без человеческой модуляции
      // (органический множитель и микро-джиттер отключаются).
      boolean smart = Modules.AA_SMART.value;
      float organicFactor = smart ? (0.86F + 0.14F * (float)Math.sin(phase * 1.13)) * rampIn : 1.0F;
      float nearEase = MathHelper.clamp(Math.abs(errYaw) / 7.5F, 0.28F, 1.0F);

      float stepYaw = 0.0F;
      if (snapMode) {
         // 40–150x: мгновенная наводка в центр хитбокса, без инерции и торможения
         stepYaw = errYaw;
         intYaw = 0.0F;
         velYaw = 0.0F;
      } else if (fightingYaw || Math.abs(errYaw) < YAW_DEADZONE_DEG) {
         holdFrames++;
         intYaw *= 0.70F;
         velYaw *= Math.max(0.0F, 1.0F - dt * 16.0F);
      } else {
         float kpYaw = MathHelper.lerp(speedNorm, 4.0F, 10.8F) * MathHelper.lerp(smoothNorm, 1.08F, 0.50F) * organicFactor * nearEase;
         float kiYaw = MathHelper.lerp(smoothNorm, 0.22F, 0.08F);
         float kdYaw = MathHelper.lerp(smoothNorm, 0.05F, 0.15F);
         intYaw = MathHelper.clamp(intYaw + errYaw * dt, -3.5F, 3.5F);
         float dYaw = MathHelper.clamp((errYaw - prevErrYaw) / dt, -140.0F, 140.0F);
         prevErrYaw = errYaw;
         float maxYawDegPerSec = MathHelper.lerp(speedNorm, 95.0F, 620.0F) * organicFactor;
         float cmdYaw = MathHelper.clamp(kpYaw * errYaw + kiYaw * intYaw + kdYaw * dYaw, -maxYawDegPerSec, maxYawDegPerSec);
         float blendYaw = 1.0F - (float)Math.exp(-MathHelper.lerp(smoothNorm, 18.0F, 5.8F) * dt);
         velYaw += (cmdYaw - velYaw) * blendYaw;
         stepYaw = velYaw * dt;
         if (Math.abs(stepYaw) > Math.abs(errYaw)) {
            stepYaw = errYaw;
         }
      }

      float stepPitch = 0.0F;
      if (snapMode) {
         stepPitch = errPitch;
         velPitch = 0.0F;
      } else if (fightingPitch || Math.abs(errPitch) < PITCH_DEADZONE_DEG) {
         velPitch *= Math.max(0.0F, 1.0F - dt * 14.0F);
      } else {
         float closeDamp = MathHelper.clamp((float)((horiz - 0.35) / 1.15), 0.22F, 1.0F) * rampIn;
         float kpPitch = MathHelper.lerp(speedNorm, 2.3F, 5.5F) * MathHelper.lerp(smoothNorm, 1.0F, 0.50F) * closeDamp;
         float maxPitchDegPerSec = MathHelper.lerp(speedNorm, 34.0F, 170.0F) * closeDamp;
         float cmdPitch = MathHelper.clamp(kpPitch * errPitch, -maxPitchDegPerSec, maxPitchDegPerSec);
         float blendPitch = 1.0F - (float)Math.exp(-MathHelper.lerp(smoothNorm, 10.5F, 4.2F) * dt);
         velPitch += (cmdPitch - velPitch) * blendPitch;
         stepPitch = velPitch * dt;
         if (Math.abs(stepPitch) > Math.abs(errPitch)) {
            stepPitch = errPitch;
         }
      }

      // п.16: недовод — целимся чуть мимо центра, как живая рука.
      float underYaw = Math.abs(errYaw) > UNDERSHOOT_DEG * 3.0F ? UNDERSHOOT_DEG * Math.signum(errYaw) : 0.0F;
      stepYaw -= underYaw;

      // п.15: джиттер ±10 %, чтобы движение не было математически идеальным.
      float jitter = smart
         ? 1.0F + (float)Math.sin(phase * 3.7) * 0.06F + (float)Math.sin(phase * 11.3) * 0.04F
         : 1.0F;
      stepYaw *= jitter;
      stepPitch *= 1.0F + (float)Math.sin(phase * 4.3 + 1.1) * 0.06F;

      // п.13: жёсткие потолки шага за кадр; п.10: pitch не более yaw/3.2.
      stepYaw = MathHelper.clamp(stepYaw, -MAX_STEP_YAW_DEG, MAX_STEP_YAW_DEG);
      float pitchCap = Math.min(MAX_STEP_PITCH_DEG, Math.max(1.0F, Math.abs(stepYaw)) / 3.2F + 0.6F);
      stepPitch = MathHelper.clamp(stepPitch, -pitchCap, pitchCap);

      // п.14: рывок не более 1.5x от предыдущего шага — без «телепорта» прицела.
      stepYaw = MathHelper.clamp(stepYaw, prevStepYaw - 1.5F * Math.max(0.5F, Math.abs(prevStepYaw)),
         prevStepYaw + 1.5F * Math.max(0.5F, Math.abs(prevStepYaw)));
      prevStepYaw = stepYaw;

      // п.17/п.18: раз в 50 кадров шаг проседает — микро-пауза живой руки.
      frameCounter++;
      if (frameCounter % 50 == 0) {
         stepYaw *= 0.4F;
         stepPitch *= 0.4F;
      }

      // Exact mouse-sensitivity GCD quantization with sub-pixel residual accumulation
      double sens = (Double)mc.options.getMouseSensitivity().getValue();
      double f = sens * 0.6 + 0.2;
      double gcd = f * f * f * 1.2;
      if (gcd < 1.0E-6) {
         return;
      }

      double wantYaw = stepYaw + gcdRemYaw;
      double wantPitch = stepPitch + gcdRemPitch;
      long ticksX = Math.round(wantYaw / gcd);
      long ticksY = Math.round(wantPitch / gcd);
      double appliedYaw = ticksX * gcd;
      double appliedPitch = ticksY * gcd;
      gcdRemYaw = MathHelper.clamp(wantYaw - appliedYaw, -gcd, gcd);
      gcdRemPitch = MathHelper.clamp(wantPitch - appliedPitch, -gcd, gcd);

      if (ticksX == 0L && ticksY == 0L) {
         return;
      }

      // changeLookDirection multiplies by 0.15 -> passing applied / 0.15 yields exact mouse-pixel steps
      player.changeLookDirection(appliedYaw / 0.15, appliedPitch / 0.15);
      lastYaw = player.getYaw();
      lastPitch = player.getPitch();
   }

   private static void dampen() {
      velYaw *= 0.6F;
      velPitch *= 0.5F;
      intYaw *= 0.5F;
      gcdRemYaw *= 0.5;
      gcdRemPitch *= 0.5;
   }

   private static boolean hasLineOfSight(MinecraftClient mc, ClientPlayerEntity player, double x0, double y0, double z0, double x1, double y1, double z1) {
      BlockHitResult hit = mc.world.raycast(new RaycastContext(new Vec3d(x0, y0, z0), new Vec3d(x1, y1, z1), ShapeType.COLLIDER, FluidHandling.NONE, player));
      return hit.getType() == Type.MISS;
   }

   private static LivingEntity pickTarget(
      MinecraftClient mc, ClientPlayerEntity player, double eyeX, double eyeY, double eyeZ, double lookX, double lookY, double lookZ
   ) {
      LivingEntity best = null;
      double bestScore = Double.MAX_VALUE;
      LivingEntity recent = CombatTracker.active(mc, 3_500_000_000L);
      double fovDeg = MathHelper.clamp(Modules.AA_FOV.value, 1.0, 360.0);
      double maxHalfAngleDeg = fovDeg * 0.5;
      int priority = Modules.AA_PRIORITY.index; // 0 = Crosshair, 1 = Low HP, 2 = Single

      if (priority == 2 && lockedTargetId != -1) {
         Entity locked = mc.world.getEntityById(lockedTargetId);
         if (locked instanceof LivingEntity living && isValidCandidate(player, living, recent)) {
            double dx = living.getX() - eyeX;
            double dy = living.getY() + living.getHeight() * 0.54 - eyeY;
            double dz = living.getZ() - eyeZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq >= 0.04 && distSq <= rangeSq() * 1.15) {
               double dist = Math.sqrt(distSq);
               double cos = (dx * lookX + dy * lookY + dz * lookZ) / dist;
               double angleDeg = Math.toDegrees(Math.acos(MathHelper.clamp(cos, -1.0, 1.0)));
               if ((fovDeg >= 359.5 || angleDeg <= maxHalfAngleDeg * 1.15) && player.canSee(living)) {
                  return living;
               }
            }
         }
      }

      for (Entity e : mc.world.getEntities()) {
         if (e instanceof LivingEntity living && !AntiBotFeature.isBot(living) && isValidCandidate(player, living, recent)) {
            double dx = living.getX() - eyeX;
            double dy = living.getY() + living.getHeight() * 0.54 - eyeY;
            double dz = living.getZ() - eyeZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (!(distSq < 0.04) && !(distSq > rangeSq())) {
               double dist = Math.sqrt(distSq);
               double cos = (dx * lookX + dy * lookY + dz * lookZ) / dist;
               double angleDeg = Math.toDegrees(Math.acos(MathHelper.clamp(cos, -1.0, 1.0)));
               if (!(fovDeg < 359.5) || !(angleDeg > maxHalfAngleDeg)) {
                  double score;
                  if (priority == 1) {
                     double hp = Math.max(0.0, living.getHealth() + living.getAbsorptionAmount());
                     double maxHp = Math.max(1.0, living.getMaxHealth());
                     // п.6: угол * дистанция * «добиваемость» — добиваем раненых охотнее.
                     score = angleDeg * (1.0 + dist / 6.0) * (1.0 + (1.0 - hp / maxHp) * 0.6) + hp * 0.6;
                  } else {
                     // п.7: гистерезис 0.72 — текущую цель меняем только при явно лучшей.
                     double sticky = living.getId() == lockedTargetId ? STICKY_SCORE : 1.0;
                     double maxHp = Math.max(1.0, living.getMaxHealth());
                     double hp = Math.max(0.0, living.getHealth());
                     score = (angleDeg * (1.0 + dist / 6.0) * (1.0 + (1.0 - hp / maxHp) * 0.6)) * sticky
                        + dist * 0.9;
                  }

                  // Raycast only when this candidate could actually become the new best,
                  // instead of paying player.canSee() for every entity in range.
                  if (score < bestScore && player.canSee(living)) {
                     bestScore = score;
                     best = living;
                  }
               }
            }
         }
      }

      return best;
   }

   private static boolean isValidCandidate(ClientPlayerEntity player, LivingEntity living, LivingEntity recent) {
      if (living == player || !living.isAlive() || living.isRemoved() || living.isSpectator() || living.isInvulnerable()) {
         return false;
      }

      if (living instanceof PlayerEntity p) {
         return !p.isCreative() && (!Modules.AA_IGNORE_FRIENDS.value || !UiState.hasFriend(p.getName().getString()));
      }

      return living == recent;
   }
}
