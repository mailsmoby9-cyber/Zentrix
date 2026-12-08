package dev.zentrix.feature;

public final class TpsTracker {
   private static final int WINDOW = 14;
   private static final float[] SAMPLES = new float[WINDOW];
   private static float sum;
   private static int count = 0;
   private static int cursor = 0;
   private static long lastPacketNs = 0L;
   private static float smoothedTps = 20.0F;

   private TpsTracker() {
   }

   public static void onWorldTimePacket() {
      long now = System.nanoTime();
      if (lastPacketNs != 0L) {
         double sec = (now - lastPacketNs) / 1.0E9;
         if (sec >= 0.08 && sec <= 15.0) {
            float sample = (float)Math.max(0.0, Math.min(20.0, 20.0 / sec));
            float replaced = SAMPLES[cursor];
            SAMPLES[cursor] = sample;
            cursor = (cursor + 1) % WINDOW;
            if (count < WINDOW) {
               count++;
            }

            // бегущая сумма: раньше 14 слотов складывались на каждый пакет времени мира
            sum -= replaced;
            sum += sample;
            smoothedTps = sum / count;
         }
      }

      lastPacketNs = now;
   }

   public static float getTps() {
      if (lastPacketNs == 0L || count == 0) {
         return 20.0F;
      }

      double since = (System.nanoTime() - lastPacketNs) / 1.0E9;
      if (since > 2.2) {
         // Server stalled / lagging — smoothly decay estimated TPS
         float lagTps = (float)Math.max(0.0, Math.min(20.0, 20.0 / since));
         return Math.min(smoothedTps, lagTps);
      }

      return smoothedTps;
   }

   public static void reset() {
      count = 0;
      cursor = 0;
      sum = 0.0F;
      lastPacketNs = 0L;
      smoothedTps = 20.0F;
   }
}
