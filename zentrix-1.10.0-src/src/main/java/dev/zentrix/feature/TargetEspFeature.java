package dev.zentrix.feature;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuBuffer.MappedView;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.mixin.RenderPipelinesAccessor;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.Theme;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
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
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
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

public final class TargetEspFeature {
   private static final float[] CORNER_X = new float[4];
   private static final float[] CORNER_Z = new float[4];
   private static final float[] CORNER_X2 = new float[4];
   private static final float[] CORNER_Z2 = new float[4];
   private static final Logger LOGGER = LoggerFactory.getLogger("zentrix");
   private static final float TAU = (float) (Math.PI * 2);
   private static final long START_NS = System.nanoTime();
   private static final float MAX_DIST_SQ = 4096.0F;
   private static final float LOD_DIST_SQ = 144.0F;
   private static final int N_GLOW = 12;
   private static final float[] C12 = new float[13];
   private static final float[] S12 = new float[13];
   private static final int N_SCAN = 28;
   private static final float[] SCAN_UX = new float[N_SCAN + 1];
   private static final float[] SCAN_UZ = new float[N_SCAN + 1];
   private static final float[] SCAN_ANG = new float[N_SCAN + 1];
   private static final int[][] CORNER_DIRS = new int[][]{{-1, 1}, {1, 1}, {-1, -1}, {1, -1}};
   private static final float[] BLOOM_SCALE = new float[]{2.45F, 2.05F, 1.72F, 1.44F, 1.22F};
   private static final float[] BLOOM_ALPHA = new float[]{0.045F, 0.075F, 0.115F, 0.165F, 0.24F};
   private static RenderPipeline seeThroughPipeline;
   private static RenderPipeline scanPipeline;
   private static final RenderPipeline DEPTH_PIPELINE;
   private static final int MIN_GPU_BYTES = 131072;
   private static final BufferAllocator ALLOCATOR;
   private static final Vector4f COLOR_MODULATOR;
   private static final Vector3f MODEL_OFFSET;
   private static final Matrix4f TEXTURE_MATRIX;
   private static MappableRingBuffer vertexBuffer;
   private static boolean broken;
   private static BufferBuilder buf;
   private static Matrix4fc pose;
   private static float fade;
   private static float colR;
   private static float colG;
   private static float colB;
   private static float col2R;
   private static float col2G;
   private static float col2B;
   private static float bRx;
   private static float bRz;
   private static float bUx;
   private static float bUy;
   private static float bUz;
   private static float spinCos = 1.0F;
   private static float spinSin = 0.0F;
   private static float hitFlash;
   private static long lastFrameNs;
   private static long lastSeenAttackNs;
   private static int lastSeenHurtTime;

   private TargetEspFeature() {
   }

   public static void init() {
      WorldRenderEvents.BEFORE_TRANSLUCENT.register(TargetEspFeature::onWorldRender);
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> close());
   }

   public static void clear() {
      hitFlash = 0.0F;
      lastSeenAttackNs = 0L;
      lastSeenHurtTime = 0;
   }

   private static RenderPipeline ensureSeeThrough() {
      if (seeThroughPipeline == null) {
         seeThroughPipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(new Snippet[]{RenderPipelinesAccessor.zentrix$positionColorSnippet()})
               .withLocation(Identifier.of("zentrix", "pipeline/target_esp"))
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         );
      }

      return seeThroughPipeline;
   }

   private static RenderPipeline ensureScanPipeline() {
      if (scanPipeline == null) {
         scanPipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(new Snippet[]{RenderPipelinesAccessor.zentrix$positionColorSnippet()})
               .withLocation(Identifier.of("zentrix", "pipeline/target_esp_scan"))
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         );
      }

      return scanPipeline;
   }

   private static void onWorldRender(WorldRenderContext context) {
      if (!PanicFeature.isActive() && Modules.TARGET_ESP.on() && !broken) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world != null) {
            long now = System.nanoTime();
            float dt = lastFrameNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastFrameNs) / 1.0E9F));
            lastFrameNs = now;
            long keepNs = (long)(Modules.TESP_DURATION.value * 1.0E9);
            LivingEntity t = CombatTracker.active(mc, keepNs);
            if (t == null) {
               hitFlash = Math.max(0.0F, hitFlash - dt * 4.0F);
            } else {
               long lastHit = CombatTracker.lastHitNs();
               boolean freshHit = lastHit != lastSeenAttackNs || t.hurtTime > lastSeenHurtTime && t.hurtTime >= 7;
               lastSeenAttackNs = lastHit;
               lastSeenHurtTime = t.hurtTime;
               if (!freshHit && t.hurtTime < 8) {
                  hitFlash = Math.max(0.0F, hitFlash - dt * 2.0F);
               } else {
                  hitFlash = Math.min(1.0F, hitFlash + dt * 16.0F);
                  if (freshHit) {
                     hitFlash = Math.max(hitFlash, 0.85F);
                  }
               }

               float smoothRed = hitFlash * hitFlash * (3.0F - 2.0F * hitFlash);
               long since = now - lastHit;
               fade = MathHelper.clamp((float)(now - CombatTracker.targetSinceNs()) * 4.5E-9F, 0.0F, 1.0F)
                  * MathHelper.clamp((float)(keepNs - since) * 2.2E-9F, 0.0F, 1.0F);
               if (!(fade <= 0.001F)) {
                  Vec3d cam = context.worldState().cameraRenderState.pos;
                  float pt = mc.getRenderTickCounter().getTickProgress(false);
                  float rx = (float)(MathHelper.lerp(pt, t.lastX, t.getX()) - cam.x);
                  float ry = (float)(MathHelper.lerp(pt, t.lastY, t.getY()) - cam.y);
                  float rz = (float)(MathHelper.lerp(pt, t.lastZ, t.getZ()) - cam.z);
                  float distSq = rx * rx + ry * ry + rz * rz;
                  if (!(distSq > MAX_DIST_SQ)) {
                     boolean near = distSq < LOD_DIST_SQ;
                     float time = (float)((now - START_NS) * 1.0E-9 % 3600.0);
                     float h = t.getHeight();
                     float w = t.getWidth();
                     float scale = Modules.TESP_SIZE.value;
                     int style = Modules.TESP_STYLE.index;
                     RenderPipeline pipe = (style == 1 || style == 5) ? ensureSeeThrough() : (style == 2 ? ensureScanPipeline() : DEPTH_PIPELINE);
                     Theme.sync();
                     boolean defaultPalette = Modules.ACCENT_PALETTE == null || Modules.ACCENT_PALETTE.index == 0;
                     float accAR = (Theme.ACCENT_A >>> 16 & 0xFF) / 255.0F;
                     float accAG = (Theme.ACCENT_A >>> 8 & 0xFF) / 255.0F;
                     float accAB = (Theme.ACCENT_A & 0xFF) / 255.0F;
                     float accBR = (Theme.ACCENT_B >>> 16 & 0xFF) / 255.0F;
                     float accBG = (Theme.ACCENT_B >>> 8 & 0xFF) / 255.0F;
                     float accBB = (Theme.ACCENT_B & 0xFF) / 255.0F;

                     try {
                        buf = new BufferBuilder(ALLOCATOR, pipe.getVertexFormatMode(), pipe.getVertexFormat());
                        pose = context.matrices().peek().getPositionMatrix();
                        float themeR = defaultPalette ? (UiState.light ? 0.14F : 0.94F) : accAR;
                        float themeG = defaultPalette ? (UiState.light ? 0.16F : 0.96F) : accAG;
                        float themeB = defaultPalette ? (UiState.light ? 0.21F : 1.0F) : accAB;
                        if (style == 1) {
                           colR = MathHelper.lerp(smoothRed, themeR, 1.0F);
                           colG = MathHelper.lerp(smoothRed, themeG, 1.0F);
                           colB = MathHelper.lerp(smoothRed, themeB, 1.0F);
                           cubeBrackets(rx, ry, rz, h, w, time, scale, smoothRed);
                        } else if (style == 2) {
                           // Scan в монохроме: холодный «серебряный» гребень и более тёмный шлейф.
                           // Раньше здесь был cyan/violet — единственный цветной остров в интерфейсе.
                           float s1R = defaultPalette ? (UiState.light ? 0.22F : 0.96F) : accAR;
                           float s1G = defaultPalette ? (UiState.light ? 0.22F : 0.96F) : accAG;
                           float s1B = defaultPalette ? (UiState.light ? 0.24F : 0.98F) : accAB;
                           float s2R = defaultPalette ? (UiState.light ? 0.38F : 0.64F) : accBR;
                           float s2G = defaultPalette ? (UiState.light ? 0.38F : 0.64F) : accBG;
                           float s2B = defaultPalette ? (UiState.light ? 0.40F : 0.66F) : accBB;
                           colR = MathHelper.lerp(smoothRed, s1R, 0.98F);
                           colG = MathHelper.lerp(smoothRed, s1G, 0.24F);
                           colB = MathHelper.lerp(smoothRed, s1B, 0.30F);
                           col2R = MathHelper.lerp(smoothRed, s2R, 0.92F);
                           col2G = MathHelper.lerp(smoothRed, s2G, 0.16F);
                           col2B = MathHelper.lerp(smoothRed, s2B, 0.24F);
                           float bodyYaw = MathHelper.lerpAngleDegrees(pt, t.lastBodyYaw, t.bodyYaw);
                           float headYaw = MathHelper.lerpAngleDegrees(pt, t.lastHeadYaw, t.headYaw);
                           float headPitch = MathHelper.lerp(pt, t.lastPitch, t.getPitch());
                           float limbSwing = t.limbAnimator.getAnimationProgress(pt);
                           float limbAmp = t.limbAnimator.getAmplitude(pt);
                           scanWave(rx, ry, rz, h, w, bodyYaw, headYaw, headPitch, limbSwing, limbAmp, t instanceof PlayerEntity, time, scale, near, smoothRed);
                        } else if (style == 3) {
                           colR = MathHelper.lerp(smoothRed, themeR, 0.98F);
                           colG = MathHelper.lerp(smoothRed, themeG, 0.24F);
                           colB = MathHelper.lerp(smoothRed, themeB, 0.28F);
                           col2R = MathHelper.lerp(smoothRed, accBR, 0.92F);
                           col2G = MathHelper.lerp(smoothRed, accBG, 0.18F);
                           col2B = MathHelper.lerp(smoothRed, accBB, 0.24F);
                           haloRing(rx, ry, rz, h, w, time, scale, smoothRed);
                        } else if (style == 4) {
                           colR = MathHelper.lerp(smoothRed, themeR, 0.98F);
                           colG = MathHelper.lerp(smoothRed, themeG, 0.24F);
                           colB = MathHelper.lerp(smoothRed, themeB, 0.28F);
                           col2R = MathHelper.lerp(smoothRed, accBR, 0.92F);
                           col2G = MathHelper.lerp(smoothRed, accBG, 0.18F);
                           col2B = MathHelper.lerp(smoothRed, accBB, 0.24F);
                           orbits(rx, ry, rz, h, w, time, scale, smoothRed);
                        } else if (style == 5) {
                           colR = MathHelper.lerp(smoothRed, themeR, 0.98F);
                           colG = MathHelper.lerp(smoothRed, themeG, 0.22F);
                           colB = MathHelper.lerp(smoothRed, themeB, 0.26F);
                           corners3d(rx, ry, rz, h, w, time, scale, smoothRed);
                        } else {
                           colR = MathHelper.lerp(smoothRed, themeR, 0.98F);
                           colG = MathHelper.lerp(smoothRed, themeG, 0.26F);
                           colB = MathHelper.lerp(smoothRed, themeB, 0.30F);
                           souls(rx, ry, rz, h, w, time, scale, near ? 8 : 5);
                        }

                        BuiltBuffer built = buf.endNullable();
                        buf = null;
                        if (built != null) {
                           drawMesh(mc, pipe, built);
                        }
                     } catch (RuntimeException e) {
                        LOGGER.error("TargetESP render failed, disabling", e);
                        broken = true;
                     }
                  }
               }
            }
         }
      }
   }

   private static void v(float x, float y, float z, float r, float g, float b, float a) {
      buf.vertex(pose, x, y, z).color(r, g, b, MathHelper.clamp(a * fade, 0.0F, 1.0F));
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
         } else {
            float invH = 1.0F / hl;
            float invD = 1.0F / d;
            bRx = -z * invH;
            bRz = x * invH;
            bUx = -x * y * invH * invD;
            bUy = hl * invD;
            bUz = -z * y * invH * invD;
         }
      }
   }

   private static void cubeBrackets(float rx, float ry, float rz, float h, float w, float time, float scale, float redAmt) {
      // Pure 2D billboard spin locked strictly on the target's torso (no vertical drop/rise):
      // 0..2s: rotates smoothly clockwise, eases out to a soft stop.
      // 2..4s: reverses smoothly counterclockwise back to start.
      float ct = time % 4.0F;
      float spinAmp = (float)(Math.PI * 1.25);
      float angle = ct < 2.0F
         ? spinAmp * Ease.inOutCubic(ct * 0.5F)
         : spinAmp * (1.0F - Ease.inOutCubic((ct - 2.0F) * 0.5F));

      spinCos = MathHelper.cos(angle);
      spinSin = MathHelper.sin(angle);
      float cy = ry + h * 0.54F;
      basis(rx, cy, rz);
      float pulse = 1.0F + 0.018F * MathHelper.sin(time * 2.2F) + redAmt * 0.055F;
      float half = Math.max(0.38F, Math.min(0.64F, Math.max(w * 0.65F, h * 0.27F))) * scale * pulse;
      float arm = half * 0.64F;
      float thick = half * 0.215F;
      float rad = half * 0.22F;
      float bloomBoost = UiState.light ? 0.65F : 1.0F + redAmt * 0.2F;

      for (int layer = 0; layer < BLOOM_SCALE.length; layer++) {
         float lt = thick * BLOOM_SCALE[layer];
         float la = BLOOM_ALPHA[layer] * bloomBoost;

         for (int[] d : CORNER_DIRS) {
            drawCornerBracket(rx, cy, rz, d[0], d[1], half, arm, lt, rad, colR, colG, colB, la);
         }
      }

      for (int[] d : CORNER_DIRS) {
         drawCornerBracket(rx, cy, rz, d[0], d[1], half, arm, thick, rad, colR, colG, colB, 0.9F);
      }

      float hiR = UiState.light ? Math.min(1.0F, colR + 0.22F) : Math.min(1.0F, colR + 0.08F);
      float hiG = UiState.light ? Math.min(1.0F, colG + 0.22F) : Math.min(1.0F, colG + 0.08F);
      float hiB = UiState.light ? Math.min(1.0F, colB + 0.22F) : Math.min(1.0F, colB + 0.08F);

      for (int[] d : CORNER_DIRS) {
         drawCornerBracket(rx, cy, rz, d[0], d[1], half, arm * 0.97F, thick * 0.56F, rad, hiR, hiG, hiB, 0.85F);
      }
   }

   private static void drawCornerBracket(
      float cx, float cy, float cz, int sx, int sy, float half, float arm, float thick, float rad, float r, float g, float b, float a
   ) {
      float ht = thick * 0.5F;
      float acx = sx * (half - rad);
      float acy = sy * (half - rad);
      float hx0 = sx * (half - arm);
      float hy = sy * half;
      planeSegment(cx, cy, cz, hx0, hy, acx, hy, ht, r, g, b, a);
      planeDisk(cx, cy, cz, hx0, hy, ht, r, g, b, a);
      float vx = sx * half;
      float vy0 = sy * (half - arm);
      planeSegment(cx, cy, cz, vx, vy0, vx, acy, ht, r, g, b, a);
      planeDisk(cx, cy, cz, vx, vy0, ht, r, g, b, a);
      float startAng;
      if (sx > 0 && sy > 0) {
         startAng = 0.0F;
      } else if (sx < 0 && sy > 0) {
         startAng = (float) (Math.PI / 2);
      } else if (sx < 0 && sy < 0) {
         startAng = (float) Math.PI;
      } else {
         startAng = (float) (Math.PI * 3.0 / 2.0);
      }

      int segs = 7;
      float rIn = Math.max(0.002F, rad - ht);
      float rOut = rad + ht;

      for (int i = 0; i < segs; i++) {
         float a0 = startAng + (float)((Math.PI / 2) * i / segs);
         float a1 = startAng + (float)((Math.PI / 2) * (i + 1) / segs);
         float c0 = MathHelper.cos(a0);
         float s0 = MathHelper.sin(a0);
         float c1 = MathHelper.cos(a1);
         float s1 = MathHelper.sin(a1);
         planeQuad(
            cx,
            cy,
            cz,
            acx + c0 * rIn,
            acy + s0 * rIn,
            acx + c0 * rOut,
            acy + s0 * rOut,
            acx + c1 * rOut,
            acy + s1 * rOut,
            acx + c1 * rIn,
            acy + s1 * rIn,
            r,
            g,
            b,
            a
         );
      }
   }

   private static void planeSegment(float cx, float cy, float cz, float x0, float y0, float x1, float y1, float ht, float r, float g, float b, float a) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float len = MathHelper.sqrt(dx * dx + dy * dy);
      if (!(len < 1.0E-5F)) {
         float nx = -dy / len * ht;
         float ny = dx / len * ht;
         planeQuad(cx, cy, cz, x0 - nx, y0 - ny, x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, r, g, b, a);
      }
   }

   private static void planeDisk(float cx, float cy, float cz, float lx, float ly, float rad, float r, float g, float b, float a) {
      for (int i = 0; i < 12; i++) {
         float x1 = lx + C12[i] * rad;
         float y1 = ly + S12[i] * rad;
         float x2 = lx + C12[i + 1] * rad;
         float y2 = ly + S12[i + 1] * rad;
         planeQuad(cx, cy, cz, lx, ly, x1, y1, x2, y2, lx, ly, r, g, b, a);
      }
   }

   private static void planeQuad(
      float cx, float cy, float cz, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3, float r, float g, float b, float a
   ) {
      emitPlaneVert(cx, cy, cz, u0, v0, r, g, b, a);
      emitPlaneVert(cx, cy, cz, u1, v1, r, g, b, a);
      emitPlaneVert(cx, cy, cz, u2, v2, r, g, b, a);
      emitPlaneVert(cx, cy, cz, u3, v3, r, g, b, a);
   }

   private static void emitPlaneVert(float cx, float cy, float cz, float u, float v, float r, float g, float b, float a) {
      // Rotate strictly inside the 2D billboard plane (roll around camera view axis)
      // so the bracket square never turns edge-on in 3D.
      float ru = u * spinCos - v * spinSin;
      float rv = u * spinSin + v * spinCos;
      float wx = cx + bRx * ru + bUx * rv;
      float wy = cy + bUy * rv;
      float wz = cz + bRz * ru + bUz * rv;
      v(wx, wy, wz, r, g, b, a);
   }

   // Full-body holographic Scan TargetESP: scans head, torso, BOTH arms, and BOTH legs individually for players
   private static void scanWave(
      float rx,
      float ry,
      float rz,
      float h,
      float w,
      float bodyYawDeg,
      float headYawDeg,
      float headPitchDeg,
      float limbSwing,
      float limbAmp,
      boolean isPlayer,
      float time,
      float scale,
      boolean near,
      float redAmt
   ) {
      float phase = time * (TAU / 1.75F);
      float waveT = 0.5F - 0.5F * MathHelper.cos(phase);
      float velSign = MathHelper.sin(phase);
      float dirBlend = MathHelper.clamp(velSign * 2.4F, -1.0F, 1.0F);
      float frontNorm = 0.03F + waveT * 0.94F;

      float yawRad = (float)Math.toRadians(-bodyYawDeg);
      float cosY = MathHelper.cos(yawRad);
      float sinY = MathHelper.sin(yawRad);
      float sizeMul = 0.85F + 0.15F * scale;

      float tailDown = MathHelper.lerp((dirBlend + 1.0F) * 0.5F, 0.085F, 0.29F);
      float tailUp = MathHelper.lerp((dirBlend + 1.0F) * 0.5F, 0.29F, 0.085F);
      float bandMin = Math.max(0.0F, frontNorm - tailDown);
      float bandMax = Math.min(1.0F, frontNorm + tailUp);

      float coreR = MathHelper.lerp(0.76F, colR, 1.0F);
      float coreG = MathHelper.lerp(0.76F, colG, 1.0F);
      float coreB = MathHelper.lerp(0.76F, colB, 1.0F);
      float intensity = UiState.light ? 0.88F : 1.0F;

      if (isPlayer) {
         // Full 6-part anatomical player scan (head + torso + left arm + right arm + left leg + right leg)
         float sY = h / 1.80F;
         float expand = 0.018F + (scale - 1.0F) * 0.015F;
         float legAng = MathHelper.cos(limbSwing * 0.6662F) * 1.15F * Math.min(1.0F, limbAmp);
         float armAng = MathHelper.cos(limbSwing * 0.6662F + (float)Math.PI) * 0.95F * Math.min(1.0F, limbAmp);
         int slicesPerPart = near ? 8 : 5;

         // Left & Right Legs (y: 0.0 .. 0.72 * sY, pivot at hip 0.72 * sY)
         float hipY = 0.72F * sY;
         emitBodyPartScan(rx, ry, rz, h, -0.125F, hipY, 0.0F, 0.132F + expand, 0.132F + expand, -hipY, 0.0F, bodyYawDeg, -legAng, bandMin, bandMax, frontNorm, tailDown, tailUp, slicesPerPart, coreR, coreG, coreB, intensity, redAmt);
         emitBodyPartScan(rx, ry, rz, h, 0.125F, hipY, 0.0F, 0.132F + expand, 0.132F + expand, -hipY, 0.0F, bodyYawDeg, legAng, bandMin, bandMax, frontNorm, tailDown, tailUp, slicesPerPart, coreR, coreG, coreB, intensity, redAmt);

         // Torso (y: 0.72 .. 1.44 * sY)
         emitBodyPartScan(rx, ry, rz, h, 0.0F, hipY, 0.0F, 0.258F + expand, 0.135F + expand, 0.0F, 0.72F * sY, bodyYawDeg, 0.0F, bandMin, bandMax, frontNorm, tailDown, tailUp, slicesPerPart, coreR, coreG, coreB, intensity, redAmt);

         // Left & Right Arms (shoulder pivot at 1.38 * sY, hanging down to 0.70 * sY)
         float shoulderY = 1.38F * sY;
         emitBodyPartScan(rx, ry, rz, h, -0.388F, shoulderY, 0.0F, 0.132F + expand, 0.132F + expand, -0.68F * sY, 0.06F * sY, bodyYawDeg, armAng, bandMin, bandMax, frontNorm, tailDown, tailUp, slicesPerPart, coreR, coreG, coreB, intensity, redAmt);
         emitBodyPartScan(rx, ry, rz, h, 0.388F, shoulderY, 0.0F, 0.132F + expand, 0.132F + expand, -0.68F * sY, 0.06F * sY, bodyYawDeg, -armAng, bandMin, bandMax, frontNorm, tailDown, tailUp, slicesPerPart, coreR, coreG, coreB, intensity, redAmt);

         // Head (neck pivot at 1.44 * sY, height 0.48 * sY, rotated with headYaw & headPitch)
         float neckY = 1.44F * sY;
         emitBodyPartScan(rx, ry, rz, h, 0.0F, neckY, 0.0F, 0.262F + expand, 0.262F + expand, 0.0F, Math.max(0.36F, h - neckY + 0.04F), headYawDeg, (float)Math.toRadians(headPitchDeg), bandMin, bandMax, frontNorm, tailDown, tailUp, slicesPerPart, coreR, coreG, coreB, intensity, redAmt);
      } else {
         // Non-player mobs: smooth silhouette contour shell
         int slices = near ? 12 : 8;
         for (int s = 0; s < slices; s++) {
            float t0 = (float)s / slices;
            float t1 = (float)(s + 1) / slices;
            float yn0 = MathHelper.lerp(t0, bandMin, bandMax);
            float yn1 = MathHelper.lerp(t1, bandMin, bandMax);
            float w0 = scanWeight(yn0, frontNorm, tailDown, tailUp);
            float w1 = scanWeight(yn1, frontNorm, tailDown, tailUp);
            if (w0 < 0.004F && w1 < 0.004F) {
               continue;
            }

            float a0 = w0 * w0 * (0.68F + redAmt * 0.14F) * intensity;
            float a1 = w1 * w1 * (0.68F + redAmt * 0.14F) * intensity;
            float r0 = scanColorChannel(w0, col2R, colR, coreR);
            float g0 = scanColorChannel(w0, col2G, colG, coreG);
            float b0 = scanColorChannel(w0, col2B, colB, coreB);
            float r1 = scanColorChannel(w1, col2R, colR, coreR);
            float g1 = scanColorChannel(w1, col2G, colG, coreG);
            float b1 = scanColorChannel(w1, col2B, colB, coreB);
            float hx0 = scanHalfX(yn0, w, false) * sizeMul;
            float hz0 = scanHalfZ(yn0, w, false) * sizeMul;
            float hx1 = scanHalfX(yn1, w, false) * sizeMul;
            float hz1 = scanHalfZ(yn1, w, false) * sizeMul;

            for (int i = 0; i < N_SCAN; i++) {
               float ripA = scanRipple(SCAN_ANG[i], time) * h;
               float ripB = scanRipple(SCAN_ANG[i + 1], time) * h;
               float y00 = ry + MathHelper.clamp(yn0 * h + ripA * w0, 0.0F, h + 0.03F);
               float y01 = ry + MathHelper.clamp(yn0 * h + ripB * w0, 0.0F, h + 0.03F);
               float y10 = ry + MathHelper.clamp(yn1 * h + ripA * w1, 0.0F, h + 0.03F);
               float y11 = ry + MathHelper.clamp(yn1 * h + ripB * w1, 0.0F, h + 0.03F);
               float lx00 = SCAN_UX[i] * hx0;
               float lz00 = SCAN_UZ[i] * hz0;
               float lx01 = SCAN_UX[i + 1] * hx0;
               float lz01 = SCAN_UZ[i + 1] * hz0;
               float lx10 = SCAN_UX[i] * hx1;
               float lz10 = SCAN_UZ[i] * hz1;
               float lx11 = SCAN_UX[i + 1] * hx1;
               float lz11 = SCAN_UZ[i + 1] * hz1;
               v(rx + lx00 * cosY - lz00 * sinY, y00, rz + lx00 * sinY + lz00 * cosY, r0, g0, b0, a0);
               v(rx + lx01 * cosY - lz01 * sinY, y01, rz + lx01 * sinY + lz01 * cosY, r0, g0, b0, a0);
               v(rx + lx11 * cosY - lz11 * sinY, y11, rz + lx11 * sinY + lz11 * cosY, r1, g1, b1, a1);
               v(rx + lx10 * cosY - lz10 * sinY, y10, rz + lx10 * sinY + lz10 * cosY, r1, g1, b1, a1);
            }
         }

         float fhx = scanHalfX(frontNorm, w, false) * sizeMul + 0.008F;
         float fhz = scanHalfZ(frontNorm, w, false) * sizeMul + 0.008F;
         emitScanBand(rx, ry, rz, h, frontNorm, 0.036F * h, fhx + 0.012F, fhz + 0.012F, cosY, sinY, time, colR, colG, colB, 0.42F * intensity);
         emitScanBand(rx, ry, rz, h, frontNorm, 0.013F * h, fhx + 0.016F, fhz + 0.016F, cosY, sinY, time, coreR, coreG, coreB, 0.92F * intensity);
      }

      // Twinkling 4-point sparkle stars around the entire body (including arms & head)
      int starCount = near ? 16 : 9;
      for (int i = 0; i < starCount; i++) {
         float seed = i * 2.3999632F;
         float twinkle = MathHelper.sin(time * (2.6F + (i % 4) * 0.55F) + seed * 3.1F);
         float alpha = Math.max(0.0F, twinkle);
         alpha = alpha * alpha;
         if (alpha < 0.04F) {
            continue;
         }

         float ang = seed + time * (0.28F + (i % 3) * 0.12F) * ((i & 1) == 0 ? 1.0F : -1.0F);
         float syNorm;
         if (i < starCount / 2) {
            float off = ((i % 5) - 2) * 0.085F + MathHelper.sin(time * 1.4F + seed) * 0.04F;
            syNorm = MathHelper.clamp(frontNorm + off, 0.05F, 0.97F);
         } else {
            syNorm = 0.08F + ((i * 0.37F + time * 0.07F) % 0.88F);
         }

         float shx = (isPlayer ? 0.54F : scanHalfX(syNorm, w, false)) * sizeMul + 0.06F + (i % 3) * 0.065F;
         float shz = (isPlayer ? 0.32F : scanHalfZ(syNorm, w, false)) * sizeMul + 0.06F + (i % 3) * 0.065F;
         float lx = MathHelper.cos(ang) * shx;
         float lz = MathHelper.sin(ang) * shz;
         float sx = rx + lx * cosY - lz * sinY;
         float sy = ry + syNorm * h;
         float sz = rz + lx * sinY + lz * cosY;

         float starSize = (0.045F + (i % 3) * 0.016F) * scale * (0.55F + 0.45F * alpha);
         boolean useSec = (i % 3) == 1;
         float sr = useSec ? col2R : colR;
         float sg = useSec ? col2G : colG;
         float sb = useSec ? col2B : colB;
         drawSparkle4(sx, sy, sz, starSize, sr, sg, sb, alpha * 0.92F * intensity);
      }
   }

   private static void emitBodyPartScan(
      float rx,
      float ry,
      float rz,
      float totalH,
      float pivotX,
      float pivotY,
      float pivotZ,
      float hx,
      float hz,
      float yLocalMin,
      float yLocalMax,
      float yawDeg,
      float pitchRad,
      float bandMin,
      float bandMax,
      float frontNorm,
      float tailDown,
      float tailUp,
      int slices,
      float coreR,
      float coreG,
      float coreB,
      float intensity,
      float redAmt
   ) {
      float yawRad = (float)Math.toRadians(-yawDeg);
      float cosY = MathHelper.cos(yawRad);
      float sinY = MathHelper.sin(yawRad);
      float cosP = MathHelper.cos(pitchRad);
      float sinP = MathHelper.sin(pitchRad);
      float invH = 1.0F / Math.max(0.2F, totalH);

      // Compute rotated world-relative pivot position
      float pwx = rx + pivotX * cosY - pivotZ * sinY;
      float pwy = ry + pivotY;
      float pwz = rz + pivotX * sinY + pivotZ * cosY;

      // Four box corners in local X/Z
      // Общие буферы углов: раньше здесь каждый кадр создавалось по два массива на цель.
      float[] cx = CORNER_X;
      float[] cz = CORNER_Z;
      cx[0] = -hx; cx[1] = hx; cx[2] = hx; cx[3] = -hx;
      cz[0] = -hz; cz[1] = -hz; cz[2] = hz; cz[3] = hz;

      for (int s = 0; s < slices; s++) {
         float ly0 = MathHelper.lerp((float)s / slices, yLocalMin, yLocalMax);
         float ly1 = MathHelper.lerp((float)(s + 1) / slices, yLocalMin, yLocalMax);
         float yn0 = MathHelper.clamp((pivotY + ly0 * cosP) * invH, 0.0F, 1.0F);
         float yn1 = MathHelper.clamp((pivotY + ly1 * cosP) * invH, 0.0F, 1.0F);
         if (Math.max(yn0, yn1) < bandMin - 0.02F || Math.min(yn0, yn1) > bandMax + 0.02F) {
            continue;
         }

         float w0 = scanWeight(yn0, frontNorm, tailDown, tailUp);
         float w1 = scanWeight(yn1, frontNorm, tailDown, tailUp);
         if (w0 < 0.01F && w1 < 0.01F) {
            continue;
         }

         float a0 = w0 * w0 * (0.64F + redAmt * 0.14F) * intensity;
         float a1 = w1 * w1 * (0.64F + redAmt * 0.14F) * intensity;
         float r0 = scanColorChannel(w0, col2R, colR, coreR);
         float g0 = scanColorChannel(w0, col2G, colG, coreG);
         float b0 = scanColorChannel(w0, col2B, colB, coreB);
         float r1 = scanColorChannel(w1, col2R, colR, coreR);
         float g1 = scanColorChannel(w1, col2G, colG, coreG);
         float b1 = scanColorChannel(w1, col2B, colB, coreB);

         for (int f = 0; f < 4; f++) {
            int f2 = (f + 1) & 3;
            emitPartVertex(pwx, pwy, pwz, cx[f], ly0, cz[f], cosY, sinY, cosP, sinP, r0, g0, b0, a0);
            emitPartVertex(pwx, pwy, pwz, cx[f2], ly0, cz[f2], cosY, sinY, cosP, sinP, r0, g0, b0, a0);
            emitPartVertex(pwx, pwy, pwz, cx[f2], ly1, cz[f2], cosY, sinY, cosP, sinP, r1, g1, b1, a1);
            emitPartVertex(pwx, pwy, pwz, cx[f], ly1, cz[f], cosY, sinY, cosP, sinP, r1, g1, b1, a1);
         }
      }

      // Bright leading-edge scan ring right where the scan front intersects this body part
      float frontWorldY = frontNorm * totalH;
      float localFrontY = (frontWorldY - pivotY) / (Math.abs(cosP) < 0.25F ? 0.25F : cosP);
      if (localFrontY >= yLocalMin - 0.04F && localFrontY <= yLocalMax + 0.04F) {
         float lyC = MathHelper.clamp(localFrontY, yLocalMin, yLocalMax);
         float bandHalf = 0.022F * totalH;
         float lyLo = Math.max(yLocalMin, lyC - bandHalf);
         float lyHi = Math.min(yLocalMax, lyC + bandHalf);
         float ehx = hx + 0.008F;
         float ehz = hz + 0.008F;
         float[] ex = CORNER_X2;
         float[] ez = CORNER_Z2;
         ex[0] = -ehx; ex[1] = ehx; ex[2] = ehx; ex[3] = -ehx;
         ez[0] = -ehz; ez[1] = -ehz; ez[2] = ehz; ez[3] = ehz;
         float peakA = 0.92F * intensity;

         for (int f = 0; f < 4; f++) {
            int f2 = (f + 1) & 3;
            emitPartVertex(pwx, pwy, pwz, ex[f], lyLo, ez[f], cosY, sinY, cosP, sinP, colR, colG, colB, 0.0F);
            emitPartVertex(pwx, pwy, pwz, ex[f2], lyLo, ez[f2], cosY, sinY, cosP, sinP, colR, colG, colB, 0.0F);
            emitPartVertex(pwx, pwy, pwz, ex[f2], lyC, ez[f2], cosY, sinY, cosP, sinP, coreR, coreG, coreB, peakA);
            emitPartVertex(pwx, pwy, pwz, ex[f], lyC, ez[f], cosY, sinY, cosP, sinP, coreR, coreG, coreB, peakA);

            emitPartVertex(pwx, pwy, pwz, ex[f], lyC, ez[f], cosY, sinY, cosP, sinP, coreR, coreG, coreB, peakA);
            emitPartVertex(pwx, pwy, pwz, ex[f2], lyC, ez[f2], cosY, sinY, cosP, sinP, coreR, coreG, coreB, peakA);
            emitPartVertex(pwx, pwy, pwz, ex[f2], lyHi, ez[f2], cosY, sinY, cosP, sinP, colR, colG, colB, 0.0F);
            emitPartVertex(pwx, pwy, pwz, ex[f], lyHi, ez[f], cosY, sinY, cosP, sinP, colR, colG, colB, 0.0F);
         }
      }

      // Top & bottom caps when the wave passes over shoulders/head/feet/hands
      float topYn = MathHelper.clamp((pivotY + yLocalMax * cosP) * invH, 0.0F, 1.0F);
      float topW = scanWeight(topYn, frontNorm, tailDown, tailUp);
      if (topW > 0.05F) {
         float ta = topW * topW * 0.42F * intensity;
         float tr = scanColorChannel(topW, col2R, colR, coreR);
         float tg = scanColorChannel(topW, col2G, colG, coreG);
         float tb = scanColorChannel(topW, col2B, colB, coreB);
         emitPartVertex(pwx, pwy, pwz, cx[0], yLocalMax, cz[0], cosY, sinY, cosP, sinP, tr, tg, tb, ta);
         emitPartVertex(pwx, pwy, pwz, cx[1], yLocalMax, cz[1], cosY, sinY, cosP, sinP, tr, tg, tb, ta);
         emitPartVertex(pwx, pwy, pwz, cx[2], yLocalMax, cz[2], cosY, sinY, cosP, sinP, tr, tg, tb, ta);
         emitPartVertex(pwx, pwy, pwz, cx[3], yLocalMax, cz[3], cosY, sinY, cosP, sinP, tr, tg, tb, ta);
      }

      float botYn = MathHelper.clamp((pivotY + yLocalMin * cosP) * invH, 0.0F, 1.0F);
      float botW = scanWeight(botYn, frontNorm, tailDown, tailUp);
      if (botW > 0.05F) {
         float ba = botW * botW * 0.42F * intensity;
         float br = scanColorChannel(botW, col2R, colR, coreR);
         float bg = scanColorChannel(botW, col2G, colG, coreG);
         float bb = scanColorChannel(botW, col2B, colB, coreB);
         emitPartVertex(pwx, pwy, pwz, cx[0], yLocalMin, cz[0], cosY, sinY, cosP, sinP, br, bg, bb, ba);
         emitPartVertex(pwx, pwy, pwz, cx[1], yLocalMin, cz[1], cosY, sinY, cosP, sinP, br, bg, bb, ba);
         emitPartVertex(pwx, pwy, pwz, cx[2], yLocalMin, cz[2], cosY, sinY, cosP, sinP, br, bg, bb, ba);
         emitPartVertex(pwx, pwy, pwz, cx[3], yLocalMin, cz[3], cosY, sinY, cosP, sinP, br, bg, bb, ba);
      }
   }

   private static void emitPartVertex(
      float pwx,
      float pwy,
      float pwz,
      float lx,
      float ly,
      float lz,
      float cosY,
      float sinY,
      float cosP,
      float sinP,
      float r,
      float g,
      float b,
      float a
   ) {
      // Pitch around local X axis (limb swing / head tilt), then yaw around Y axis
      float py = ly * cosP - lz * sinP;
      float pz = ly * sinP + lz * cosP;
      float wx = pwx + lx * cosY - pz * sinY;
      float wy = pwy + py;
      float wz = pwz + lx * sinY + pz * cosY;
      v(wx, wy, wz, r, g, b, a);
   }

   private static void emitScanBand(
      float rx,
      float ry,
      float rz,
      float h,
      float frontNorm,
      float halfBand,
      float hx,
      float hz,
      float cosY,
      float sinY,
      float time,
      float r,
      float g,
      float b,
      float peakAlpha
   ) {
      for (int i = 0; i < N_SCAN; i++) {
         float ripA = scanRipple(SCAN_ANG[i], time) * h;
         float ripB = scanRipple(SCAN_ANG[i + 1], time) * h;
         float cyA = ry + MathHelper.clamp(frontNorm * h + ripA, 0.0F, h + 0.03F);
         float cyB = ry + MathHelper.clamp(frontNorm * h + ripB, 0.0F, h + 0.03F);

         float lx0 = SCAN_UX[i] * hx;
         float lz0 = SCAN_UZ[i] * hz;
         float lx1 = SCAN_UX[i + 1] * hx;
         float lz1 = SCAN_UZ[i + 1] * hz;

         float wx0 = rx + lx0 * cosY - lz0 * sinY;
         float wz0 = rz + lx0 * sinY + lz0 * cosY;
         float wx1 = rx + lx1 * cosY - lz1 * sinY;
         float wz1 = rz + lx1 * sinY + lz1 * cosY;

         // Lower feather -> center peak
         v(wx0, cyA - halfBand, wz0, r, g, b, 0.0F);
         v(wx1, cyB - halfBand, wz1, r, g, b, 0.0F);
         v(wx1, cyB, wz1, r, g, b, peakAlpha);
         v(wx0, cyA, wz0, r, g, b, peakAlpha);

         // Center peak -> upper feather
         v(wx0, cyA, wz0, r, g, b, peakAlpha);
         v(wx1, cyB, wz1, r, g, b, peakAlpha);
         v(wx1, cyB + halfBand, wz1, r, g, b, 0.0F);
         v(wx0, cyA + halfBand, wz0, r, g, b, 0.0F);
      }
   }

   private static float scanRipple(float ang, float time) {
      return 0.022F * MathHelper.sin(ang * 3.0F + time * 4.6F) + 0.009F * MathHelper.cos(ang * 2.0F - time * 3.1F);
   }

   private static float scanWeight(float yn, float frontNorm, float tailDown, float tailUp) {
      float d = yn - frontNorm;
      if (d <= 0.0F) {
         return MathHelper.clamp(1.0F + d / Math.max(0.01F, tailDown), 0.0F, 1.0F);
      } else {
         return MathHelper.clamp(1.0F - d / Math.max(0.01F, tailUp), 0.0F, 1.0F);
      }
   }

   private static float scanColorChannel(float w, float tailC, float midC, float coreC) {
      if (w < 0.72F) {
         return MathHelper.lerp(w / 0.72F, tailC, midC);
      } else {
         return MathHelper.lerp((w - 0.72F) / 0.28F, midC, coreC);
      }
   }

   private static float smoothstep(float edge0, float edge1, float x) {
      float t = MathHelper.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float scanHalfX(float yn, float w, boolean isPlayer) {
      if (!isPlayer) {
         return Math.max(0.32F, w * 0.54F);
      }
      // Legs (0.285) -> Torso+Arms (0.455) -> Head (0.295)
      float legToTorso = smoothstep(0.35F, 0.44F, yn);
      float torsoToHead = smoothstep(0.71F, 0.79F, yn);
      float val = MathHelper.lerp(legToTorso, 0.285F, 0.455F);
      return MathHelper.lerp(torsoToHead, val, 0.295F);
   }

   private static float scanHalfZ(float yn, float w, boolean isPlayer) {
      if (!isPlayer) {
         return Math.max(0.32F, w * 0.54F);
      }
      // Legs (0.185) -> Torso (0.205) -> Head (0.295)
      float legToTorso = smoothstep(0.35F, 0.44F, yn);
      float torsoToHead = smoothstep(0.71F, 0.79F, yn);
      float val = MathHelper.lerp(legToTorso, 0.185F, 0.205F);
      return MathHelper.lerp(torsoToHead, val, 0.295F);
   }

   private static void drawSparkle4(float x, float y, float z, float size, float r, float g, float b, float a) {
      basis(x, y, z);
      float arm = size;
      float thick = size * 0.22F;
      float wR = MathHelper.lerp(0.68F, r, 1.0F);
      float wG = MathHelper.lerp(0.68F, g, 1.0F);
      float wB = MathHelper.lerp(0.68F, b, 1.0F);

      // Soft outer glow rays
      sparkleStar(x, y, z, arm * 1.48F, thick * 1.55F, r, g, b, a * 0.36F);
      // Crisp bright 4-point star core
      sparkleStar(x, y, z, arm, thick, wR, wG, wB, a);
   }

   private static void sparkleStar(float x, float y, float z, float arm, float thick, float r, float g, float b, float a) {
      float txR = bRx * thick;
      float tzR = bRz * thick;
      float txU = bUx * thick;
      float tyU = bUy * thick;
      float tzU = bUz * thick;

      // Right ray
      v(x, y, z, r, g, b, a);
      v(x + txU, y + tyU, z + tzU, r, g, b, a * 0.45F);
      v(x + bRx * arm, y, z + bRz * arm, r, g, b, 0.0F);
      v(x - txU, y - tyU, z - tzU, r, g, b, a * 0.45F);

      // Left ray
      v(x, y, z, r, g, b, a);
      v(x - txU, y - tyU, z - tzU, r, g, b, a * 0.45F);
      v(x - bRx * arm, y, z - bRz * arm, r, g, b, 0.0F);
      v(x + txU, y + tyU, z + tzU, r, g, b, a * 0.45F);

      // Up ray
      v(x, y, z, r, g, b, a);
      v(x - txR, y, z - tzR, r, g, b, a * 0.45F);
      v(x + bUx * arm, y + bUy * arm, z + bUz * arm, r, g, b, 0.0F);
      v(x + txR, y, z + tzR, r, g, b, a * 0.45F);

      // Down ray
      v(x, y, z, r, g, b, a);
      v(x + txR, y, z + tzR, r, g, b, a * 0.45F);
      v(x - bUx * arm, y - bUy * arm, z - bUz * arm, r, g, b, 0.0F);
      v(x - txR, y, z - tzR, r, g, b, a * 0.45F);
   }

   private static void haloRing(float rx, float ry, float rz, float h, float w, float time, float scale, float redAmt) {
      float rad = Math.max(0.45F, w * 0.72F) * scale * (1.0F + 0.04F * MathHelper.sin(time * 3.0F) + redAmt * 0.08F);
      float y = ry + h + 0.14F + 0.045F * MathHelper.sin(time * 2.5F);
      int segs = 32;
      float band = 0.042F * scale;
      float glowBand = 0.14F * scale;

      for (int i = 0; i < segs; i++) {
         float a0 = time * 1.4F + (i * TAU) / segs;
         float a1 = time * 1.4F + ((i + 1) * TAU) / segs;
         float c0 = MathHelper.cos(a0);
         float s0 = MathHelper.sin(a0);
         float c1 = MathHelper.cos(a1);
         float s1 = MathHelper.sin(a1);
         float mix0 = 0.5F + 0.5F * MathHelper.sin(a0 * 2.0F);
         float mix1 = 0.5F + 0.5F * MathHelper.sin(a1 * 2.0F);
         float r0 = MathHelper.lerp(mix0, colR, col2R);
         float g0 = MathHelper.lerp(mix0, colG, col2G);
         float b0 = MathHelper.lerp(mix0, colB, col2B);
         float r1 = MathHelper.lerp(mix1, colR, col2R);
         float g1 = MathHelper.lerp(mix1, colG, col2G);
         float b1 = MathHelper.lerp(mix1, colB, col2B);

         // Bright core halo ring
         v(rx + c0 * (rad - band), y, rz + s0 * (rad - band), r0, g0, b0, 0.92F);
         v(rx + c0 * (rad + band), y, rz + s0 * (rad + band), r0, g0, b0, 0.92F);
         v(rx + c1 * (rad + band), y, rz + s1 * (rad + band), r1, g1, b1, 0.92F);
         v(rx + c1 * (rad - band), y, rz + s1 * (rad - band), r1, g1, b1, 0.92F);

         // Soft vertical aura skirt beneath the halo
         v(rx + c0 * rad, y, rz + s0 * rad, r0, g0, b0, 0.42F);
         v(rx + c1 * rad, y, rz + s1 * rad, r1, g1, b1, 0.42F);
         v(rx + c1 * (rad + glowBand * 0.4F), y - glowBand, rz + s1 * (rad + glowBand * 0.4F), r1, g1, b1, 0.0F);
         v(rx + c0 * (rad + glowBand * 0.4F), y - glowBand, rz + s0 * (rad + glowBand * 0.4F), r0, g0, b0, 0.0F);
      }
   }

   private static void orbits(float rx, float ry, float rz, float h, float w, float time, float scale, float redAmt) {
      float rad = Math.max(0.58F, w * 0.95F) * scale * (1.0F + redAmt * 0.06F);
      float cy = ry + h * 0.52F;
      int segs = 32;
      float thick = 0.022F * scale;

      // Two tilted counter-rotating atomic orbital rings around the target
      for (int ring = 0; ring < 2; ring++) {
         float tiltX = ring == 0 ? 0.58F : -0.58F;
         float rotY = time * (ring == 0 ? 1.15F : -1.05F) + ring * 1.57F;
         float cosT = MathHelper.cos(tiltX);
         float sinT = MathHelper.sin(tiltX);
         float cosY = MathHelper.cos(rotY);
         float sinY = MathHelper.sin(rotY);
         float rr = ring == 0 ? colR : col2R;
         float rg = ring == 0 ? colG : col2G;
         float rb = ring == 0 ? colB : col2B;

         for (int i = 0; i < segs; i++) {
            float a0 = (i * TAU) / segs;
            float a1 = ((i + 1) * TAU) / segs;
            float lx0 = MathHelper.cos(a0) * rad;
            float lz0 = MathHelper.sin(a0) * rad;
            float lx1 = MathHelper.cos(a1) * rad;
            float lz1 = MathHelper.sin(a1) * rad;

            float y0 = lz0 * sinT;
            float z0p = lz0 * cosT;
            float y1 = lz1 * sinT;
            float z1p = lz1 * cosT;

            float wx0 = rx + lx0 * cosY - z0p * sinY;
            float wy0 = cy + y0;
            float wz0 = rz + lx0 * sinY + z0p * cosY;
            float wx1 = rx + lx1 * cosY - z1p * sinY;
            float wy1 = cy + y1;
            float wz1 = rz + lx1 * sinY + z1p * cosY;

            v(wx0, wy0 - thick, wz0, rr, rg, rb, 0.72F);
            v(wx0, wy0 + thick, wz0, rr, rg, rb, 0.72F);
            v(wx1, wy1 + thick, wz1, rr, rg, rb, 0.72F);
            v(wx1, wy1 - thick, wz1, rr, rg, rb, 0.72F);
         }

         // Glowing orbiting satellite spark on each ring
         float orbA = time * (ring == 0 ? 3.2F : -2.8F) + ring * 2.1F;
         float ox = MathHelper.cos(orbA) * rad;
         float oz = MathHelper.sin(orbA) * rad;
         float oy = oz * sinT;
         float ozp = oz * cosT;
         float gx = rx + ox * cosY - ozp * sinY;
         float gy = cy + oy;
         float gz = rz + ox * sinY + ozp * cosY;
         glow(gx, gy, gz, 0.14F * scale, rr, rg, rb, 0.55F);
         glow(gx, gy, gz, 0.065F * scale, 1.0F, 1.0F, 1.0F, 0.95F);
      }
   }

   private static void corners3d(float rx, float ry, float rz, float h, float w, float time, float scale, float redAmt) {
      float half = Math.max(0.32F, w * 0.56F) * (0.9F + 0.1F * scale) * (1.0F + 0.025F * MathHelper.sin(time * 3.0F) + redAmt * 0.05F);
      float arm = Math.min(half * 0.58F, h * 0.22F);
      float t = 0.018F * scale;
      float x0 = rx - half;
      float x1 = rx + half;
      float y0 = ry + 0.02F;
      float y1 = ry + h + 0.02F;
      float z0 = rz - half;
      float z1 = rz + half;

      for (int sx = 0; sx < 2; sx++) {
         float cx = sx == 0 ? x0 : x1;
         float dx = sx == 0 ? arm : -arm;
         for (int sy = 0; sy < 2; sy++) {
            float cy = sy == 0 ? y0 : y1;
            float dy = sy == 0 ? arm : -arm;
            for (int sz = 0; sz < 2; sz++) {
               float cz = sz == 0 ? z0 : z1;
               float dz = sz == 0 ? arm : -arm;
               emitBar3d(cx, cy, cz, cx + dx, cy, cz, t, colR, colG, colB, 0.92F);
               emitBar3d(cx, cy, cz, cx, cy + dy, cz, t, colR, colG, colB, 0.92F);
               emitBar3d(cx, cy, cz, cx, cy, cz + dz, t, colR, colG, colB, 0.92F);
            }
         }
      }
   }

   private static void emitBar3d(float x0, float y0, float z0, float x1, float y1, float z1, float t, float r, float g, float b, float a) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;
      // Draw two crossed quads along the bar so it looks crisp from any camera angle
      if (Math.abs(dy) > 0.001F) {
         v(x0 - t, y0, z0, r, g, b, a); v(x0 + t, y0, z0, r, g, b, a); v(x1 + t, y1, z1, r, g, b, a); v(x1 - t, y1, z1, r, g, b, a);
         v(x0, y0, z0 - t, r, g, b, a); v(x0, y0, z0 + t, r, g, b, a); v(x1, y1, z1 + t, r, g, b, a); v(x1, y1, z1 - t, r, g, b, a);
      } else {
         v(x0, y0 - t, z0, r, g, b, a); v(x0, y0 + t, z0, r, g, b, a); v(x1, y1 + t, z1, r, g, b, a); v(x1, y1 - t, z1, r, g, b, a);
         float nx = Math.abs(dx) > 0.001F ? 0.0F : t;
         float nz = Math.abs(dz) > 0.001F ? 0.0F : t;
         v(x0 - nx, y0, z0 - nz, r, g, b, a); v(x0 + nx, y0, z0 + nz, r, g, b, a); v(x1 + nx, y1, z1 + nz, r, g, b, a); v(x1 - nx, y1, z1 - nz, r, g, b, a);
      }
   }

   private static void souls(float rx, float ry, float rz, float h, float w, float time, float scale, int tail) {
      float rad = Math.max(0.55F, w * 0.9F) * scale;
      float midY = ry + h * 0.52F;
      float ampY = h * 0.34F;
      float baseR = 0.085F * scale;

      for (int s = 0; s < 3; s++) {
         float off = s * (float) (Math.PI * 2.0 / 3.0);

         for (int i = tail; i >= 0; i--) {
            float k = 1.0F - (float)i / (tail + 1);
            float t = time - i * 0.055F;
            float a = t * 2.15F + off;
            float px = rx + MathHelper.cos(a) * rad;
            float py = midY + MathHelper.sin(t * 2.65F + off * 1.3F) * ampY;
            float pz = rz + MathHelper.sin(a) * rad;
            float sz = baseR * (0.28F + 0.72F * k);
            float al = k * k * 0.75F;
            glow(px, py, pz, sz * 1.9F, colR, colG, colB, al * 0.38F);
            glow(px, py, pz, sz * 0.95F, 1.0F, 1.0F, 1.0F, al * 0.85F);
         }
      }
   }

   private static void glow(float x, float y, float z, float rad, float r, float g, float b, float a) {
      basis(x, y, z);

      for (int i = 0; i < 12; i++) {
         float c0 = C12[i] * rad;
         float s0 = S12[i] * rad;
         float c1 = C12[i + 1] * rad;
         float s1 = S12[i + 1] * rad;
         v(x, y, z, r, g, b, a);
         v(x + bRx * c0 + bUx * s0, y + bUy * s0, z + bRz * c0 + bUz * s0, r, g, b, 0.0F);
         v(x + bRx * c1 + bUx * s1, y + bUy * s1, z + bRz * c1 + bUz * s1, r, g, b, 0.0F);
         v(x, y, z, r, g, b, a);
      }
   }

   private static void drawMesh(MinecraftClient mc, RenderPipeline pipe, BuiltBuffer built) {
      BuiltBuffer var3 = built;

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

               vertexBuffer = new MappableRingBuffer(() -> "zentrix_target_esp", 34, Math.max(bytes, 131072));
            }

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            MappedView view = encoder.mapBuffer(vertexBuffer.getBlocking().slice(0L, bytes), false, true);

            try {
               MemoryUtil.memCopy(built.getBuffer(), view.data());
            } catch (Throwable var20) {
               if (view != null) {
                  try {
                     view.close();
                  } catch (Throwable var18) {
                     var20.addSuppressed(var18);
                  }
               }

               throw var20;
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
               () -> "zentrix_target_esp", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty()
            );

            try {
               pass.setPipeline(pipe);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("DynamicTransforms", transforms);
               pass.setVertexBuffer(0, vertexBuffer.getBlocking());
               pass.setIndexBuffer(indexBuf, indexType);
               pass.drawIndexed(0, 0, indexCount, 1);
            } catch (Throwable var19) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var17) {
                     var19.addSuppressed(var17);
                  }
               }

               throw var19;
            }

            if (pass != null) {
               pass.close();
            }

            vertexBuffer.rotate();
         } catch (Throwable var21) {
            if (var3 != null) {
               try {
                  var3.close();
               } catch (Throwable var16) {
                  var21.addSuppressed(var16);
               }
            }

            throw var21;
         }

         if (var3 != null) {
            var3.close();
         }

         return;
      }

      if (var3 != null) {
         var3.close();
      }
   }

   private static void close() {
      if (vertexBuffer != null) {
         vertexBuffer.close();
         vertexBuffer = null;
      }
   }

   static {
      for (int i = 0; i <= 12; i++) {
         C12[i] = (float)Math.cos(i * Math.PI * 2.0 / 12.0);
         S12[i] = (float)Math.sin(i * Math.PI * 2.0 / 12.0);
      }

      for (int i = 0; i <= N_SCAN; i++) {
         float ang = (float)(i * Math.PI * 2.0 / N_SCAN);
         SCAN_ANG[i] = ang;
         double c = Math.cos(ang);
         double s = Math.sin(ang);
         // Superellipse (rounded rectangle contour that hugs voxel player limbs cleanly)
         SCAN_UX[i] = (float)(Math.signum(c) * Math.pow(Math.abs(c), 0.62));
         SCAN_UZ[i] = (float)(Math.signum(s) * Math.pow(Math.abs(s), 0.62));
      }

      DEPTH_PIPELINE = RenderPipelines.DEBUG_QUADS;
      ALLOCATOR = new BufferAllocator(131072);
      COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
      MODEL_OFFSET = new Vector3f();
      TEXTURE_MATRIX = new Matrix4f();
      hitFlash = 0.0F;
      lastFrameNs = 0L;
      lastSeenAttackNs = 0L;
      lastSeenHurtTime = 0;
   }
}
