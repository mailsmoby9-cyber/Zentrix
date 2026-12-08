package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;

public final class AutoSprintFeature {
   private static boolean forcing;

   private AutoSprintFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AutoSprintFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      // TriggerBot.sprintLocked() покрывает окно между setSprinting(false) и ударом,
      // поэтому AutoSprint больше не возвращает спринт раньше времени (крит переставал засчитываться).
      if (Modules.AUTO_SPRINT.on() && mc.player != null && mc.currentScreen == null
         && !TriggerBotFeature.isTapActive() && !TriggerBotFeature.sprintLocked()) {
         GameOptions o = mc.options;
         boolean forward = o.forwardKey.isPressed() && !o.backKey.isPressed();
         boolean anyMove = o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed();
         if (forward) {
            o.sprintKey.setPressed(true);
            forcing = true;
            if (Modules.AS_KEEP_ON_HIT.value
               && !mc.player.isSprinting()
               && !mc.player.isUsingItem()
               && !mc.player.isSneaking()
               && !mc.player.horizontalCollision
               && mc.player.getHungerManager().getFoodLevel() > 6) {
               mc.player.setSprinting(true);
            }
         } else if (Modules.AS_OMNI.value
            && anyMove
            && !mc.player.isSneaking()
            && !mc.player.isUsingItem()
            && !mc.player.horizontalCollision
            && mc.player.getHungerManager().getFoodLevel() > 6) {
            mc.player.setSprinting(true);
            release(mc);
         } else {
            release(mc);
         }
      } else {
         release(mc);
      }
   }

   private static void release(MinecraftClient mc) {
      if (forcing && mc != null && mc.options != null) {
         boolean physSprint = !TriggerBotFeature.isTapActive() && TriggerBotFeature.isPhysicallyPressed(mc, mc.options.sprintKey);
         mc.options.sprintKey.setPressed(physSprint);
         forcing = false;
      }
   }
}
