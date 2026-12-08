package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.AuthScreen;
import dev.zentrix.ui.ClickGuiScreen;
import dev.zentrix.ui.MenuThemeRenderer;
import dev.zentrix.ui.ZentrixPauseScreen;
import dev.zentrix.ui.ZentrixTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
   @Shadow
   public int width;
   @Shadow
   public int height;
   @Shadow
   protected MinecraftClient client;

   private boolean zentrix$shouldStyle() {
      if (!Modules.customMenusOn()) {
         return false;
      }

      Object self = this;
      return !(self instanceof ClickGuiScreen)
         && !(self instanceof AuthScreen)
         && !(self instanceof ZentrixTitleScreen)
         && !(self instanceof ZentrixPauseScreen)
         && !(self instanceof ChatScreen)
         && !(self instanceof HandledScreen)
         && !(self instanceof DeathScreen);
   }

   @Inject(method = "renderPanoramaBackground(Lnet/minecraft/client/gui/DrawContext;F)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$replacePanorama(DrawContext context, float deltaTicks, CallbackInfo ci) {
      if (this.zentrix$shouldStyle()) {
         MenuThemeRenderer.renderBackdrop(context, this.width, this.height, false);
         ci.cancel();
      }
   }

   @Inject(method = "renderInGameBackground(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$replaceInGameBg(DrawContext context, CallbackInfo ci) {
      if (this.zentrix$shouldStyle()) {
         MenuThemeRenderer.renderBackdrop(context, this.width, this.height, true);
         ci.cancel();
      }
   }

   @Inject(method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;IIII)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$cleanDarkening(DrawContext context, int x, int y, int w, int h, CallbackInfo ci) {
      if (this.zentrix$shouldStyle()) {
         ci.cancel();
      }
   }
}
