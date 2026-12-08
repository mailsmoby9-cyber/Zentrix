package dev.zentrix.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Profiles {
   public static final int NAME_MAX = 24;
   private static final String PREFIX = "cfg-";
   private static final String SUFFIX = ".json";
   private static final Logger LOG = LoggerFactory.getLogger("zentrix");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private Profiles() {
   }

   private static Path dir() {
      return FabricLoader.getInstance().getConfigDir().resolve("zentrix-dlc").resolve("configs");
   }

   private static Path file(String name) {
      return dir().resolve("cfg-" + name + ".json");
   }

   public static String clean(String raw) {
      StringBuilder sb = new StringBuilder();
      boolean lastSpace = true;
      int i = 0;

      while (i < raw.length()) {
         int cp = raw.codePointAt(i);
         i += Character.charCount(cp);
         if (cp == 32) {
            if (!lastSpace) {
               sb.append(' ');
            }

            lastSpace = true;
         } else if (Character.isLetterOrDigit(cp) || cp == 45 || cp == 95) {
            sb.appendCodePoint(cp);
            lastSpace = false;
         }
      }

      String s = sb.toString().trim();
      if (s.codePointCount(0, s.length()) > 24) {
         s = s.substring(0, s.offsetByCodePoints(0, 24)).trim();
      }

      return s;
   }

   public static List<String> list() {
      List<String> out = new ArrayList<>();
      Path d = dir();
      if (!Files.isDirectory(d)) {
         return out;
      }

      try (DirectoryStream<Path> ds = Files.newDirectoryStream(d, "cfg-*.json")) {
         for (Path p : ds) {
            String f = p.getFileName().toString();
            String name = f.substring("cfg-".length(), f.length() - ".json".length());
            if (!name.isEmpty() && clean(name).equals(name)) {
               out.add(name);
            }
         }
      } catch (IOException e) {
         LOG.warn("Could not list configs", e);
      }

      out.sort(String.CASE_INSENSITIVE_ORDER);
      return out;
   }

   public static String save(String rawName) {
      String name = clean(rawName);
      if (name.isEmpty()) {
         return null;
      }

      JsonObject root = new JsonObject();
      root.addProperty("version", 1);
      root.addProperty("name", name);
      root.add("modules", Config.modulesToJson(false));

      try {
         Io.writeAtomic(file(name), GSON.toJson(root));
         return name;
      } catch (IOException e) {
         LOG.warn("Could not save config {}", name, e);
         return null;
      }
   }

   public static boolean load(String name) {
      Path p = file(name);
      if (!Files.isRegularFile(p)) {
         return false;
      }

      try {
         JsonElement root = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
         if (!root.isJsonObject()) {
            return false;
         }

         JsonObject mods = Config.obj(root.getAsJsonObject(), "modules");
         if (mods == null) {
            return false;
         }

         Config.applyModules(mods, false);
         return true;
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not load config {}", name, e);
         return false;
      }
   }

   public static boolean delete(String name) {
      try {
         return Files.deleteIfExists(file(name));
      } catch (IOException e) {
         LOG.warn("Could not delete config {}", name, e);
         return false;
      }
   }
}
