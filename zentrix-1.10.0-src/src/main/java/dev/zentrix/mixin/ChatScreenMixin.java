package dev.zentrix.mixin;

import dev.zentrix.feature.PanicFeature;
import dev.zentrix.ui.HudOverlay;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
   protected ChatScreenMixin(Text title) {
      super(title);
   }

   @Inject(method = "sendMessage(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$panicChatScreenIntercept(String chatText, boolean addToHistory, CallbackInfo ci) {
      if (PanicFeature.interceptChat(chatText)) {
         ci.cancel();
      }
   }

   @Inject(method = "render", at = @At("TAIL"))
   private void zentrix$renderHudEditor(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (!PanicFeature.isActive()) {
         HudOverlay.renderInChat(context, mouseX, mouseY);
      }
   }

   @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
   private void zentrix$chatMouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
      if (!PanicFeature.isActive() && click.button() == 0 && HudOverlay.chatMouseDown(click.x(), click.y(), this.height)) {
         cir.setReturnValue(true);
      }
   }

   public boolean mouseDragged(Click click, double deltaX, double deltaY) {
      return !PanicFeature.isActive() && HudOverlay.chatMouseDrag(click.x(), click.y()) ? true : super.mouseDragged(click, deltaX, deltaY);
   }

   public boolean mouseReleased(Click click) {
      return !PanicFeature.isActive() && HudOverlay.chatMouseUp() ? true : super.mouseReleased(click);
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void zentrix$chatClose(CallbackInfo ci) {
      HudOverlay.chatMouseUp();
   }
}
