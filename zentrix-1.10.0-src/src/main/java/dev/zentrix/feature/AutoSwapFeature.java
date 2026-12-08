package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiSounds;
import dev.zentrix.ui.AutoSwapScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Flexible legit GTA-style radial AutoSwap controller.
 * - Configurable active wheel categories
 * - Mainhand mode: if "Prefer empty slot" is enabled and item is in inventory, moves it into a free hotbar slot first
 * - Single clean human-paced swap action after natural micro-delay
 */
public final class AutoSwapFeature {
   /** Индекс offhand в PlayerScreenHandler (магическая «40» из старых правок). */
   private static final int OFFHAND_SLOT = 40;
   public enum CategorySlot {
      TOTEM("Totem", Items.TOTEM_OF_UNDYING),
      TALISMAN("Sphere", Items.PLAYER_HEAD),
      GAPPLE("GApple", Items.ENCHANTED_GOLDEN_APPLE),
      SHIELD("Shield", Items.SHIELD),
      PEARL("Pearl", Items.ENDER_PEARL),
      UTILITY("Crystal", Items.END_CRYSTAL);

      public final String label;
      public final Item fallbackIcon;

      CategorySlot(String label, Item fallbackIcon) {
         this.label = label;
         this.fallbackIcon = fallbackIcon;
      }

      public boolean isEnabledInWheel() {
         return switch (this) {
            case TOTEM -> Modules.ASW_TOTEM.value;
            case TALISMAN -> Modules.ASW_SPHERE.value;
            case GAPPLE -> Modules.ASW_GAPPLE.value;
            case SHIELD -> Modules.ASW_SHIELD.value;
            case PEARL -> Modules.ASW_PEARL.value;
            case UTILITY -> Modules.ASW_UTILITY.value;
         };
      }
   }

   private static CategorySlot pendingSwap = null;
   private static long executeAtNs = 0L;

   private AutoSwapFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(AutoSwapFeature::onTick);
   }

   public static List<CategorySlot> activeSlots() {
      CategorySlot[] all = CategorySlot.values();
      List<CategorySlot> list = new ArrayList<>(all.length);
      for (CategorySlot s : all) {
         if (s.isEnabledInWheel()) {
            list.add(s);
         }
      }
      if (list.isEmpty()) {
         list.add(CategorySlot.TOTEM);
      }
      return list;
   }

   public static void openWheel(MinecraftClient mc, int triggerKey) {
      if (mc == null || mc.player == null || PanicFeature.isActive() || !Modules.AUTO_SWAP.on()) {
         return;
      }

      if (mc.currentScreen instanceof AutoSwapScreen) {
         mc.setScreen(null);
         return;
      }

      if (mc.currentScreen == null) {
         UiSounds.click();
         mc.setScreen(new AutoSwapScreen(triggerKey));
      }
   }

   public static void queueSwap(CategorySlot slot) {
      if (slot == null) {
         return;
      }

      long baseMs = Math.round(Modules.ASW_DELAY.value);
      long jitter = ThreadLocalRandom.current().nextLong(-10L, 14L);
      long delayMs = Math.max(18L, baseMs + jitter);
      pendingSwap = slot;
      executeAtNs = System.nanoTime() + delayMs * 1_000_000L;
   }

   private static void onTick(MinecraftClient mc) {
      if (PanicFeature.isActive() || !Modules.AUTO_SWAP.on() || mc.player == null || mc.interactionManager == null) {
         pendingSwap = null;
         return;
      }

      if (pendingSwap == null || System.nanoTime() < executeAtNs) {
         return;
      }

      if (mc.currentScreen != null) {
         return;
      }

      CategorySlot target = pendingSwap;
      pendingSwap = null;
      performLegitSwap(mc, mc.player, target);
   }

   private static void performLegitSwap(MinecraftClient mc, ClientPlayerEntity player, CategorySlot cat) {
      if (player.currentScreenHandler != player.playerScreenHandler) {
         return;
      }

      int screenSlot = findScreenSlot(player, cat);
      if (screenSlot < 0) {
         return;
      }

      boolean toOffhand = Modules.ASW_TARGET.index == 0;
      if (toOffhand) {
         if (matches(player.getOffHandStack(), cat)) {
            return;
         }

         mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, screenSlot, OFFHAND_SLOT, SlotActionType.SWAP, player);
         UiSounds.toggle(true);
      } else {
         // Mainhand mode:
         // 1) Already on hotbar -> just select that hotbar slot
         if (screenSlot >= 36 && screenSlot <= 44) {
            player.getInventory().setSelectedSlot(screenSlot - 36);
            UiSounds.toggle(true);
            return;
         }

         // 2) In inventory: if Prefer empty slot is ON, find a free hotbar slot first; else swap into current slot
         int targetHotbar = player.getInventory().getSelectedSlot();
         if (Modules.ASW_EMPTY_SLOT.value) {
            int freeSlot = findEmptyHotbarSlot(player);
            if (freeSlot >= 0) {
               targetHotbar = freeSlot;
            }
         }

         mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, screenSlot, targetHotbar, SlotActionType.SWAP, player);
         player.getInventory().setSelectedSlot(targetHotbar);
         UiSounds.toggle(true);
      }
   }

   private static int findEmptyHotbarSlot(ClientPlayerEntity player) {
      PlayerInventory inv = player.getInventory();
      for (int i = 0; i < 9; i++) {
         if (inv.getStack(i).isEmpty()) {
            return i;
         }
      }
      return -1;
   }

   public static ItemStack findPreviewStack(ClientPlayerEntity player, CategorySlot cat) {
      if (player == null) {
         return new ItemStack(cat.fallbackIcon);
      }

      if (matches(player.getOffHandStack(), cat)) {
         return player.getOffHandStack();
      }

      int idx = findInventoryIndex(player, cat);
      if (idx >= 0) {
         return player.getInventory().getStack(idx);
      }

      return ItemStack.EMPTY;
   }

   public static int countInInventory(ClientPlayerEntity player, CategorySlot cat) {
      if (player == null) {
         return 0;
      }

      int total = 0;
      if (matches(player.getOffHandStack(), cat)) {
         total += player.getOffHandStack().getCount();
      }

      PlayerInventory inv = player.getInventory();
      for (int i = 0; i < 36; i++) {
         ItemStack st = inv.getStack(i);
         if (matches(st, cat)) {
            total += st.getCount();
         }
      }

      return total;
   }

   private static int findScreenSlot(ClientPlayerEntity player, CategorySlot cat) {
      int idx = findInventoryIndex(player, cat);
      if (idx < 0) {
         return -1;
      }
      return idx < 9 ? 36 + idx : idx;
   }

   private static int findInventoryIndex(ClientPlayerEntity player, CategorySlot cat) {
      PlayerInventory inv = player.getInventory();
      for (int i = 0; i < 9; i++) {
         if (matches(inv.getStack(i), cat)) {
            return i;
         }
      }

      for (int i = 9; i < 36; i++) {
         if (matches(inv.getStack(i), cat)) {
            return i;
         }
      }

      return -1;
   }

   public static boolean matches(ItemStack st, CategorySlot cat) {
      if (st == null || st.isEmpty()) {
         return false;
      }

      return switch (cat) {
         case TOTEM -> st.isOf(Items.TOTEM_OF_UNDYING);
         case TALISMAN -> st.isOf(Items.PLAYER_HEAD)
            || (st.isOf(Items.TOTEM_OF_UNDYING) && st.hasGlint())
            || st.isOf(Items.HEART_OF_THE_SEA)
            || st.isOf(Items.NETHER_STAR);
         case GAPPLE -> st.isOf(Items.ENCHANTED_GOLDEN_APPLE) || st.isOf(Items.GOLDEN_APPLE) || st.isOf(Items.GOLDEN_CARROT);
         case SHIELD -> st.isOf(Items.SHIELD);
         case PEARL -> st.isOf(Items.ENDER_PEARL) || st.isOf(Items.CHORUS_FRUIT);
         case UTILITY -> st.isOf(Items.END_CRYSTAL)
            || st.isOf(Items.FIREWORK_ROCKET)
            || st.isOf(Items.WIND_CHARGE)
            || st.isOf(Items.EXPERIENCE_BOTTLE)
            || st.isOf(Items.COBWEB);
      };
   }
}
