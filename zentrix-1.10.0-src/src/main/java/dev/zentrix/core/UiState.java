package dev.zentrix.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class UiState {
   public static final int MAX_FRIENDS = 100;
   public static final int MAX_WAYPOINTS = 100;
   public static boolean light;
   public static boolean sideCollapsed;
   public static Category category;
   public static String panicCode = "0909";
   private static final Set<String> COLLAPSED = new HashSet<>();
   private static final Set<String> FAVORITES = new LinkedHashSet<>();
   private static final List<String> FRIENDS = new ArrayList<>();
   private static final List<UiState.Waypoint> WAYPOINTS = new ArrayList<>();
   private static final Set<String> HUD_WAYPOINTS = new LinkedHashSet<>();
   private static final Map<String, UiState.HudPos> HUD_POS = new LinkedHashMap<>();

   private UiState() {
   }

   public static void resetHudLayout() {
      HUD_POS.clear();
      HUD_POS.put("watermark", new UiState.HudPos(0.015F, 0.02F));
      HUD_POS.put("binds", new UiState.HudPos(0.015F, 0.105F));
      HUD_POS.put("cooldowns", new UiState.HudPos(0.015F, 0.255F));
      HUD_POS.put("staff", new UiState.HudPos(0.015F, 0.39F));
      HUD_POS.put("waypoints", new UiState.HudPos(0.015F, 0.525F));
      HUD_POS.put("potions", new UiState.HudPos(0.84F, 0.025F));
      HUD_POS.put("targethud", new UiState.HudPos(0.555F, 0.56F));
      HUD_POS.put("notifications", new UiState.HudPos(0.815F, 0.8F));
      HUD_POS.put("armor", new UiState.HudPos(0.5F, 0.865F));
      HUD_POS.put("keystrokes", new UiState.HudPos(0.015F, 0.68F));
      HUD_POS.put("coords", new UiState.HudPos(0.015F, 0.935F));
      HUD_POS.put("arraylist", new UiState.HudPos(0.985F, 0.02F));
      HUD_POS.put("cps", new UiState.HudPos(0.015F, 0.865F));
      HUD_POS.put("session", new UiState.HudPos(0.84F, 0.34F));
   }

   public static UiState.HudPos hudPos(String id) {
      return HUD_POS.computeIfAbsent(id, k -> new UiState.HudPos(0.02F, 0.02F));
   }

   public static void setHudPos(String id, float x, float y) {
      UiState.HudPos p = hudPos(id);
      p.x = Math.max(0.0F, Math.min(1.0F, x));
      p.y = Math.max(0.0F, Math.min(1.0F, y));
   }

   public static Map<String, UiState.HudPos> allHudPositions() {
      return HUD_POS;
   }

   /** Сброс всех виджетов HUD в левый верхний угол (кнопка «Reset layout»). */
   public static void resetHudPositions() {
      for (UiState.HudPos p : HUD_POS.values()) {
         p.x = 0.02F;
         p.y = 0.02F;
      }
   }

   public static boolean isOpen(Module m) {
      return !COLLAPSED.contains(m.name);
   }

   public static void setOpen(Module m, boolean open) {
      if (open) {
         COLLAPSED.remove(m.name);
      } else {
         COLLAPSED.add(m.name);
      }
   }

   public static boolean anyOpen(List<Module> modules) {
      for (Module m : modules) {
         if (!m.settings.isEmpty() && isOpen(m)) {
            return true;
         }
      }

      return false;
   }

   public static void setAllOpen(List<Module> modules, boolean open) {
      for (Module m : modules) {
         if (!m.settings.isEmpty()) {
            setOpen(m, open);
         }
      }
   }

   public static boolean isFav(Module m) {
      return FAVORITES.contains(m.name);
   }

   public static void setFav(Module m, boolean on) {
      if (on) {
         FAVORITES.add(m.name);
      } else {
         FAVORITES.remove(m.name);
      }
   }

   public static int favCount() {
      return FAVORITES.size();
   }

   static Set<String> favorites() {
      return FAVORITES;
   }

   public static List<String> friends() {
      return FRIENDS;
   }

   public static boolean addFriend(String name) {
      String n = name.trim();
      if (!n.isEmpty() && FRIENDS.size() < 100 && !hasFriend(n)) {
         FRIENDS.add(n);
         return true;
      } else {
         return false;
      }
   }

   public static boolean isFriend(String name) {
      return hasFriend(name);
   }

   public static boolean hasFriend(String name) {
      int n = FRIENDS.size();
      if (n != 0 && name != null) {
         for (int i = 0; i < n; i++) {
            if (FRIENDS.get(i).equalsIgnoreCase(name)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static void removeFriend(int i) {
      if (i >= 0 && i < FRIENDS.size()) {
         FRIENDS.remove(i);
      }
   }

   public static boolean removeFriend(String name) {
      return name == null ? false : FRIENDS.removeIf(f -> f.equalsIgnoreCase(name));
   }

   public static List<UiState.Waypoint> waypoints() {
      return WAYPOINTS;
   }

   public static boolean addWaypoint(UiState.Waypoint w) {
      if (WAYPOINTS.size() >= 100) {
         return false;
      }

      WAYPOINTS.add(w);
      HUD_WAYPOINTS.add(w.name());
      return true;
   }

   public static void removeWaypoint(int i) {
      if (i >= 0 && i < WAYPOINTS.size()) {
         UiState.Waypoint removed = WAYPOINTS.remove(i);
         HUD_WAYPOINTS.remove(removed.name());
      }
   }

   public static Set<String> hudWaypointNames() {
      return HUD_WAYPOINTS;
   }

   public static boolean isWaypointSelectedForHud(UiState.Waypoint w) {
      return w != null && HUD_WAYPOINTS.contains(w.name());
   }

   public static void toggleWaypointHud(UiState.Waypoint w) {
      if (w == null) {
         return;
      }

      if (!HUD_WAYPOINTS.remove(w.name())) {
         HUD_WAYPOINTS.add(w.name());
      }
   }

   public static List<UiState.Waypoint> selectedHudWaypoints() {
      List<UiState.Waypoint> out = new ArrayList<>();
      for (UiState.Waypoint w : WAYPOINTS) {
         if (HUD_WAYPOINTS.contains(w.name())) {
            out.add(w);
         }
      }
      return out;
   }

   public static boolean matches(String haystack, String needle) {
      return haystack.toLowerCase(Locale.ROOT).contains(needle);
   }

   static {
      resetHudLayout();
   }

   public static final class HudPos {
      public float x;
      public float y;

      public HudPos(float x, float y) {
         this.x = x;
         this.y = y;
      }
   }

   public record Waypoint(String name, int x, int y, int z, String dim) {
   }
}
