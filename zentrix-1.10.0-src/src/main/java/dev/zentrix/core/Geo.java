package dev.zentrix.core;

import java.util.Locale;

public final class Geo {
   private Geo() {
   }

   public static boolean sameDim(Geo.Pos p, UiState.Waypoint w) {
      return w.dim().isEmpty() || p.dim().isEmpty() || p.dim().equals(w.dim());
   }

   public static double distance(Geo.Pos p, UiState.Waypoint w) {
      double dx = w.x() + 0.5 - p.x();
      double dy = w.y() + 0.5 - p.y();
      double dz = w.z() + 0.5 - p.z();
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   public static double wrap(double deg) {
      double r = deg % 360.0;
      if (r >= 180.0) {
         r -= 360.0;
      }

      if (r < -180.0) {
         r += 360.0;
      }

      return r;
   }

   public static double relativeYaw(Geo.Pos p, UiState.Waypoint w) {
      double dx = w.x() + 0.5 - p.x();
      double dz = w.z() + 0.5 - p.z();
      return wrap(Math.toDegrees(Math.atan2(dz, dx)) - 90.0 - p.yaw());
   }

   public static String arrow(double rel) {
      double a = Math.abs(rel);
      if (a <= 45.0) {
         return "↑";
      } else if (a >= 135.0) {
         return "↓";
      } else {
         return rel > 0.0 ? "→" : "←";
      }
   }

   public static String distanceText(double d) {
      return d < 1000.0 ? Math.round(d) + " m" : String.format(Locale.ROOT, "%.1f km", d / 1000.0);
   }

   public record Pos(double x, double y, double z, float yaw, String dim) {
   }
}
