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
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.mixin.RenderPipelinesAccessor;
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
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WorldDraw3d {
   private static final Logger LOGGER = LoggerFactory.getLogger("zentrix");
   private static final int MIN_GPU_BYTES = 262144;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f MODEL_OFFSET = new Vector3f();
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static RenderPipeline depthNoCullPipeline;
   private static RenderPipeline seeThroughPipeline;
   private static MappableRingBuffer vertexBuffer;
   private static boolean broken;
   private static boolean initialized;
   private static BufferBuilder buf;
   private static Matrix4fc pose;
   private static boolean hasVerts;

   private WorldDraw3d() {
   }

   public static void init() {
      if (!initialized) {
         initialized = true;
         WorldRenderEvents.END_MAIN.register(WorldDraw3d::onEndMain);
         ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> {
            if (vertexBuffer != null) {
               vertexBuffer.close();
               vertexBuffer = null;
            }

            ALLOCATOR.close();
         });
      }
   }

   private static void onEndMain(WorldRenderContext ctx) {
      if (!PanicFeature.isActive() && !broken) {
         boolean needSeeThrough = EspFeature.needsBoxes()
            || Modules.TRACERS.on()
            || Modules.STORAGE_ESP.on() && StorageEspFeature.hasBoxes()
            || Modules.WAYPOINTS_3D.on() && Modules.WP_BEAM.value && !UiState.waypoints().isEmpty()
            || Modules.HOLE_ESP.on()
            || Modules.HIT_COLOR.on();
         boolean needDepth = Modules.JUMP_CIRCLES.on() && JumpCirclesFeature.hasActive()
            || Modules.KILL_EFFECT.on() && KillEffectFeature.hasActive()
            || Modules.TRAILS.on()
            || Modules.CHINA_HAT.on()
            || Modules.CUSTOM_CAPE.on()
            || Modules.BLOCK_OVERLAY.on()
            || Modules.CHUNK_BORDERS.on()
            || Modules.BREADCRUMBS.on();
         if (needSeeThrough || needDepth) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world != null && mc.player != null) {
               if (ctx.matrices() != null) {
                  Theme.sync();
                  Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
                  float pt = mc.getRenderTickCounter().getTickProgress(false);
                  Matrix4fc mat = ctx.matrices().peek().getPositionMatrix();

                  try {
                     if (needDepth) {
                        begin(mat);
                        if (Modules.JUMP_CIRCLES.on() && JumpCirclesFeature.hasActive()) {
                           JumpCirclesFeature.emit(mc, cam);
                        }

                        if (Modules.KILL_EFFECT.on() && KillEffectFeature.hasActive()) {
                           KillEffectFeature.emit(mc, cam);
                        }

                        if (Modules.TRAILS.on()) {
                           TrailsFeature.emit(mc, cam, pt);
                        }

                        if (Modules.CHINA_HAT.on()) {
                           ChinaHatFeature.emit(mc, cam, pt);
                        }

                        if (Modules.CUSTOM_CAPE.on()) {
                           CustomCapeFeature.emit(mc, cam, pt);
                        }

                        if (Modules.BLOCK_OVERLAY.on()) {
                           WorldVisualsFeature.emitBlockOverlay(mc, cam);
                        }

                        if (Modules.CHUNK_BORDERS.on()) {
                           WorldVisualsFeature.emitChunkBorders(mc, cam);
                        }

                        if (Modules.BREADCRUMBS.on()) {
                           WorldVisualsFeature.emitBreadcrumbs(mc, cam);
                        }

                        flush(depthNoCullPipeline());
                     }

                     if (needSeeThrough) {
                        begin(mat);
                        if (EspFeature.needsBoxes()) {
                           EspFeature.emit(mc, cam, pt);
                        }

                        if (Modules.TRACERS.on()) {
                           TracersFeature.emit(mc, cam, pt);
                        }

                        if (Modules.STORAGE_ESP.on() && StorageEspFeature.hasBoxes()) {
                           StorageEspFeature.emit(mc, cam);
                        }

                        if (Modules.WAYPOINTS_3D.on() && Modules.WP_BEAM.value) {
                           Waypoints3dFeature.emit(mc, cam);
                        }

                        if (Modules.HOLE_ESP.on()) {
                           WorldVisualsFeature.emitHoles(mc, cam);
                        }

                        if (Modules.HIT_COLOR.on()) {
                           WorldVisualsFeature.emitHitColor(mc, cam, pt);
                        }

                        flush(seeThroughPipeline());
                     }
                  } catch (Throwable t) {
                     broken = true;
                     LOGGER.error("zentrix WorldDraw3d render failed", t);
                  }
               }
            }
         }
      }
   }

   private static void begin(Matrix4fc mat) {
      pose = mat;
      hasVerts = false;
      buf = new BufferBuilder(ALLOCATOR, DrawMode.QUADS, RenderPipelines.DEBUG_QUADS.getVertexFormat());
   }

   public static void line(float x0, float y0, float z0, float x1, float y1, float z1, float halfWidth, float r, float g, float b, float a0, float a1) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;
      float lenSq = dx * dx + dy * dy + dz * dz;
      if (!(lenSq < 1.0E-8F)) {
         float mx = (x0 + x1) * 0.5F;
         float my = (y0 + y1) * 0.5F;
         float mz = (z0 + z1) * 0.5F;
         float sx = dy * mz - dz * my;
         float sy = dz * mx - dx * mz;
         float sz = dx * my - dy * mx;
         float slen = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
         if (slen < 1.0E-5F) {
            sx = -dz;
            sy = 0.0F;
            sz = dx;
            slen = (float)Math.sqrt(sx * sx + sz * sz);
            if (slen < 1.0E-5F) {
               sx = 1.0F;
               sy = 0.0F;
               sz = 0.0F;
               slen = 1.0F;
            }
         }

         float inv = halfWidth / slen;
         sx *= inv;
         sy *= inv;
         sz *= inv;
         quad(
            x0 - sx,
            y0 - sy,
            z0 - sz,
            r,
            g,
            b,
            a0,
            x0 + sx,
            y0 + sy,
            z0 + sz,
            r,
            g,
            b,
            a0,
            x1 + sx,
            y1 + sy,
            z1 + sz,
            r,
            g,
            b,
            a1,
            x1 - sx,
            y1 - sy,
            z1 - sz,
            r,
            g,
            b,
            a1
         );
      }
   }

   public static void quad(
      float x0,
      float y0,
      float z0,
      float r0,
      float g0,
      float b0,
      float a0,
      float x1,
      float y1,
      float z1,
      float r1,
      float g1,
      float b1,
      float a1,
      float x2,
      float y2,
      float z2,
      float r2,
      float g2,
      float b2,
      float a2,
      float x3,
      float y3,
      float z3,
      float r3,
      float g3,
      float b3,
      float a3
   ) {
      if (!(a0 <= 0.004F) || !(a1 <= 0.004F) || !(a2 <= 0.004F) || !(a3 <= 0.004F)) {
         hasVerts = true;
         buf.vertex(pose, x0, y0, z0).color(r0, g0, b0, a0);
         buf.vertex(pose, x1, y1, z1).color(r1, g1, b1, a1);
         buf.vertex(pose, x2, y2, z2).color(r2, g2, b2, a2);
         buf.vertex(pose, x3, y3, z3).color(r3, g3, b3, a3);
      }
   }

   public static void quad(
      float x0,
      float y0,
      float z0,
      float x1,
      float y1,
      float z1,
      float x2,
      float y2,
      float z2,
      float x3,
      float y3,
      float z3,
      float r,
      float g,
      float b,
      float a
   ) {
      if (!(a <= 0.004F)) {
         hasVerts = true;
         buf.vertex(pose, x0, y0, z0).color(r, g, b, a);
         buf.vertex(pose, x1, y1, z1).color(r, g, b, a);
         buf.vertex(pose, x2, y2, z2).color(r, g, b, a);
         buf.vertex(pose, x3, y3, z3).color(r, g, b, a);
      }
   }

   public static void themeRgb(int argb, float[] out) {
      out[0] = (argb >>> 16 & 0xFF) * 0.003921569F;
      out[1] = (argb >>> 8 & 0xFF) * 0.003921569F;
      out[2] = (argb & 0xFF) * 0.003921569F;
   }

   public static void boxFilled(float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
      quad(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, a);
      quad(x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, r, g, b, a);
      quad(x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, r, g, b, a);
      quad(x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
      quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);
      quad(x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, r, g, b, a);
   }

   public static void boxOutline(float x0, float y0, float z0, float x1, float y1, float z1, float hw, float r, float g, float b, float a) {
      line(x0, y0, z0, x1, y0, z0, hw, r, g, b, a, a);
      line(x1, y0, z0, x1, y0, z1, hw, r, g, b, a, a);
      line(x1, y0, z1, x0, y0, z1, hw, r, g, b, a, a);
      line(x0, y0, z1, x0, y0, z0, hw, r, g, b, a, a);
      line(x0, y1, z0, x1, y1, z0, hw, r, g, b, a, a);
      line(x1, y1, z0, x1, y1, z1, hw, r, g, b, a, a);
      line(x1, y1, z1, x0, y1, z1, hw, r, g, b, a, a);
      line(x0, y1, z1, x0, y1, z0, hw, r, g, b, a, a);
      line(x0, y0, z0, x0, y1, z0, hw, r, g, b, a, a);
      line(x1, y0, z0, x1, y1, z0, hw, r, g, b, a, a);
      line(x1, y0, z1, x1, y1, z1, hw, r, g, b, a, a);
      line(x0, y0, z1, x0, y1, z1, hw, r, g, b, a, a);
   }

   private static void flush(RenderPipeline pipeline) {
      if (!hasVerts) {
         BuiltBuffer discard = buf.endNullable();
         if (discard != null) {
            discard.close();
         }

         buf = null;
      } else {
         BuiltBuffer built = buf.endNullable();
         buf = null;
         if (built != null) {
            try {
               int bytes = built.getBuffer().remaining();
               if (bytes > 0) {
                  if (vertexBuffer == null || vertexBuffer.size() < bytes) {
                     if (vertexBuffer != null) {
                        vertexBuffer.close();
                     }

                     vertexBuffer = new MappableRingBuffer(() -> "zentrix_world3d", 34, Math.max(262144, Integer.highestOneBit(bytes) << 1));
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

                  GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                     .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
                  ShapeIndexBuffer idxBuf = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
                  GpuBuffer indices = idxBuf.getIndexBuffer(built.getDrawParameters().indexCount());
                  Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
                  RenderPass pass = encoder.createRenderPass(
                     () -> "zentrix_world3d", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty()
                  );

                  try {
                     pass.setPipeline(pipeline);
                     RenderSystem.bindDefaultUniforms(pass);
                     pass.setUniform("DynamicTransforms", transforms);
                     pass.setVertexBuffer(0, vertexBuffer.getBlocking());
                     pass.setIndexBuffer(indices, idxBuf.getIndexType());
                     pass.drawIndexed(0, 0, built.getDrawParameters().indexCount(), 1);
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
                  return;
               }
            } finally {
               built.close();
            }
         }
      }
   }

   private static RenderPipeline depthNoCullPipeline() {
      if (depthNoCullPipeline == null) {
         depthNoCullPipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(new Snippet[]{RenderPipelinesAccessor.zentrix$positionColorSnippet()})
               .withLocation(Identifier.of("zentrix", "pipeline/world3d_depth"))
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         );
      }

      return depthNoCullPipeline;
   }

   private static RenderPipeline seeThroughPipeline() {
      if (seeThroughPipeline == null) {
         seeThroughPipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(new Snippet[]{RenderPipelinesAccessor.zentrix$positionColorSnippet()})
               .withLocation(Identifier.of("zentrix", "pipeline/world3d_seethrough"))
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         );
      }

      return seeThroughPipeline;
   }
}
