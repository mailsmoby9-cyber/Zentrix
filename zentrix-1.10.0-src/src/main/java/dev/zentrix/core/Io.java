package dev.zentrix.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class Io {
   private Io() {
   }

   static void writeAtomic(Path target, String text) throws IOException {
      Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
      Files.createDirectories(target.getParent());
      Files.writeString(tmp, text, StandardCharsets.UTF_8);

      try {
         Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
         Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }
}
