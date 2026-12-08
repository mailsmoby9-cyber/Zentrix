package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.PanicFeature;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
   @Inject(method = "getAndUpdateRenderState(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;", at = @At("RETURN"))
   private void zentrix$cleanRenderState(Entity entity, float tickProgress, CallbackInfoReturnable<EntityRenderState> cir) {
      EntityRenderState state = (EntityRenderState)cir.getReturnValue();
      if (state != null && !PanicFeature.isActive()) {
         if (Modules.NAME_TAGS.on() && entity instanceof PlayerEntity p) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || p != mc.player || Modules.NT_SELF.value) {
               state.displayName = null;
            }
         }

         boolean perfShadows = Modules.APPEARANCE.on() && Modules.GFX_QUALITY.index == 2;
         if ((Modules.NO_RENDER.on() && Modules.NR_ENTITIES.value) || perfShadows) {
            state.shadowRadius = 0.0F;
            state.shadowPieces.clear();
            if (Modules.NO_RENDER.on() && Modules.NR_ENTITIES.value) {
               state.onFire = false;
               state.outlineColor = 0;
            }
         }
      }
   }

   @Inject(method = "shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/Frustum;DDD)Z", at = @At("HEAD"), cancellable = true)
   private void zentrix$cullEntities(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
      if (PanicFeature.isActive()) {
         return;
      }

      if (Modules.NO_RENDER.on() && Modules.NR_ENTITIES.value && entity.getType() == EntityType.EXPERIENCE_BOTTLE) {
         cir.setReturnValue(false);
         return;
      }

      // FpsBoost / Performance quality profile: cull distant non-combat decorative clutter
      boolean fpsOn = Modules.FPS_BOOST.on() && Modules.FPS_ENTITIES.value;
      boolean perfMode = Modules.APPEARANCE.on() && Modules.GFX_QUALITY.index == 2;
      if ((fpsOn || perfMode) && !(entity instanceof PlayerEntity)) {
         boolean decorative = entity instanceof ItemFrameEntity
            || entity instanceof PaintingEntity
            || entity instanceof ArmorStandEntity
            || entity.getType() == EntityType.EXPERIENCE_ORB
            || entity.getType() == EntityType.FALLING_BLOCK;
         if (decorative) {
            double dist = fpsOn ? Modules.FPS_DIST.value : 32.0;
            double dx = entity.getX() - x;
            double dy = entity.getY() - y;
            double dz = entity.getZ() - z;
            if (dx * dx + dy * dy + dz * dz > dist * dist) {
               cir.setReturnValue(false);
            }
         }
      }
   }
}
