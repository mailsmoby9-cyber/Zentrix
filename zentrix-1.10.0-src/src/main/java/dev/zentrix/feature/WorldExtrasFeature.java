package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class WorldExtrasFeature {
   private static int farmCooldown = 0;

   private WorldExtrasFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(WorldExtrasFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.AUTO_FARM.on() && mc.player != null && mc.world != null && mc.interactionManager != null) {
         if (mc.currentScreen == null) {
            if (farmCooldown > 0) {
               farmCooldown--;
            } else {
               int range = Math.max(2, Math.min(5, Math.round(Modules.FARM_RANGE.value)));
               BlockPos origin = mc.player.getBlockPos();

               for (int dx = -range; dx <= range; dx++) {
                  for (int dy = -1; dy <= 2; dy++) {
                     for (int dz = -range; dz <= range; dz++) {
                        BlockPos pos = origin.add(dx, dy, dz);
                        if (!(mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > (range + 0.5) * (range + 0.5))) {
                           BlockState st = mc.world.getBlockState(pos);
                           Block b = st.getBlock();
                           boolean mature = false;
                           if (b instanceof CropBlock crop && crop.isMature(st)) {
                              mature = true;
                           } else if (b instanceof NetherWartBlock && (Integer)st.get(NetherWartBlock.AGE) >= 3) {
                              mature = true;
                           }

                           if (mature) {
                              mc.interactionManager.attackBlock(pos, Direction.UP);
                              mc.player.swingHand(Hand.MAIN_HAND);
                              farmCooldown = 3;
                              return;
                           }
                        }
                     }
                  }
               }

               if (Modules.FARM_REPLANT.value) {
                  int seedSlot = findSeedSlot(mc);
                  if (seedSlot >= 0) {
                     for (int dx = -range; dx <= range; dx++) {
                        for (int dy = -2; dy <= 1; dy++) {
                           for (int dz = -range; dz <= range; dz++) {
                              BlockPos soil = origin.add(dx, dy, dz);
                              BlockPos above = soil.up();
                              if (mc.world.getBlockState(above).isAir()) {
                                 Block soilBlock = mc.world.getBlockState(soil).getBlock();
                                 Item seedItem = mc.player.getInventory().getStack(seedSlot).getItem();
                                 boolean validSoil = seedItem == Items.NETHER_WART ? soilBlock == Blocks.SOUL_SAND : soilBlock == Blocks.FARMLAND;
                                 if (validSoil && !(mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(soil)) > (range + 0.5) * (range + 0.5))) {
                                    int prev = mc.player.getInventory().getSelectedSlot();
                                    mc.player.getInventory().setSelectedSlot(seedSlot);
                                    BlockHitResult bhr = new BlockHitResult(Vec3d.ofCenter(soil).add(0.0, 0.5, 0.0), Direction.UP, soil, false);
                                    mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, bhr);
                                    mc.player.swingHand(Hand.MAIN_HAND);
                                    mc.player.getInventory().setSelectedSlot(prev);
                                    farmCooldown = 3;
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
   }

   private static int findSeedSlot(MinecraftClient mc) {
      for (int i = 0; i < 9; i++) {
         ItemStack st = mc.player.getInventory().getStack(i);
         if (!st.isEmpty()) {
            Item it = st.getItem();
            if (it == Items.WHEAT_SEEDS || it == Items.CARROT || it == Items.POTATO || it == Items.BEETROOT_SEEDS || it == Items.NETHER_WART) {
               return i;
            }
         }
      }

      return -1;
   }
}
