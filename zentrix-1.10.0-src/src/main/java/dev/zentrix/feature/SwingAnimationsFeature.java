package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public final class SwingAnimationsFeature {
   private SwingAnimationsFeature() {
   }

   public static boolean isActive() {
      return !PanicFeature.isActive() && Modules.SWING_ANIMATIONS.on();
   }

   /** Adjusts vanilla hand swing duration based on SW_SPEED slider. */
   public static int adjustSwingDuration(int vanillaDuration) {
      if (!isActive()) {
         return vanillaDuration;
      }

      float speed = Math.max(0.4F, Math.min(2.5F, Modules.SW_SPEED.value));
      return Math.max(2, Math.round(vanillaDuration / speed));
   }

   /**
    * Applies custom first-person swing transform for the given style.
    * Invoked from HeldItemRendererMixin right before item rendering.
    */
   public static void apply(MatrixStack matrices, Arm arm, float swingProgress, float equipProgress) {
      if (!isActive() || swingProgress <= 0.001F) {
         return;
      }

      int side = arm == Arm.RIGHT ? 1 : -1;
      float smooth = Math.max(0.2F, Math.min(2.0F, Modules.SW_SMOOTH.value));
      // Shape the swing curve using smoothness: higher smoothness softens start/end acceleration
      float t = MathHelper.clamp(swingProgress, 0.0F, 1.0F);
      float eased = easeCurve(t, smooth);
      float sin = MathHelper.sin(eased * (float)Math.PI);
      float sinSqrt = MathHelper.sin(MathHelper.sqrt(eased) * (float)Math.PI);
      float sinSq = MathHelper.sin(eased * eased * (float)Math.PI);
      int style = Modules.SW_STYLE.index;

      switch (style) {
         case 0 -> { // Smooth — silky flowing diagonal swing
            matrices.translate(side * (-0.06F * sinSqrt), -0.05F * sin, -0.08F * sinSqrt);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (26.0F * sinSqrt)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-46.0F * sinSqrt));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (-18.0F * sin)));
         }
         case 1 -> { // Slash — crisp samurai diagonal cut
            matrices.translate(side * (-0.12F * sinSqrt), 0.04F * sin - 0.08F * sinSq, -0.10F * sinSqrt);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (38.0F * sinSqrt)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (32.0F * sin)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-72.0F * sinSqrt));
         }
         case 2 -> { // Spin — full 360 degree flourish spin
            matrices.translate(side * (-0.04F * sin), 0.03F * sin, -0.06F * sin);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360.0F * eased));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (16.0F * sin)));
         }
         case 3 -> { // Bonk — overhead heavy strike
            matrices.translate(0.0F, 0.09F * sin - 0.14F * sinSq, -0.09F * sinSqrt);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-88.0F * sinSqrt));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (-8.0F * sin)));
         }
         case 4 -> { // Side — classic sideways PvP sweep
            matrices.translate(side * (-0.16F * sinSqrt), -0.02F * sin, -0.04F * sin);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (62.0F * sinSqrt)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (-44.0F * sinSqrt)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-24.0F * sin));
         }
         case 5 -> { // Swipe — wide horizontal arc across screen
            matrices.translate(side * (-0.22F * sin), 0.02F * sinSqrt, -0.08F * sin);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (78.0F * sin)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30.0F * sinSqrt));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (22.0F * sinSq)));
         }
         case 6 -> { // Block — 1.7-inspired blockhit tilt & punch
            matrices.translate(side * (-0.11F * sinSqrt), 0.05F * sinSqrt, -0.09F * sin);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (42.0F * sinSqrt)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-54.0F * sinSqrt));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (-36.0F * sinSqrt)));
         }
         case 7 -> { // Push — sharp forward thrust jab
            matrices.translate(side * (-0.03F * sin), -0.03F * sin, -0.26F * sinSqrt);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-22.0F * sinSqrt));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (12.0F * sin)));
         }
         case 8 -> { // Flip — sleek horizontal wrist roll
            matrices.translate(side * (-0.07F * sin), 0.05F * sinSqrt, -0.08F * sin);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (-360.0F * eased)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-34.0F * sinSqrt));
         }
         default -> { // 9 = Wave — graceful sinusoidal figure-eight wave
            float wave = MathHelper.sin(eased * (float)(Math.PI * 2.0));
            matrices.translate(side * (-0.10F * sin + 0.05F * wave), 0.04F * wave, -0.10F * sinSqrt);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (30.0F * sin + 16.0F * wave)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-48.0F * sinSqrt));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (24.0F * wave)));
         }
      }
   }

   private static float easeCurve(float t, float smooth) {
      // Smoothness blends linear with cubic ease-in-out
      float cubic = t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) * 0.5F;
      float blend = MathHelper.clamp((smooth - 0.2F) / 1.8F, 0.0F, 1.0F);
      return MathHelper.lerp(blend, t, cubic);
   }
}
