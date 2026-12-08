package dev.zentrix.ui;

/**
 * Тонкие визуальные слои поверх обычных прямоугольников: тень, внутренняя подсветка кромки,
 * внешнее свечение, вертикальные затухания и «стеклянный» блик.
 *
 * Всё нарисовано через уже существующие {@link Draw#fill} / {@link Draw#rrect}, поэтому
 * совместимо с любой версией рендера и не требует своих пайплайнов. Ни один метод не
 * создаёт объектов: это важно, потому что вызывается десятки раз за кадр.
 */
public final class Fx {
   private Fx() {
   }

   /**
    * Мягкая тень под панелью. Четыре слоя с падающей альфой — дешевле размытия и
    * на тёмном фоне неотличимо от него по ощущению.
    */
   public static void shadow(float x, float y, float w, float h, float r, int color, int alpha) {
      if (alpha <= 2) {
         return;
      }

      for (int i = 3; i >= 1; i--) {
         float g = i * 2.8F;
         int a = Math.round(alpha * (0.42F / i));
         if (a <= 0) {
            continue;
         }

         Draw.rrect(x - g, y - g + 7.0F, w + g * 2.0F, h + g * 2.0F, r + g, Colors.withAlpha(color, a));
      }
   }

   /**
    * Внутренняя подсветка верхней кромки: один пиксель почти белого с затуханием к краям.
    * Именно это отличает «стекло» от плоской заливки — и стоит всего две полоски.
    */
   public static void topEdge(float x, float y, float w, int color, int alpha) {
      if (alpha <= 2 || w <= 6.0F) {
         return;
      }

      float half = w * 0.5F;
      Draw.hGrad(x + 4.0F, y + 1.0F, half - 4.0F, 1.0F, Colors.withAlpha(color, 0), Colors.withAlpha(color, alpha));
      Draw.hGrad(x + half, y + 1.0F, half - 4.0F, 1.0F, Colors.withAlpha(color, alpha), Colors.withAlpha(color, 0));
   }

   /** Нижняя кромка: очень слабая тёмная линия, «подпирает» карточку. */
   public static void bottomEdge(float x, float y, float w, int alpha) {
      if (alpha > 2) {
         Draw.hGrad(x + 6.0F, y, w - 12.0F, 1.0F, Colors.withAlpha(-16777216, 0), Colors.withAlpha(-16777216, alpha));
      }
   }

   /** Внешнее свечение под элементом (рисуется ДО самого элемента). */
   public static void glow(float x, float y, float w, float h, float r, int color, int alpha) {
      if (alpha <= 2) {
         return;
      }

      for (int i = 2; i >= 1; i--) {
         float g = i * 2.0F;
         Draw.rrect(x - g, y - g, w + g * 2.0F, h + g * 2.0F, r + g, Colors.withAlpha(color, Math.round(alpha * (0.55F / i))));
      }
   }

   /** Вертикальное затухание: непрозрачно сверху → прозрачно снизу (или наоборот). */
   public static void vFade(float x, float y, float w, float h, int color, int fromA, int toA, int bands) {
      if (h <= 0.0F || (fromA <= 1 && toA <= 1)) {
         return;
      }

      int n = Math.max(2, Math.min(24, bands));
      float bh = h / n;
      for (int i = 0; i < n; i++) {
         float t = (i + 0.5F) / n;
         int a = Math.round(fromA + (toA - fromA) * t);
         if (a > 1) {
            Draw.fill(x, y + i * bh, w, bh + 0.6F, Colors.withAlpha(color, a));
         }
      }
   }

   /** Угловое затенение панели: темнее в углах, светлее к центру. */
   public static void vignette(float x, float y, float w, float h, int alpha) {
      if (alpha <= 2) {
         return;
      }

      Draw.hGrad(x, y, w * 0.45F, h, Colors.withAlpha(-16777216, alpha), Colors.withAlpha(-16777216, 0));
      Draw.hGrad(x + w * 0.55F, y, w * 0.45F, h, Colors.withAlpha(-16777216, 0), Colors.withAlpha(-16777216, alpha));
   }

   /** Диагональный блик по верхней полосе — «пробегающий свет» (используется раз в несколько секунд). */
   public static void sheen(float x, float y, float w, float h, float pos, int alpha) {
      if (alpha <= 2) {
         return;
      }

      float sw = w * 0.34F;
      float sx = x + (w + sw * 2.0F) * pos - sw * 1.5F;
      Draw.clip(x, y, w, h);
      Draw.hGrad(sx, y, sw, h, Colors.withAlpha(-1, 0), Colors.withAlpha(-1, alpha));
      Draw.hGrad(sx + sw, y, sw, h, Colors.withAlpha(-1, alpha), Colors.withAlpha(-1, 0));
      Draw.unclip();
   }
}
