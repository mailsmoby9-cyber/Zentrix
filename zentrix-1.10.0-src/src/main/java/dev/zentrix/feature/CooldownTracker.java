package dev.zentrix.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class CooldownTracker {
   private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
   private static final List<ActiveCooldown> ACTIVE_OUT = new ArrayList<>(12);
   private static final Comparator<ActiveCooldown> BY_REMAINING = Comparator.comparingDouble(a -> a.remainingSec);
   private static final Pattern SEC_PATTERN = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(?:сек|sec|s\\b|с\\b)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

   // Pre-allocated singletons (zero per-tick allocation; fireworks explicitly excluded)
   private static final ItemStack[] DEFAULT_WATCH = new ItemStack[]{
      new ItemStack(Items.ENDER_PEARL),
      new ItemStack(Items.GOLDEN_APPLE),
      new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
      new ItemStack(Items.CHORUS_FRUIT),
      new ItemStack(Items.SHIELD),
      new ItemStack(Items.WIND_CHARGE),
      new ItemStack(Items.ENDER_EYE),
      new ItemStack(Items.DRIED_KELP),
      new ItemStack(Items.TOTEM_OF_UNDYING)
   };

   private CooldownTracker() {
   }

   public static void clear() {
      ENTRIES.clear();
   }

   private static boolean isExcluded(Item item) {
      return item == Items.FIREWORK_ROCKET;
   }

   private static boolean isExcludedId(Identifier id) {
      if (id == null) {
         return false;
      }
      String p = id.getPath();
      return p.contains("firework") || p.contains("rocket");
   }

   /** Called from ClientPlayNetworkHandlerMixin when server sends CooldownUpdateS2CPacket. */
   public static void onServerCooldown(Identifier groupId, int durationTicks) {
      if (groupId == null || isExcludedId(groupId)) {
         return;
      }

      String key = groupId.toString();
      if (durationTicks <= 0) {
         ENTRIES.remove(key);
         return;
      }

      ItemStack icon = resolveIconForGroup(groupId);
      if (!icon.isEmpty() && isExcluded(icon.getItem())) {
         return;
      }

      long now = System.currentTimeMillis();
      float totalSec = durationTicks / 20.0F;
      String label = icon.isEmpty() ? prettifyId(groupId.getPath()) : icon.getName().getString();
      ENTRIES.put(key, new Entry(key, icon, label, now, now + (long)(totalSec * 1000.0F), totalSec));
   }

   /** Also parses server actionbar/chat cooldown messages for servers with custom plugin cooldowns. */
   public static void onServerMessage(String text) {
      if (text == null || text.isEmpty()) {
         return;
      }

      String low = text.toLowerCase(Locale.ROOT);
      if (low.contains("фейерверк") || low.contains("салют") || low.contains("firework") || low.contains("ракет")) {
         return;
      }

      if (!low.contains("кд")
         && !low.contains("подожд")
         && !low.contains("перезаряд")
         && !low.contains("cooldown")
         && !low.contains("wait ")
         && !low.contains("осталось")) {
         return;
      }

      Matcher m = SEC_PATTERN.matcher(low);
      if (!m.find()) {
         return;
      }

      float sec;
      try {
         sec = Float.parseFloat(m.group(1).replace(',', '.'));
      } catch (NumberFormatException ignored) {
         return;
      }

      if (sec <= 0.1F || sec > 600.0F) {
         return;
      }

      ItemStack matched = matchItemFromText(low);
      if (matched.isEmpty()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && mc.player != null) {
            ItemStack main = mc.player.getMainHandStack();
            if (!main.isEmpty() && !isExcluded(main.getItem())) {
               matched = main.copyWithCount(1);
            }
         }
      }

      if (matched.isEmpty() || isExcluded(matched.getItem())) {
         return;
      }

      String key = "msg:" + Registries.ITEM.getId(matched.getItem());
      long now = System.currentTimeMillis();
      Entry prev = ENTRIES.get(key);
      float total = prev != null && prev.totalSec >= sec ? prev.totalSec : sec;
      ENTRIES.put(key, new Entry(key, matched, matched.getName().getString(), now, now + (long)(sec * 1000.0F), total));
   }

   /** Syncs with vanilla ItemCooldownManager every client tick to keep progress accurate on all servers. */
   public static void tick(MinecraftClient mc) {
      long now = System.currentTimeMillis();
      if (mc == null || mc.player == null || mc.world == null) {
         if (!ENTRIES.isEmpty()) {
            ENTRIES.clear();
         }
         return;
      }

      ItemCooldownManager mgr = mc.player.getItemCooldownManager();
      PlayerInventory inv = mc.player.getInventory();

      int invSize = inv.size();
      for (int i = 0; i < invSize; i++) {
         syncStack(mgr, inv.getStack(i), now);
      }

      syncStack(mgr, mc.player.getOffHandStack(), now);
      for (ItemStack def : DEFAULT_WATCH) {
         if (mgr.isCoolingDown(def)) {
            syncStack(mgr, def, now);
         }
      }

      if (!ENTRIES.isEmpty()) {
         Iterator<Map.Entry<String, Entry>> it = ENTRIES.entrySet().iterator();
         while (it.hasNext()) {
            Entry e = it.next().getValue();
            if (e.endMs <= now) {
               it.remove();
            } else if (!e.key.startsWith("msg:") && !e.icon.isEmpty() && !mgr.isCoolingDown(e.icon) && now - e.startMs > 250L) {
               it.remove();
            }
         }
      }
   }

   private static void syncStack(ItemCooldownManager mgr, ItemStack stack, long now) {
      if (stack == null || stack.isEmpty() || isExcluded(stack.getItem()) || !mgr.isCoolingDown(stack)) {
         return;
      }

      Identifier group = mgr.getGroup(stack);
      if (isExcludedId(group)) {
         return;
      }

      String key = group != null ? group.toString() : Registries.ITEM.getId(stack.getItem()).toString();
      float prog = mgr.getCooldownProgress(stack, 0.0F);
      Entry existing = ENTRIES.get(key);
      if (existing != null) {
         if (existing.icon.isEmpty()) {
            existing.icon = stack.copyWithCount(1);
            existing.label = stack.getName().getString();
         }

         if (prog > 0.0F && prog <= 1.0F && existing.totalSec > 0.05F) {
            long estEnd = now + (long)(prog * existing.totalSec * 1000.0F);
            if (Math.abs(estEnd - existing.endMs) > 350L) {
               existing.endMs = estEnd;
            }
         }
      } else {
         float estTotal = estimateDefaultDuration(stack.getItem());
         long remMs = (long)(Math.max(0.05F, prog) * estTotal * 1000.0F);
         ENTRIES.put(key, new Entry(key, stack.copyWithCount(1), stack.getName().getString(), now, now + remMs, estTotal));
      }
   }

   public static List<ActiveCooldown> active() {
      ACTIVE_OUT.clear();
      if (ENTRIES.isEmpty()) {
         return ACTIVE_OUT;
      }

      long now = System.currentTimeMillis();
      for (Entry e : ENTRIES.values()) {
         long remMs = e.endMs - now;
         if (remMs > 40L) {
            float remSec = remMs / 1000.0F;
            float frac = e.totalSec > 0.01F ? Math.max(0.0F, Math.min(1.0F, remSec / e.totalSec)) : 0.0F;
            ACTIVE_OUT.add(new ActiveCooldown(e.icon, e.label, remSec, frac));
         }
      }

      if (ACTIVE_OUT.size() > 1) {
         ACTIVE_OUT.sort(BY_REMAINING);
      }
      return ACTIVE_OUT;
   }

   private static ItemStack resolveIconForGroup(Identifier groupId) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null && mc.player != null) {
         ItemCooldownManager mgr = mc.player.getItemCooldownManager();
         PlayerInventory inv = mc.player.getInventory();

         for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (!st.isEmpty() && groupId.equals(mgr.getGroup(st))) {
               return st.copyWithCount(1);
            }
         }

         ItemStack off = mc.player.getOffHandStack();
         if (!off.isEmpty() && groupId.equals(mgr.getGroup(off))) {
            return off.copyWithCount(1);
         }
      }

      if (Registries.ITEM.containsId(groupId)) {
         Item item = Registries.ITEM.get(groupId);
         if (item != Items.AIR && !isExcluded(item)) {
            return new ItemStack(item);
         }
      }

      return ItemStack.EMPTY;
   }

   private static ItemStack matchItemFromText(String low) {
      if (low.contains("чарк") || low.contains("enchanted") || low.contains("зачарован")) {
         return new ItemStack(Items.ENCHANTED_GOLDEN_APPLE);
      } else if (low.contains("яблок") || low.contains("гепл") || low.contains("gapple") || low.contains("golden apple")) {
         return new ItemStack(Items.GOLDEN_APPLE);
      } else if (low.contains("жемчуг") || low.contains("пёрл") || low.contains("перл") || low.contains("pearl")) {
         return new ItemStack(Items.ENDER_PEARL);
      } else if (low.contains("хорус") || low.contains("chorus")) {
         return new ItemStack(Items.CHORUS_FRUIT);
      } else if (low.contains("щит") || low.contains("shield")) {
         return new ItemStack(Items.SHIELD);
      } else if (low.contains("тотем") || low.contains("totem")) {
         return new ItemStack(Items.TOTEM_OF_UNDYING);
      } else if (low.contains("трапк") || low.contains("дезор") || low.contains("пласт") || low.contains("смерч")) {
         return new ItemStack(Items.NETHERITE_SCRAP);
      } else {
         return ItemStack.EMPTY;
      }
   }

   private static float estimateDefaultDuration(Item item) {
      if (item == Items.ENDER_PEARL || item == Items.CHORUS_FRUIT) {
         return 1.0F;
      } else if (item == Items.SHIELD) {
         return 5.0F;
      } else if (item == Items.WIND_CHARGE) {
         return 0.5F;
      } else {
         return 3.0F;
      }
   }

   private static String prettifyId(String path) {
      String[] parts = path.split("_");
      StringBuilder sb = new StringBuilder();

      for (String p : parts) {
         if (!p.isEmpty()) {
            if (sb.length() > 0) {
               sb.append(' ');
            }

            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
         }
      }

      return sb.toString();
   }

   public record ActiveCooldown(ItemStack icon, String label, float remainingSec, float fraction) {
   }

   private static final class Entry {
      final String key;
      ItemStack icon;
      String label;
      final long startMs;
      long endMs;
      final float totalSec;

      Entry(String key, ItemStack icon, String label, long startMs, long endMs, float totalSec) {
         this.key = key;
         this.icon = icon;
         this.label = label;
         this.startMs = startMs;
         this.endMs = endMs;
         this.totalSec = totalSec;
      }
   }
}
