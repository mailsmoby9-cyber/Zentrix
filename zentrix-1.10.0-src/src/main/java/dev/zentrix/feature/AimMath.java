package dev.zentrix.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AimMath {
   public static final double SENS_SCALE = 0.6;
   public static final double SENS_OFFSET = 0.2;
   public static final double INPUT_MULT = 8.0;
   public static final double LOOK_PER_INPUT = 0.15;

   private AimMath() {
   }

   public static double clamp(double v, double lo, double hi) {
      return v < lo ? lo : Math.min(v, hi);
   }

   public static double wrapDegrees(double deg) {
      double r = deg % 360.0;
      if (r >= 180.0) {
         r -= 360.0;
      }

      if (r < -180.0) {
         r += 360.0;
      }

      return r;
   }

   public static double yawTo(AimMath.V3 from, AimMath.V3 to) {
      return wrapDegrees(Math.toDegrees(Math.atan2(to.z() - from.z(), to.x() - from.x())) - 90.0);
   }

   public static double pitchTo(AimMath.V3 from, AimMath.V3 to) {
      double dx = to.x() - from.x();
      double dy = to.y() - from.y();
      double dz = to.z() - from.z();
      return -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
   }

   public static AimMath.V3 lookVector(double yawDeg, double pitchDeg) {
      double yaw = Math.toRadians(yawDeg);
      double pitch = Math.toRadians(pitchDeg);
      double cp = Math.cos(pitch);
      return new AimMath.V3(-Math.sin(yaw) * cp, -Math.sin(pitch), Math.cos(yaw) * cp);
   }

   public static double angleBetweenDeg(AimMath.V3 a, AimMath.V3 b) {
      double la = a.length();
      double lb = b.length();
      if (!(la < 1.0E-9) && !(lb < 1.0E-9)) {
         double dot = (a.x() * b.x() + a.y() * b.y() + a.z() * b.z()) / (la * lb);
         return Math.toDegrees(Math.acos(clamp(dot, -1.0, 1.0)));
      } else {
         return 180.0;
      }
   }

   public static double responseRate(double smoothness) {
      return 24.0 + -22.0 * clamp(smoothness, 0.0, 1.0);
   }

   public static double stepFraction(double rate, double dt) {
      return 1.0 - Math.exp(-rate * dt);
   }

   public static AimMath.Step smoothStep(double dyaw, double dpitch, double smoothness, double maxDegPerSec, double finishDegPerSec, double dt) {
      double err = Math.hypot(dyaw, dpitch);
      if (err > 1.0E-6 && dt > 0.0) {
         double eased = err * stepFraction(responseRate(smoothness), dt);
         double floor = Math.min(err, finishDegPerSec * dt);
         double mag = Math.min(Math.max(eased, floor), maxDegPerSec * dt);
         double r = mag / err;
         return new AimMath.Step(dyaw * r, dpitch * r);
      } else {
         return new AimMath.Step(0.0, 0.0);
      }
   }

   public static double leadSeconds(double smoothness) {
      return clamp(1.0 / responseRate(smoothness), 0.0, 0.25);
   }

   public static AimMath.V3 predict(AimMath.V3 point, AimMath.V3 velocity, double leadSec, double maxOffset) {
      if (maxOffset <= 1.0E-4) {
         return point;
      }

      double ox = velocity.x() * leadSec;
      double oy = velocity.y() * leadSec;
      double oz = velocity.z() * leadSec;
      double len = Math.sqrt(ox * ox + oy * oy + oz * oz);
      if (len > maxOffset && len > 1.0E-9) {
         double s = maxOffset / len;
         ox *= s;
         oy *= s;
         oz *= s;
      }

      return new AimMath.V3(point.x() + ox, point.y() + oy, point.z() + oz);
   }

   public static AimMath.V3 lerp(AimMath.V3 a, AimMath.V3 b, double t) {
      return new AimMath.V3(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
   }

   public static double mouseStepDegrees(double sensitivity) {
      double d = sensitivity * 0.6 + 0.2;
      return d * d * d * 8.0 * 0.15;
   }

   public static double mouseInputPerCount(double sensitivity) {
      double d = sensitivity * 0.6 + 0.2;
      return d * d * d * 8.0;
   }

   public static AimMath.Quantized quantize(double wantedDeg, double carryDeg, double stepDeg) {
      double total = wantedDeg + carryDeg;
      long counts = Math.round(total / stepDeg);
      return new AimMath.Quantized(counts, total - counts * stepDeg);
   }

   public static double smoothNoise(double t, double phaseA, double phaseB) {
      return (Math.sin(t * 1.7 + phaseA) + 0.5 * Math.sin(t * 3.1 + phaseB)) / 1.5;
   }

   public static List<AimMath.V3> samplesByAngle(
      AimMath.V3 eye, double yaw, double pitch, double minX, double minY, double minZ, double maxX, double maxY, double maxZ
   ) {
      AimMath.V3 look = lookVector(yaw, pitch);
      List<AimMath.Scored> all = new ArrayList<>(63);

      for (int ix = 0; ix < 3; ix++) {
         for (int iy = 0; iy < 7; iy++) {
            for (int iz = 0; iz < 3; iz++) {
               AimMath.V3 p = new AimMath.V3(
                  minX + (maxX - minX) * (0.1 + 0.8 * ix / 2.0), minY + (maxY - minY) * (0.05 + 0.9 * iy / 6.0), minZ + (maxZ - minZ) * (0.1 + 0.8 * iz / 2.0)
               );
               all.add(new AimMath.Scored(p, angleBetweenDeg(look, p.minus(eye))));
            }
         }
      }

      all.sort(Comparator.comparingDouble(AimMath.Scored::angle));
      List<AimMath.V3> out = new ArrayList<>(all.size());

      for (AimMath.Scored s : all) {
         out.add(s.point());
      }

      return out;
   }

   public record Quantized(long counts, double carry) {
   }

   private record Scored(AimMath.V3 point, double angle) {
   }

   public record Step(double yaw, double pitch) {
   }

   public record V3(double x, double y, double z) {
      public AimMath.V3 minus(AimMath.V3 o) {
         return new AimMath.V3(this.x - o.x, this.y - o.y, this.z - o.z);
      }

      public double length() {
         return Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
      }
   }
}
