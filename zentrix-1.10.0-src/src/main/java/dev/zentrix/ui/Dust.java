package dev.zentrix.ui;

import java.util.Random;

public final class Dust {
   private static final int LUT_SIZE = 256;
   private static final int LUT_MASK = 255;
   private static final float RAD_TO_LUT = 40.743664F;
   private static final float[] SIN = new float[256];
   public final int n;
   private final float[] x;
   private final float[] y;
   private final float[] rise;
   private final float[] size;
   private final float[] phase;
   private final Random rng;

   /**
    * Быстрый синус по таблице на 256 отсчётов.
    * Таблица i-я = sin(2*pi*i/256), поэтому аргумент переводим в обороты,
    * а не «умножаем на 40.74»: раньше период был неверный и волна шла рывками.
    */
   private static float fastSin(float rad) {
      float turns = rad / 6.2831855F;
      int idx = (int)(turns * 256.0F) & 0xFF;
      return SIN[idx];
   }

   public Dust(int n, long seed, float w, float h) {
      this.n = n;
      this.rng = new Random(seed);
      this.x = new float[n];
      this.y = new float[n];
      this.rise = new float[n];
      this.size = new float[n];
      this.phase = new float[n];

      for (int i = 0; i < n; i++) {
         this.respawn(i, w, h);
         this.y[i] = this.rng.nextFloat() * h;
      }
   }

   private void respawn(int i, float w, float h) {
      this.x[i] = this.rng.nextFloat() * w;
      this.y[i] = h + 4.0F;
      this.rise[i] = 4.0F + this.rng.nextFloat() * 9.0F;
      this.size[i] = this.rng.nextFloat() < 0.25F ? 2.0F : 1.0F;
      this.phase[i] = this.rng.nextFloat() * 6.283F;
   }

   public void step(float dt, float time, float w, float h) {
      float t06 = time * 0.6F;
      float drift = 3.0F * dt;

      for (int i = 0; i < this.n; i++) {
         this.y[i] = this.y[i] - this.rise[i] * dt;
         this.x[i] = this.x[i] + fastSin(t06 + this.phase[i]) * drift;
         if (this.y[i] < -4.0F) {
            this.respawn(i, w, h);
         }
      }
   }

   public float x(int i) {
      return this.x[i];
   }

   public float y(int i) {
      return this.y[i];
   }

   public float size(int i) {
      return this.size[i];
   }

   public float alpha(int i, float h) {
      float edge = Math.min(this.y[i], h - this.y[i]) / 40.0F;
      return Ease.clamp(edge, 0.0F, 1.0F) * (0.4F + 0.6F * (0.5F + 0.5F * fastSin(this.phase[i] + this.y[i] * 0.05F)));
   }

   static {
      for (int i = 0; i < 256; i++) {
         SIN[i] = (float)Math.sin(i * 0.02454369260617026);
      }
   }
}
