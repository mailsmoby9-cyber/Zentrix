package dev.zentrix.core;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Auth {
   public static final String INVITE = "Test01";
   public static final int ITERATIONS = 100000;
   public static final int NAME_MIN = 3;
   public static final int NAME_MAX = 16;
   public static final int PASS_MIN = 4;
   public static final int PASS_MAX = 32;

   private Auth() {
   }

   public static boolean validName(String n) {
      int len = n.codePointCount(0, n.length());
      return len >= 3 && len <= 16 ? n.codePoints().allMatch(cp -> Character.isLetterOrDigit(cp) || cp == 95) : false;
   }

   public static boolean validPassword(String p) {
      int len = p.codePointCount(0, p.length());
      return len >= 4 && len <= 32;
   }

   public static boolean inviteOk(String s) {
      return MessageDigest.isEqual(s.getBytes(StandardCharsets.UTF_8), "Test01".getBytes(StandardCharsets.UTF_8));
   }

   public static Auth.Check check(String name, String pass, String invite) {
      if (!validName(name)) {
         return Auth.Check.NAME;
      } else if (!validPassword(pass)) {
         return Auth.Check.PASSWORD;
      } else {
         return !inviteOk(invite) ? Auth.Check.INVITE : Auth.Check.OK;
      }
   }

   public static byte[] newSalt() {
      byte[] salt = new byte[16];
      new SecureRandom().nextBytes(salt);
      return salt;
   }

   public static byte[] hash(String password, byte[] salt, int iterations) {
      PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);

      try {
         return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      } catch (GeneralSecurityException e) {
         throw new IllegalStateException("PBKDF2 is not available", e);
      } finally {
         spec.clearPassword();
      }
   }

   public static boolean verify(String password, byte[] salt, byte[] expected, int iterations) {
      return MessageDigest.isEqual(hash(password, salt, iterations), expected);
   }

   public enum Check {
      OK,
      NAME,
      PASSWORD,
      INVITE,
      SAVE;
   }
}
