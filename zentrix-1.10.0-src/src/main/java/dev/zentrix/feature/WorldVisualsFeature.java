package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Theme;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.shape.VoxelShape;

public final class WorldVisualsFeature {
   private static final float[] RGB = new float[3];
   private static final Deque<Vec3d> CRUMBS = new ArrayDeque<>(320);
   private static int crumbsWorldHash = 0;
   private static final List<WorldVisualsFeature.Hole> HOLES = new ArrayList<>(48);
   private static long lastHoleScanMs = 0L;

   private static double boX0;
   private static double boY0;
   private static double boZ0;
   private static double boX1;
   private static double boY1;
   private static double boZ1;
   private static float boAlpha = 0.0F;
   private static boolean boInit = false;
   private static long boLastNs = 0L;

   private WorldVisualsFeature() {
   }

   public static void emitBlockOverlay(MinecraftClient mc, Vec3d cam) {
      if (Modules.BLOCK_OVERLAY.on() && mc.world != null) {
         long now = System.nanoTime();
         float dt = boLastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - boLastNs) / 1.0E9F));
         boLastNs = now;

         HitResult hr = mc.crosshairTarget;
         boolean hasTarget = false;
         Box targetBox = null;
         if (hr instanceof BlockHitResult bhr && hr.getType() == Type.BLOCK) {
            BlockPos pos = bhr.getBlockPos();
            if (!mc.world.getBlockState(pos).isAir()) {
               VoxelShape shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
               targetBox = shape.isEmpty() ? new Box(pos) : shape.getBoundingBox().offset(pos);
               hasTarget = true;
            }
         }

         if (hasTarget) {
            if (!boInit || boAlpha < 0.05F) {
               boX0 = targetBox.minX;
               boY0 = targetBox.minY;
               boZ0 = targetBox.minZ;
               boX1 = targetBox.maxX;
               boY1 = targetBox.maxY;
               boZ1 = targetBox.maxZ;
               boInit = true;
            } else {
               double follow = Modules.animsOn() ? 1.0 - Math.exp(-18.0 * dt) : 1.0;
               boX0 += (targetBox.minX - boX0) * follow;
               boY0 += (targetBox.minY - boY0) * follow;
               boZ0 += (targetBox.minZ - boZ0) * follow;
               boX1 += (targetBox.maxX - boX1) * follow;
               boY1 += (targetBox.maxY - boY1) * follow;
               boZ1 += (targetBox.maxZ - boZ1) * follow;
            }
            boAlpha = Math.min(1.0F, boAlpha + dt * 12.0F);
         } else {
            boAlpha = Math.max(0.0F, boAlpha - dt * 10.0F);
            if (boAlpha <= 0.01F) {
               boInit = false;
               return;
            }
         }

         if (boInit && boAlpha > 0.01F) {
            double pad = 0.004;
            float x0 = (float)(boX0 - pad - cam.x);
            float y0 = (float)(boY0 - pad - cam.y);
            float z0 = (float)(boZ0 - pad - cam.z);
            float x1 = (float)(boX1 + pad - cam.x);
            float y1 = (float)(boY1 + pad - cam.y);
            float z1 = (float)(boZ1 + pad - cam.z);
            WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
            float r = RGB[0];
            float g = RGB[1];
            float b = RGB[2];
            if (Modules.BO_FILL.value) {
               WorldDraw3d.boxFilled(x0, y0, z0, x1, y1, z1, r, g, b, 0.14F * boAlpha);
            }

            float hw = 0.01F * Modules.BO_WIDTH.value;
            WorldDraw3d.boxOutline(x0, y0, z0, x1, y1, z1, hw, r, g, b, 0.85F * boAlpha);
         }
      } else {
         boAlpha = 0.0F;
         boInit = false;
      }
   }

   public static void emitChunkBorders(MinecraftClient mc, Vec3d cam) {
      if (Modules.CHUNK_BORDERS.on() && mc.world != null && mc.player != null) {
         int cx = mc.player.getBlockX() >> 4 << 4;
         int cz = mc.player.getBlockZ() >> 4 << 4;
         int baseY = Math.max(mc.world.getBottomY(), mc.player.getBlockY() - 8);
         int topY = baseY + Math.round(Modules.CB_HEIGHT.value);
         float x0 = (float)(cx - cam.x);
         float x1 = (float)(cx + 16 - cam.x);
         float z0 = (float)(cz - cam.z);
         float z1 = (float)(cz + 16 - cam.z);
         float y0 = (float)(baseY - cam.y);
         float y1 = (float)(topY - cam.y);
         WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
         float r = RGB[0];
         float g = RGB[1];
         float b = RGB[2];
         float mainW = 0.022F;
         float subW = 0.011F;
         WorldDraw3d.line(x0, y0, z0, x0, y1, z0, mainW, r, g, b, 0.82F, 0.82F);
         WorldDraw3d.line(x1, y0, z0, x1, y1, z0, mainW, r, g, b, 0.82F, 0.82F);
         WorldDraw3d.line(x1, y0, z1, x1, y1, z1, mainW, r, g, b, 0.82F, 0.82F);
         WorldDraw3d.line(x0, y0, z1, x0, y1, z1, mainW, r, g, b, 0.82F, 0.82F);

         for (int i = 4; i < 16; i += 4) {
            float xi = x0 + i;
            float zi = z0 + i;
            WorldDraw3d.line(xi, y0, z0, xi, y1, z0, subW, r, g, b, 0.28F, 0.28F);
            WorldDraw3d.line(xi, y0, z1, xi, y1, z1, subW, r, g, b, 0.28F, 0.28F);
            WorldDraw3d.line(x0, y0, zi, x0, y1, zi, subW, r, g, b, 0.28F, 0.28F);
            WorldDraw3d.line(x1, y0, zi, x1, y1, zi, subW, r, g, b, 0.28F, 0.28F);
         }

         for (int y = baseY; y <= topY; y += 4) {
            float yf = (float)(y - cam.y);
            float a = y % 16 == 0 ? 0.62F : 0.24F;
            float w = y % 16 == 0 ? 0.016F : subW;
            WorldDraw3d.line(x0, yf, z0, x1, yf, z0, w, r, g, b, a, a);
            WorldDraw3d.line(x1, yf, z0, x1, yf, z1, w, r, g, b, a, a);
            WorldDraw3d.line(x1, yf, z1, x0, yf, z1, w, r, g, b, a, a);
            WorldDraw3d.line(x0, yf, z1, x0, yf, z0, w, r, g, b, a, a);
         }
      }
   }

   public static void emitBreadcrumbs(MinecraftClient mc, Vec3d cam) {
      if (Modules.BREADCRUMBS.on() && mc.world != null && mc.player != null) {
         int wh = System.identityHashCode(mc.world);
         if (wh != crumbsWorldHash) {
            CRUMBS.clear();
            crumbsWorldHash = wh;
         }

         Vec3d cur = new Vec3d(mc.player.getX(), mc.player.getY() + 0.08, mc.player.getZ());
         Vec3d last = CRUMBS.peekLast();
         if (last == null || last.squaredDistanceTo(cur) > 0.09) {
            if (last != null && last.squaredDistanceTo(cur) > 64.0) {
               CRUMBS.clear();
            }

            CRUMBS.addLast(cur);
         }

         int max = Math.max(20, Math.round(Modules.BC_POINTS.value));

         while (CRUMBS.size() > max) {
            CRUMBS.pollFirst();
         }

         int n = CRUMBS.size();
         if (n >= 2) {
            WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
            float r = RGB[0];
            float g = RGB[1];
            float b = RGB[2];
            Vec3d prev = null;
            int idx = 0;

            for (Vec3d pt : CRUMBS) {
               if (prev != null) {
                  float a0 = 0.1F + (float)(idx - 1) / (n - 1) * 0.78F;
                  float a1 = 0.1F + (float)idx / (n - 1) * 0.78F;
                  WorldDraw3d.line(
                     (float)(prev.x - cam.x),
                     (float)(prev.y - cam.y),
                     (float)(prev.z - cam.z),
                     (float)(pt.x - cam.x),
                     (float)(pt.y - cam.y),
                     (float)(pt.z - cam.z),
                     0.016F,
                     r,
                     g,
                     b,
                     a0,
                     a1
                  );
               }

               prev = pt;
               idx++;
            }
         }
      } else {
         if (!CRUMBS.isEmpty()) {
            CRUMBS.clear();
         }
      }
   }

   public static void emitHoles(MinecraftClient mc, Vec3d cam) {
      if (Modules.HOLE_ESP.on() && mc.world != null && mc.player != null) {
         long now = System.currentTimeMillis();
         if (now - lastHoleScanMs > 220L) {
            lastHoleScanMs = now;
            scanHoles(mc);
         }

         if (!HOLES.isEmpty()) {
            boolean doFill = Modules.HE_FILL.value;

            for (WorldVisualsFeature.Hole h : HOLES) {
               float r;
               float g;
               float b;
               if (h.type == 0) {
                  r = 0.2F;
                  g = 0.88F;
                  b = 0.55F;
               } else if (h.type == 1) {
                  r = 0.96F;
                  g = 0.45F;
                  b = 0.45F;
               } else {
                  r = 0.98F;
                  g = 0.76F;
                  b = 0.22F;
               }

               float x0 = (float)(h.x + 0.04 - cam.x);
               float y0 = (float)(h.y + 0.02 - cam.y);
               float z0 = (float)(h.z + 0.04 - cam.z);
               float x1 = (float)(h.x + 0.96 - cam.x);
               float y1 = (float)(h.y + 0.28 - cam.y);
               float z1 = (float)(h.z + 0.96 - cam.z);
               if (doFill) {
                  WorldDraw3d.boxFilled(x0, y0, z0, x1, y1, z1, r, g, b, 0.2F);
               }

               WorldDraw3d.boxOutline(x0, y0, z0, x1, y1, z1, 0.014F, r, g, b, 0.82F);
            }
         }
      }
   }

   private static void scanHoles(MinecraftClient mc) {
      HOLES.clear();
      int r = Math.max(4, Math.min(16, Math.round(Modules.HE_RANGE.value)));
      BlockPos origin = mc.player.getBlockPos();
      Mutable m = new Mutable();
      Direction[] dirs = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

      for (int dx = -r; dx <= r; dx++) {
         for (int dy = -4; dy <= 4; dy++) {
            for (int dz = -r; dz <= r; dz++) {
               if (dx * dx + dz * dz <= r * r) {
                  int x = origin.getX() + dx;
                  int y = origin.getY() + dy;
                  int z = origin.getZ() + dz;
                  m.set(x, y, z);
                  if (mc.world.getBlockState(m).isAir()) {
                     m.set(x, y + 1, z);
                     if (mc.world.getBlockState(m).isAir()) {
                        m.set(x, y - 1, z);
                        Block floor = mc.world.getBlockState(m).getBlock();
                        if (isBlastProof(floor)) {
                           int bedrocks = floor == Blocks.BEDROCK ? 1 : 0;
                           int obsidians = floor != Blocks.BEDROCK ? 1 : 0;
                           boolean safe = true;

                           for (Direction d : dirs) {
                              m.set(x + d.getOffsetX(), y, z + d.getOffsetZ());
                              Block side = mc.world.getBlockState(m).getBlock();
                              if (!isBlastProof(side)) {
                                 safe = false;
                                 break;
                              }

                              if (side == Blocks.BEDROCK) {
                                 bedrocks++;
                              } else {
                                 obsidians++;
                              }
                           }

                           if (safe) {
                              int type = obsidians == 0 ? 0 : (bedrocks == 0 ? 1 : 2);
                              HOLES.add(new WorldVisualsFeature.Hole(x, y, z, type));
                              if (HOLES.size() >= 64) {
                                 return;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isBlastProof(Block b) {
      return b == Blocks.BEDROCK
         || b == Blocks.OBSIDIAN
         || b == Blocks.CRYING_OBSIDIAN
         || b == Blocks.RESPAWN_ANCHOR
         || b == Blocks.NETHERITE_BLOCK
         || b == Blocks.ANCIENT_DEBRIS;
   }

   public static void emitHitColor(MinecraftClient mc, Vec3d cam, float pt) {
      if (Modules.HIT_COLOR.on() && mc.world != null && mc.player != null) {
         WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
         float r = RGB[0];
         float g = RGB[1];
         float b = RGB[2];
         float baseAlpha = Modules.HC_ALPHA.value;

         for (Entity e : mc.world.getEntities()) {
            if (e instanceof LivingEntity le && le != mc.player && le.hurtTime > 0 && le.maxHurtTime > 0 && !(le.squaredDistanceTo(mc.player) > 4096.0)) {
               float frac = MathHelper.clamp((float)le.hurtTime / le.maxHurtTime, 0.0F, 1.0F);
               double ix = MathHelper.lerp(pt, le.lastX, le.getX());
               double iy = MathHelper.lerp(pt, le.lastY, le.getY());
               double iz = MathHelper.lerp(pt, le.lastZ, le.getZ());
               double hw = le.getWidth() * 0.52;
               double hh = le.getHeight() + 0.04;
               float x0 = (float)(ix - hw - cam.x);
               float y0 = (float)(iy - cam.y);
               float z0 = (float)(iz - hw - cam.z);
               float x1 = (float)(ix + hw - cam.x);
               float y1 = (float)(iy + hh - cam.y);
               float z1 = (float)(iz + hw - cam.z);
               WorldDraw3d.boxFilled(x0, y0, z0, x1, y1, z1, r, g, b, baseAlpha * frac * 0.45F);
               WorldDraw3d.boxOutline(x0, y0, z0, x1, y1, z1, 0.014F, r, g, b, Math.min(1.0F, baseAlpha * frac * 1.35F));
            }
         }
      }
   }

   private record Hole(int x, int y, int z, int type) {
   }
}
