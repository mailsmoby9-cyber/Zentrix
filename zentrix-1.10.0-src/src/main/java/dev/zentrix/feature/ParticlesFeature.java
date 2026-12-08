package dev.zentrix.feature;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuBuffer.MappedView;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Theme;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ParticlesFeature {
   private static final Logger LOGGER = LoggerFactory.getLogger("zentrix");
   private static final int MAX_ORBS = 640;
   private static final int N_RING = 10;
   private static final float[] C10 = new float[11];
   private static final float[] S10 = new float[11];
   private static final ParticlesFeature.Orb[] POOL = new ParticlesFeature.Orb[MAX_ORBS];
   private static int nextSlot = 0;
   private static int aliveCount = 0;
   private static final Map<Integer, ParticlesFeature.TrackedProj> TRACKED = new HashMap<>(32);
   private static final RenderPipeline PIPELINE;
   private static final int MIN_GPU_BYTES = 131072;
   private static final BufferAllocator ALLOCATOR;
   private static final Vector4f COLOR_MODULATOR;
   private static final Vector3f MODEL_OFFSET;
   private static final Matrix4f TEXTURE_MATRIX;
   private static MappableRingBuffer vertexBuffer;
   private static boolean broken;
   private static long lastFrameNs;
   private static BufferBuilder buf;
   private static Matrix4fc pose;
   private static float bRx;
   private static float bRz;
   private static float bUx;
   private static float bUy;
   private static float bUz;

   private ParticlesFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(ParticlesFeature::onTick);
      WorldRenderEvents.BEFORE_TRANSLUCENT.register(ParticlesFeature::onWorldRender);
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> close());
   }

   public static void clear() {
      TRACKED.clear();
      for (int i = 0; i < MAX_ORBS; i++) {
         POOL[i].alive = false;
      }
      aliveCount = 0;
   }

   public static void onAttack(Entity target) {
      if (!PanicFeature.isActive() && Modules.PARTICLES.on() && Modules.PART_HIT.value && target != null) {
         int count = Math.max(6, Math.round(Modules.PART_COUNT.value * 2.0F));
         spawnBurst(target.getX(), target.getY() + target.getHeight() * 0.55, target.getZ(), count, 0.14, 0.085F);
      }
   }

   public static void spawnExternalBurst(double x, double y, double z, int count) {
      if (!PanicFeature.isActive()) {
         spawnBurst(x, y, z, count, 0.19, 0.1F);
      }
   }

   private static ParticlesFeature.Orb acquireOrb() {
      ParticlesFeature.Orb o = POOL[nextSlot];
      nextSlot = (nextSlot + 1) % MAX_ORBS;
      if (!o.alive) {
         aliveCount++;
      }

      o.alive = true;
      return o;
   }

   private static void onTick(MinecraftClient mc) {
      if (!PanicFeature.isActive() && Modules.PARTICLES.on() && mc.world != null && mc.player != null) {
         for (ParticlesFeature.TrackedProj tp : TRACKED.values()) {
            tp.seen = false;
         }

         int trailInterval = Math.max(1, Math.round(Modules.PART_INTERVAL.value));
         int trailCount = Math.max(1, Math.round(Modules.PART_COUNT.value));
         int throwCount = Math.round(Modules.PART_THROW.value);
         int impactCount = Math.round(Modules.PART_IMPACT.value);

         for (Entity e : mc.world.getEntities()) {
            if ((e instanceof ThrownEntity || e instanceof PersistentProjectileEntity || e instanceof ProjectileEntity)
               && !e.isRemoved()
               && !(mc.player.squaredDistanceTo(e) > 9216.0)) {
               int id = e.getId();
               boolean isPearl = e instanceof EnderPearlEntity;
               ParticlesFeature.TrackedProj tp = TRACKED.get(id);
               if (tp == null) {
                  tp = new ParticlesFeature.TrackedProj();
                  tp.x = e.getX();
                  tp.y = e.getY();
                  tp.z = e.getZ();
                  tp.isPearl = isPearl;
                  tp.seen = true;
                  TRACKED.put(id, tp);
                  if (throwCount > 0 && e.age <= 6) {
                     int burst = isPearl ? Math.max(throwCount, trailCount * 2) : throwCount;
                     spawnBurst(tp.x, tp.y, tp.z, burst, isPearl ? 0.14 : 0.12, 0.075F);
                  }
               } else {
                  double prevX = tp.x;
                  double prevY = tp.y;
                  double prevZ = tp.z;
                  tp.seen = true;
                  tp.ticks++;
                  boolean moving = Math.abs(e.getX() - prevX) + Math.abs(e.getY() - prevY) + Math.abs(e.getZ() - prevZ) > 0.03;
                  tp.x = e.getX();
                  tp.y = e.getY();
                  tp.z = e.getZ();
                  if (Modules.PART_TRAIL.value && moving) {
                     if (isPearl) {
                        // Dense, richly interpolated ender pearl flight trail (controlled by PART_COUNT & PART_SCALE)
                        int pearlCount = Math.max(2, trailCount * 2);
                        for (int k = 0; k < pearlCount; k++) {
                           double frac = (double)k / pearlCount;
                           double ix = MathHelper.lerp(frac, prevX, tp.x);
                           double iy = MathHelper.lerp(frac, prevY, tp.y);
                           double iz = MathHelper.lerp(frac, prevZ, tp.z);
                           spawnPearlTrailOrb(ix, iy, iz, tp.ticks * 0.8 + frac * Math.PI * 2.0);
                        }
                     } else if (tp.ticks % trailInterval == 0) {
                        for (int k = 0; k < trailCount; k++) {
                           double frac = trailCount == 1 ? 1.0 : (double)k / (trailCount - 1);
                           spawnTrailOrb(
                              MathHelper.lerp(frac, prevX, tp.x),
                              MathHelper.lerp(frac, prevY, tp.y),
                              MathHelper.lerp(frac, prevZ, tp.z)
                           );
                        }
                     }
                  }
               }
            }
         }

         Iterator<Entry<Integer, ParticlesFeature.TrackedProj>> it = TRACKED.entrySet().iterator();

         while (it.hasNext()) {
            ParticlesFeature.TrackedProj tp = it.next().getValue();
            if (!tp.seen) {
               if (impactCount > 0) {
                  int burst = tp.isPearl ? Math.max(impactCount, trailCount * 2) : impactCount;
                  spawnBurst(tp.x, tp.y, tp.z, burst, 0.17, 0.088F);
               }

               it.remove();
            }
         }
      } else {
         if (!TRACKED.isEmpty()) {
            TRACKED.clear();
         }

         if (!Modules.KILL_EFFECT.on() && aliveCount > 0) {
            for (ParticlesFeature.Orb o : POOL) {
               o.alive = false;
            }

            aliveCount = 0;
         }
      }
   }

   private static void spawnBurst(double x, double y, double z, int count, double speed, float baseRad) {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      float scale = Modules.PART_SCALE.value;

      for (int i = 0; i < count; i++) {
         double theta = rng.nextDouble(Math.PI * 2);
         double phi = Math.acos(rng.nextDouble(-1.0, 1.0));
         double sp = speed * rng.nextDouble(0.45, 1.25);
         ParticlesFeature.Orb o = acquireOrb();
         o.x = x + rng.nextDouble(-0.12, 0.12);
         o.y = y + rng.nextDouble(-0.12, 0.12);
         o.z = z + rng.nextDouble(-0.12, 0.12);
         o.vx = Math.sin(phi) * Math.cos(theta) * sp;
         o.vy = Math.cos(phi) * sp * 0.75 + 0.025;
         o.vz = Math.sin(phi) * Math.sin(theta) * sp;
         o.age = 0.0F;
         o.maxAge = (float)rng.nextDouble(0.65, 1.25) * Modules.PART_LIFE.value;
         o.radius = baseRad * scale * (float)rng.nextDouble(0.7, 1.3);
      }
   }

   private static void spawnTrailOrb(double x, double y, double z) {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      ParticlesFeature.Orb o = acquireOrb();
      o.x = x + rng.nextDouble(-0.06, 0.06);
      o.y = y + rng.nextDouble(-0.06, 0.06);
      o.z = z + rng.nextDouble(-0.06, 0.06);
      o.vx = rng.nextDouble(-0.018, 0.018);
      o.vy = rng.nextDouble(0.005, 0.028);
      o.vz = rng.nextDouble(-0.018, 0.018);
      o.age = 0.0F;
      o.maxAge = (float)rng.nextDouble(0.55, 0.95) * Modules.PART_LIFE.value;
      o.radius = 0.065F * Modules.PART_SCALE.value * (float)rng.nextDouble(0.75, 1.2);
   }

   private static void spawnPearlTrailOrb(double x, double y, double z, double spiralAng) {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      ParticlesFeature.Orb o = acquireOrb();
      double swirlR = 0.06 + rng.nextDouble(0.0, 0.08);
      o.x = x + Math.cos(spiralAng) * swirlR + rng.nextDouble(-0.04, 0.04);
      o.y = y + rng.nextDouble(-0.07, 0.07);
      o.z = z + Math.sin(spiralAng) * swirlR + rng.nextDouble(-0.04, 0.04);
      o.vx = Math.cos(spiralAng) * 0.024 + rng.nextDouble(-0.022, 0.022);
      o.vy = rng.nextDouble(-0.012, 0.032);
      o.vz = Math.sin(spiralAng) * 0.024 + rng.nextDouble(-0.022, 0.022);
      o.age = 0.0F;
      o.maxAge = (float)rng.nextDouble(0.75, 1.45) * Modules.PART_LIFE.value;
      o.radius = 0.068F * Modules.PART_SCALE.value * (float)rng.nextDouble(0.65, 1.35);
   }

   private static void onWorldRender(WorldRenderContext context) {
      if (!PanicFeature.isActive() && (Modules.PARTICLES.on() || Modules.KILL_EFFECT.on()) && !broken && aliveCount > 0) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world != null) {
            long now = System.nanoTime();
            float dt = lastFrameNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastFrameNs) / 1.0E9F));
            lastFrameNs = now;
            float step60 = dt * 20.0F;
            float drag = (float)Math.pow(0.92, step60);
            Theme.sync();
            float cr;
            float cg;
            float cb;
            float coreR;
            float coreG;
            float coreB;
            boolean customPalette = Modules.ACCENT_PALETTE != null && Modules.ACCENT_PALETTE.index != 0;
            if (customPalette) {
               cr = (Theme.ACCENT_A >>> 16 & 0xFF) / 255.0F;
               cg = (Theme.ACCENT_A >>> 8 & 0xFF) / 255.0F;
               cb = (Theme.ACCENT_A & 0xFF) / 255.0F;
               coreR = MathHelper.lerp(0.62F, cr, 1.0F);
               coreG = MathHelper.lerp(0.62F, cg, 1.0F);
               coreB = MathHelper.lerp(0.62F, cb, 1.0F);
            } else if (UiState.light) {
               cr = 0.16F;
               cg = 0.18F;
               cb = 0.22F;
               coreR = 0.35F;
               coreG = 0.38F;
               coreB = 0.44F;
            } else {
               cr = 0.72F;
               cg = 0.86F;
               cb = 1.0F;
               coreR = 1.0F;
               coreG = 1.0F;
               coreB = 1.0F;
            }

            Vec3d cam = context.worldState().cameraRenderState.pos;

            try {
               buf = new BufferBuilder(ALLOCATOR, PIPELINE.getVertexFormatMode(), PIPELINE.getVertexFormat());
               pose = context.matrices().peek().getPositionMatrix();

               for (int i = 0; i < MAX_ORBS; i++) {
                  ParticlesFeature.Orb o = POOL[i];
                  if (o.alive) {
                     o.age += dt;
                     if (o.age >= o.maxAge) {
                        o.alive = false;
                        aliveCount--;
                     } else {
                        o.x = o.x + o.vx * step60;
                        o.y = o.y + o.vy * step60;
                        o.z = o.z + o.vz * step60;
                        o.vx *= drag;
                        // Gravity slider: positive pulls particles downward, negative makes them float upward
                        double grav = -0.0032 * Modules.PART_GRAVITY.value;
                        o.vy = o.vy * drag + grav * step60;
                        o.vz *= drag;
                        float rx = (float)(o.x - cam.x);
                        float ry = (float)(o.y - cam.y);
                        float rz = (float)(o.z - cam.z);
                        if (!(rx * rx + ry * ry + rz * rz > 6400.0F)) {
                           float life = o.age / o.maxAge;
                           float fadeIn = MathHelper.clamp(life * 7.0F, 0.0F, 1.0F);
                           float fadeOut = 1.0F - life * life;
                           float alpha = fadeIn * fadeOut;
                           if (!(alpha <= 0.01F)) {
                              float sz = o.radius * (0.65F + 0.35F * fadeIn) * (0.45F + 0.55F * fadeOut);
                              int shape = Modules.PART_SHAPE.index;
                              if (shape == 0) {
                                 glowOrb(rx, ry, rz, sz * 2.1F, cr, cg, cb, alpha * 0.34F);
                                 glowOrb(rx, ry, rz, sz * 0.95F, coreR, coreG, coreB, alpha * 0.9F);
                              } else {
                                 glowOrb(rx, ry, rz, sz * 1.85F, cr, cg, cb, alpha * 0.24F);
                                 drawShapedParticle(rx, ry, rz, sz * 1.35F, shape, coreR, coreG, coreB, cr, cg, cb, alpha * 0.95F);
                              }
                           }
                        }
                     }
                  }
               }

               BuiltBuffer built = buf.endNullable();
               buf = null;
               if (built != null) {
                  drawMesh(mc, built);
               }
            } catch (RuntimeException e) {
               LOGGER.error("zentrix particles render failed, disabling", e);
               broken = true;
            }
         }
      } else {
         lastFrameNs = System.nanoTime();
      }
   }

   private static void glowOrb(float x, float y, float z, float rad, float r, float g, float b, float a) {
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

      for (int i = 0; i < 10; i++) {
         float c0 = C10[i] * rad;
         float s0 = S10[i] * rad;
         float c1 = C10[i + 1] * rad;
         float s1 = S10[i + 1] * rad;
         buf.vertex(pose, x, y, z).color(r, g, b, a);
         buf.vertex(pose, x + bRx * c0 + bUx * s0, y + bUy * s0, z + bRz * c0 + bUz * s0).color(r, g, b, 0.0F);
         buf.vertex(pose, x + bRx * c1 + bUx * s1, y + bUy * s1, z + bRz * c1 + bUz * s1).color(r, g, b, 0.0F);
         buf.vertex(pose, x, y, z).color(r, g, b, a);
      }
   }

   private static void emitBillQuad(float x, float y, float z, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3, float r, float g, float b, float a) {
      buf.vertex(pose, x + bRx * u0 + bUx * v0, y + bUy * v0, z + bRz * u0 + bUz * v0).color(r, g, b, a);
      buf.vertex(pose, x + bRx * u1 + bUx * v1, y + bUy * v1, z + bRz * u1 + bUz * v1).color(r, g, b, a);
      buf.vertex(pose, x + bRx * u2 + bUx * v2, y + bUy * v2, z + bRz * u2 + bUz * v2).color(r, g, b, a);
      buf.vertex(pose, x + bRx * u3 + bUx * v3, y + bUy * v3, z + bRz * u3 + bUz * v3).color(r, g, b, a);
   }

   private static void emitBillBar(float x, float y, float z, float u0, float v0, float u1, float v1, float halfW, float r, float g, float b, float a) {
      float du = u1 - u0;
      float dv = v1 - v0;
      float len = MathHelper.sqrt(du * du + dv * dv);
      if (len < 1.0E-5F) {
         return;
      }
      float nu = -dv / len * halfW;
      float nv = du / len * halfW;
      emitBillQuad(x, y, z, u0 - nu, v0 - nv, u0 + nu, v0 + nv, u1 + nu, v1 + nv, u1 - nu, v1 - nv, r, g, b, a);
   }

   private static void drawShapedParticle(float x, float y, float z, float sz, int shape, float r, float g, float b, float cr, float cg, float cb, float a) {
      // Billboard basis is already computed by the preceding outer glowOrb call
      switch (shape) {
         case 1 -> { // Star (4-point crisp star)
            float t = sz * 0.22F;
            emitBillQuad(x, y, z, 0, sz, t, t, sz, 0, t, -t, r, g, b, a);
            emitBillQuad(x, y, z, 0, -sz, -t, -t, -sz, 0, -t, t, r, g, b, a);
            emitBillQuad(x, y, z, -t, t, t, t, t, -t, -t, -t, r, g, b, a);
         }
         case 2 -> { // Heart (two upper lobes + lower V-tip)
            float hr = 0.98F, hg = 0.34F, hb = 0.46F;
            emitBillQuad(x, y, z, -sz * 0.85F, sz * 0.25F, -sz * 0.35F, sz * 0.82F, 0.0F, sz * 0.35F, 0.0F, -sz * 0.88F, hr, hg, hb, a);
            emitBillQuad(x, y, z, 0.0F, sz * 0.35F, sz * 0.35F, sz * 0.82F, sz * 0.85F, sz * 0.25F, 0.0F, -sz * 0.88F, hr, hg, hb, a);
         }
         case 3 -> { // Snow (6-ray crisp crystal snowflake)
            float hw = sz * 0.13F;
            for (int k = 0; k < 3; k++) {
               float ang = k * (float)(Math.PI / 3.0);
               float ca = MathHelper.cos(ang) * sz;
               float sa = MathHelper.sin(ang) * sz;
               emitBillBar(x, y, z, -ca, -sa, ca, sa, hw, r, g, b, a);
            }
         }
         case 4 -> { // Cross (clean plus/cross reticle)
            float hw = sz * 0.22F;
            emitBillBar(x, y, z, -sz * 0.85F, 0, sz * 0.85F, 0, hw, r, g, b, a);
            emitBillBar(x, y, z, 0, -sz * 0.85F, 0, sz * 0.85F, hw, r, g, b, a);
         }
         default -> { // 5 = Bolt (sharp zigzag lightning bolt)
            float hw = sz * 0.18F;
            emitBillBar(x, y, z, sz * 0.18F, sz * 0.95F, -sz * 0.32F, sz * 0.05F, hw, r, g, b, a);
            emitBillBar(x, y, z, -sz * 0.32F, sz * 0.05F, sz * 0.28F, -sz * 0.05F, hw, cr, cg, cb, a);
            emitBillBar(x, y, z, sz * 0.28F, -sz * 0.05F, -sz * 0.18F, -sz * 0.95F, hw, r, g, b, a);
         }
      }
   }

   private static void drawMesh(MinecraftClient mc, BuiltBuffer built) {
      BuiltBuffer var2 = built;

      label98: {
         try {
            DrawParameters params = built.getDrawParameters();
            int indexCount = params.indexCount();
            if (indexCount == 0) {
               break label98;
            }

            int bytes = built.getBuffer().remaining();
            if (vertexBuffer == null || vertexBuffer.size() < bytes) {
               if (vertexBuffer != null) {
                  vertexBuffer.close();
               }

               vertexBuffer = new MappableRingBuffer(() -> "zentrix_particles", 34, Math.max(bytes, 65536));
            }

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            MappedView view = encoder.mapBuffer(vertexBuffer.getBlocking().slice(0L, bytes), false, true);

            try {
               MemoryUtil.memCopy(built.getBuffer(), view.data());
            } catch (Throwable var19) {
               if (view != null) {
                  try {
                     view.close();
                  } catch (Throwable var17) {
                     var19.addSuppressed(var17);
                  }
               }

               throw var19;
            }

            if (view != null) {
               view.close();
            }

            ShapeIndexBuffer shape = RenderSystem.getSequentialBuffer(params.mode());
            GpuBuffer indexBuf = shape.getIndexBuffer(indexCount);
            IndexType indexType = shape.getIndexType();
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            Framebuffer fb = mc.getFramebuffer();
            RenderPass pass = encoder.createRenderPass(
               () -> "zentrix_particles", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty()
            );

            try {
               pass.setPipeline(PIPELINE);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("DynamicTransforms", transforms);
               pass.setVertexBuffer(0, vertexBuffer.getBlocking());
               pass.setIndexBuffer(indexBuf, indexType);
               pass.drawIndexed(0, 0, indexCount, 1);
            } catch (Throwable var18) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var16) {
                     var18.addSuppressed(var16);
                  }
               }

               throw var18;
            }

            if (pass != null) {
               pass.close();
            }

            vertexBuffer.rotate();
         } catch (Throwable var20) {
            if (var2 != null) {
               try {
                  var2.close();
               } catch (Throwable var15) {
                  var20.addSuppressed(var15);
               }
            }

            throw var20;
         }

         if (var2 != null) {
            var2.close();
         }

         return;
      }

      if (var2 != null) {
         var2.close();
      }
   }

   private static void close() {
      if (vertexBuffer != null) {
         vertexBuffer.close();
         vertexBuffer = null;
      }
   }

   static {
      for (int i = 0; i <= 10; i++) {
         C10[i] = (float)Math.cos(i * Math.PI * 2.0 / 10.0);
         S10[i] = (float)Math.sin(i * Math.PI * 2.0 / 10.0);
      }

      for (int i = 0; i < MAX_ORBS; i++) {
         POOL[i] = new ParticlesFeature.Orb();
      }

      PIPELINE = RenderPipelines.DEBUG_QUADS;
      ALLOCATOR = new BufferAllocator(MIN_GPU_BYTES);
      COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
      MODEL_OFFSET = new Vector3f();
      TEXTURE_MATRIX = new Matrix4f();
      lastFrameNs = 0L;
   }

   private static final class Orb {
      boolean alive;
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      float age;
      float maxAge;
      float radius;
   }

   private static final class TrackedProj {
      double x;
      double y;
      double z;
      int ticks;
      boolean seen;
      boolean isPearl;
   }
}
