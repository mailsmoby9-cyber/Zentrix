package dev.zentrix.ui;

public final class Ease {
   private Ease() {
   }

   public static float clamp(float v, float lo, float hi) {
      return v < lo ? lo : Math.min(v, hi);
   }

   public static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   public static float outCubic(float t) {
      float u = 1.0F - clamp(t, 0.0F, 1.0F);
      return 1.0F - u * u * u;
   }

   public static float outExpo(float t) {
      t = clamp(t, 0.0F, 1.0F);
      return t >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0 * t);
   }

   public static float out3(float t) {
      return outCubic(t);
   }

   public static float step(float cur, float target, float speed) {
      float k = 1.0F - (float)Math.exp(-Math.max(0.01F, speed));
      float next = cur + (target - cur) * k;
      return Math.abs(target - next) < 0.001F ? target : next;
   }

   public static float inOutCubic(float t) {
      t = clamp(t, 0.0F, 1.0F);
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
   }

   /** Квинта: самая «дорогая» кривая выезда — резкий старт, длинный мягкий хвост. */
   public static float outQuint(float t) {
      float u = 1.0F - clamp(t, 0.0F, 1.0F);
      return 1.0F - u * u * u * u * u;
   }

   public static float inOutQuint(float t) {
      t = clamp(t, 0.0F, 1.0F);
      return t < 0.5F ? 16.0F * t * t * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 5.0) / 2.0F;
   }

   /** Плавный S-переход (smoothstep) — для масок и глоу. */
   public static float smooth(float t) {
      t = clamp(t, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   /** «Импульс»: 0 -> 1 -> 0. Удобно для одноразовых вспышек. */
   public static float pulse(float t) {
      t = clamp(t, 0.0F, 1.0F);
      return (float)Math.sin(t * Math.PI);
   }

   public static float outBack(float t) {
      t = clamp(t, 0.0F, 1.0F);
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      float u = t - 1.0F;
      return 1.0F + c3 * u * u * u + c1 * u * u;
   }
}
