package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.AttributeModifiersComponent.Entry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

public final class AutoArmorFeature {
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final int[] SCREEN_ARMOR_IDX = new int[]{5, 6, 7, 8};
   private static long lastActionMs = 0L;

   private AutoArmorFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AutoArmorFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.AUTO_ARMOR.on() && mc.player != null && mc.interactionManager != null) {
         ClientPlayerEntity player = mc.player;
         if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
            if (Modules.AA_ARMOR_ONLY_INV.value) {
               if (!(mc.currentScreen instanceof InventoryScreen)) {
                  return;
               }
            } else if (mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen)) {
               return;
            }

            if (player.currentScreenHandler == player.playerScreenHandler) {
               long now = System.currentTimeMillis();
               if (now - lastActionMs >= (long)Modules.AA_ARMOR_DELAY.value) {
                  PlayerInventory inv = player.getInventory();

                  for (int a = 0; a < 4; a++) {
                     EquipmentSlot slot = ARMOR_SLOTS[a];
                     ItemStack current = player.getEquippedStack(slot);
                     double curScore = scoreArmor(current, slot);
                     int bestScreenSlot = -1;
                     double bestScore = curScore;

                     for (int i = 0; i < 36; i++) {
                        ItemStack st = inv.getStack(i);
                        double sc = scoreArmor(st, slot);
                        if (sc > bestScore + 0.05) {
                           bestScore = sc;
                           bestScreenSlot = i < 9 ? 36 + i : i;
                        }
                     }

                     if (bestScreenSlot >= 0) {
                        int syncId = player.playerScreenHandler.syncId;
                        int armorIdx = SCREEN_ARMOR_IDX[a];
                        if (current.isEmpty()) {
                           mc.interactionManager.clickSlot(syncId, bestScreenSlot, 0, SlotActionType.QUICK_MOVE, player);
                        } else {
                           mc.interactionManager.clickSlot(syncId, bestScreenSlot, 0, SlotActionType.PICKUP, player);
                           mc.interactionManager.clickSlot(syncId, armorIdx, 0, SlotActionType.PICKUP, player);
                           mc.interactionManager.clickSlot(syncId, bestScreenSlot, 0, SlotActionType.PICKUP, player);
                        }

                        lastActionMs = now;
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private static double scoreArmor(ItemStack stack, EquipmentSlot wantedSlot) {
      if (stack != null && !stack.isEmpty()) {
         EquippableComponent eq = (EquippableComponent)stack.get(DataComponentTypes.EQUIPPABLE);
         if (eq != null && eq.slot() == wantedSlot) {
            double armor = 0.0;
            double toughness = 0.0;
            AttributeModifiersComponent mods = (AttributeModifiersComponent)stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            if (mods != null) {
               for (Entry entry : mods.modifiers()) {
                  if (entry.attribute().equals(EntityAttributes.ARMOR)) {
                     armor += entry.modifier().value();
                  } else if (entry.attribute().equals(EntityAttributes.ARMOR_TOUGHNESS)) {
                     toughness += entry.modifier().value();
                  }
               }
            }

            double durBonus = 0.0;
            int maxDmg = stack.getMaxDamage();
            if (maxDmg > 0) {
               durBonus = (double)(maxDmg - stack.getDamage()) / maxDmg * 0.5;
            }

            double enchBonus = stack.hasEnchantments() ? 1.2 : 0.0;
            return armor * 2.0 + toughness * 1.4 + enchBonus + durBonus;
         } else {
            return 0.0;
         }
      } else {
         return 0.0;
      }
   }
}
