package dev.zentrix.ui;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.joml.Vector3fc;

public final class EntityHeads2d {
   private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

   /** Один лог на класс проблемы: без спама в консоль каждый кадр. */
   private static void warnOnce(String key, Throwable t) {
      if (WARNED.add(key)) {
         org.slf4j.LoggerFactory.getLogger("zentrix").debug("[zentrix] {}: {}", key, t.toString());
      }
   }

   private static void warnOnce(Throwable t) {
      warnOnce(t.getClass().getSimpleName(), t);
   }
   private static final Identifier DRAGON_TEX = Identifier.of("minecraft", "textures/entity/enderdragon/dragon.png");
   private static final Identifier ENDERMAN_EYES = Identifier.of("minecraft", "textures/entity/enderman/enderman_eyes.png");
   private static final Identifier SPIDER_EYES = Identifier.of("minecraft", "textures/entity/spider_eyes.png");
   private static final Identifier PHANTOM_EYES = Identifier.of("minecraft", "textures/entity/phantom_eyes.png");
   private static final Identifier BREEZE_EYES = Identifier.of("minecraft", "textures/entity/breeze/breeze_eyes.png");
   private static final Identifier CREAKING_EYES = Identifier.of("minecraft", "textures/entity/creaking/creaking_eyes.png");
   private static final EntityHeads2d.FaceUV DEFAULT_UV = new EntityHeads2d.FaceUV(0.125F, 0.125F, 0.25F, 0.25F);
   private static final EntityHeads2d.FaceUV DRAGON_UV = new EntityHeads2d.FaceUV(0.5F, 0.1796875F, 0.5625F, 0.2421875F);
   private static final EntityHeads2d.FaceUV SLIME_UV = new EntityHeads2d.FaceUV(0.125F, 0.75F, 0.21875F, 0.9375F);
   private static final Map<EntityType<?>, EntityHeads2d.FaceUV> UV_CACHE = new IdentityHashMap<>();
   private static final MatrixStack DUMMY_STACK = new MatrixStack();

   private EntityHeads2d() {
   }

   public static void draw(MinecraftClient mc, LivingEntity entity, float x, float y, float size, int tint) {
      if (mc != null && entity != null && !(size <= 0.0F)) {
         if (entity instanceof PlayerEntity pe) {
            SkinTextures skin = resolvePlayerSkin(mc, pe);
            if (skin != null) {
               Draw.playerFace2d(skin.body().texturePath(), x, y, size, tint);
               return;
            }
         }

         if (entity.getType() == EntityType.ENDER_DRAGON) {
            Draw.uvQuad(DRAGON_TEX, x, y, size, size, DRAGON_UV.u0, DRAGON_UV.v0, DRAGON_UV.u1, DRAGON_UV.v1, tint);
         } else {
            try {
               EntityRenderManager disp = mc.getEntityRenderDispatcher();
               if (disp.getRenderer(entity) instanceof LivingEntityRenderer<?, ?, ?> ler) {
                  Identifier tex = getTextureUnchecked(disp, ler, entity);
                  if (tex != null) {
                     EntityHeads2d.FaceUV uv = UV_CACHE.get(entity.getType());
                     if (uv == null) {
                        uv = resolveMobUV(entity.getType(), ler.getModel().getRootPart());
                        UV_CACHE.put(entity.getType(), uv);
                     }

                     Draw.uvQuad(tex, x, y, size, size, uv.u0, uv.v0, uv.u1, uv.v1, tint);
                     if (uv.hasHat) {
                        float pad = size * 0.04F;
                        Draw.uvQuad(tex, x - pad, y - pad, size + pad * 2.0F, size + pad * 2.0F, uv.hu0, uv.hv0, uv.hu1, uv.hv1, tint);
                     }

                     if (entity.getType() == EntityType.SLIME) {
                        drawSlimeFaceDetails(tex, x, y, size, tint);
                     }

                     Identifier eyes = emissiveEyes(entity.getType());
                     if (eyes != null) {
                        Draw.uvQuad(eyes, x, y, size, size, uv.u0, uv.v0, uv.u1, uv.v1, tint);
                     }

                     return;
                  }
               }
            } catch (Throwable t) {
               // скин/плащ могли не загрузиться — уходим на букву-заглушку, но не молчим
               warnOnce(t);
            }

            String name = Draw.sanitize(entity.getName().getString());
            String ch = name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
            Draw.textCentered(ch, x + size * 0.5F, y + (size - 9.0F) * 0.5F, Theme.TEXT, true);
         }
      }
   }

   private static void drawSlimeFaceDetails(Identifier slimeTex, float x, float y, float size, int tint) {
      float ins = size * 0.1F;
      Draw.uvQuad(slimeTex, x + ins, y + ins, size - ins * 2.0F, size - ins * 2.0F, SLIME_UV.u0, SLIME_UV.v0, SLIME_UV.u1, SLIME_UV.v1, tint);
      float es = size * 0.22F;
      Draw.fill(x + size * 0.16F, y + size * 0.28F, es, es, Colors.lerp(-15062502, -11201259, 0.0F));
      Draw.fill(x + size * 0.62F, y + size * 0.28F, es, es, Colors.lerp(-15062502, -11201259, 0.0F));
      Draw.fill(x + size * 0.5F, y + size * 0.62F, size * 0.15F, size * 0.14F, -15062502);
   }

   private static Identifier emissiveEyes(EntityType<?> type) {
      if (type == EntityType.ENDERMAN) {
         return ENDERMAN_EYES;
      } else if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) {
         return SPIDER_EYES;
      } else if (type == EntityType.PHANTOM) {
         return PHANTOM_EYES;
      } else if (type == EntityType.BREEZE) {
         return BREEZE_EYES;
      } else {
         return type == EntityType.CREAKING ? CREAKING_EYES : null;
      }
   }

   private static Identifier getTextureUnchecked(EntityRenderManager disp, LivingEntityRenderer ler, LivingEntity entity) {
      return disp.getAndUpdateRenderState(entity, 1.0F) instanceof LivingEntityRenderState lstate ? ler.getTexture(lstate) : null;
   }

   private static SkinTextures resolvePlayerSkin(MinecraftClient mc, PlayerEntity player) {
      if (mc.getNetworkHandler() != null) {
         PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
         if (entry != null) {
            SkinTextures st = entry.getSkinTextures();
            if (st != null) {
               return st;
            }
         }
      }

      return player instanceof AbstractClientPlayerEntity acp ? acp.getSkin() : null;
   }

   private static EntityHeads2d.FaceUV resolveMobUV(EntityType<?> type, ModelPart root) {
      if (root == null) {
         return DEFAULT_UV;
      }

      float[] bestHead = new float[5];
      float[] bestHat = new float[5];
      float[] bestBody = new float[5];
      bestHead[0] = -1.0F;
      bestHat[0] = -1.0F;
      bestBody[0] = -1.0F;
      root.forEachCuboid(
         DUMMY_STACK,
         (entry, path, index, cuboid) -> {
            if (cuboid != null && cuboid.sides != null) {
               float cw = Math.abs(cuboid.maxX - cuboid.minX);
               float ch = Math.abs(cuboid.maxY - cuboid.minY);
               float area = cw * ch;
               if (!(area < 1.0F)) {
                  Quad front = pickFrontQuad(cuboid);
                  if (front != null) {
                     float[] uv = quadBounds(front);
                     if (uv != null) {
                        String p = path == null ? "" : path.toLowerCase(Locale.ROOT);
                        String leaf = p;
                        int slash = p.lastIndexOf(47);
                        if (slash >= 0 && slash + 1 < p.length()) {
                           leaf = p.substring(slash + 1);
                        }

                        boolean isHat = leaf.contains("hat") || leaf.equals("headwear") || leaf.equals("outer_head");
                        boolean isAccessory = leaf.contains("ear")
                           || leaf.contains("horn")
                           || leaf.contains("nose")
                           || leaf.contains("snout")
                           || leaf.contains("beak")
                           || leaf.contains("jaw")
                           || leaf.contains("tendril")
                           || leaf.contains("antenna")
                           || leaf.contains("crest")
                           || leaf.contains("neck")
                           || leaf.contains("tongue")
                           || leaf.contains("mane")
                           || leaf.contains("brim")
                           || leaf.contains("visor")
                           || leaf.contains("wing")
                           || leaf.contains("leg")
                           || leaf.contains("arm")
                           || leaf.contains("tail")
                           || leaf.contains("fin")
                           || leaf.contains("tentacle")
                           || leaf.contains("rod");
                        boolean isHeadPath = !isHat
                           && !isAccessory
                           && (
                              leaf.equals("head")
                                 || leaf.equals("real_head")
                                 || leaf.equals("main_head")
                                 || leaf.equals("center_head")
                                 || leaf.contains("head")
                           );
                        if (isHat) {
                           if (area > bestHat[0]) {
                              bestHat[0] = area;
                              bestHat[1] = uv[0];
                              bestHat[2] = uv[1];
                              bestHat[3] = uv[2];
                              bestHat[4] = uv[3];
                           }
                        } else if (isHeadPath) {
                           float score = area * (!leaf.equals("head") && !leaf.equals("real_head") && !leaf.equals("center_head") ? 1.0F : 1.5F);
                           if (score > bestHead[0]) {
                              bestHead[0] = score;
                              bestHead[1] = uv[0];
                              bestHead[2] = uv[1];
                              bestHead[3] = uv[2];
                              bestHead[4] = uv[3];
                           }
                        } else if (!isAccessory) {
                           float score = area * (!leaf.equals("body") && !leaf.equals("cube") && !leaf.equals("lid") && !leaf.equals("shell") ? 0.8F : 1.4F);
                           if (score > bestBody[0]) {
                              bestBody[0] = score;
                              bestBody[1] = uv[0];
                              bestBody[2] = uv[1];
                              bestBody[3] = uv[2];
                              bestBody[4] = uv[3];
                           }
                        }
                     }
                  }
               }
            }
         }
      );
      float[] chosen = bestHead[0] > 0.0F ? bestHead : (bestBody[0] > 0.0F ? bestBody : null);
      if (chosen == null) {
         return DEFAULT_UV;
      }

      boolean hasHat = bestHead[0] > 0.0F && bestHat[0] > 0.0F && Math.abs(bestHat[1] - chosen[1]) + Math.abs(bestHat[2] - chosen[2]) > 0.01F;
      return new EntityHeads2d.FaceUV(chosen[1], chosen[2], chosen[3], chosen[4], hasHat, bestHat[1], bestHat[2], bestHat[3], bestHat[4]);
   }

   private static Quad pickFrontQuad(Cuboid cuboid) {
      Quad north = null;
      Quad south = null;
      Quad any = null;

      for (Quad q : cuboid.sides) {
         if (q != null && q.vertices() != null && q.vertices().length >= 4) {
            if (any == null) {
               any = q;
            }

            Vector3fc dir = q.direction();
            if (dir != null) {
               if (dir.z() < -0.5F) {
                  north = q;
               } else if (dir.z() > 0.5F) {
                  south = q;
               }
            }
         }
      }

      return north != null ? north : (south != null ? south : any);
   }

   private static float[] quadBounds(Quad q) {
      float minU = Float.MAX_VALUE;
      float minV = Float.MAX_VALUE;
      float maxU = -Float.MAX_VALUE;
      float maxV = -Float.MAX_VALUE;

      for (Vertex v : q.vertices()) {
         float u = v.u();
         float vv = v.v();
         if (u < minU) {
            minU = u;
         }

         if (u > maxU) {
            maxU = u;
         }

         if (vv < minV) {
            minV = vv;
         }

         if (vv > maxV) {
            maxV = vv;
         }
      }

      return !(maxU - minU < 1.0E-4F) && !(maxV - minV < 1.0E-4F) ? new float[]{minU, minV, maxU, maxV} : null;
   }

   private static final class FaceUV {
      final float u0;
      final float v0;
      final float u1;
      final float v1;
      final boolean hasHat;
      final float hu0;
      final float hv0;
      final float hu1;
      final float hv1;

      FaceUV(float u0, float v0, float u1, float v1, boolean hasHat, float hu0, float hv0, float hu1, float hv1) {
         this.u0 = u0;
         this.v0 = v0;
         this.u1 = u1;
         this.v1 = v1;
         this.hasHat = hasHat;
         this.hu0 = hu0;
         this.hv0 = hv0;
         this.hu1 = hu1;
         this.hv1 = hv1;
      }

      FaceUV(float u0, float v0, float u1, float v1) {
         this(u0, v0, u1, v1, false, 0.0F, 0.0F, 0.0F, 0.0F);
      }
   }
}
