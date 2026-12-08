package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public final class AutoTotemFeature {
   /** Индекс offhand в PlayerScreenHandler (магическая «40» из старых правок). */
   private static final int OFFHAND_SLOT = 40;
   private static final int OFFHAND_SWAP_BUTTON = 40;
   private static Item savedPrevItem = null;
   private static int savedFromSlot = -1;
   private static int cooldownTicks = 0;

   private AutoTotemFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AutoTotemFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (!Modules.AUTO_TOTEM.on() || mc.player == null || mc.interactionManager == null) {
         savedPrevItem = null;
         savedFromSlot = -1;
         cooldownTicks = 0;
      } else if (cooldownTicks > 0) {
         cooldownTicks--;
      } else {
         ClientPlayerEntity player = mc.player;
         if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
            if (mc.currentScreen == null && player.currentScreenHandler == player.playerScreenHandler) {
               float effHp = player.getHealth() + player.getAbsorptionAmount();
               boolean fallDanger = Modules.AT_FALL.value && player.fallDistance > 3.5 && !player.isGliding();
               boolean needTotem = Modules.AT_ALWAYS.value || effHp <= Modules.AT_HEALTH.value || fallDanger;
               ItemStack offhand = player.getOffHandStack();
               boolean holdingTotem = offhand.isOf(Items.TOTEM_OF_UNDYING);
               if (needTotem) {
                  if (holdingTotem) {
                     return;
                  }

                  int slot = findTotemScreenSlot(player);
                  if (slot < 0) {
                     return;
                  }

                  if (!offhand.isEmpty() && !offhand.isOf(Items.TOTEM_OF_UNDYING)) {
                     savedPrevItem = offhand.getItem();
                     savedFromSlot = slot;
                  }

                  mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, slot, OFFHAND_SLOT, SlotActionType.SWAP, player);
                  cooldownTicks = 2;
               } else if (Modules.AT_RETURN.value && holdingTotem && savedPrevItem != null && effHp > Modules.AT_HEALTH.value + 1.5F) {
                  int retSlot = findItemScreenSlot(player, savedPrevItem, savedFromSlot);
                  if (retSlot >= 0) {
                     mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, retSlot, OFFHAND_SLOT, SlotActionType.SWAP, player);
                     cooldownTicks = 2;
                  }

                  savedPrevItem = null;
                  savedFromSlot = -1;
               }
            }
         }
      }
   }

   private static int findTotemScreenSlot(ClientPlayerEntity player) {
      PlayerInventory inv = player.getInventory();

      for (int i = 9; i < 36; i++) {
         if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
            return 36 + i;
         }
      }

      return -1;
   }

   private static int findItemScreenSlot(ClientPlayerEntity player, Item item, int preferredScreenSlot) {
      PlayerInventory inv = player.getInventory();
      if (preferredScreenSlot >= 9 && preferredScreenSlot < 36) {
         if (inv.getStack(preferredScreenSlot).isOf(item)) {
            return preferredScreenSlot;
         }
      } else if (preferredScreenSlot >= 36 && preferredScreenSlot <= 44 && inv.getStack(preferredScreenSlot - 36).isOf(item)) {
         return preferredScreenSlot;
      }

      for (int i = 9; i < 36; i++) {
         if (inv.getStack(i).isOf(item)) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (inv.getStack(i).isOf(item)) {
            return 36 + i;
         }
      }

      return -1;
   }
}
