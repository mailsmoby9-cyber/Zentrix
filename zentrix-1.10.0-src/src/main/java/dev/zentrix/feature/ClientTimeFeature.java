package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

public final class ClientTimeFeature {
   private static boolean wasEnabled;

   private ClientTimeFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(ClientTimeFeature::onTick);
   }

   private static long targetTime() {
      return switch (Modules.CT_PRESET.index) {
         case 1 -> 1000L;
         case 2 -> 6000L;
         case 3 -> 12500L;
         case 4 -> 14000L;
         case 5 -> 18000L;
         default -> Math.round(Modules.CT_TIME.value);
      };
   }

   private static void onTick(MinecraftClient mc) {
      if (mc.world == null) {
         wasEnabled = false;
      } else {
         if (Modules.CLIENT_TIME.on()) {
            mc.world.setTime(mc.world.getTime(), targetTime(), false);
            wasEnabled = true;
         } else if (wasEnabled) {
            mc.world.setTime(mc.world.getTime(), mc.world.getTimeOfDay(), true);
            wasEnabled = false;
         }
      }
   }
}
