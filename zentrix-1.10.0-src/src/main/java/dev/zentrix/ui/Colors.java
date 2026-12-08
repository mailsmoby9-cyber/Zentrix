package dev.zentrix.ui;

public final class Colors {
   private Colors() {
   }

   public static int withAlpha(int c, int a) {
      return (a & 0xFF) << 24 | c & 16777215;
   }

   public static int scaleAlpha(int c, float f) {
      if (f >= 0.999F) {
         return c;
      }

      if (f <= 0.0F) {
         return c & 16777215;
      }

      int a = (int)((c >>> 24) * f + 0.5F);
      return a << 24 | c & 16777215;
   }

   public static int lerp(int a, int b, float t) {
      if (t <= 0.0F) {
         return a;
      }

      if (t >= 1.0F) {
         return b;
      }

      int aa = a >>> 24 & 0xFF;
      int ba = b >>> 24 & 0xFF;
      int ar = a >>> 16 & 0xFF;
      int br = b >>> 16 & 0xFF;
      int ag = a >>> 8 & 0xFF;
      int bg = b >>> 8 & 0xFF;
      int ab = a & 0xFF;
      int bb = b & 0xFF;
      int oa = (int)(aa + (ba - aa) * t + 0.5F);
      int or = (int)(ar + (br - ar) * t + 0.5F);
      int og = (int)(ag + (bg - ag) * t + 0.5F);
      int ob = (int)(ab + (bb - ab) * t + 0.5F);
      return oa << 24 | or << 16 | og << 8 | ob;
   }
}
