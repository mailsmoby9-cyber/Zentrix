package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Theme;
import org.joml.Vector4f;

/**
 * CustomSky ambience and fog color presets.
 * Hooked directly into FogRendererMixin with zero extra packets.
 */
public final class CustomSkyFeature {
   private CustomSkyFeature() {
   }

   public static boolean active() {
      return !PanicFeature.isActive() && Modules.CUSTOM_SKY.on() && Modules.CSKY_FOG.value;
   }

   public static Vector4f tintFogColor(Vector4f original) {
      if (original == null || !active()) {
         return original;
      }

      int rgb = presetRgb();
      float tr = ((rgb >> 16) & 255) / 255.0F;
      float tg = ((rgb >> 8) & 255) / 255.0F;
      float tb = (rgb & 255) / 255.0F;
      float mix = Math.max(0.15F, Math.min(1.0F, Modules.CSKY_STRENGTH.value));

      return new Vector4f(
         original.x + (tr - original.x) * mix,
         original.y + (tg - original.y) * mix,
         original.z + (tb - original.z) * mix,
         original.w
      );
   }

   private static int presetRgb() {
      return switch (Modules.CSKY_PRESET.index) {
         case 0 -> Theme.ACCENT_A & 0xFFFFFF; // Theme accent
         case 1 -> 0x16122E;                  // Space (deep cosmic indigo)
         case 2 -> 0xC85A32;                  // Sunset (warm amber-coral dusk)
         default -> 0x0B1022;                 // Midnight (sleek deep navy)
      };
   }
}
