package dev.zentrix.ui;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;

public final class Theme {
   public static int ACCENT_A;
   public static int ACCENT_B;
   public static int ACCENT;
   public static int BODY;
   public static int WIN_BG;
   public static int PANEL;
   public static int SIDEBAR;
   public static int CARD;
   public static int CARD_HOVER;
   public static int CARD_BORDER;
   public static int TRACK;
   public static int TRACK_OFF;
   public static int CHIP;
   public static int TEXT;
   public static int TEXT_DIM;
   public static int TEXT_FAINT;
   public static int TEXT_MUTED;
   public static int OFF_TEXT;
   public static int GLOW;
   public static int LINE;
   public static int DIVIDER;
   public static int EDGE;
   public static int HOVER_TINT;
   public static int DIM;
   public static int SHADOW;
   public static int KNOB;
   public static int KNOB_OFF;
   public static int KNOB_RING;
   public static int BADGE_SEL;
   public static int PILL;
   public static int ON_PILL;
   public static int ON_ACCENT;
   public static int LOGO;
   public static int GOOD;

   // ---- сетка и радиусы: единственный источник истины для всего интерфейса ----
   /** Шаг сетки: любой отступ и высота кратны 2, всё, что «на глаз», запрещено. */
   public static final float GRID = 2.0F;
   /** Высота шапки карточки модуля. */
   public static final float CARD_H = 34.0F;
   /** Радиусы: только эти четыре значения. */
   public static final float R_XS = 3.0F;
   public static final float R_SM = 4.5F;
   public static final float R_MD = 6.0F;
   public static final float R_LG = 10.0F;
   /** Вертикальные отступы, чтобы строки не «дрожали» относительно сетки. */
   public static final float ROW_BOOL = 24.0F;
   public static final float ROW_SLIDER = 30.0F;
   public static final float ROW_MODE = 24.0F;
   public static final float ROW_GAP = 5.0F;
   // монохром: 8 палитр = 8 градаций серого, от графита до чистого белого
   private static final int[][] PALETTES = new int[][]{
      {-1, -1, -1, -1, -16777216, -1},
      {-2039584, -3355444, -3355444, -1, -16777216, -1},
      {-4144960, -5592406, -5592406, -1, -16777216, -1},
      {-6250336, -7566196, -7566196, -1, -16777216, -1},
      {-8355712, -9868951, -9868951, -1, -16777216, -1},
      {-9868951, -11184811, -11184811, -1, -16777216, -1},
      {-11842741, -13158601, -13158601, -1, -16777216, -1},
      {-1, -3355444, -3355444, -1, -16777216, -1}
   };   private static float lastT = -1.0F;
   private static int lastPal = -1;
   private static long lastChromaMs = -1L;

   private Theme() {
   }

   public static void sync() {
      update(UiState.light ? 1.0F : 0.0F);
   }

   public static int paletteCount() {
      return PALETTES.length + 1;
   }

   public static int swatch(int idx, boolean light) {
      if (idx >= PALETTES.length) {
         float wave = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() % 2400L / 2400.0 * Math.PI * 2.0);
         int v = light ? silverMix(90, 150, wave) : silverMix(200, 255, wave);
         return v;
      } else {
         int safe = Math.max(0, Math.min(PALETTES.length - 1, idx));
         return light ? PALETTES[safe][2] : PALETTES[safe][0];
      }
   }

   /** Строго серый цвет заданной яркости (0..255) — без цветовых каналов. */
   private static int silverMix(int from, int to, float t) {
      int v = Math.round(from + (to - from) * Math.max(0.0F, Math.min(1.0F, t)));
      return 0xFF000000 | v << 16 | v << 8 | v;
   }

   private static int m(int dark, int light, float t) {
      return Colors.lerp(dark, light, t);
   }

   public static void update(float t) {
      int pal = Modules.ACCENT_PALETTE != null ? Modules.ACCENT_PALETTE.index : 0;
      boolean chroma = pal >= PALETTES.length;
      long nowMs = System.currentTimeMillis();
      if (chroma || t != lastT || pal != lastPal) {
         if (!chroma || t != lastT || pal != lastPal || nowMs - lastChromaMs >= 30L) {
            lastT = t;
            lastPal = pal;
            lastChromaMs = nowMs;
            int accDarkA;
            int accDarkB;
            int accLightA;
            int accLightB;
            int onAccDark;
            int onAccLight;
            if (chroma) {
               // «Серебряное мерцание» вместо радуги: яркость ходит между #C8C8C8 и #FFFFFF.
               // Интерфейс обязан оставаться чёрно-белым, поэтому hue здесь больше не нужен.
               float wave = 0.5F + 0.5F * (float)Math.sin(nowMs % 2400L / 2400.0 * Math.PI * 2.0);
               int a = silverMix(200, 255, wave);
               int b = silverMix(170, 230, wave);
               accDarkA = a;
               accDarkB = b;
               accLightA = silverMix(90, 150, wave);
               accLightB = silverMix(120, 190, wave);
               onAccDark = -16777216;
               onAccLight = -1;
            } else {
               int safe = Math.max(0, Math.min(PALETTES.length - 1, pal));
               int[] p = PALETTES[safe];
               accDarkA = p[0];
               accDarkB = p[1];
               accLightA = p[2];
               accLightB = p[3];
               onAccDark = p[4];
               onAccLight = p[5];
            }

            ACCENT_A = m(accDarkA, accLightA, t);
            ACCENT_B = m(accDarkB, accLightB, t);
            ACCENT = ACCENT_A;
            // Поверхности: интерфейс чёрный. Окно #070707, карточка #0E0E0E,
            // наведение #151515. Светлая тема остаётся как альтернатива.
            BODY = m(0xFF070707, -8566310, t);
            WIN_BG = BODY;
            PANEL = m(0xFF090909, -5590862, t);
            SIDEBAR = m(0xFF050505, -171601672, t);
            CARD = m(0xFF0E0E0E, -1, t);
            CARD_HOVER = m(0xFF151515, -855049, t);
            CARD_BORDER = m(0xFF1F1F1F, -3683628, t);
            TRACK = m(0xFF1A1A1A, -1644306, t);
            TRACK_OFF = m(0xFF232323, -3551784, t);
            CHIP = m(0xFF141414, -1841684, t);
            // Три уровня контраста текста — и ни одним больше.
            TEXT = m(0xFFF7F7F7, -15724268, t);
            TEXT_DIM = m(0xFF979797, -14013388, t);
            TEXT_FAINT = m(0xFF5A5A5A, -9736064, t);
            TEXT_MUTED = TEXT_FAINT;
            OFF_TEXT = m(0xFF3E3E3E, -7433310, t);
            GLOW = ACCENT_A;
            LINE = m(-14013388, 638587156, t);
            DIVIDER = LINE;
            EDGE = m(-14013388, 940577044, t);
            HOVER_TINT = m(385875967, 269488404, t);
            DIM = m(-1375205108, 1644693772, t);
            SHADOW = m(335544320, 234881024, t);
            KNOB = ACCENT_A;
            KNOB_OFF = m(-4934476, -1, t);
            KNOB_RING = m(1879048192, -1, t);
            BADGE_SEL = m(-14013388, -2828320, t);
            PILL = m(-854792, -15329509, t);
            ON_PILL = m(-15724268, -1, t);
            ON_ACCENT = m(onAccDark, onAccLight, t);
            LOGO = ACCENT_A;
            GOOD = ACCENT_A;
         }
      }
   }


   public static void outline(float x, float y, float w, float h, float r, int c) {
      outline(x, y, w, h, r, 1.5F, c);
   }

   public static void outline(float x, float y, float w, float h, float r, float thickness, int c) {
      if (c >>> 24 != 0 && !(w <= 2.0F) && !(h <= 2.0F)) {
         float ins = Math.min(r * 0.7F, Math.min(w, h) * 0.25F);
         Draw.fill(x + ins, y, Math.max(0.0F, w - ins * 2.0F), thickness, c);
         Draw.fill(x + ins, y + h - thickness, Math.max(0.0F, w - ins * 2.0F), thickness, c);
         Draw.fill(x, y + ins, thickness, Math.max(0.0F, h - ins * 2.0F), c);
         Draw.fill(x + w - thickness, y + ins, thickness, Math.max(0.0F, h - ins * 2.0F), c);
      }
   }

   public static void box(float x, float y, float w, float h, float r, float borderW, int borderCol, int fillCol) {
      Draw.rrect(x, y, w, h, r, borderCol);
      float bw = Math.max(1.0F, borderW);
      Draw.rrect(x + bw, y + bw, Math.max(0.0F, w - bw * 2.0F), Math.max(0.0F, h - bw * 2.0F), Math.max(1.0F, r - bw * 0.65F), fillCol);
   }

   public static int accent(float t) {
      return Colors.lerp(ACCENT_A, ACCENT_B, t);
   }

   static {
      update(0.0F);
   }
}
