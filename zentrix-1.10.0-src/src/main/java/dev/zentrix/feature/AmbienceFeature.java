package dev.zentrix.feature;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuBuffer.MappedView;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.zentrix.core.Modules;
import dev.zentrix.mixin.RenderPipelinesAccessor;
import dev.zentrix.ui.Theme;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ambience: living atmosphere for the overworld.
 *
 * <p>Three layers, each switchable on its own:
 * <ul>
 *    <li>Gradient sky tint - re-colours the vanilla zenith and horizon colours, so the sky keeps
 *        its native smooth top-to-bottom blend but follows the selected preset.</li>
 *    <li>Ambient motes - soft billboard particles floating around the player (orbs, hearts,
 *        snowflakes, sparks) rendered through the native 1.21.11 Blaze3D pipeline.</li>
 *    <li>Celestial tweaks - sun/moon size multiplier and star brightness, applied to vanilla.</li>
 * </ul>
 *
 * <p>Everything is allocation free per frame and disabled instantly by the Panic key.
 */
public final class AmbienceFeature {
   private static final Logger LOGGER = LoggerFactory.getLogger("zentrix");
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector4f FOG_TMP = new Vector4f();
   private static final Vector3f MODEL_OFFSET = new Vector3f();
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int N_RING = 10;
   private static final float[] C10 = new float[N_RING + 1];
   private static final float[] S10 = new float[N_RING + 1];
   private static final int MAX_MOTES = 240;
   private static final Mote[] POOL = new Mote[MAX_MOTES];
   private static final float[] TMP = new float[3];
   private static final float[] MOTE_RGB = new float[3];
   private static int nextSlot;
   private static int aliveCount;
   private static RenderPipeline motePipeline;
   private static MappableRingBuffer vertexBuffer;
   private static boolean broken;
   private static boolean initialized;
   private static BufferBuilder buf;
   private static Matrix4fc pose;
   private static boolean hasVerts;
   private static long lastFrameNs;
   private static float bRx;
   private static float bRz;
   private static float bUx;
   private static float bUy;
   private static float bUz;

   private AmbienceFeature() {
   }

   public static void init() {
      if (!initialized) {
         initialized = true;
         ClientTickEvents.END_CLIENT_TICK.register(AmbienceFeature::onTick);
         WorldRenderEvents.END_MAIN.register(AmbienceFeature::onWorldRender);
         ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> close());
      }
   }

   /** Сбрасывает аварийный флаг, чтобы частицы ожили после исправления или переключения модуля. */
   public static void revive() {
      broken = false;
   }

   public static void close() {
      if (vertexBuffer != null) {
         vertexBuffer.close();
         vertexBuffer = null;
      }

      clear();
   }

   public static void clear() {
      aliveCount = 0;

      for (int i = 0; i < MAX_MOTES; i++) {
         POOL[i].alive = false;
      }
   }

   public static boolean skyActive() {
      MinecraftClient mc = MinecraftClient.getInstance();
      // в дождь и грозу ванильное небо уже серое: тинт поверх давал грязный оттенок
      boolean stormy = mc != null && mc.world != null
         && (mc.world.isRaining() || mc.world.isThundering());
      return !PanicFeature.isActive() && Modules.AMBIENCE.on()
         && overworld() && !stormy && Modules.AMB_SKY.value > 0.001F;
   }

   /** Ambience задуман для Верхнего мира: в Аду/Энде небо и частицы не трогаем. */
   public static boolean overworld() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc != null && mc.world != null && mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD;
   }

   public static boolean motesActive() {
      return !PanicFeature.isActive() && Modules.AMBIENCE.on() && !broken
         && overworld() && Math.round(Modules.AMB_MOTES.value) > 0;
   }

   public static boolean enabled() {
      return !PanicFeature.isActive() && Modules.AMBIENCE.on();
   }

   // ------------------------------------------------------------------ palette

   private static float dayFactor() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null) {
         return 1.0F;
      }

      double t = (double)(mc.world.getTimeOfDay() % 24000L) / 24000.0;
      return (float)(0.5 + 0.5 * Math.cos((t - 0.25) * Math.PI * 2.0));
   }

   /**
    * Returns {zenith, middle, horizon} packed RGB for the selected preset.
    * Preset 0 follows the active accent palette and drifts between day and night colours.
    */
   private static void presetRgb(int preset, float[] out) {
      switch (preset) {
         case 1 -> {
            out[0] = 0x2E2A6B;
            out[1] = 0xC85A32;
            out[2] = 0xFFC46B;
         }
         case 2 -> {
            out[0] = 0x0B1022;
            out[1] = 0x243B6B;
            out[2] = 0x4C7FB5;
         }
         case 3 -> {
            out[0] = 0x0A0716;
            out[1] = 0x1E1440;
            out[2] = 0x3A2A6B;
         }
         case 4 -> {
            out[0] = 0x04121A;
            out[1] = 0x0E4C4A;
            out[2] = 0x2FBF8F;
         }
         case 5 -> {
            out[0] = 0x14060C;
            out[1] = 0x4C0F22;
            out[2] = 0xC8304E;
         }
         default -> {
            float day = dayFactor();
            int accent = Theme.ACCENT_A & 0xFFFFFF;
            float zr = MathHelper.lerp(day, 0.02F, cr(accent) * 0.5F + 0.3F);
            float zg = MathHelper.lerp(day, 0.03F, cg(accent) * 0.5F + 0.36F);
            float zb = MathHelper.lerp(day, 0.11F, cb(accent) * 0.5F + 0.55F);
            float mr = MathHelper.lerp(day, 0.09F, 0.56F);
            float mg = MathHelper.lerp(day, 0.14F, 0.77F);
            float mb = MathHelper.lerp(day, 0.30F, 0.94F);
            float hr = MathHelper.lerp(day, 0.20F, 0.87F);
            float hg = MathHelper.lerp(day, 0.30F, 0.95F);
            float hb = MathHelper.lerp(day, 0.52F, 1.0F);
            out[0] = pack(zr, zg, zb);
            out[1] = pack(mr, mg, mb);
            out[2] = pack(hr, hg, hb);
         }
      }
   }

   private static int pack(float r, float g, float b) {
      int ri = (int)(MathHelper.clamp(r, 0.0F, 1.0F) * 255.0F) & 255;
      int gi = (int)(MathHelper.clamp(g, 0.0F, 1.0F) * 255.0F) & 255;
      int bi = (int)(MathHelper.clamp(b, 0.0F, 1.0F) * 255.0F) & 255;
      return ri << 16 | gi << 8 | bi;
   }

   private static float cr(int rgb) {
      return (rgb >> 16 & 255) / 255.0F;
   }

   private static float cg(int rgb) {
      return (rgb >> 8 & 255) / 255.0F;
   }

   private static float cb(int rgb) {
      return (rgb & 255) / 255.0F;
   }

   private static int mixRgb(int base, int target, float t) {
      float br = cr(base);
      float bg = cg(base);
      float bb = cb(base);
      return pack(br + (cr(target) - br) * t, bg + (cg(target) - bg) * t, bb + (cb(target) - bb) * t);
   }

   private static float strength() {
      return MathHelper.clamp(Modules.AMB_SKY.value, 0.0F, 1.0F);
   }

   // ------------------------------------------------------------------ sky hooks

   /** Re-colours the vanilla zenith colour so the sky keeps its native vertical gradient. */
   public static int tintSkyColor(int vanilla) {
      if (!skyActive()) {
         return vanilla;
      }

      presetRgb(Modules.AMB_PRESET.index, TMP);
      return mixRgb(vanilla, (int)TMP[0], strength() * 0.88F);
   }

   /** Re-colours the horizon glow band (sunrise / sunset colour). */
   public static int tintSunsetColor(int vanilla) {
      if (!skyActive()) {
         return vanilla;
      }

      presetRgb(Modules.AMB_PRESET.index, TMP);
      return mixRgb(vanilla, (int)TMP[2], strength() * 0.8F);
   }

   /** Scales the vanilla star brightness (0 hides them completely). */
   public static float starBrightness(float vanilla) {
      if (!enabled()) {
         return vanilla;
      }

      return MathHelper.clamp(vanilla * (Modules.AMB_STARS.value / 100.0F), 0.0F, 4.0F);
   }

   /** Multiplier applied to the vanilla sun / moon quad scale. */
   public static float celestialScale() {
      if (!enabled()) {
         return 1.0F;
      }

      return MathHelper.clamp(Modules.AMB_SUN.value, 0.5F, 2.5F);
   }

   /**
    * Fog receives the horizon colour so the distance blends into the sky.
    *
    * <p>Дальность тоже должна жить, а не только небо: раньше окно тумана было привязано к
    * яркости неба (strength * 0.55), поэтому на низкой интенсивности далёкий план оставался
    * ванильным. Теперь окно считается от границы радиуса частиц и не уходит ниже 0.35:
    * далёкие чанки всё равно подкрашиваются пресетом, но у горизонта остаётся ванильный градиент
    * (сила подмеса плавно падает с 1.0 на границе радиуса до 0.35 на 1.75 радиуса).
    */
   public static Vector4f tintFog(Vector4f original, float dist) {
      if (original == null || !skyActive()) {
         return original;
      }

      Theme.sync();
      presetRgb(Modules.AMB_PRESET.index, TMP);
      float radius = Math.max(8.0F, Modules.AMB_RADIUS.value);
      float edge = MathHelper.clamp(1.0F - (dist - radius) / (radius * 0.75F), 0.0F, 1.0F);
      float far = 0.35F + 0.65F * edge;
      float t = MathHelper.clamp((0.35F + 0.65F * strength()) * far, 0.0F, 0.9F);
      // переиспользуем буфер вместо new Vector4f на каждый кадр
      FOG_TMP.set(
         original.x + (cr((int)TMP[2]) - original.x) * t,
         original.y + (cg((int)TMP[2]) - original.y) * t,
         original.z + (cb((int)TMP[2]) - original.z) * t,
         original.w
      );
      return FOG_TMP;
   }

   // ------------------------------------------------------------------ motes

   private static RenderPipeline motePipeline() {
      if (motePipeline == null) {
         motePipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(new Snippet[]{RenderPipelinesAccessor.zentrix$positionColorSnippet()})
               .withLocation(Identifier.of("zentrix", "pipeline/ambience_motes"))
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .withBlend(BlendFunction.TRANSLUCENT)
               .build()
         );
      }

      return motePipeline;
   }

   private static void onTick(MinecraftClient mc) {
      if (!motesActive() || mc.world == null || mc.player == null) {
         // модуль выключили или сменили измерение — гасим пул, иначе при включении
         // частицы появляются рывком на старых местах
         if (aliveCount > 0) {
            clear();
         }
         return;
      }

      // Палитра нужна только когда реально рисуем частицы — раньше пересчитывалась каждый тик.
      Theme.sync();
      int target = Math.min(MAX_MOTES, Math.round(Modules.AMB_MOTES.value));
      float radius = Modules.AMB_RADIUS.value;
      float sizeScale = Modules.AMB_MOTE_SIZE.value;
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      int guard = 0;

      while (aliveCount < target && guard++ < MAX_MOTES) {
         Mote m = acquire();
         if (m == null) {
            break;
         }
         float ang = rng.nextFloat() * 6.2831855F;
         float dist = MathHelper.sqrt((float)rng.nextDouble()) * radius;
         // привязка к камере: частицы не уезжают из кадра при обзоре от третьего лица
         double cx = mc.player.getX();
         double cz = mc.player.getZ();
         net.minecraft.client.render.Camera cam0 = mc.gameRenderer == null ? null : mc.gameRenderer.getCamera();
         if (cam0 != null && cam0.isReady()) {
            Vec3d cp = cam0.getCameraPos();
            cx = cp.x;
            cz = cp.z;
         }
         m.x = cx + MathHelper.cos(ang) * dist;
         m.z = cz + MathHelper.sin(ang) * dist;
         // высота в тех же пределах, что и горизонтальный радиус: не улетают под ноги и не висят над головой
         m.y = mc.player.getY() + rng.nextDouble(-radius * 0.35, radius * 0.65);
         m.vx = rng.nextDouble(-0.012, 0.012);
         m.vy = rng.nextDouble(0.004, 0.022);
         m.vz = rng.nextDouble(-0.012, 0.012);
         m.age = 0.0F;
         m.maxAge = (float)rng.nextDouble(4.5, 9.5);
         m.size = 0.075F * sizeScale * (float)rng.nextDouble(0.8, 1.4);
         m.spin = rng.nextFloat() * 6.2831855F;
      }

      // держим ровно тот радиус, в котором создаём (было в 4 раза больше => «пусто рядом, густо далеко»)
      float keep = radius * radius;

      for (int i = 0; i < MAX_MOTES; i++) {
         Mote m = POOL[i];
         if (m.alive && mc.player.squaredDistanceTo(m.x, m.y, m.z) > (double)keep) {
            m.alive = false;
            aliveCount--;
         }
      }
   }

   /**
    * Берёт свободный слот. Раньше занятый слот перезапускался на месте: живая частица
    * телепортировалась, а счётчик после её смерти уезжал в минус и держался всю сессию.
    */
   private static Mote acquire() {
      for (int i = 0; i < MAX_MOTES; i++) {
         int idx = (nextSlot + i) % MAX_MOTES;
         Mote m = POOL[idx];
         if (!m.alive) {
            nextSlot = (idx + 1) % MAX_MOTES;
            m.alive = true;
            aliveCount++;
            return m;
         }
      }

      return null;
   }

   private static void onWorldRender(WorldRenderContext context) {
      if (!motesActive() || aliveCount <= 0) {
         lastFrameNs = System.nanoTime();
         return;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || context.matrices() == null) {
         return;
      }

      long now = System.nanoTime();
      float dt = lastFrameNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastFrameNs) / 1.0E9F));
      lastFrameNs = now;
      float step = dt * 20.0F;
      Theme.sync();
      presetRgb(Modules.AMB_PRESET.index, TMP);
      MOTE_RGB[0] = MathHelper.lerp(0.45F, cr((int)TMP[2]), 1.0F);
      MOTE_RGB[1] = MathHelper.lerp(0.45F, cg((int)TMP[2]), 1.0F);
      MOTE_RGB[2] = MathHelper.lerp(0.45F, cb((int)TMP[2]), 1.0F);
      float radius = Modules.AMB_RADIUS.value;
      float radiusSq = radius * radius;
      int shape = Modules.AMB_MOTE_SHAPE.index;

      try {
         begin(context.matrices().peek().getPositionMatrix());
         Vec3d cam = context.worldState().cameraRenderState.pos;

         for (int i = 0; i < MAX_MOTES; i++) {
            Mote m = POOL[i];
            if (!m.alive) {
               continue;
            }

            m.age += dt;
            if (m.age >= m.maxAge) {
               m.alive = false;
               aliveCount--;
               continue;
            }

            m.x = m.x + m.vx * step;
            m.y = m.y + m.vy * step;
            m.z = m.z + m.vz * step;
            m.spin += dt * 0.6F;
            float rx = (float)(m.x - cam.x);
            float ry = (float)(m.y - cam.y);
            float rz = (float)(m.z - cam.z);
            float distSq = rx * rx + ry * ry + rz * rz;
            if (distSq > radiusSq) {
               continue;
            }


            float life = m.age / m.maxAge;
            float fadeIn = MathHelper.clamp(life * 6.0F, 0.0F, 1.0F);
            float fadeOut = 1.0F - life * life;
            // Мягкое затухание по краю радиуса: у границы ПЛАВНО уходит в ноль,
            // а не обрезается на 0.2 — из-за обрезки частицы «пропадали» на глазах.
            float edge = MathHelper.clamp(1.0F - MathHelper.sqrt(distSq) / radius, 0.0F, 1.0F);
            float distFade = edge * edge;
            float alpha = fadeIn * fadeOut * distFade * 1.35F;
            if (alpha > 1.0F) {
               alpha = 1.0F;
            }
            if (alpha <= 0.012F) {
               continue;
            }

            float size = m.size * (0.7F + 0.3F * fadeIn) * (0.45F + 0.55F * fadeOut);
            basis(rx, ry, rz);
            switch (shape) {
               case 1 -> heart(rx, ry, rz, size, MOTE_RGB[0], MOTE_RGB[1], MOTE_RGB[2], alpha);
               case 2 -> snowflake(rx, ry, rz, size, MOTE_RGB[0], MOTE_RGB[1], MOTE_RGB[2], alpha, m.spin);
               case 3 -> spark(rx, ry, rz, size, MOTE_RGB[0], MOTE_RGB[1], MOTE_RGB[2], alpha);
               default -> {
                  orb(rx, ry, rz, size * 2.15F, MOTE_RGB[0], MOTE_RGB[1], MOTE_RGB[2], alpha * 0.3F);
                  orb(rx, ry, rz, size * 0.9F, 1.0F, 1.0F, 1.0F, alpha * 0.85F);
               }
            }
         }

         if (hasVerts) {
            flush(motePipeline());
         } else {
            BuiltBuffer discard = buf.endNullable();
            if (discard != null) {
               discard.close();
            }

            buf = null;
         }
      } catch (Throwable t) {
         broken = true;
         LOGGER.error("zentrix ambience render failed, disabling", t);
      }
   }

   private static void basis(float x, float y, float z) {
      float hl2 = x * x + z * z;
      float hl = MathHelper.sqrt(hl2);
      if (hl < 1.0E-4F) {
         bRx = 1.0F;
         bRz = 0.0F;
         bUx = 0.0F;
         bUy = 0.0F;
         bUz = y > 0.0F ? -1.0F : 1.0F;
      } else {
         float d = MathHelper.sqrt(hl2 + y * y);
         if (d < 1.0E-4F) {
            bRx = 1.0F;
            bRz = 0.0F;
            bUx = 0.0F;
            bUy = 1.0F;
            bUz = 0.0F;
            return;
         }

         float invH = 1.0F / hl;
         float invD = 1.0F / d;
         bRx = -z * invH;
         bRz = x * invH;
         bUx = -x * y * invH * invD;
         bUy = hl * invD;
         bUz = -z * y * invH * invD;
      }
   }

   private static void orb(float x, float y, float z, float rad, float r, float g, float b, float a) {
      for (int i = 0; i < N_RING; i++) {
         float c0 = C10[i] * rad;
         float s0 = S10[i] * rad;
         float c1 = C10[i + 1] * rad;
         float s1 = S10[i + 1] * rad;
         hasVerts = true;
         buf.vertex(pose, x, y, z).color(r, g, b, a);
         buf.vertex(pose, x + bRx * c0 + bUx * s0, y + bUy * s0, z + bRz * c0 + bUz * s0).color(r, g, b, 0.0F);
         buf.vertex(pose, x + bRx * c1 + bUx * s1, y + bUy * s1, z + bRz * c1 + bUz * s1).color(r, g, b, 0.0F);
         buf.vertex(pose, x, y, z).color(r, g, b, a);
      }
   }

   private static void quad(
      float x, float y, float z, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3, float r, float g, float b, float a
   ) {
      hasVerts = true;
      buf.vertex(pose, x + bRx * u0 + bUx * v0, y + bUy * v0, z + bRz * u0 + bUz * v0).color(r, g, b, a);
      buf.vertex(pose, x + bRx * u1 + bUx * v1, y + bUy * v1, z + bRz * u1 + bUz * v1).color(r, g, b, a);
      buf.vertex(pose, x + bRx * u2 + bUx * v2, y + bUy * v2, z + bRz * u2 + bUz * v2).color(r, g, b, a);
      buf.vertex(pose, x + bRx * u3 + bUx * v3, y + bUy * v3, z + bRz * u3 + bUz * v3).color(r, g, b, a);
   }

   private static void bar(float x, float y, float z, float u0, float v0, float u1, float v1, float halfW, float r, float g, float b, float a) {
      float du = u1 - u0;
      float dv = v1 - v0;
      float len = MathHelper.sqrt(du * du + dv * dv);
      if (len < 1.0E-5F) {
         return;
      }

      float nu = -dv / len * halfW;
      float nv = du / len * halfW;
      quad(x, y, z, u0 - nu, v0 - nv, u0 + nu, v0 + nv, u1 + nu, v1 + nv, u1 - nu, v1 - nv, r, g, b, a);
   }

   private static void heart(float x, float y, float z, float sz, float r, float g, float b, float a) {
      quad(x, y, z, -sz * 0.85F, sz * 0.25F, -sz * 0.35F, sz * 0.82F, 0.0F, sz * 0.35F, 0.0F, -sz * 0.88F, r, g, b, a);
      quad(x, y, z, 0.0F, sz * 0.35F, sz * 0.35F, sz * 0.82F, sz * 0.85F, sz * 0.25F, 0.0F, -sz * 0.88F, r, g, b, a);
   }

   private static void snowflake(float x, float y, float z, float sz, float r, float g, float b, float a, float spin) {
      float hw = sz * 0.13F;

      for (int k = 0; k < 3; k++) {
         float ang = spin + k * (float)(Math.PI / 3.0);
         float ca = MathHelper.cos(ang) * sz;
         float sa = MathHelper.sin(ang) * sz;
         bar(x, y, z, -ca, -sa, ca, sa, hw, r, g, b, a);
      }
   }

   private static void spark(float x, float y, float z, float sz, float r, float g, float b, float a) {
      float hw = sz * 0.16F;
      bar(x, y, z, -sz * 0.9F, 0.0F, sz * 0.9F, 0.0F, hw, r, g, b, a);
      bar(x, y, z, 0.0F, -sz * 0.9F, 0.0F, sz * 0.9F, hw, r, g, b, a);
   }

   // ------------------------------------------------------------------ mesh

   private static void begin(Matrix4fc mat) {
      pose = mat;
      hasVerts = false;
      buf = new BufferBuilder(ALLOCATOR, DrawMode.QUADS, RenderPipelines.DEBUG_QUADS.getVertexFormat());
   }

   private static void flush(RenderPipeline pipeline) {
      BuiltBuffer built = buf.endNullable();
      buf = null;
      if (built == null) {
         return;
      }

      try {
         int bytes = built.getBuffer().remaining();
         if (bytes <= 0) {
            return;
         }

         if (vertexBuffer == null || vertexBuffer.size() < bytes) {
            if (vertexBuffer != null) {
               vertexBuffer.close();
            }

            vertexBuffer = new MappableRingBuffer(() -> "zentrix_ambience", 34, Math.max(262144, Integer.highestOneBit(bytes) << 1));
         }

         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         MappedView view = encoder.mapBuffer(vertexBuffer.getBlocking().slice(0L, bytes), false, true);

         try {
            MemoryUtil.memCopy(built.getBuffer(), view.data());
         } finally {
            view.close();
         }

         GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
         ShapeIndexBuffer idxBuf = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indices = idxBuf.getIndexBuffer(built.getDrawParameters().indexCount());
         Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
         RenderPass pass = encoder.createRenderPass(
            () -> "zentrix_ambience", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty()
         );

         try {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, vertexBuffer.getBlocking());
            pass.setIndexBuffer(indices, idxBuf.getIndexType());
            pass.drawIndexed(0, 0, built.getDrawParameters().indexCount(), 1);
         } finally {
            pass.close();
         }

         vertexBuffer.rotate();
      } finally {
         built.close();
      }
   }

   static {
      for (int i = 0; i <= N_RING; i++) {
         C10[i] = MathHelper.cos(i * (float)Math.PI * 2.0F / N_RING);
         S10[i] = MathHelper.sin(i * (float)Math.PI * 2.0F / N_RING);
      }

      for (int i = 0; i < MAX_MOTES; i++) {
         POOL[i] = new Mote();
      }
   }

   private static final class Mote {
      boolean alive;
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      float age;
      float maxAge;
      float size;
      float spin;
   }
}
