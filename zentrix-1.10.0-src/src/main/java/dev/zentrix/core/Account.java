package dev.zentrix.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Account {
   private static final Logger LOG = LoggerFactory.getLogger("zentrix");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final SecureRandom RNG = new SecureRandom();
   private static String user = "";
   private static byte[] salt;
   private static byte[] hash;
   private static int iterations;
   private static int launchesSinceAuth;
   private static int nextAuthAt = 4;

   private Account() {
   }

   private static Path path() {
      return FabricLoader.getInstance().getConfigDir().resolve("zentrix-account.json");
   }

   private static int pickNextInterval() {
      return 4 + RNG.nextInt(2);
   }

   public static boolean exists() {
      return !user.isEmpty() && salt != null && hash != null;
   }

   public static String user() {
      return user;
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
            String name = o.get("user").getAsString();
            byte[] s = Base64.getDecoder().decode(o.get("salt").getAsString());
            byte[] h = Base64.getDecoder().decode(o.get("hash").getAsString());
            int it = o.get("iterations").getAsInt();
            if (!Auth.validName(name) || s.length == 0 || h.length == 0 || it < 1000) {
               return;
            }

            user = name;
            salt = s;
            hash = h;
            iterations = it;
            launchesSinceAuth = o.has("launchesSinceAuth") && o.get("launchesSinceAuth").isJsonPrimitive()
               ? Math.max(0, o.get("launchesSinceAuth").getAsInt())
               : 0;
            int next = o.has("nextAuthAt") && o.get("nextAuthAt").isJsonPrimitive() ? o.get("nextAuthAt").getAsInt() : 0;
            nextAuthAt = next != 4 && next != 5 ? pickNextInterval() : next;
         } catch (IOException | RuntimeException e) {
            LOG.warn("Could not read {}, you will be asked to register again", p, e);
         }
      }
   }

   private static void saveState() throws IOException {
      JsonObject o = new JsonObject();
      o.addProperty("user", user);
      o.addProperty("salt", Base64.getEncoder().encodeToString(salt));
      o.addProperty("hash", Base64.getEncoder().encodeToString(hash));
      o.addProperty("iterations", iterations);
      o.addProperty("launchesSinceAuth", launchesSinceAuth);
      o.addProperty("nextAuthAt", nextAuthAt);
      Io.writeAtomic(path(), GSON.toJson(o));
   }

   public static synchronized Auth.Check register(String name, String pass, String invite) {
      Auth.Check c = Auth.check(name, pass, invite);
      if (c != Auth.Check.OK) {
         return c;
      }

      byte[] s = Auth.newSalt();
      byte[] h = Auth.hash(pass, s, 100000);
      String prevUser = user;
      byte[] prevSalt = salt;
      byte[] prevHash = hash;
      int prevIt = iterations;
      int prevLaunches = launchesSinceAuth;
      int prevNext = nextAuthAt;
      user = name;
      salt = s;
      hash = h;
      iterations = 100000;
      launchesSinceAuth = 0;
      nextAuthAt = pickNextInterval();

      try {
         saveState();
      } catch (IOException e) {
         user = prevUser;
         salt = prevSalt;
         hash = prevHash;
         iterations = prevIt;
         launchesSinceAuth = prevLaunches;
         nextAuthAt = prevNext;
         LOG.warn("Could not write the account file", e);
         return Auth.Check.SAVE;
      }

      return Auth.Check.OK;
   }

   public static synchronized boolean recordLaunchAndNeedsPassword() {
      if (!exists()) {
         return false;
      }

      launchesSinceAuth++;
      if (nextAuthAt < 4 || nextAuthAt > 5) {
         nextAuthAt = pickNextInterval();
      }

      boolean needs = launchesSinceAuth >= nextAuthAt;

      try {
         saveState();
      } catch (IOException e) {
         LOG.warn("Could not update launch counter", e);
      }

      return needs;
   }

   public static synchronized void onPasswordVerified() {
      if (exists()) {
         launchesSinceAuth = 0;
         nextAuthAt = pickNextInterval();

         try {
            saveState();
         } catch (IOException e) {
            LOG.warn("Could not reset launch counter", e);
         }
      }
   }

   public static boolean verify(String pass) {
      return exists() && Auth.verify(pass, salt, hash, iterations);
   }
}
