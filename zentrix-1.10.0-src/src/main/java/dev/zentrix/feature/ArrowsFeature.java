package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Colors;
import dev.zentrix.ui.Draw;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.Theme;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public final class ArrowsFeature {
   private static final Identifier ICON_ARROW = Identifier.of("zentrix", "textures/gui/icons/arrow.png");
   private static final Map<Integer, ArrowState> STATES = new HashMap<>(24);
   private static final Set<Integer> SEEN = new HashSet<>(24);
   private static final String[] DIST_CACHE = new String[257];
   // Монохром: друзья отличаются светлым серебром, а не зелёным.
   private static final int FRIEND_COLOR = 0xFFC8C8C8;
   private static long lastNs = 0L;

   static {
      for (int i = 0; i < DIST_CACHE.length; i++) {
         DIST_CACHE[i] = i + "m";
      }
   }

   private ArrowsFeature() {
   }

   public static void clear() {
      STATES.clear();
   }

   public static void render(DrawContext ctx, float tickProgress) {
      if (PanicFeature.isActive() || !Modules.ARROWS.on()) {
         if (!STATES.isEmpty()) {
            STATES.clear();
         }
         return;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null || mc.options.hudHidden) {
         return;
      }

      List<AbstractClientPlayerEntity> players = mc.world.getPlayers();
      if (players.size() <= 1 && STATES.isEmpty()) {
         return;
      }

      long now = System.nanoTime();
      float dt = lastNs == 0L ? 0.016F : Math.min(0.05F, (now - lastNs) / 1.0E9F);
      lastNs = now;

      // Pre-compute exponential smoothing factors once per frame
      float kAngle = 1.0F - (float)Math.exp(-15.0F * dt);
      float kDist = 1.0F - (float)Math.exp(-12.0F * dt);
      float kFadeIn = 1.0F - (float)Math.exp(-11.0F * dt);
      float kFadeOut = 1.0F - (float)Math.exp(-14.0F * dt);

      float prevScale = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.origin(0.0F, 0.0F);
      float cx = mc.getWindow().getScaledWidth() * 0.5F;
      float cy = mc.getWindow().getScaledHeight() * 0.5F;
      float baseRadius = Modules.ARR_RADIUS.value;
      float arrowSize = 11.5F * Modules.ARR_SIZE.value;
      boolean showFriends = Modules.ARR_FRIENDS.value && !UiState.friends().isEmpty();
      boolean showDist = Modules.ARR_DISTANCE.value;
      double px = MathHelper.lerp(tickProgress, mc.player.lastRenderX, mc.player.getX());
      double pz = MathHelper.lerp(tickProgress, mc.player.lastRenderZ, mc.player.getZ());
      float playerYaw = MathHelper.lerpAngleDegrees(tickProgress, mc.player.lastYaw, mc.player.getYaw());
      float timeSec = now * 1.0E-9F;

      SEEN.clear();
      int count = players.size();
      for (int i = 0; i < count; i++) {
         PlayerEntity target = players.get(i);
         if (target != mc.player && !target.isRemoved() && target.isAlive() && !target.isSpectator() && !AntiBotFeature.isBot(target)) {
            double tx = MathHelper.lerp(tickProgress, target.lastRenderX, target.getX());
            double tz = MathHelper.lerp(tickProgress, target.lastRenderZ, target.getZ());
            double dx = tx - px;
            double dz = tz - pz;
            double distSq = dx * dx + dz * dz;
            if (distSq < 0.64) {
               continue;
            }
            double dist = Math.sqrt(distSq);

            int id = target.getId();
            SEEN.add(id);
            float worldYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
            float relDeg = MathHelper.wrapDegrees(worldYaw - playerYaw);
            boolean friend = showFriends && UiState.isFriend(target.getName().getString());

            ArrowState st = STATES.get(id);
            if (st == null) {
               st = new ArrowState(relDeg, (float)dist, friend);
               STATES.put(id, st);
            } else {
               st.angleDeg = lerpAngle(st.angleDeg, relDeg, kAngle);
               st.dist += ((float)dist - st.dist) * kDist;
               st.friend = friend;
            }

            st.alpha += (1.0F - st.alpha) * kFadeIn;
         }
      }

      Iterator<Map.Entry<Integer, ArrowState>> it = STATES.entrySet().iterator();
      while (it.hasNext()) {
         Map.Entry<Integer, ArrowState> entry = it.next();
         int id = entry.getKey();
         ArrowState st = entry.getValue();
         if (!SEEN.contains(id)) {
            st.alpha -= st.alpha * kFadeOut;
            if (st.alpha < 0.03F) {
               it.remove();
               continue;
            }
         }

         float closeness = Ease.clamp(1.0F - st.dist * 0.015625F, 0.0F, 1.0F);
         float pulse = MathHelper.sin(timeSec * 3.4F + id * 1.7F) * (1.4F + closeness * 1.1F);
         float rad = st.angleDeg * 0.017453292F;
         float sinR = MathHelper.sin(rad);
         float cosR = MathHelper.cos(rad);
         float r = baseRadius + pulse;
         float ax = cx + sinR * r;
         float ay = cy - cosR * r;

         int baseCol = st.friend ? FRIEND_COLOR : Theme.ACCENT_A;
         float alpha = Ease.clamp(st.alpha * (0.62F + 0.38F * closeness), 0.0F, 1.0F);

         Draw.iconRot(ICON_ARROW, ax, ay, arrowSize + 3.0F, 64, rad, Colors.scaleAlpha(baseCol, alpha * 0.24F));
         Draw.iconRot(ICON_ARROW, ax, ay, arrowSize, 64, rad, Colors.scaleAlpha(baseCol, alpha * 0.96F));

         if (showDist && st.alpha > 0.35F) {
            String dText = formatDist(st.dist);
            float lr = r + arrowSize * 0.82F + 4.0F;
            Draw.textCentered(dText, cx + sinR * lr, cy - cosR * lr - 4.0F, Colors.scaleAlpha(Theme.TEXT, alpha * 0.88F), false);
         }
      }

      Draw.setScale(prevScale);
   }

   private static float lerpAngle(float current, float target, float t) {
      return current + MathHelper.wrapDegrees(target - current) * t;
   }

   private static String formatDist(float meters) {
      int m = Math.round(meters);
      if (m >= 0 && m < DIST_CACHE.length) {
         return DIST_CACHE[m];
      }
      if (meters >= 1000.0F) {
         return (Math.round(meters * 0.01F) / 10.0F) + "km";
      }
      return m + "m";
   }

   private static final class ArrowState {
      float angleDeg;
      float dist;
      float alpha;
      boolean friend;

      ArrowState(float angleDeg, float dist, boolean friend) {
         this.angleDeg = angleDeg;
         this.dist = dist;
         this.alpha = 0.05F;
         this.friend = friend;
      }
   }
}
