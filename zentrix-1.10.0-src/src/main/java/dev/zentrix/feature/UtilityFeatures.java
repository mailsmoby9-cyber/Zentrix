package dev.zentrix.feature;

import dev.zentrix.core.Config;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Modules;
import dev.zentrix.core.Notifications;
import dev.zentrix.core.UiState;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class UtilityFeatures {
   private static boolean eating = false;
   private static int savedSlot = -1;
   private static int fishRecastTicks = -1;
   private static boolean fishBobberWasAbove = false;
   private static int respawnTimer = -1;
   private static long lastStealMs = 0L;
   private static long lastCleanMs = 0L;
   private static boolean mlgPlaced = false;
   private static BlockPos mlgPos = null;
   private static int mlgPrevSlot = -1;
   private static int mlgPickupDelay = 0;
   private static int autoGgTicks = -1;
   private static long lastAutoGgMs = 0L;
   private static boolean prevMiddleDown = false;
   private static final String[] VICTORY_TRIGGERS = new String[]{
      "victory!", "you won", "1st killer", "winner:", "game over", "победа", "вы победили", "матч окончен", "игра окончена"
   };

   private UtilityFeatures() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(UtilityFeatures::onTick);
   }

   public static void onChatMessage(String raw) {
      if (Modules.AUTO_GG.on() && raw != null && !raw.isEmpty()) {
         long now = System.currentTimeMillis();
         if (now - lastAutoGgMs >= 8000L) {
            String lower = raw.toLowerCase(Locale.ROOT);

            for (String trig : VICTORY_TRIGGERS) {
               if (lower.contains(trig)) {
                  autoGgTicks = Math.max(2, Math.round(Modules.AGG_DELAY.value));
                  lastAutoGgMs = now;
                  return;
               }
            }
         }
      }
   }

   private static void onTick(MinecraftClient mc) {
      if (mc.player != null && mc.world != null) {
         tickAutoRespawn(mc);
         tickAutoEat(mc);
         tickAutoFish(mc);
         tickChestStealer(mc);
         tickInvCleaner(mc);
         tickAutoMlg(mc);
         tickAutoGg(mc);
         tickMiddleClickFriend(mc);
      } else {
         resetTransient(mc);
      }
   }

   private static void resetTransient(MinecraftClient mc) {
      if (eating && mc.options != null) {
         mc.options.useKey.setPressed(false);
      }

      eating = false;
      savedSlot = -1;
      fishRecastTicks = -1;
      respawnTimer = -1;
      mlgPlaced = false;
      mlgPos = null;
      mlgPrevSlot = -1;
      autoGgTicks = -1;
   }

   private static void tickAutoEat(MinecraftClient mc) {
      if (Modules.AUTO_EAT.on() && mc.currentScreen == null) {
         ClientPlayerEntity p = mc.player;
         int food = p.getHungerManager().getFoodLevel();
         boolean needEat = food <= Math.round(Modules.AE_HUNGER.value) || p.getHealth() <= Modules.AE_HEALTH.value && food < 20;
         if (eating) {
            if (food < 20 && isFood(p.getMainHandStack())) {
               mc.options.useKey.setPressed(true);
            } else {
               stopEating(mc);
            }
         } else if (needEat) {
            int bestSlot = -1;
            int bestNutr = -1;

            for (int i = 0; i < 9; i++) {
               ItemStack st = p.getInventory().getStack(i);
               FoodComponent fc = (FoodComponent)st.get(DataComponentTypes.FOOD);
               if (fc != null && !st.isOf(Items.ROTTEN_FLESH) && !st.isOf(Items.SPIDER_EYE) && !st.isOf(Items.PUFFERFISH) && !st.isOf(Items.POISONOUS_POTATO)) {
                  int score = fc.nutrition();
                  if (score > bestNutr) {
                     bestNutr = score;
                     bestSlot = i;
                  }
               }
            }

            if (bestSlot >= 0) {
               savedSlot = p.getInventory().getSelectedSlot();
               p.getInventory().setSelectedSlot(bestSlot);
               mc.options.useKey.setPressed(true);
               eating = true;
            }
         }
      } else {
         if (eating) {
            stopEating(mc);
         }
      }
   }

   private static void stopEating(MinecraftClient mc) {
      eating = false;
      if (mc.options != null) {
         mc.options.useKey.setPressed(false);
      }

      if (mc.player != null && savedSlot >= 0 && savedSlot < 9) {
         mc.player.getInventory().setSelectedSlot(savedSlot);
      }

      savedSlot = -1;
   }

   private static boolean isFood(ItemStack st) {
      return st != null && !st.isEmpty() && st.get(DataComponentTypes.FOOD) != null;
   }

   private static void tickAutoFish(MinecraftClient mc) {
      if (Modules.AUTO_FISH.on() && mc.interactionManager != null && mc.currentScreen == null) {
         ClientPlayerEntity p = mc.player;
         Hand rodHand = p.getMainHandStack().isOf(Items.FISHING_ROD) ? Hand.MAIN_HAND : (p.getOffHandStack().isOf(Items.FISHING_ROD) ? Hand.OFF_HAND : null);
         if (rodHand == null) {
            fishRecastTicks = -1;
         } else if (fishRecastTicks > 0) {
            fishRecastTicks--;
            if (fishRecastTicks == 0) {
               mc.interactionManager.interactItem(p, rodHand);
               fishRecastTicks = -1;
               fishBobberWasAbove = false;
            }
         } else {
            FishingBobberEntity hook = p.fishHook;
            if (hook != null) {
               double vy = hook.getVelocity().y;
               if (hook.isTouchingWater()) {
                  if (vy > -0.02) {
                     fishBobberWasAbove = true;
                  }

                  if (fishBobberWasAbove && vy < -0.09 && Math.abs(hook.getVelocity().x) < 0.04 && Math.abs(hook.getVelocity().z) < 0.04) {
                     mc.interactionManager.interactItem(p, rodHand);
                     fishRecastTicks = Math.max(4, Math.round(Modules.AF_RECAST.value));
                     fishBobberWasAbove = false;
                  }
               }
            }
         }
      } else {
         fishRecastTicks = -1;
      }
   }

   private static void tickAutoRespawn(MinecraftClient mc) {
      if (!Modules.AUTO_RESPAWN.on()) {
         respawnTimer = -1;
      } else {
         if (mc.currentScreen instanceof DeathScreen) {
            if (respawnTimer < 0) {
               respawnTimer = Math.max(0, Math.round(Modules.AR_DELAY.value));
            } else if (respawnTimer == 0) {
               mc.player.requestRespawn();
               mc.setScreen(null);
               respawnTimer = -1;
            } else {
               respawnTimer--;
            }
         } else {
            respawnTimer = -1;
         }
      }
   }

   private static void tickChestStealer(MinecraftClient mc) {
      if (Modules.CHEST_STEALER.on() && mc.interactionManager != null) {
         if (mc.currentScreen instanceof GenericContainerScreen gcs) {
            long var10 = System.currentTimeMillis();
            long delay = Math.max(25L, Math.round(Modules.CS_DELAY.value));
            if (var10 - lastStealMs >= delay) {
               GenericContainerScreenHandler handler = (GenericContainerScreenHandler)gcs.getScreenHandler();
               int chestSlots = handler.getRows() * 9;

               for (int i = 0; i < chestSlots; i++) {
                  ItemStack st = handler.getSlot(i).getStack();
                  if (!st.isEmpty()) {
                     mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                     lastStealMs = var10;
                     return;
                  }
               }

               if (Modules.CS_CLOSE.value) {
                  mc.player.closeHandledScreen();
                  lastStealMs = var10;
               }
            }
         }
      }
   }

   private static void tickInvCleaner(MinecraftClient mc) {
      if (Modules.INV_CLEANER.on() && mc.interactionManager != null) {
         if (!Modules.IC_ONLY_INV.value || mc.currentScreen instanceof InventoryScreen) {
            if (Modules.IC_ONLY_INV.value || mc.currentScreen == null || mc.currentScreen instanceof InventoryScreen) {
               long now = System.currentTimeMillis();
               long delay = Math.max(50L, Math.round(Modules.IC_DELAY.value));
               if (now - lastCleanMs >= delay) {
                  PlayerScreenHandler handler = mc.player.playerScreenHandler;

                  for (int i = 9; i < 45; i++) {
                     ItemStack st = handler.getSlot(i).getStack();
                     if (!st.isEmpty() && isJunkItem(st.getItem())) {
                        mc.interactionManager.clickSlot(handler.syncId, i, 1, SlotActionType.THROW, mc.player);
                        lastCleanMs = now;
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isJunkItem(Item item) {
      return item == Items.ROTTEN_FLESH
         || item == Items.POISONOUS_POTATO
         || item == Items.SPIDER_EYE
         || item == Items.DEAD_BUSH
         || item == Items.WHEAT_SEEDS
         || item == Items.GRAVEL
         || item == Items.ANDESITE
         || item == Items.DIORITE
         || item == Items.GRANITE
         || item == Items.TUFF
         || item == Items.DEEPSLATE
         || item == Items.COBBLED_DEEPSLATE
         || item == Items.DIRT
         || item == Items.STRING
         || item == Items.FLOWER_POT;
   }

   private static void tickAutoMlg(MinecraftClient mc) {
      if (Modules.AUTO_MLG.on() && mc.interactionManager != null && mc.currentScreen == null) {
         ClientPlayerEntity p = mc.player;
         if (mlgPlaced) {
            if (mlgPickupDelay > 0) {
               mlgPickupDelay--;
            } else {
               if (Modules.MLG_PICKUP.value && mlgPos != null && p.getMainHandStack().isOf(Items.BUCKET)) {
                  p.setPitch(89.5F);
                  BlockHitResult bhr = new BlockHitResult(Vec3d.ofCenter(mlgPos), Direction.UP, mlgPos, false);
                  mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, bhr);
                  mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
               }

               if (mlgPrevSlot >= 0 && mlgPrevSlot < 9) {
                  p.getInventory().setSelectedSlot(mlgPrevSlot);
               }

               mlgPlaced = false;
               mlgPos = null;
               mlgPrevSlot = -1;
            }
         } else if (!p.isOnGround() && !p.isSubmergedInWater() && !p.getAbilities().flying) {
            if (!(p.fallDistance < Modules.MLG_HEIGHT.value) && !(p.getVelocity().y > -0.45)) {
               BlockPos feet = p.getBlockPos();
               BlockPos landing = null;

               for (int dy = 1; dy <= 3; dy++) {
                  BlockPos check = feet.down(dy);
                  if (!mc.world.getBlockState(check).getCollisionShape(mc.world, check).isEmpty()) {
                     landing = check;
                     break;
                  }
               }

               if (landing != null) {
                  int bucketSlot = -1;

                  for (int i = 0; i < 9; i++) {
                     if (p.getInventory().getStack(i).isOf(Items.WATER_BUCKET)) {
                        bucketSlot = i;
                        break;
                     }
                  }

                  if (bucketSlot >= 0) {
                     mlgPrevSlot = p.getInventory().getSelectedSlot();
                     p.getInventory().setSelectedSlot(bucketSlot);
                     p.setPitch(89.5F);
                     BlockHitResult bhr = new BlockHitResult(Vec3d.ofCenter(landing).add(0.0, 0.5, 0.0), Direction.UP, landing, false);
                     mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, bhr);
                     mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
                     mlgPlaced = true;
                     mlgPos = landing.up();
                     mlgPickupDelay = 6;
                  }
               }
            }
         }
      } else {
         mlgPlaced = false;
         mlgPos = null;
      }
   }

   private static void tickAutoGg(MinecraftClient mc) {
      if (autoGgTicks >= 0) {
         if (autoGgTicks == 0) {
            autoGgTicks = -1;
            if (Modules.AUTO_GG.on() && mc.getNetworkHandler() != null) {
               String msg = Modules.AGG_MSG.current();
               mc.getNetworkHandler().sendChatMessage(msg);
            }
         } else {
            autoGgTicks--;
         }
      }
   }

   private static void tickMiddleClickFriend(MinecraftClient mc) {
      if (Modules.MCF.on() && mc.currentScreen == null) {
         long win = mc.getWindow().getHandle();
         boolean down = GLFW.glfwGetMouseButton(win, 2) == 1;
         if (down && !prevMiddleDown && mc.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof PlayerEntity target) {
            String name = target.getName().getString();
            if (UiState.hasFriend(name)) {
               UiState.removeFriend(name);
               Notifications.info(I18n.t("Friend removed"), name);
            } else {
               UiState.addFriend(name);
               Notifications.info(I18n.t("Friend added"), name);
            }

            Config.save();
         }

         prevMiddleDown = down;
      } else {
         prevMiddleDown = false;
      }
   }
}
