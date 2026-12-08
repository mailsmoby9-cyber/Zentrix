package dev.zentrix.ui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

public final class Draw {
   private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

   /** Один лог на класс проблемы: без спама в консоль каждый кадр. */
   private static void warnOnce(String key, Throwable t) {
      if (WARNED.add(key)) {
         org.slf4j.LoggerFactory.getLogger("zentrix").debug("[zentrix] {}: {}", key, t.toString());
      }
   }

   public static final boolean ALL_HEAVY = true;
   public static final float DEFAULT_SCALE = 0.85F;
   private static final int STEPS = 23;
   public static float S = 0.85F;
   private static int step = stepOf(0.85F);
   public static final float FH = 9.0F;
   private static final Identifier ROUND = Identifier.of("zentrix", "textures/gui/round.png");
   private static final Identifier ICONS_SDF = Identifier.of("zentrix", "textures/gui/icons_sdf.png");
   private static boolean iconSdf = true;
   /** Identifier -> номер ячейки SDF-атласа (-1 = нет в атласе). Без кэша на каждую иконку
    *  каждый кадр строились две подстроки — это сотни объектов в секунду. */
   private static final java.util.Map<Identifier, Integer> ICON_CELLS = new java.util.HashMap<>();
   private static final int TEX = 128;
   private static final int HALF = 64;
   private static final Map<String, Float> WIDTH_REG = new HashMap<>(512);
   private static final Map<String, Float> WIDTH_HVY = new HashMap<>(512);
   private static final Map<String, Float> WIDTH_TAB_REG = new HashMap<>(256);
   private static final Map<String, Float> WIDTH_TAB_HVY = new HashMap<>(256);
   private static final Map<String, Draw.RollState> ROLL = new HashMap<>(32);
   private static float gradStep = 6.0F;
   private static boolean low;
   private static DrawContext g;
   private static TextRenderer tr;
   private static float ox;
   private static float oy;
   private static float mul = 1.0F;

   private Draw() {
   }

   private static int stepOf(float s) {
      return Math.max(0, Math.min(22, Math.round((s - 0.1F) / 0.05F)));
   }

   /**
    * Масштаб текста держим непрерывным, а не по 23 ступеням.
    * Раньше шаг квантования переключался посреди перетаскивания ползунка:
    * вся раскладка пересчитывалась, окно перескакивало — это и было «дёрганье».
    */
   public static boolean setScale(float s) {
      float c = Math.max(0.10F, Math.min(1.20F, s));
      // отличаем только реальные изменения, погрешность плавающей точки не считаем
      if (Math.abs(c - S) < 1.0E-4F) {
         return false;
      }

      S = c;
      // ступень нужна только для округления пикселей атласа, берём ближайшую
      step = stepOf(c);
      return true;
   }

   /**
    * Парная к begin(). Нужна, чтобы статическое состояние (g/tr/ox/oy/mul) не «протекало»
    * в следующий экран: раньше begin вызывали 15 раз, а сбрасывали никогда.
    */
   public static void end() {
      g = null;
      tr = null;
      ox = 0.0F;
      oy = 0.0F;
      mul = 1.0F;
   }

   public static void begin(DrawContext ctx, TextRenderer renderer) {
      // Новая пачка рисования — сбрасываем накопленные поля, иначе они «протекают»
      // из предыдущего вызова (после введения end() это стало безопасно и предсказуемо).
      ox = 0.0F;
      oy = 0.0F;
      mul = 1.0F;
      g = ctx;
      tr = renderer;
      oy = 0.0F;
      ox = 0.0F;
      mul = 1.0F;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null && mc.getWindow() != null) {
         FontAtlas.beginFrame(mc.getWindow().getScaleFactor());
      }
   }

   // ---- стек 2D-трансформаций (масштаб вокруг точки) ----
   // В 1.21.11 у DrawContext есть Matrix3x2fStack; проще накапливать масштаб в Draw
   // и применять к координатам сами: так не нужно трогать scissor и батчи.
   private static float tx = 0.0F;
   private static float ty = 0.0F;
   private static float tscl = 1.0F;
   private static float tx2 = 0.0F;
   private static float ty2 = 0.0F;
   private static float tscl2 = 1.0F;
   private static float tmx = 0.0F;
   private static float tmy = 0.0F;
   private static float tmx2 = 0.0F;
   private static float tmy2 = 0.0F;

   /** Начать масштабирование относительно точки (cx, cy). */
   public static void pushTransform(float cx, float cy, float scale) {
      tx2 = tx;
      ty2 = ty;
      tscl2 = tscl;
      tmx2 = tmx;
      tmy2 = tmy;
      tmx = cx;
      tmy = cy;
      tscl = scale;
      tx = 0.0F;
      ty = 0.0F;
   }

   public static void popTransform() {
      tx = tx2;
      ty = ty2;
      tscl = tscl2;
      tmx = tmx2;
      tmy = tmy2;
   }

   /** Точка в системе текущей трансформации. */
   public static float mx(float x) {
      return x * tscl + mxt();
   }

   public static float my(float y) {
      return y * tscl + myt();
   }

   private static float mxt() {
      return tmx - tmx * tscl + tx;
   }

   private static float myt() {
      return tmy - tmy * tscl + ty;
   }

   public static void origin(float x, float y) {
      ox = x;
      oy = y;
   }

   public static void lowFx(boolean on) {
      gradStep = on ? 14.0F : 6.0F;
      low = on;
   }

   public static float alpha(float a) {
      float prev = mul;
      mul *= a;
      return prev;
   }

   public static void restore(float prev) {
      mul = prev;
   }

   public static void fill(float x, float y, float w, float h, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0) {
         int x1 = Math.round(x * S + ox);
         int y1 = Math.round(y * S + oy);
         int x2 = Math.round((x + w) * S + ox);
         int y2 = Math.round((y + h) * S + oy);
         if (w > 0.0F && x2 <= x1) {
            x2 = x1 + 1;
         }

         if (h > 0.0F && y2 <= y1) {
            y2 = y1 + 1;
         }

         if (x2 > x1 && y2 > y1) {
            g.fill(x1, y1, x2, y2, c);
         }
      }
   }

   private static void corner(int x, int y, int size, int u, int v, int c) {
      g.drawTexture(RenderPipelines.GUI_TEXTURED, ROUND, x, y, u, v, size, size, 64, 64, 128, 128, c);
   }

   public static void rrect(float x, float y, float w, float h, float r, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0 && !(w <= 0.0F) && !(h <= 0.0F)) {
         x = mx(x);
         y = my(y);
         w *= tscl;
         h *= tscl;
         r *= tscl;
         int x1 = Math.round(x * S + ox);
         int y1 = Math.round(y * S + oy);
         int x2 = Math.round((x + w) * S + ox);
         int y2 = Math.round((y + h) * S + oy);
         if (x2 > x1 && y2 > y1) {
            int rad = Math.round(Math.min(r * S, Math.min(x2 - x1, y2 - y1) / 2.0F));
            GuiBatch.drawRRect(g, ROUND, x1, y1, x2, y2, rad, c);
         }
      }
   }

   public static void circle(float cx, float cy, float r, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0 && !(r <= 0.0F)) {
         cx = mx(cx);
         cy = my(cy);
         r *= tscl;
         int d = Math.round(r * 2.0F * S);
         if (d < 2) {
            d = 2;
         }

         int x = Math.round(cx * S + ox - d / 2.0F);
         int y = Math.round(cy * S + oy - d / 2.0F);
         g.drawTexture(RenderPipelines.GUI_TEXTURED, ROUND, x, y, 0.0F, 0.0F, d, d, 128, 128, 128, 128, c);
      }
   }

   public static void hGrad(float x, float y, float w, float h, int c1, int c2) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         int sc1 = Colors.scaleAlpha(c1, mul);
         int sc2 = Colors.scaleAlpha(c2, mul);
         if ((sc1 >>> 24) == 0 && (sc2 >>> 24) == 0) {
            return;
         }
         int x1 = Math.round(x * S + ox);
         int y1 = Math.round(y * S + oy);
         int x2 = Math.round((x + w) * S + ox);
         int y2 = Math.round((y + h) * S + oy);
         if (x2 <= x1) x2 = x1 + 1;
         if (y2 <= y1) y2 = y1 + 1;
         GuiBatch.drawHGrad(g, x1, y1, x2, y2, sc1, sc2);
      }
   }

   public static void hGradSmooth(float x, float y, float w, float h, float r, int cLeft, int cMid, int cRight) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         int sl = Colors.scaleAlpha(cLeft, mul);
         int sm = Colors.scaleAlpha(cMid, mul);
         int sr = Colors.scaleAlpha(cRight, mul);
         if ((sl >>> 24) == 0 && (sm >>> 24) == 0 && (sr >>> 24) == 0) {
            return;
         }
         int x1 = Math.round(x * S + ox);
         int y1 = Math.round(y * S + oy);
         int x2 = Math.round((x + w) * S + ox);
         int y2 = Math.round((y + h) * S + oy);
         if (x2 <= x1 || y2 <= y1) {
            return;
         }
         if (r > 1.0F && x2 - x1 > 4) {
            int cap = Math.min((x2 - x1) / 2, Math.max(2, Math.round(r * S)));
            GuiBatch.drawRRect(g, ROUND, x1, y1, x1 + cap * 2, y2, cap, sl);
            GuiBatch.drawHGrad3(g, x1 + cap, y1, x2, y2, sl, sm, sr);
         } else {
            GuiBatch.drawHGrad3(g, x1, y1, x2, y2, sl, sm, sr);
         }
      }
   }

   public static void clip(float x, float y, float w, float h) {
      g.enableScissor(Math.round(x * S + ox), Math.round(y * S + oy), Math.round((x + w) * S + ox), Math.round((y + h) * S + oy));
   }

   public static void unclip() {
      g.disableScissor();
   }

   public static void icon(Identifier id, float x, float y, float size, int tex, int c) {
      c = Colors.scaleAlpha(c, mul);
      x = mx(x);
      y = my(y);
      size *= tscl;
      int s = Math.round(size * S);
      if (c >>> 24 == 0 || s <= 0) {
         return;
      }
      int px = Math.round(x * S + ox);
      int py = Math.round(y * S + oy);

      // SDF-путь: атлас расстояний + свой шейдер => гладкая кромка на любом размере.
      if (iconSdf && ShaderGui.iconSdfReady()) {
         Integer cached = ICON_CELLS.get(id);
         if (cached == null) {
            cached = IconSdf.indexOf(iconName(id));
            ICON_CELLS.put(id, cached);
         }
         int cell = cached;
         if (cell >= 0) {
            float U = IconSdf.ATLAS;
            float u0 = cell % IconSdf.COLS * (float)IconSdf.CELL / U;
            float v0 = (float)(cell / IconSdf.COLS * IconSdf.CELL) / U;
            float du = (float)IconSdf.CELL / U;
            g.drawTexture(ShaderGui.iconPipeline(), ICONS_SDF, px, py, u0, v0, s, s,
               IconSdf.CELL, IconSdf.CELL, IconSdf.ATLAS, IconSdf.ATLAS, c);
            return;
         }
      }

      g.drawTexture(RenderPipelines.GUI_TEXTURED, id, px, py, 0.0F, 0.0F, s, s, tex, tex, tex, tex, c);
   }

   /** «zentrix:textures/gui/icons/check.png» -> «check». */
   private static String iconName(Identifier id) {
      String path = id.getPath();
      int slash = path.lastIndexOf('/');
      String file = slash >= 0 ? path.substring(slash + 1) : path;
      int dot = file.lastIndexOf('.');
      return dot > 0 ? file.substring(0, dot) : file;
   }

   /** Фолбэк на исходные PNG, если SDF-атлас недоступен. */
   public static void setIconSdf(boolean on) {
      iconSdf = on;
   }

   public static void iconRot(Identifier id, float cx, float cy, float size, int tex, float angle, int c) {
      Matrix3x2fStack m = g.getMatrices();
      float px = cx * S + ox;
      float py = cy * S + oy;
      m.pushMatrix();
      m.translate(px, py);
      m.rotate(angle);
      m.translate(-px, -py);
      icon(id, cx - size / 2.0F, cy - size / 2.0F, size, tex, c);
      m.popMatrix();
   }

   public static void guiSprite(Identifier sprite, float x, float y, float size, int c) {
      c = Colors.scaleAlpha(c, mul);
      int s = Math.round(size * S);
      if (c >>> 24 != 0 && s > 0) {
         g.drawGuiTexture(RenderPipelines.GUI_TEXTURED, sprite, Math.round(x * S + ox), Math.round(y * S + oy), s, s, c);
      }
   }

   public static void uvQuad(Identifier tex, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int c) {
      c = Colors.scaleAlpha(c, mul);
      int pw = Math.round(w * S);
      int ph = Math.round(h * S);
      if (c >>> 24 != 0 && pw > 0 && ph > 0 && tex != null) {
         int px = Math.round(x * S + ox);
         int py = Math.round(y * S + oy);
         int V = 1024;
         float u = u0 * 1024.0F;
         float v = v0 * 1024.0F;
         int rw = Math.max(1, Math.round((u1 - u0) * 1024.0F));
         int rh = Math.max(1, Math.round((v1 - v0) * 1024.0F));
         g.drawTexture(RenderPipelines.GUI_TEXTURED, tex, px, py, u, v, pw, ph, rw, rh, 1024, 1024, c);
      }
   }

   public static void playerFace2d(Identifier skinTex, float x, float y, float size, int c) {
      c = Colors.scaleAlpha(c, mul);
      int s = Math.round(size * S);
      if (c >>> 24 != 0 && s > 0 && skinTex != null) {
         int px = Math.round(x * S + ox);
         int py = Math.round(y * S + oy);
         g.drawTexture(RenderPipelines.GUI_TEXTURED, skinTex, px, py, 8.0F, 8.0F, s, s, 8, 8, 64, 64, c);
         int pad = Math.max(1, Math.round(s * 0.04F));
         g.drawTexture(RenderPipelines.GUI_TEXTURED, skinTex, px - pad, py - pad, 40.0F, 8.0F, s + pad * 2, s + pad * 2, 8, 8, 64, 64, c);
      }
   }

   public static void playerHead(SkinTextures skin, float x, float y, float size, int c) {
      if (skin != null) {
         playerFace2d(skin.body().texturePath(), x, y, size, c);
      }
   }

   public static void entityHead3d(LivingEntity entity, float x, float y, float w, float h) {
      if (entity != null && !(mul < 0.08F)) {
         int x1 = Math.round(x * S + ox);
         int y1 = Math.round(y * S + oy);
         int x2 = Math.round((x + w) * S + ox);
         int y2 = Math.round((y + h) * S + oy);
         if (x2 - x1 >= 4 && y2 - y1 >= 4) {
            try {
               float boxH = y2 - y1;
               float entH = Math.max(0.45F, entity.getHeight());
               float entW = Math.max(0.45F, entity.getWidth());
               float eyeH = entity.getEyeHeight(entity.getPose());
               float headZoom = Math.min(2.15F, Math.max(0.85F, 1.35F / Math.max(0.55F, entW)));
               int size = Math.max(8, Math.round(boxH * 0.56F * headZoom));
               float yOffset = (eyeH - entH * 0.5F) * 0.85F - 0.1F;
               float lookX = (x1 + x2) * 0.5F + boxH * 0.65F;
               float lookY = (y1 + y2) * 0.5F - boxH * 0.12F;
               InventoryScreen.drawEntity(g, x1, y1, x2, y2, size, yOffset, lookX, lookY, entity);
            } catch (Throwable t) {
               // 2D-головы не критичны: рисуем точку вместо падения экрана, но след оставляем.
               warnOnce("head2d", t);
            }
         }
      }
   }

   public static void texPx(Identifier id, int x, int y, int w, int h, int texW, int texH, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0 && w > 0 && h > 0) {
         g.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0.0F, 0.0F, w, h, texW, texH, texW, texH, c);
      }
   }

   private static boolean heavy(boolean strong) {
      return strong || S > 0.71F;
   }

   public static String sanitize(String s) {
      return FontAtlas.sanitize(s);
   }

   public static void text(String s, float x, float y, int c, boolean strong) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 >= 6 && s != null && !s.isEmpty()) {
         FontAtlas.draw(g, tr, s, mx(x) * S + ox, my(y) * S + oy, tscl, c, heavy(strong), false);
      }
   }

   /**
    * Акцентная строка: ключевые слова белым (hard 255) и на один шаг жирнее.
    * Цвет остальных слов берётся из переданного, поэтому подложка/выключенное состояние не ломаются.
    */
   public static void textAccent(String s, float x, float y, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 >= 6 && s != null && !s.isEmpty()) {
         FontAtlas.draw(g, tr, s, x * S + ox, y * S + oy, 1.0F, c, true, false);
      }
   }

   public static void textBold(String s, float x, float y, int c, boolean strong) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 >= 6 && s != null && !s.isEmpty()) {
         FontAtlas.draw(g, tr, s, mx(x) * S + ox, my(y) * S + oy, tscl, c, true, false);
      }
   }

   /** #FFFFFF с прозрачностью исходного цвета — «важные слова белым». */
   public static int pureWhite(int c) {
      return (c & 0xFF000000) | 0xFFFFFF;
   }

   public static void textTabular(String s, float x, float y, int c, boolean strong) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 >= 6 && s != null && !s.isEmpty()) {
         FontAtlas.draw(g, tr, s, mx(x) * S + ox, my(y) * S + oy, tscl, c, heavy(strong), true);
      }
   }

   public static float widthTabular(String s, boolean strong) {
      if (s != null && !s.isEmpty()) {
         boolean hv = heavy(strong);
         Map<String, Float> cache = hv ? WIDTH_TAB_HVY : WIDTH_TAB_REG;
         Float w = cache.get(s);
         if (w == null) {
            if (cache.size() > 1024) {
               cache.clear();
            }

            w = FontAtlas.width(s, hv, true, tr);
            cache.put(s, w);
         }

         return w;
      } else {
         return 0.0F;
      }
   }

   public static float width(String s, boolean strong) {
      if (s != null && !s.isEmpty()) {
         boolean hv = heavy(strong);
         Map<String, Float> cache = hv ? WIDTH_HVY : WIDTH_REG;
         Float w = cache.get(s);
         if (w == null) {
            if (cache.size() > 1400) {
               cache.clear();
            }

            w = FontAtlas.width(s, hv, tr);
            cache.put(s, w);
         }

         return w;
      } else {
         return 0.0F;
      }
   }

   public static void textCentered(String s, float cx, float y, int c, boolean strong) {
      text(s, cx - width(s, strong) / 2.0F, y, c, strong);
   }

   public static void textCenteredAccent(String s, float cx, float y, int c) {
      textAccent(s, cx - width(s, true) / 2.0F, y, c);
   }

   public static String fit(String s, float maxW, boolean strong) {
      if (s == null) {
         return "";
      }

      // Кэш: результат зависит только от строки, ширины и веса, а вызывается это
      // десятки раз за кадр для одних и тех же подписей. Ключ собирается один раз,
      // подстрока — только при первом промахе.
      int wq = Math.round(maxW * 0.5F);
      String key = (strong ? "1" : "0") + wq + "|" + s;
      String hit = FIT_CACHE.get(key);
      if (hit != null) {
         return hit;
      }

      String out = fitSlow(s, maxW, strong);
      if (FIT_CACHE.size() > 1800) {
         FIT_CACHE.clear();
      }

      FIT_CACHE.put(key, out);
      return out;
   }

   private static final Map<String, String> FIT_CACHE = new HashMap<>();

   private static String fitSlow(String s, float maxW, boolean strong) {
      String clean = FontAtlas.sanitize(s);
      if (!clean.isEmpty() && !(width(clean, strong) <= maxW)) {
         boolean hv = heavy(strong);
         float ellW = FontAtlas.charWidth('…', hv, false, tr);
         float limit = maxW - ellW;
         if (limit <= 0.0F) {
            return clean.substring(0, 1) + "…";
         }

         float acc = 0.0F;
         int cut = 1;
         int i = 0;

         for (int n = clean.length(); i < n; i++) {
            float cw = FontAtlas.charWidth(clean.charAt(i), hv, false, tr);
            if (acc + cw > limit) {
               break;
            }

            acc += cw;
            cut = i + 1;
         }

         return clean.substring(0, cut) + "…";
      } else {
         return clean;
      }
   }

   public static void glowText(String s, float x, float y, int c, boolean strong, float glow) {
      if (glow > 0.02F && !low && s != null && !s.isEmpty()) {
         float gAmt = Math.min(1.0F, glow);
         boolean hv = heavy(strong);
         int c1 = Colors.scaleAlpha(Colors.withAlpha(Theme.GLOW, Math.round(40.0F * gAmt)), mul);
         // Координаты в «дизайнерских» единицах: FontAtlas сам умножает на Draw.S.
         // Раньше сюда шли уже умноженные px/py — свечение уезжало от текста.
         float d1 = 0.85F;
         if (c1 >>> 24 >= 6) {
            FontAtlas.draw(g, tr, s, x - d1 + ox, y - d1 * 0.5F + oy, 1.0F, c1, hv);
            FontAtlas.draw(g, tr, s, x + d1 + ox, y + d1 * 0.5F + oy, 1.0F, c1, hv);
         }
      }

      text(s, x, y, c, strong);
   }

   public static void rollingText(String key, String value, double numericValue, float x, float y, int c, boolean strong, boolean rightAlign) {
      Draw.RollState st = ROLL.computeIfAbsent(key, k -> new Draw.RollState());
      long now = System.nanoTime();
      float dt = st.lastNs == 0L ? 0.016F : Math.min(0.05F, (float)(now - st.lastNs) / 1.0E9F);
      st.lastNs = now;
      if (!value.equals(st.cur)) {
         if (!st.cur.isEmpty()) {
            st.prev = st.cur;
            if (!Double.isNaN(st.lastNum) && !Double.isNaN(numericValue) && numericValue != st.lastNum) {
               st.dir = numericValue > st.lastNum ? 1 : -1;
            } else {
               st.dir = 1;
            }

            st.anim = 0.0F;
         }

         st.cur = value;
         st.lastNum = numericValue;
      }

      if (st.anim < 1.0F) {
         st.anim = Math.min(1.0F, st.anim + dt * 7.5F);
      }

      float curW = widthTabular(value, strong);
      float drawX = rightAlign ? x - curW : x;
      if (!(st.anim >= 0.99F) && !st.prev.isEmpty() && !low) {
         float e = Ease.outExpo(st.anim);
         float prevW = widthTabular(st.prev, strong);
         float clipW = Math.max(curW, prevW) + 4.0F;
         float clipX = rightAlign ? x - clipW + 2.0F : x - 2.0F;
         clip(clipX, y - 2.0F, clipW, 13.0F);
         float shift = 11.0F * st.dir;
         float prevX = rightAlign ? x - prevW : x;
         boolean hv = heavy(strong);
         if (st.prev.length() == value.length()) {
            float cx = drawX;
            int colSteady = Colors.scaleAlpha(c, mul);
            int colOld = Colors.scaleAlpha(c, mul * (1.0F - e));
            int colNew = Colors.scaleAlpha(c, mul * e);

            for (int i = 0; i < value.length(); i++) {
               char chNew = value.charAt(i);
               char chOld = st.prev.charAt(i);
               float cw = FontAtlas.charWidth(chNew, hv, true, tr);
               if (chNew == chOld) {
                  FontAtlas.drawChar(g, tr, chNew, cx * S + ox, y * S + oy, 1.0F, colSteady, hv, true);
               } else {
                  FontAtlas.drawChar(g, tr, chOld, cx * S + ox, (y - shift * e) * S + oy, 1.0F, colOld, hv, true);
                  FontAtlas.drawChar(g, tr, chNew, cx * S + ox, (y + shift * (1.0F - e)) * S + oy, 1.0F, colNew, hv, true);
               }

               cx += cw;
            }
         } else {
            float aPrev = alpha(1.0F - e);
            textTabular(st.prev, prevX, y - shift * e, c, strong);
            restore(aPrev);
            float aCur = alpha(e);
            textTabular(value, drawX, y + shift * (1.0F - e), c, strong);
            restore(aCur);
         }

         unclip();
      } else {
         textTabular(value, drawX, y, c, strong);
      }
   }

   public static void textScaled(String s, float cx, float y, int c, boolean strong, float k) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 >= 6 && s != null && !s.isEmpty()) {
         boolean hv = heavy(strong);
         // Порядок важен: FontAtlas.draw умножает позицию на Draw.S САМ. Раньше здесь
         // координата тоже умножались на S, и глифы уезжали вбок/вниз — так и появлялось
         // «наложение» в кнопке «Активировать» при масштабе != 1.
         float w = width(s, strong) * k;
         FontAtlas.draw(g, tr, s, cx - w / 2.0F + ox, y + oy, k, c, hv);
      }
   }

   public static void ellipse(float cx, float cy, float rx, float ry, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0 && !(rx <= 0.0F) && !(ry <= 0.0F)) {
         int w = Math.max(2, Math.round(rx * 2.0F * S));
         int h = Math.max(2, Math.round(ry * 2.0F * S));
         int x = Math.round(cx * S + ox - w / 2.0F);
         int y = Math.round(cy * S + oy - h / 2.0F);
         g.drawTexture(RenderPipelines.GUI_TEXTURED, ROUND, x, y, 0.0F, 0.0F, w, h, 128, 128, 128, 128, c);
      }
   }

   public static void fillPx(int x1, int y1, int x2, int y2, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0 && x2 > x1 && y2 > y1) {
         g.fill(x1, y1, x2, y2, c);
      }
   }

   public static void ellipsePx(float cx, float cy, float rx, float ry, int c) {
      c = Colors.scaleAlpha(c, mul);
      if (c >>> 24 != 0 && !(rx <= 0.0F) && !(ry <= 0.0F)) {
         int w = Math.max(2, Math.round(rx * 2.0F));
         int h = Math.max(2, Math.round(ry * 2.0F));
         g.drawTexture(RenderPipelines.GUI_TEXTURED, ROUND, Math.round(cx - w / 2.0F), Math.round(cy - h / 2.0F), 0.0F, 0.0F, w, h, 128, 128, 128, 128, c);
      }
   }

   public static void warm(String s) {
      FontAtlas.ready();
   }

   private static final class RollState {
      String cur = "";
      String prev = "";
      double lastNum = Double.NaN;
      int dir = 1;
      float anim = 1.0F;
      long lastNs = 0L;
   }
}
