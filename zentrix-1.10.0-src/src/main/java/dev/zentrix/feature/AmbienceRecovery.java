package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Оживляет Ambience после аварии. Раньше флаг broken ставился один раз и частицы
 * не возвращались до перезапуска игры: одного сбоя хватало навсегда.
 */
public final class AmbienceRecovery {
   private static final Logger LOGGER = LoggerFactory.getLogger("zentrix");
   private static boolean installed;

   private AmbienceRecovery() {
   }

   public static void init() {
      if (installed) {
         return;
      }
      installed = true;

      ClientLifecycleEvents.CLIENT_STOPPING.register(client -> AmbienceFeature.revive());
   }

   /** Вызывается при включении модуля из любого места (GUI, конфиг, бинд). */
   public static void onModuleToggled() {
      if (Modules.AMBIENCE.on()) {
         AmbienceFeature.revive();
         LOGGER.debug("zentrix ambience revived");
      }
   }
}
