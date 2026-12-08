package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.util.math.Box;

public final class SafeWalkFeature {
   private static boolean forcingSneak = false;

   private SafeWalkFeature() {
   }

   public static void init() {
      ClientTickEvents.START_CLIENT_TICK.register(SafeWalkFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.SAFE_WALK.on() && mc.player != null && mc.world != null && mc.currentScreen == null) {
         ClientPlayerEntity p = mc.player;
         if (!p.isAlive() || !p.isOnGround() || p.getAbilities().flying || p.isGliding()) {
            release(mc);
         } else if (Modules.SW_BLOCKS_ONLY.value
            && !(p.getMainHandStack().getItem() instanceof BlockItem)
            && !(p.getOffHandStack().getItem() instanceof BlockItem)) {
            release(mc);
         } else {
            double edge = Modules.SW_EDGE.value;
            Box bb = p.getBoundingBox();
            double shrink = Math.min(0.28, edge);
            Box probe = new Box(bb.minX + shrink, bb.minY - 0.55, bb.minZ + shrink, bb.maxX - shrink, bb.minY - 0.02, bb.maxZ - shrink);
            boolean atEdge = mc.world.isSpaceEmpty(p, probe);
            if (atEdge) {
               mc.options.sneakKey.setPressed(true);
               forcingSneak = true;
            } else {
               release(mc);
            }
         }
      } else {
         release(mc);
      }
   }

   private static void release(MinecraftClient mc) {
      if (forcingSneak && mc != null && mc.options != null) {
         mc.options.sneakKey.setPressed(TriggerBotFeature.isPhysicallyPressed(mc, mc.options.sneakKey));
         forcingSneak = false;
      }
   }
}
