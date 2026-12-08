package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.AimAssistFeature;
import dev.zentrix.feature.BowAimFeature;
import dev.zentrix.feature.PanicFeature;
import dev.zentrix.feature.TriggerBotFeature;
import dev.zentrix.ui.ZentrixPauseScreen;
import dev.zentrix.ui.ZentrixTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.item.BlockItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
   @Shadow
   private int itemUseCooldown;

   @ModifyVariable(method = "setScreen(Lnet/minecraft/client/gui/screen/Screen;)V", at = @At("HEAD"), argsOnly = true)
   private Screen zentrix$replaceVanillaMenus(Screen screen) {
      if (PanicFeature.isActive() || !Modules.customMenusOn()) {
         return screen;
      } else if (screen instanceof TitleScreen) {
         return new ZentrixTitleScreen();
      } else {
         return screen instanceof GameMenuScreen gm && gm.shouldShowMenu() ? new ZentrixPauseScreen() : screen;
      }
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void zentrix$onFrame(boolean tick, CallbackInfo ci) {
      if (!PanicFeature.isActive()) {
         MinecraftClient self = (MinecraftClient)(Object)this;
         AimAssistFeature.onFrame(self);
         TriggerBotFeature.onFrame(self);
         BowAimFeature.onFrame(self);
      }
   }

   @Inject(method = "tick", at = @At("HEAD"))
   private void zentrix$fastPlace(CallbackInfo ci) {
      if (!PanicFeature.isActive() && Modules.FAST_PLACE.on()) {
         MinecraftClient self = (MinecraftClient)(Object)this;
         if (self.player != null && self.currentScreen == null) {
            if (!Modules.FP_BLOCKS_ONLY.value
               || self.player.getMainHandStack().getItem() instanceof BlockItem
               || self.player.getOffHandStack().getItem() instanceof BlockItem) {
               int delay = Math.max(0, Math.round(Modules.FP_DELAY.value));
               if (this.itemUseCooldown > delay) {
                  this.itemUseCooldown = delay;
               }
            }
         }
      }
   }
}
