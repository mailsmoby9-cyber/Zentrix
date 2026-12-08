package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;

public final class AutoToolFeature {
   private static int savedSlot = -1;

   private AutoToolFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AutoToolFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.AUTO_TOOL.on() && mc.player != null && mc.world != null && mc.currentScreen == null) {
         ClientPlayerEntity player = mc.player;
         if (!player.isCreative() && !player.isSpectator()) {
            boolean mining = mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof BlockHitResult bhr && bhr.getType() == Type.BLOCK;
            if (!mining) {
               restore(mc);
            } else {
               BlockHitResult bhr = (BlockHitResult)mc.crosshairTarget;
               BlockState state = mc.world.getBlockState(bhr.getBlockPos());
               if (!state.isAir() && !(state.getHardness(mc.world, bhr.getBlockPos()) < 0.0F)) {
                  PlayerInventory inv = player.getInventory();
                  int cur = inv.getSelectedSlot();
                  int bestSlot = cur;
                  float bestSpeed = scoreTool(inv.getStack(cur), state);

                  for (int i = 0; i < 9; i++) {
                     float sc = scoreTool(inv.getStack(i), state);
                     if (sc > bestSpeed + 0.01F) {
                        bestSpeed = sc;
                        bestSlot = i;
                     }
                  }

                  if (bestSlot != cur) {
                     if (savedSlot < 0) {
                        savedSlot = cur;
                     }

                     inv.setSelectedSlot(bestSlot);
                  }
               } else {
                  restore(mc);
               }
            }
         } else {
            restore(mc);
         }
      } else {
         restore(mc);
      }
   }

   private static float scoreTool(ItemStack stack, BlockState state) {
      if (stack.isEmpty()) {
         return 1.0F;
      }

      float speed = stack.getMiningSpeedMultiplier(state);
      if (stack.isSuitableFor(state)) {
         speed += 1.5F;
      }

      return speed;
   }

   private static void restore(MinecraftClient mc) {
      if (savedSlot >= 0) {
         if (Modules.TOOL_SWITCH_BACK.value && mc != null && mc.player != null) {
            mc.player.getInventory().setSelectedSlot(savedSlot);
         }

         savedSlot = -1;
      }
   }
}
