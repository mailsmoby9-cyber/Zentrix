package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Theme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Vector3fc;

public final class StorageEspFeature {
   private static final int MAX_BOXES = 256;
   private static final int[] BX = new int[256];
   private static final int[] BY = new int[256];
   private static final int[] BZ = new int[256];
   private static final byte[] KIND = new byte[256];
   private static final float[] RGB = new float[3];
   private static int boxCount = 0;
   private static int tickCounter = 0;

   private StorageEspFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(StorageEspFeature::onTick);
   }

   public static boolean hasBoxes() {
      return boxCount > 0;
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.STORAGE_ESP.on() && mc.world != null && mc.player != null) {
         if (tickCounter++ % 10 == 0) {
            boolean chests = Modules.ST_CHESTS.value;
            boolean ender = Modules.ST_ENDER.value;
            boolean shulkers = Modules.ST_SHULKERS.value;
            boolean barrels = Modules.ST_BARRELS.value;
            if (!chests && !ender && !shulkers && !barrels) {
               boxCount = 0;
            } else {
               int radius = Math.max(1, Math.min(8, Math.round(Modules.ST_RANGE.value)));
               ChunkPos center = mc.player.getChunkPos();
               int n = 0;

               label88:
               for (int cx = center.x - radius; cx <= center.x + radius; cx++) {
                  for (int cz = center.z - radius; cz <= center.z + radius; cz++) {
                     WorldChunk chunk = mc.world.getChunkManager().getChunk(cx, cz, ChunkStatus.FULL, false);
                     if (chunk != null) {
                        for (BlockEntity be : chunk.getBlockEntities().values()) {
                           byte k = -1;
                           if (!chests || !(be instanceof ChestBlockEntity) && !(be instanceof TrappedChestBlockEntity)) {
                              if (ender && be instanceof EnderChestBlockEntity) {
                                 k = 1;
                              } else if (shulkers && be instanceof ShulkerBoxBlockEntity) {
                                 k = 2;
                              } else if (barrels && be instanceof BarrelBlockEntity) {
                                 k = 3;
                              }
                           } else {
                              k = 0;
                           }

                           if (k >= 0) {
                              BlockPos pos = be.getPos();
                              BX[n] = pos.getX();
                              BY[n] = pos.getY();
                              BZ[n] = pos.getZ();
                              KIND[n] = k;
                              if (++n >= 256) {
                                 break label88;
                              }
                           }
                        }
                     }
                  }
               }

               boxCount = n;
            }
         }
      } else {
         boxCount = 0;
      }
   }

   public static void emit(MinecraftClient mc, Vec3d cam) {
      int n = boxCount;
      if (n > 0) {
         Vector3fc fwd = mc.gameRenderer.getCamera().getHorizontalPlane();
         float fx = fwd.x();
         float fy = fwd.y();
         float fz = fwd.z();

         for (int i = 0; i < n; i++) {
            float x0 = (float)(BX[i] - cam.x);
            float y0 = (float)(BY[i] - cam.y);
            float z0 = (float)(BZ[i] - cam.z);
            float depth = (x0 + 0.5F) * fx + (y0 + 0.5F) * fy + (z0 + 0.5F) * fz;
            if (!(depth < -1.5F)) {
               float pad = KIND[i] != 3 && KIND[i] != 2 ? 0.06F : 0.01F;
               float minX = x0 + pad;
               float minY = y0 + 0.01F;
               float minZ = z0 + pad;
               float maxX = x0 + 1.0F - pad;
               float maxY = y0 + (KIND[i] <= 1 ? 0.88F : 0.99F);
               float maxZ = z0 + 1.0F - pad;

               int col = switch (KIND[i]) {
                  case 0 -> -680437;
                  case 1 -> -5745161;
                  case 2 -> -13058568;
                  default -> Theme.ACCENT_B;
               };
               WorldDraw3d.themeRgb(col, RGB);
               float r = RGB[0];
               float g = RGB[1];
               float b = RGB[2];
               float dist = (float)Math.sqrt(x0 * x0 + y0 * y0 + z0 * z0);
               float w = Math.min(0.028F, 0.005F + dist * 4.5E-4F);
               float fa = 0.11F;
               WorldDraw3d.quad(minX, minY, minZ, maxX, minY, minZ, maxX, maxY, minZ, minX, maxY, minZ, r, g, b, fa);
               WorldDraw3d.quad(minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, fa);
               WorldDraw3d.quad(minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, r, g, b, fa);
               WorldDraw3d.quad(maxX, minY, minZ, maxX, minY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, r, g, b, fa);
               WorldDraw3d.quad(minX, maxY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, fa);
               float ea = 0.78F;
               WorldDraw3d.line(minX, minY, minZ, maxX, minY, minZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(maxX, minY, minZ, maxX, minY, maxZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(maxX, minY, maxZ, minX, minY, maxZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(minX, minY, maxZ, minX, minY, minZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(minX, maxY, minZ, maxX, maxY, minZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(maxX, maxY, minZ, maxX, maxY, maxZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(maxX, maxY, maxZ, minX, maxY, maxZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(minX, maxY, maxZ, minX, maxY, minZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(minX, minY, minZ, minX, maxY, minZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(maxX, minY, minZ, maxX, maxY, minZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(maxX, minY, maxZ, maxX, maxY, maxZ, w, r, g, b, ea, ea);
               WorldDraw3d.line(minX, minY, maxZ, minX, maxY, maxZ, w, r, g, b, ea, ea);
            }
         }
      }
   }
}
