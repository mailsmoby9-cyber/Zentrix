package dev.zentrix.ui;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.zentrix.mixin.RenderPipelinesAccessor;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Собственные шейдерные пайплайны интерфейса.
 *
 * Что дают:
 *  - принудительный монохром во фрагменте: даже цветной вершинный цвет станет серым,
 *    поэтому «чёрно-белым» интерфейс остаётся железно, а не по договорённости;
 *  - ordered dither 4x4 — тёмные панели и градиенты HUD не полосуются на 8-битном буфере;
 *  - SDF-иконки: из атласа расстояний получается гладкий край на любом размере.
 *
 * ОГРАНИЧЕНИЕ, проверенное по байткоду GuiRenderer 1.21.11: при отрисовке GUI-элемента
 * игра выставляет только пайплайн, вершинный буфер, scissor и сэмплер Sampler0.
 * Собственные uniform'ы НЕ выставляются — кастомный слот остался бы с мусором от
 * предыдущего прохода. Поэтому здесь ноль собственных uniform'ов, а форма
 * (скругление, кромка иконки) приходит из SDF-текстуры через Sampler0.
 *
 * Если пайплайн не поднялся (другая версия игры, ошибка компиляции шейдера),
 * roundPipeline()/iconPipeline() возвращают null и вызывающий код рисует штатным
 * путём — падения меню не будет.
 */
public final class ShaderGui {
   private static final Logger LOG = LoggerFactory.getLogger("zentrix-shader");

   private static final Identifier SOLID_VSH = Identifier.of("zentrix", "zentrix_round");
   private static final Identifier SOLID_FSH = Identifier.of("zentrix", "zentrix_round");
   private static final Identifier ICON_VSH = Identifier.of("zentrix", "zentrix_icon");
   private static final Identifier ICON_FSH = Identifier.of("zentrix", "zentrix_icon");

   private static RenderPipeline solid;
   private static RenderPipeline icon;
   private static boolean tried;
   private static boolean solidOk;
   private static boolean iconOk;

   private ShaderGui() {
   }

   private static void init() {
      if (tried) {
         return;
      }
      tried = true;
      solid = build(SOLID_VSH, SOLID_FSH, false, "gui_mono");
      solidOk = solid != null;
      icon = build(ICON_VSH, ICON_FSH, true, "gui_icon_sdf");
      iconOk = icon != null;
   }

   private static RenderPipeline build(Identifier vsh, Identifier fsh, boolean textured, String label) {
      try {
         RenderPipeline.Snippet snippet = textured
            ? RenderPipelinesAccessor.zentrix$positionTexColorSnippet()
            : RenderPipelinesAccessor.zentrix$positionColorSnippet();
         RenderPipeline p = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(snippet)
               .withLocation(Identifier.of("zentrix", "pipeline/" + label))
               .withVertexShader(vsh)
               .withFragmentShader(fsh)
               .withBlend(BlendFunction.TRANSLUCENT)
               .withVertexFormat(
                  textured ? VertexFormats.POSITION_TEXTURE_COLOR : VertexFormats.POSITION_COLOR,
                  VertexFormat.DrawMode.QUADS)
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         );
         LOG.info("[zentrix] shader pipeline '{}' готов", label);
         return p;
      } catch (Throwable t) {
         LOG.warn("[zentrix] шейдер '{}' не поднялся, работаем штатным путём", label, t);
         return null;
      }
   }

   /** Пайплайн заливки/градиентов (монохром + dither). null — использовать штатный GUI. */
   public static RenderPipeline solidPipeline() {
      init();
      return solidOk ? solid : RenderPipelines.GUI;
   }

   /** Пайплайн SDF-иконок. null — рисовать исходный PNG. */
   public static RenderPipeline iconPipeline() {
      init();
      return iconOk ? icon : null;
   }

   public static boolean iconSdfReady() {
      init();
      return iconOk;
   }

   /** Сброс после смены настроек графики — пайплайны пересоберутся. */
   public static void invalidate() {
      tried = false;
      solid = null;
      icon = null;
      solidOk = false;
      iconOk = false;
   }
}
