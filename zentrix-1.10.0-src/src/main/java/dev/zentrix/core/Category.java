package dev.zentrix.core;

public enum Category {
   FAVORITES("Favorites", "star", Category.Kind.FAVORITES),
   COMBAT("Combat", "combat", Category.Kind.MODULES),
   MOVEMENT("Movement", "movement", Category.Kind.MODULES),
   PLAYER("Player", "users", Category.Kind.MODULES),
   RENDER("Render", "render", Category.Kind.MODULES),
   VISUAL("Visual", "visuals", Category.Kind.MODULES),
   CLIENT("Client", "client", Category.Kind.MODULES),
   WAYPOINTS("Waypoints", "pin", Category.Kind.PAGE),
   CONFIGS("Configs", "folder", Category.Kind.PAGE),
   BINDS("Binds", "binds", Category.Kind.PAGE),
   FRIENDS("Friends", "users", Category.Kind.PAGE);

   public final String label;
   public final String icon;
   public final Category.Kind kind;

   Category(String label, String icon, Category.Kind kind) {
      this.label = label;
      this.icon = icon;
      this.kind = kind;
   }

   public boolean isPage() {
      return this.kind == Category.Kind.PAGE;
   }

   public enum Kind {
      MODULES,
      FAVORITES,
      PAGE;
   }
}
