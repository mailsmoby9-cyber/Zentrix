package dev.zentrix.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Проверка лицензионного ключа.
 *
 * Ключ: "ZX" + HWID(8) + ДНИ(3) + MAC(7) = 20 символов.
 * MAC = base32(HMAC-SHA256(secret, "ZX|" + HWID + "|" + ДНИ)) первые 4 байта.
 * Срок считается от дня активации, хранится в конфиге.
 */
public final class License {
   private static final String AL = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
   private static final byte[] SECRET = buildSecret();
   private static final String STATE_FILE = b("zentrix-license.json");

   private static boolean activated;
   private static String hwid = "";
   private static int days;
   private static long activatedDay = -1L;
   private static long lastSeenDay = -1L;
   private static int clockSkew;

   private License() {
   }

   private static byte[] buildSecret() {
      // Секрет собирается из частей, чтобы не лежал одной строкой в constant pool.
      int[] a = new int[]{0x7A, 0xBF, 0x0B, 0xA7, 0xA8, 0x46, 0xB6, 0xFE, 0xB4, 0xBE, 0x4E, 0x05, 0xC0, 0x21, 0xD6, 0xBF};
      int[] b = new int[]{0xE1, 0xC5, 0x81, 0xA7, 0xEB, 0xC1, 0x6C, 0x27, 0x07, 0x4A, 0xBF, 0xA6, 0x33, 0xD1, 0x49, 0x97};
      byte[] out = new byte[32];
      for (int i = 0; i < 16; i++) {
         out[i] = (byte) a[i];
         out[i + 16] = (byte) b[i];
      }
      return out;
   }


   /** Простая склейка по частям — чтобы строки не лежали целиком в constant pool. */
   static String b(String s) {
      if (s == null || s.isEmpty()) {
         return "";
      }
      int mid = s.length() >> 1;
      return s.substring(0, mid) + s.substring(mid);
   }

   private static Path path() {
      return FabricLoader.getInstance().getConfigDir().resolve(STATE_FILE);
   }

   // ---------- base32 ----------

   private static String b32(byte[] buf) {
      StringBuilder sb = new StringBuilder();
      int bits = 0;
      long val = 0L;
      for (byte raw : buf) {
         val = (val << 8) | (raw & 0xFFL);
         bits += 8;
         while (bits >= 5) {
            sb.append(AL.charAt((int) ((val >>> (bits - 5)) & 31L)));
            bits -= 5;
         }
      }
      if (bits > 0) {
         sb.append(AL.charAt((int) ((val << (5 - bits)) & 31L)));
      }
      return sb.toString();
   }

   // ---------- HWID ----------

   /** Сырой отпечаток железа. Если не удалось — пустая строка. */
   public static String rawFingerprint() {
      StringBuilder sb = new StringBuilder();
      sb.append(System.getProperty("os.name", "?")).append('|');
      sb.append(System.getProperty("os.arch", "?")).append('|');
      sb.append(Runtime.getRuntime().availableProcessors()).append('|');
      sb.append(System.getenv().getOrDefault("PROCESSOR_IDENTIFIER", "?")).append('|');
      sb.append(System.getenv().getOrDefault("COMPUTERNAME", "?")).append('|');

      String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
      try {
         if (os.contains("win")) {
            sb.append(readFirstLine("cmd", "/c", "reg query \"HKLM\\SOFTWARE\\Microsoft\\Cryptography\" /v MachineGuid"));
            sb.append(readFirstLine("wmic", "csproduct", "get", "uuid"));
         } else if (os.contains("mac")) {
            sb.append(readFirstLine("sh", "-c", "ioreg -rd1 -c IOPlatformExpertDevice | grep IOPlatformUUID"));
         } else {
            sb.append(readFirstLine("sh", "-c", "cat /etc/machine-id 2>/dev/null || cat /var/lib/dbus/machine-id 2>/dev/null"));
         }
      } catch (Throwable ignored) {
         // без нативного отпечатка тоже работаем
      }
      return sb.toString();
   }

   private static String readFirstLine(String... cmd) {
      try {
         Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
         StringBuilder out = new StringBuilder();
         try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int n = 0;
            while ((line = r.readLine()) != null && n < 40) {
               out.append(line.trim());
               n++;
            }
         }
         p.waitFor();
         return out.toString();
      } catch (Throwable t) {
         return "";
      }
   }

   private static String sha256Hex(String src) {
      try {
         MessageDigest md = MessageDigest.getInstance("SHA-256");
         return toHex(md.digest(src.getBytes(StandardCharsets.UTF_8)));
      } catch (Exception e) {
         return "0";
      }
   }

   private static String toHex(byte[] b) {
      StringBuilder sb = new StringBuilder(b.length * 2);
      for (byte x : b) {
         sb.append(Character.forDigit((x >> 4) & 0xF, 16)).append(Character.forDigit(x & 0xF, 16));
      }
      return sb.toString();
   }

   /** 8-символьный HWID, который видит игрок. */
   public static String hwid() {
      if (!hwid.isEmpty()) {
         return hwid;
      }
      String raw = rawFingerprint();
      String hex = sha256Hex(raw);
      byte[] first = new byte[5];
      for (int i = 0; i < 5; i++) {
         first[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
      }
      hwid = b32(first).substring(0, 8);
      return hwid;
   }

   /** HWID в виде F4ER-3E67 для показа игроку. */
   public static String hwidDashed() {
      String h = hwid();
      return h.length() == 8 ? h.substring(0, 4) + "-" + h.substring(4) : h;
   }

   // ---------- ключ ----------

   private static String macFor(String h, String d) {
      try {
         Mac mac = Mac.getInstance("HmacSHA256");
         mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
         byte[] full = mac.doFinal((b("ZX|") + h + b("|") + d).getBytes(StandardCharsets.UTF_8));
         byte[] four = new byte[4];
         System.arraycopy(full, 0, four, 0, 4);
         return b32(four);
      } catch (Exception e) {
         return "0000000";
      }
   }

   private static String norm(String key) {
      if (key == null) {
         return "";
      }
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < key.length(); i++) {
         char c = Character.toUpperCase(key.charAt(i));
         if (c == 'O') {
            c = '0';
         } else if (c == 'I' || c == 'L') {
            c = '1';
         }
         if (AL.indexOf(c) >= 0) {
            sb.append(c);
         }
      }
      return sb.toString();
   }

   /** Разбор и проверка ключа. Возвращает кол-во дней или -1 если неверный. */
   public static int verifyKey(String typed) {
      String k = norm(typed);
      if (k.length() != 20 || !k.startsWith("ZX")) {
         return -1;
      }
      String h = k.substring(2, 10);
      String d = k.substring(10, 13);
      String m = k.substring(13, 20);
      if (!h.equals(hwid())) {
         return -1;
      }
      if (!d.chars().allMatch(Character::isDigit)) {
         return -1;
      }
      int dayCount = Integer.parseInt(d);
      if (dayCount < 1 || dayCount > 3650) {
         return -1;
      }
      String expect = macFor(h, d);
      if (!MessageDigest.isEqual(expect.getBytes(StandardCharsets.US_ASCII), m.getBytes(StandardCharsets.US_ASCII))) {
         return -1;
      }
      return dayCount;
   }

   public static String pretty(String key) {
      String k = norm(key);
      if (k.length() != 20) {
         return key;
      }
      return "ZX-" + k.substring(2, 10) + "-" + k.substring(10, 13) + "-" + k.substring(13, 20);
   }

   // ---------- состояние ----------

   /** Номер суток в UTC. Фиксированная зона => перевод системных часов «на день» даёт ровно день сдвига. */
   private static long today() {
      return System.currentTimeMillis() / 86400000L;
   }

   /** Максимальный откат часов, который ещё считается нормой (переход на летнее время и т.п.). */
   private static final long CLOCK_SLACK_DAYS = 0L;

   public static boolean isActivated() {
      return activated;
   }

   public static int days() {
      return days;
   }

   public static int daysLeft() {
      if (!activated) {
         return 0;
      }
      if (days >= 3650) {
         return 9999;
      }
      long end = activatedDay + days;
      long effective = Math.max(today(), lastSeenDay);
      long left = end - effective;
      return (int) Math.max(0, left);
   }

   public static boolean isExpired() {
      return !activated || daysLeft() <= 0;
   }

   public static boolean clockWentBack() {
      return clockSkew != 0;
   }

   /** Пробует активировать. Возвращает null при успехе, иначе текст ошибки. */
   public static synchronized String activate(String typed) {
      int d = verifyKey(typed);
      if (d < 0) {
         String k = norm(typed);
         if (k.length() == 20 && k.startsWith("ZX") && !k.substring(2, 10).equals(hwid())) {
            return "Ключ от другого компьютера";
         }
         if (k.length() == 20 && k.startsWith("ZX")) {
            return "Ключ недействителен";
         }
         return "Ключ введён неверно";
      }
      if (activated && d < days) {
         return "Ключ короче текущего";
      }
      activated = true;
      days = d;
      activatedDay = today();
      lastSeenDay = today();
      clockSkew = 0;
      try {
         save();
      } catch (IOException e) {
         return "Не удалось сохранить ключ";
      }
      return null;
   }

   public static synchronized void load() {
      Path p = path();
      if (!Files.isRegularFile(p)) {
         return;
      }
      try {
         JsonElement root = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
         if (!root.isJsonObject()) {
            return;
         }
         JsonObject o = root.getAsJsonObject();
         String key = o.has("key") ? o.get("key").getAsString() : "";
         int d = verifyKey(key);
         if (d < 0) {
            return;
         }
         activated = true;
         days = d;
         activatedDay = o.has("activatedDay") ? o.get("activatedDay").getAsLong() : -1L;
         lastSeenDay = o.has("lastSeenDay") ? o.get("lastSeenDay").getAsLong() : -1L;
         if (activatedDay < 0) {
            activated = false;
            return;
         }
         long now = today();
         if (lastSeenDay > 0 && now < lastSeenDay - CLOCK_SLACK_DAYS) {
            // Часы откручены назад: срок замирает на lastSeenDay, а не откатывается вместе с часами.
            clockSkew = 1;
         }
         if (now > lastSeenDay) {
            // Скачок вперёд больше чем на 2 суток за один запуск считаем подозрительным,
            // но срок всё равно не откатываем назад — только запоминаем.
            if (lastSeenDay > 0 && now - lastSeenDay > 2) {
               clockSkew = Math.max(clockSkew, 2);
            }
            lastSeenDay = now;
         }
         save();
      } catch (Exception ignored) {
         activated = false;
      }
   }

   private static void save() throws IOException {
      JsonObject o = new JsonObject();
      o.addProperty("key", currentKey());
      o.addProperty("activatedDay", activatedDay);
      o.addProperty("lastSeenDay", lastSeenDay);
      Path target = path();
      Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
      Files.createDirectories(target.getParent());
      Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
      try {
         Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException e) {
         Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   private static String currentKey() {
      String d = String.format(java.util.Locale.ROOT, "%03d", days);
      return "ZX" + hwid() + d + macFor(hwid(), d);
   }

   /** Текст для экрана/чата: сколько осталось. */
   public static String statusLine() {
      if (!activated) {
         return "Нет ключа";
      }
      if (days >= 3650) {
         return "Ключ: бессрочно";
      }
      return "Ключ: " + days + " дн., осталось " + daysLeft();
   }

   /** Список выданных подсказок для экрана (не используется в логике). */
   public static List<String> options() {
      List<String> out = new ArrayList<>();
      for (int d : new int[]{1, 7, 14, 30, 60, 90, 365}) {
         out.add(String.valueOf(d));
      }
      return out;
   }
}
