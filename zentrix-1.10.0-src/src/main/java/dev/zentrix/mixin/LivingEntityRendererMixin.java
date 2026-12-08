package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.AntiBotFeature;
import dev.zentrix.feature.EspChamsLayer;
import dev.zentrix.feature.EspFeature;
import dev.zentrix.feature.PanicFeature;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1. Invisibles: renders invisible players using their real skin, semi-transparent with a subtle grayish tint.
 * 2. ESP True-Skin Chams: renders remote players fully visible through walls with their natural skin & lighting.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> {
   @Unique
   private static final Set<LivingEntityRenderState> ZENTRIX$CHAMS_STATES = Collections.newSetFromMap(new WeakHashMap<>());

   @Shadow
   public abstract Identifier getTexture(S state);

   @Inject(
      method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
      at = @At("TAIL")
   )
   private void zentrix$updateChamsAndInvisibles(T entity, S state, float tickProgress, CallbackInfo ci) {
      if (state == null) {
         return;
      }

      ZENTRIX$CHAMS_STATES.remove(state);
      if (PanicFeature.isActive() || entity == null) {
         return;
      }

      if (entity instanceof PlayerEntity p && !p.isSpectator()) {
         // Invisibles: keep invisible=true and invisibleToPlayer=false -> native translucent real-skin layer
         if (Modules.INVISIBLES.on() && state.invisible) {
            state.invisibleToPlayer = false;
         }

         // ESP Chams (Style 0 = Chams, 2 = Both): mark non-self, non-bot players to render through walls
         if (Modules.ESP.on() && Modules.ESP_PLAYERS.value && EspFeature.chamsStyle()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && p != mc.player && !AntiBotFeature.isBot(p)) {
               ZENTRIX$CHAMS_STATES.add(state);
            }
         }
      }
   }

   @Inject(
      method = "getRenderLayer(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/render/RenderLayer;",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$chamsThroughWallsLayer(S state, boolean showBody, boolean translucent, boolean showOutline, CallbackInfoReturnable<RenderLayer> cir) {
      if (!PanicFeature.isActive()
         && (showBody || translucent)
         && state instanceof PlayerEntityRenderState
         && ZENTRIX$CHAMS_STATES.contains(state)) {
         Identifier tex = this.getTexture(state);
         RenderLayer layer = EspChamsLayer.forTexture(tex);
         if (layer != null) {
            cir.setReturnValue(layer);
         }
      }
   }

   @Inject(
      method = "getMixColor(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;)I",
      at = @At("RETURN"),
      cancellable = true
   )
   private void zentrix$grayTranslucentTint(S state, CallbackInfoReturnable<Integer> cir) {
      if (!PanicFeature.isActive()
         && Modules.INVISIBLES.on()
         && state instanceof PlayerEntityRenderState
         && state.invisible
         && !state.invisibleToPlayer) {
         int alpha = Math.max(40, Math.min(230, Math.round(Modules.INV_ALPHA.value * 255.0F)));
         int grayTint = (alpha << 24) | 0xB8BEC6;
         cir.setReturnValue(grayTint);
      }
   }
}
