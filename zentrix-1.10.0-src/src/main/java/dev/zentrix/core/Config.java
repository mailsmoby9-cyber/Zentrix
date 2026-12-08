package dev.zentrix.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.zentrix.feature.PanicFeature;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Config {
   private static final int VERSION = 6;
   private static final Logger LOG = LoggerFactory.getLogger("zentrix");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private Config() {
   }

   static Path path() {
      return FabricLoader.getInstance().getConfigDir().resolve("zentrix-dlc.json");
   }

   public static synchronized void load() {
      Path p = path();
      if (Files.isRegularFile(p)) {
         try {
            JsonElement root = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) {
               return;
            }

            JsonObject o = root.getAsJsonObject();
            int version = (int)num(o, "version", 1.0);
            UiState.light = bool(o, "light", false);
            I18n.set(version >= 2 && "EN".equals(str(o, "lang", "RU")) ? I18n.Lang.EN : I18n.Lang.RU);
            UiState.category = category(str(o, "category", ""));
            applyModules(obj(o, "modules"), true);
            // миграция v6: у Speed раньше был другой диапазон (макс. 25),
            // поэтому старое значение 25 читалось как «медленно» вместо 150x.
            // Один раз поднимаем его до максимума текущего диапазона.
            if (version < 6) {
               Modules.AA_SPEED.set(Modules.AA_SPEED.max);
               Modules.AA_FOV.set(Math.min(Modules.AA_FOV.value, 180.0F));
            }
            if (version < 3) {
               Modules.setBlur(true);
            }

            UiState.sideCollapsed = bool(o, "sideCollapsed", false);
            JsonObject hud = obj(o, "hudLayout");
            if (hud != null) {
               for (Entry<String, JsonElement> entry : hud.entrySet()) {
                  if (entry.getValue().isJsonObject()) {
                     JsonObject ho = entry.getValue().getAsJsonObject();
                     float hx = (float)num(ho, "x", -1.0);
                     float hy = (float)num(ho, "y", -1.0);
                     if (hx >= 0.0F && hx <= 1.0F && hy >= 0.0F && hy <= 1.0F) {
                        UiState.HudPos pos = UiState.hudPos(entry.getKey());
                        pos.x = hx;
                        pos.y = hy;
                     }
                  }
               }
            }

            UiState.favorites().clear();

            for (JsonElement e : arr(o, "favorites")) {
               String n = e.isJsonPrimitive() ? e.getAsString() : "";
               if (Modules.find(n) != null) {
                  UiState.favorites().add(n);
               }
            }

            UiState.friends().clear();

            for (JsonElement e : arr(o, "friends")) {
               String n = e.isJsonPrimitive() ? e.getAsString() : "";
               if (Auth.validName(n)) {
                  UiState.addFriend(n);
               }
            }

            UiState.waypoints().clear();
            UiState.hudWaypointNames().clear();

            for (JsonElement e : arr(o, "waypoints")) {
               if (e.isJsonObject()) {
                  JsonObject w = e.getAsJsonObject();
                  String name = str(w, "name", "");
                  if (!name.isEmpty() && name.length() <= 24) {
                     UiState.addWaypoint(new UiState.Waypoint(name, (int)num(w, "x", 0.0), (int)num(w, "y", 0.0), (int)num(w, "z", 0.0), str(w, "dim", "")));
                  }
               }
            }

            if (o.has("hudWaypoints")) {
               UiState.hudWaypointNames().clear();

               for (JsonElement e : arr(o, "hudWaypoints")) {
                  String n = e.isJsonPrimitive() ? e.getAsString() : "";
                  if (!n.isEmpty()) {
                     UiState.hudWaypointNames().add(n);
                  }
               }
            }

            String pc = str(o, "panicCode", "0909").trim();
            UiState.panicCode = pc.isEmpty() ? "0909" : pc;
            boolean panicActive = bool(o, "panicActive", false);
            Set<String> panicSaved = new LinkedHashSet<>();

            for (JsonElement e : arr(o, "panicSaved")) {
               String n = e.isJsonPrimitive() ? e.getAsString() : "";
               if (!n.isEmpty()) {
                  panicSaved.add(n);
               }
            }

            PanicFeature.loadState(panicActive, panicSaved);
         } catch (IOException | RuntimeException e) {
            LOG.warn("Could not read {}, using defaults", p, e);
         }
      }
   }

   public static synchronized void save() {
      Path p = path();

      try {
         JsonObject root = new JsonObject();
         root.addProperty("version", VERSION);
         root.addProperty("light", UiState.light);
         root.addProperty("sideCollapsed", UiState.sideCollapsed);
         root.addProperty("lang", I18n.lang().code);
         root.addProperty("category", UiState.category == null ? "" : UiState.category.name());
         root.add("modules", modulesToJson(true));
         JsonObject hud = new JsonObject();

         for (Entry<String, UiState.HudPos> entry : UiState.allHudPositions().entrySet()) {
            JsonObject ho = new JsonObject();
            ho.addProperty("x", Math.round(entry.getValue().x * 10000.0) / 10000.0);
            ho.addProperty("y", Math.round(entry.getValue().y * 10000.0) / 10000.0);
            hud.add(entry.getKey(), ho);
         }

         root.add("hudLayout", hud);
         JsonArray fav = new JsonArray();

         for (String n : UiState.favorites()) {
            fav.add(n);
         }

         root.add("favorites", fav);
         JsonArray fr = new JsonArray();

         for (String n : UiState.friends()) {
            fr.add(n);
         }

         root.add("friends", fr);
         JsonArray wp = new JsonArray();

         for (UiState.Waypoint w : UiState.waypoints()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", w.name());
            o.addProperty("x", w.x());
            o.addProperty("y", w.y());
            o.addProperty("z", w.z());
            o.addProperty("dim", w.dim());
            wp.add(o);
         }

         root.add("waypoints", wp);
         JsonArray hwp = new JsonArray();

         for (String n : UiState.hudWaypointNames()) {
            hwp.add(n);
         }

         root.add("hudWaypoints", hwp);
         root.addProperty("panicCode", UiState.panicCode != null && !UiState.panicCode.isEmpty() ? UiState.panicCode : "0909");
         root.addProperty("panicActive", PanicFeature.isActive());
         JsonArray ps = new JsonArray();

         for (String n : PanicFeature.savedModules()) {
            ps.add(n);
         }

         root.add("panicSaved", ps);
         Io.writeAtomic(p, GSON.toJson(root));
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not write {}", p, e);
      }
   }

   static JsonObject modulesToJson(boolean withOpen) {
      JsonObject mods = new JsonObject();

      for (Module m : Modules.ALL) {
         JsonObject mo = new JsonObject();
         mo.addProperty("enabled", m.enabled);
         mo.addProperty("key", m.key);
         if (withOpen) {
            mo.addProperty("open", UiState.isOpen(m));
         }

         JsonObject so = new JsonObject();

         for (Setting s : m.settings) {
            writeSetting(s, so);
         }

         mo.add("settings", so);
         mods.add(m.name, mo);
      }

      return mods;
   }

   static void applyModules(JsonObject mods, boolean withOpen) {
      if (mods != null) {
         for (Module m : Modules.ALL) {
            JsonObject mo = obj(mods, m.name);
            if (mo == null) {
               for (Entry<String, JsonElement> entry : mods.entrySet()) {
                  if (entry.getValue().isJsonObject() && entry.getKey().replace(" ", "").equalsIgnoreCase(m.name)) {
                     mo = entry.getValue().getAsJsonObject();
                     break;
                  }
               }
            }

            if (mo != null) {
               m.enabled = bool(mo, "enabled", m.enabled);
               int k = (int)num(mo, "key", m.key);
               // 0 — «нет бинда» (GLFW_KEY_UNKNOWN), отрицательные коды — кнопки мыши
               // и прочие нестандартные: раньше они схлопывались в -1 и бинд молча терялся.
               m.key = k == 0 ? -1 : k;
               if (withOpen) {
                  UiState.setOpen(m, bool(mo, "open", true));
               }

               JsonObject so = obj(mo, "settings");
               if (so != null) {
                  for (Setting s : m.settings) {
                     readSetting(s, so);
                  }
               }
            }
         }
      }
   }

   private static void readSetting(Setting s, JsonObject so) {
      JsonElement e = so.get(s.name);
      if (e != null && e.isJsonPrimitive()) {
         JsonPrimitive v = e.getAsJsonPrimitive();
         if (s instanceof Setting.Bool b && v.isBoolean()) {
            b.value = v.getAsBoolean();
         } else if (s instanceof Setting.Slider sl && v.isNumber()) {
            double d = v.getAsDouble();
            if (Double.isFinite(d)) {
               sl.set((float)d);
            }
         } else if (s instanceof Setting.Mode mo && v.isNumber()) {
            int i = v.getAsInt();
            if (i >= 0 && i < mo.options.size()) {
               mo.index = i;
            }
         }
      }
   }

   private static void writeSetting(Setting s, JsonObject so) {
      if (s instanceof Setting.Bool b) {
         so.addProperty(s.name, b.value);
      } else if (s instanceof Setting.Slider sl) {
         so.addProperty(s.name, Math.round(sl.value * 1000.0) / 1000.0);
      } else if (s instanceof Setting.Mode mo) {
         so.addProperty(s.name, mo.index);
      }
   }

   private static Category category(String name) {
      for (Category c : Category.values()) {
         if (c.name().equals(name)) {
            return c;
         }
      }

      return null;
   }

   static JsonObject obj(JsonObject o, String key) {
      JsonElement e = o.get(key);
      return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
   }

   private static JsonArray arr(JsonObject o, String key) {
      JsonElement e = o.get(key);
      return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
   }

   private static boolean bool(JsonObject o, String key, boolean fallback) {
      JsonElement e = o.get(key);
      return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : fallback;
   }

   private static double num(JsonObject o, String key, double fallback) {
      JsonElement e = o.get(key);
      if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
         double d = e.getAsDouble();
         return Double.isFinite(d) ? d : fallback;
      } else {
         return fallback;
      }
   }

   private static String str(JsonObject o, String key, String fallback) {
      JsonElement e = o.get(key);
      return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : fallback;
   }
}
