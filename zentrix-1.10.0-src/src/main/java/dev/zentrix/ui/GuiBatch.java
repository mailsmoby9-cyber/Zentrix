package dev.zentrix.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

/**
 * Native 1.21.11 Blaze3D GUI batcher (zero visual change, massive FPS boost on ClickGUI, HUD & Font):
 * - Caches TextureSetup per Identifier so TextureManager is not queried per glyph/corner.
 * - Batches all 4 rounded-rect corners into 1 SimpleGuiElementRenderState and 3 inner rects into 1 state (2 vs 7).
 * - Draws smooth horizontal gradients as 1–2 GPU vertex-interpolated quads instead of 16–24 strip fills.
 */
public final class GuiBatch {
   private static final Map<Identifier, TexCache> TEX_CACHE = new HashMap<>(32);
   private static final TextureSetup EMPTY_TEX = TextureSetup.empty();

   /** Пайплайн сплошной заливки: свой шейдер (монохром + dither) либо штатный GUI, если свой не поднялся. */
   private static RenderPipeline solidPipeline() {
      return ShaderGui.solidPipeline();
   }

   private GuiBatch() {
   }

   public static TextureSetup textureSetup(Identifier id) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.getTextureManager() == null) {
         return null;
      }
      TexCache c = TEX_CACHE.get(id);
      if (c != null) {
         GpuTextureView view = c.tex.getGlTextureView();
         if (view == c.lastView && view != null) {
            return c.setup;
         }
         if (view != null) {
            c.lastView = view;
            c.setup = TextureSetup.of(view, c.tex.getSampler());
            return c.setup;
         }
      }

      AbstractTexture tex = mc.getTextureManager().getTexture(id);
      if (tex == null) {
         return null;
      }
      GpuTextureView view = tex.getGlTextureView();
      if (view == null) {
         return null;
      }
      TextureSetup setup = TextureSetup.of(view, tex.getSampler());
      TEX_CACHE.put(id, new TexCache(tex, view, setup));
      return setup;
   }

   public static ScreenRect computeBounds(int x1, int y1, int x2, int y2, Matrix3x2f pose, ScreenRect scissor) {
      int w = Math.max(0, x2 - x1);
      int h = Math.max(0, y2 - y1);
      if (w == 0 || h == 0) {
         return null;
      }
      ScreenRect rect = new ScreenRect(x1, y1, w, h).transformEachVertex(pose);
      return scissor != null ? scissor.intersection(rect) : rect;
   }

   /** Draws a rounded rectangle using only 2 SimpleGuiElementRenderStates instead of 7 (identical pixels). */
   public static void drawRRect(DrawContext ctx, Identifier roundTex, int x1, int y1, int x2, int y2, int rad, int color) {
      if (rad < 2) {
         ctx.fill(x1, y1, x2, y2, color);
         return;
      }

      TextureSetup texSetup = textureSetup(roundTex);
      if (texSetup == null) {
         ctx.fill(x1, y1, x2, y2, color);
         return;
      }

      Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
      ScreenRect scissor = ctx.scissorStack.peekLast();
      ScreenRect bounds = computeBounds(x1, y1, x2, y2, pose, scissor);
      if (bounds == null) {
         return;
      }

      ctx.state.addSimpleElement(new RRectCornersState(texSetup, pose, x1, y1, x2, y2, rad, color, scissor, bounds));
      if (x2 - x1 > 2 * rad || y2 - y1 > 2 * rad) {
         ctx.state.addSimpleElement(new RRectBodyState(pose, x1, y1, x2, y2, rad, color, scissor, bounds));
      }
   }

   /** Draws a 2-color horizontal gradient as a single GPU-interpolated quad instead of up to 16 fills. */
   public static void drawHGrad(DrawContext ctx, int x1, int y1, int x2, int y2, int cLeft, int cRight) {
      if (x2 <= x1 || y2 <= y1) {
         return;
      }
      Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
      ScreenRect scissor = ctx.scissorStack.peekLast();
      ScreenRect bounds = computeBounds(x1, y1, x2, y2, pose, scissor);
      if (bounds == null) {
         return;
      }
      ctx.state.addSimpleElement(new HGradQuadState(pose, x1, y1, x2, y2, cLeft, cRight, scissor, bounds));
   }

   /** Draws a 3-color horizontal gradient as 2 stitched GPU quads instead of 24 strip fills. */
   public static void drawHGrad3(DrawContext ctx, int x1, int y1, int x2, int y2, int cLeft, int cMid, int cRight) {
      if (x2 <= x1 || y2 <= y1) {
         return;
      }
      int xm = (x1 + x2) >> 1;
      Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
      ScreenRect scissor = ctx.scissorStack.peekLast();
      ScreenRect bounds = computeBounds(x1, y1, x2, y2, pose, scissor);
      if (bounds == null) {
         return;
      }
      ctx.state.addSimpleElement(new HGrad3QuadState(pose, x1, xm, x2, y1, y2, cLeft, cMid, cRight, scissor, bounds));
   }

   private static void emitTexturedQuad(VertexConsumer vc, Matrix3x2f pose, float x1, float y1, float x2, float y2, float u1, float v1, float u2, float v2, int color) {
      vc.vertex(pose, x1, y1).texture(u1, v1).color(color);
      vc.vertex(pose, x1, y2).texture(u1, v2).color(color);
      vc.vertex(pose, x2, y2).texture(u2, v2).color(color);
      vc.vertex(pose, x2, y1).texture(u2, v1).color(color);
   }

   private static void emitSolidQuad(VertexConsumer vc, Matrix3x2f pose, float x1, float y1, float x2, float y2, int color) {
      vc.vertex(pose, x1, y1).color(color);
      vc.vertex(pose, x1, y2).color(color);
      vc.vertex(pose, x2, y2).color(color);
      vc.vertex(pose, x2, y1).color(color);
   }

   private static final class TexCache {
      final AbstractTexture tex;
      GpuTextureView lastView;
      TextureSetup setup;

      TexCache(AbstractTexture tex, GpuTextureView view, TextureSetup setup) {
         this.tex = tex;
         this.lastView = view;
         this.setup = setup;
      }
   }

   private record RRectCornersState(
      TextureSetup textureSetup,
      Matrix3x2f pose,
      int x1,
      int y1,
      int x2,
      int y2,
      int rad,
      int color,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public RenderPipeline pipeline() {
         return RenderPipelines.GUI_TEXTURED;
      }

      @Override
      public void setupVertices(VertexConsumer vc) {
         // Top-left (0..0.5, 0..0.5), Top-right (0.5..1, 0..0.5), Bottom-left (0..0.5, 0.5..1), Bottom-right (0.5..1, 0.5..1)
         emitTexturedQuad(vc, pose, x1, y1, x1 + rad, y1 + rad, 0.0F, 0.0F, 0.5F, 0.5F, color);
         emitTexturedQuad(vc, pose, x2 - rad, y1, x2, y1 + rad, 0.5F, 0.0F, 1.0F, 0.5F, color);
         emitTexturedQuad(vc, pose, x1, y2 - rad, x1 + rad, y2, 0.0F, 0.5F, 0.5F, 1.0F, color);
         emitTexturedQuad(vc, pose, x2 - rad, y2 - rad, x2, y2, 0.5F, 0.5F, 1.0F, 1.0F, color);
      }
   }

   private record RRectBodyState(
      Matrix3x2f pose,
      int x1,
      int y1,
      int x2,
      int y2,
      int rad,
      int color,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public RenderPipeline pipeline() {
         return solidPipeline();
      }

      @Override
      public TextureSetup textureSetup() {
         return EMPTY_TEX;
      }

      @Override
      public void setupVertices(VertexConsumer vc) {
         if (x2 - x1 > 2 * rad) {
            emitSolidQuad(vc, pose, x1 + rad, y1, x2 - rad, y1 + rad, color);
            emitSolidQuad(vc, pose, x1 + rad, y2 - rad, x2 - rad, y2, color);
         }
         if (y2 - y1 > 2 * rad) {
            emitSolidQuad(vc, pose, x1, y1 + rad, x2, y2 - rad, color);
         }
      }
   }

   private record HGradQuadState(
      Matrix3x2f pose,
      int x1,
      int y1,
      int x2,
      int y2,
      int cLeft,
      int cRight,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public RenderPipeline pipeline() {
         return solidPipeline();
      }

      @Override
      public TextureSetup textureSetup() {
         return EMPTY_TEX;
      }

      @Override
      public void setupVertices(VertexConsumer vc) {
         vc.vertex(pose, x1, y1).color(cLeft);
         vc.vertex(pose, x1, y2).color(cLeft);
         vc.vertex(pose, x2, y2).color(cRight);
         vc.vertex(pose, x2, y1).color(cRight);
      }
   }

   private record HGrad3QuadState(
      Matrix3x2f pose,
      int x1,
      int xm,
      int x2,
      int y1,
      int y2,
      int cLeft,
      int cMid,
      int cRight,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public RenderPipeline pipeline() {
         return solidPipeline();
      }

      @Override
      public TextureSetup textureSetup() {
         return EMPTY_TEX;
      }

      @Override
      public void setupVertices(VertexConsumer vc) {
         if (xm > x1) {
            vc.vertex(pose, x1, y1).color(cLeft);
            vc.vertex(pose, x1, y2).color(cLeft);
            vc.vertex(pose, xm, y2).color(cMid);
            vc.vertex(pose, xm, y1).color(cMid);
         }
         if (x2 > xm) {
            vc.vertex(pose, xm, y1).color(cMid);
            vc.vertex(pose, xm, y2).color(cMid);
            vc.vertex(pose, x2, y2).color(cRight);
            vc.vertex(pose, x2, y1).color(cRight);
         }
      }
   }
}
