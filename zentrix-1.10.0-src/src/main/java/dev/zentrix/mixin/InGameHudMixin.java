package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.CrosshairFeature;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
   @Shadow
   @Final
   private static Identifier POWDER_SNOW_OUTLINE;

   @Inject(
      method = "renderCrosshair(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$customCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
      if (Modules.CROSSHAIR.on()) {
         CrosshairFeature.render(context);
         ci.cancel();
      }
   }

   @Inject(
      method = "renderBossBarHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$skipBossBars(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_BOSS_BAR.value) {
         ci.cancel();
      }
   }

   @Inject(
      method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$skipScoreboard(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_SCOREBOARD.value) {
         ci.cancel();
      }
   }

   @Inject(
      method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$skipScoreboardObjective(DrawContext context, ScoreboardObjective objective, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_SCOREBOARD.value) {
         ci.cancel();
      }
   }

   @Inject(method = "renderVignetteOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$skipVignette(DrawContext context, Entity entity, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_VIGNETTE.value) {
         ci.cancel();
      }
   }

   @Inject(method = "renderOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/util/Identifier;F)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$skipFrost(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_VIGNETTE.value && POWDER_SNOW_OUTLINE.equals(texture)) {
         ci.cancel();
      }
   }
}
