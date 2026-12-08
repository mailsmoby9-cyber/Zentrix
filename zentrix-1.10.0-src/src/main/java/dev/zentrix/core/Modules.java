package dev.zentrix.core;

import java.util.List;

public final class Modules {
   public static final Setting.Mode TB_MODE = new Setting.Mode("Mode", false, 0, "Smart", "Crits only", "Combo");
   public static final Setting.Bool TB_SPRINT_RESET = new Setting.Bool("Sprint reset", true);
   public static final Setting.Bool TB_RESPRINT = new Setting.Bool("Return sprint", true);
   public static final Setting.Bool TB_WEAPON_ONLY = new Setting.Bool("Weapons only", false);
   public static final Setting.Bool TB_IGNORE_FRIENDS = new Setting.Bool("Ignore friends", true);
   public static final Setting.Bool TB_ACCURACY = new Setting.Bool("Accuracy", true);
   public static final Setting.Bool TB_COOLDOWN = new Setting.Bool("Attack cooldown", true);
   public static final Setting.Bool TB_INVULN = new Setting.Bool("Invulnerability", true);
   public static final Setting.Slider TB_RANGE = new Setting.Slider("Hit range", 2.5F, 4.0F, 0.1F, 3.0F, " b");
   public static final Module TRIGGER_BOT = new Module(
         "TriggerBot", Category.COMBAT, TB_MODE, TB_SPRINT_RESET, TB_RESPRINT, TB_WEAPON_ONLY, TB_IGNORE_FRIENDS,
         TB_ACCURACY, TB_COOLDOWN, TB_INVULN, TB_RANGE
      )
      .desc("Attacks crosshair targets with timed crits and sprint resets");
   public static final Setting.Mode AA_PRIORITY = new Setting.Mode("Priority", false, 0, "Crosshair", "Low HP", "Single");
   public static final Setting.Bool AA_SMART = new Setting.Bool("Smart", true);
   public static final Setting.Bool AA_VERTICAL = new Setting.Bool("Vertical zone", true);
   public static final Setting.Bool AA_WEAPON_ONLY = new Setting.Bool("Weapons only", false);
   public static final Setting.Bool AA_IGNORE_FRIENDS = new Setting.Bool("Ignore friends", true);
   public static final Setting.Slider AA_FOV = new Setting.Slider("FOV", 1.0F, 360.0F, 1.0F, 90.0F, "°");
   public static final Setting.Slider AA_SPEED = new Setting.Slider("Speed", 1.0F, 150.0F, 1.0F, 150.0F, "x");
   public static final Setting.Slider AA_SMOOTHNESS = new Setting.Slider("Smoothness", 1.0F, 10.0F, 0.5F, 4.5F, "");
   public static final Setting.Slider AA_RANGE = new Setting.Slider("Range", 2.5F, 6.0F, 0.1F, 4.2F, " b");
   public static final Module AIM_ASSIST = new Module(
         "AimAssist", Category.COMBAT, AA_PRIORITY, AA_SMART, AA_VERTICAL, AA_WEAPON_ONLY, AA_IGNORE_FRIENDS, AA_FOV, AA_SPEED, AA_SMOOTHNESS, AA_RANGE
      )
      .desc("Smoothly guides aim with height-aware feet/head/body targeting");
   public static final Setting.Slider AC_MIN_CPS = new Setting.Slider("Min CPS", 4.0F, 18.0F, 1.0F, 9.0F, "");
   public static final Setting.Slider AC_MAX_CPS = new Setting.Slider("Max CPS", 6.0F, 20.0F, 1.0F, 13.0F, "");
   public static final Setting.Bool AC_WEAPONS_ONLY = new Setting.Bool("Weapons only", true);
   public static final Setting.Bool AC_BREAK_BLOCKS = new Setting.Bool("Pause on blocks", true);
   public static final Module AUTO_CLICKER = new Module("AutoClicker", Category.COMBAT, AC_MIN_CPS, AC_MAX_CPS, AC_WEAPONS_ONLY, AC_BREAK_BLOCKS)
      .desc("Randomized human-like left-click bursts while holding attack");
   public static final Setting.Slider VEL_H = new Setting.Slider("Horizontal", 0.0F, 100.0F, 5.0F, 60.0F, "%");
   public static final Setting.Slider VEL_V = new Setting.Slider("Vertical", 0.0F, 100.0F, 5.0F, 80.0F, "%");
   public static final Module VELOCITY = new Module("Velocity", Category.COMBAT, VEL_H, VEL_V).desc("Scales incoming knockback horizontally and vertically");
   public static final Setting.Slider WT_DURATION = new Setting.Slider("Reset ticks", 1.0F, 6.0F, 1.0F, 2.0F, " t");
   public static final Setting.Slider WT_CHANCE = new Setting.Slider("Chance", 20.0F, 100.0F, 5.0F, 100.0F, "%");
   public static final Module W_TAP = new Module("WTap", Category.COMBAT, WT_DURATION, WT_CHANCE)
      .desc("Resets sprint briefly after hits to maximize PvP knockback");
   public static final Setting.Mode CRIT_MODE = new Setting.Mode("Mode", false, 0, "Packet", "MiniJump");
   public static final Setting.Bool CRIT_WEAPONS = new Setting.Bool("Weapons only", true);
   public static final Module CRITICALS = new Module("Criticals", Category.COMBAT, CRIT_MODE, CRIT_WEAPONS)
      .desc("Forces critical hits on ground targets via micro-hop or packets");
   public static final Setting.Slider AT_HEALTH = new Setting.Slider("Health", 4.0F, 20.0F, 1.0F, 12.0F, " hp");
   public static final Setting.Bool AT_ALWAYS = new Setting.Bool("Always", false);
   public static final Setting.Bool AT_RETURN = new Setting.Bool("Return item", true);
   public static final Setting.Bool AT_FALL = new Setting.Bool("Fall check", true);
   public static final Module AUTO_TOTEM = new Module("AutoTotem", Category.COMBAT, AT_HEALTH, AT_ALWAYS, AT_RETURN, AT_FALL)
      .desc("Automatically equips Totem of Undying in offhand on danger");
   public static final Setting.Slider HB_SIZE = new Setting.Slider("Size", 0.0F, 0.5F, 0.05F, 0.15F, "");
   public static final Setting.Bool HB_PLAYERS_ONLY = new Setting.Bool("Players only", true);
   public static final Setting.Bool HB_IGNORE_FRIENDS = new Setting.Bool("Ignore friends", true);
   public static final Module HITBOXES = new Module("Hitboxes", Category.COMBAT, HB_SIZE, HB_PLAYERS_ONLY, HB_IGNORE_FRIENDS)
      .desc("Expands target bounding boxes for easier hit registration");
   public static final Setting.Slider AA_ARMOR_DELAY = new Setting.Slider("Delay", 50.0F, 400.0F, 25.0F, 125.0F, " ms");
   public static final Setting.Bool AA_ARMOR_ONLY_INV = new Setting.Bool("Only in inventory", false);
   public static final Module AUTO_ARMOR = new Module("AutoArmor", Category.COMBAT, AA_ARMOR_DELAY, AA_ARMOR_ONLY_INV)
      .desc("Automatically equips the strongest armor pieces from inventory");
   public static final Setting.Slider SH_RANGE = new Setting.Slider("Trigger range", 3.0F, 8.0F, 0.5F, 5.5F, " m");
   public static final Setting.Bool SH_ARROWS = new Setting.Bool("Block arrows", true);
   public static final Module AUTO_SHIELD = new Module("AutoShield", Category.COMBAT, SH_RANGE, SH_ARROWS)
      .desc("Raises shield automatically against nearby swings and arrows");
   public static final Setting.Mode KE_STYLE = new Setting.Mode("Effect", false, 0, "Pulse", "Burst", "Both");
   public static final Setting.Bool KE_SOUND = new Setting.Bool("Sound", true);
   public static final Module KILL_EFFECT = new Module("KillEffect", Category.COMBAT, KE_STYLE, KE_SOUND)
      .desc("Spawns themed 3D pulse and particle bursts on enemy kills");
   public static final Setting.Bool AS_OMNI = new Setting.Bool("Omni", false);
   public static final Setting.Bool AS_KEEP_ON_HIT = new Setting.Bool("Keep on hit", true);
   public static final Module AUTO_SPRINT = new Module("AutoSprint", Category.MOVEMENT, AS_OMNI, AS_KEEP_ON_HIT)
      .desc("Keeps sprinting automatically whenever you move");
   public static final Setting.Bool GM_JUMP = new Setting.Bool("Jump", true);
   public static final Setting.Bool GM_SNEAK = new Setting.Bool("Sneak", false);
   public static final Module GUI_MOVE = new Module("GuiMove", Category.MOVEMENT, GM_JUMP, GM_SNEAK)
      .desc("Lets you walk and jump while ClickGUI or inventories are open");
   public static final Setting.Slider SW_EDGE = new Setting.Slider("Edge distance", 0.05F, 0.3F, 0.05F, 0.15F, "");
   public static final Setting.Bool SW_BLOCKS_ONLY = new Setting.Bool("Only blocks", false);
   public static final Module SAFE_WALK = new Module("SafeWalk", Category.MOVEMENT, SW_EDGE, SW_BLOCKS_ONLY)
      .desc("Prevents walking off block edges while bridging");
   public static final Setting.Slider EG_DELAY = new Setting.Slider("Release delay", 0.0F, 6.0F, 1.0F, 2.0F, " t");
   public static final Setting.Bool EG_BLOCKS_ONLY = new Setting.Bool("Only blocks", true);
   public static final Module EAGLE = new Module("Eagle", Category.MOVEMENT, EG_DELAY, EG_BLOCKS_ONLY)
      .desc("Fast-sneaks automatically at block edges for speed-bridging");
   public static final Module PARKOUR = new Module("Parkour", Category.MOVEMENT).desc("Automatically jumps at the very last pixel of any block edge");
   public static final Setting.Slider STR_STRENGTH = new Setting.Slider("Control", 0.2F, 1.0F, 0.1F, 0.8F, "");
   public static final Module AIR_STRAFE = new Module("AirStrafe", Category.MOVEMENT, STR_STRENGTH)
      .desc("Redirects mid-air horizontal momentum smoothly toward WASD");
   public static final Setting.Slider NS_SPEED = new Setting.Slider("Item speed", 40.0F, 100.0F, 5.0F, 100.0F, "%");
   public static final Setting.Bool NS_WEBS = new Setting.Bool("Cobwebs", true);
   public static final Module NO_SLOW = new Module("NoSlow", Category.MOVEMENT, NS_SPEED, NS_WEBS)
      .desc("Removes slow-down when eating, using items, or walking in webs");
   public static final Setting.Slider NF_DIST = new Setting.Slider("Min fall", 2.5F, 6.0F, 0.5F, 3.0F, " m");
   public static final Module NO_FALL = new Module("NoFall", Category.MOVEMENT, NF_DIST).desc("Sends grounded state before impact to prevent fall damage");
   public static final Setting.Slider HJ_MULT = new Setting.Slider("Jump boost", 1.1F, 2.2F, 0.1F, 1.3F, "x");
   public static final Module HIGH_JUMP = new Module("HighJump", Category.MOVEMENT, HJ_MULT)
      .desc("Increases vertical jump impulse by a configurable multiplier");
   public static final Module NO_JUMP_DELAY = new Module("NoJumpDelay", Category.MOVEMENT).desc("Eliminates the vanilla cooldown between consecutive jumps");
   public static final Setting.Slider STEP_HEIGHT = new Setting.Slider("Step height", 1.0F, 2.5F, 0.25F, 1.25F, "");
   public static final Module STEP = new Module("Step", Category.MOVEMENT, STEP_HEIGHT).desc("Steps smoothly up full blocks without needing to jump");
   public static final Setting.Slider SPIDER_SPEED = new Setting.Slider("Climb speed", 0.15F, 0.5F, 0.05F, 0.25F, "");
   public static final Module SPIDER = new Module("Spider", Category.MOVEMENT, SPIDER_SPEED).desc("Climbs vertical walls smoothly when colliding horizontally");
   public static final Setting.Slider LADDER_SPEED = new Setting.Slider("Ladder speed", 0.2F, 0.6F, 0.05F, 0.35F, "");
   public static final Module FAST_LADDER = new Module("FastLadder", Category.MOVEMENT, LADDER_SPEED).desc("Boosts climbing speed on ladders and vines");
   public static final String HUD_NAME = "HUD";
   public static final float HUD_DEFAULT_SCALE = 0.85F;
   public static final Setting.Mode HUD_STYLE = new Setting.Mode("Style", false, 0, "Glass", "Minimal", "Neon", "Solid");
   public static final Setting.Slider HUD_SCALE = new Setting.Slider("GUI scale", 0.1F, 1.0F, 0.05F, 0.85F, "x");
   public static final Setting.Slider HUD_WIDGET_SCALE = new Setting.Slider("HUD scale", 0.7F, 1.3F, 0.05F, 1.0F, "x");
   public static final Setting.Bool HUD_WATERMARK = new Setting.Bool("Watermark", true);
   public static final Setting.Bool HUD_ARRAYLIST = new Setting.Bool("ArrayList", true);
   public static final Setting.Bool HUD_TARGET = new Setting.Bool("Target HUD", true);
   public static final Setting.Bool HUD_BINDS = new Setting.Bool("Binds", true);
   public static final Setting.Bool HUD_POTIONS = new Setting.Bool("Potions", true);
   public static final Setting.Bool HUD_STAFF = new Setting.Bool("Staff list", true);
   public static final Setting.Bool HUD_NOTIFICATIONS = new Setting.Bool("Notifications", true);
   public static final Setting.Bool HUD_POTION_ALERT = new Setting.Bool("Potion 5s alert", true);
   public static final Setting.Bool HUD_LOW_ARMOR_ALERT = new Setting.Bool("Low armor alert", true);
   public static final Setting.Bool HUD_CD_READY_ALERT = new Setting.Bool("CD ready alert", true);
   public static final Setting.Bool HUD_WAYPOINTS = new Setting.Bool("Waypoints", true);
   public static final Setting.Bool HUD_COOLDOWNS = new Setting.Bool("Cooldowns", true);
   public static final Setting.Bool HUD_ARMOR = new Setting.Bool("Armor HUD", false);
   public static final Setting.Bool HUD_KEYSTROKES = new Setting.Bool("Keystrokes", false);
   public static final Setting.Bool HUD_COORDS = new Setting.Bool("Coordinates", false);
   public static final Setting.Bool HUD_CPS = new Setting.Bool("CPS & Combo", false);
   public static final Setting.Bool HUD_SESSION = new Setting.Bool("Session info", false);
   public static final Module HUD = new Module(
         "HUD",
         Category.VISUAL,
         true,
         HUD_STYLE,
         HUD_SCALE,
         HUD_WIDGET_SCALE,
         HUD_WATERMARK,
         HUD_ARRAYLIST,
         HUD_TARGET,
         HUD_BINDS,
         HUD_POTIONS,
         HUD_STAFF,
         HUD_NOTIFICATIONS,
         HUD_POTION_ALERT,
         HUD_LOW_ARMOR_ALERT,
         HUD_CD_READY_ALERT,
         HUD_WAYPOINTS,
         HUD_COOLDOWNS,
         HUD_ARMOR,
         HUD_KEYSTROKES,
         HUD_COORDS,
         HUD_CPS,
         HUD_SESSION
      )
      .desc("Draggable 8K HUD overlay widgets (edit layout while chat is open)");
   public static final Setting.Mode ESP_STYLE = new Setting.Mode("Style", false, 0, "Chams", "Box", "Both");
   public static final Setting.Bool ESP_PLAYERS = new Setting.Bool("Players", true);
   public static final Setting.Bool ESP_MOBS = new Setting.Bool("Mobs", false);
   public static final Setting.Bool ESP_ITEMS = new Setting.Bool("Items", true);
   public static final Setting.Bool ESP_HEALTH = new Setting.Bool("Health bar", true);
   public static final Setting.Bool ESP_FILL = new Setting.Bool("Fill", true);
   public static final Module ESP = new Module("ESP", Category.RENDER, ESP_STYLE, ESP_PLAYERS, ESP_MOBS, ESP_ITEMS, ESP_HEALTH, ESP_FILL)
      .desc("Renders players fully visible through walls (Chams) or 3D boxes with health bars");
   public static final Setting.Bool NT_HEALTH = new Setting.Bool("Health", true);
   public static final Setting.Bool NT_DISTANCE = new Setting.Bool("Distance", true);
   public static final Setting.Bool NT_HANDS = new Setting.Bool("Held items", true);
   public static final Setting.Slider NT_SCALE = new Setting.Slider("Scale", 0.6F, 1.6F, 0.1F, 1.0F, "x");
   public static final Setting.Bool NT_SELF = new Setting.Bool("Self", false);
   public static final Module NAME_TAGS = new Module("NameTags", Category.RENDER, NT_HEALTH, NT_DISTANCE, NT_HANDS, NT_SCALE, NT_SELF)
      .desc("Renders crisp 2D player tags with health, distance, and held items");
   public static final Setting.Slider ARR_RADIUS = new Setting.Slider("Radius", 26.0F, 95.0F, 2.0F, 48.0F, "");
   public static final Setting.Slider ARR_SIZE = new Setting.Slider("Size", 0.6F, 1.8F, 0.1F, 1.0F, "x");
   public static final Setting.Bool ARR_FRIENDS = new Setting.Bool("Green friends", true);
   public static final Setting.Bool ARR_DISTANCE = new Setting.Bool("Distance", false);
   public static final Module ARROWS = new Module("Arrows", Category.RENDER, ARR_RADIUS, ARR_SIZE, ARR_FRIENDS, ARR_DISTANCE)
      .desc("Smooth animated directional arrows pointing to nearby players");
   public static final Setting.Bool TR_PLAYERS = new Setting.Bool("Players", true);
   public static final Setting.Bool TR_MOBS = new Setting.Bool("Mobs", false);
   public static final Setting.Bool TR_FRIENDS = new Setting.Bool("Friends", true);
   public static final Module TRACERS = new Module("Tracers", Category.RENDER, TR_PLAYERS, TR_MOBS, TR_FRIENDS)
      .desc("Draws 3D tracking lines from view center to nearby targets");
   public static final Setting.Bool WP_BEAM = new Setting.Bool("Light beam", true);
   public static final Setting.Bool WP_DISTANCE = new Setting.Bool("Distance", true);
   public static final Module WAYPOINTS_3D = new Module("Waypoints3D", Category.RENDER, true, WP_BEAM, WP_DISTANCE)
      .desc("Displays saved waypoints as 3D world beams and screen badges");
   public static final Setting.Mode JC_SHAPE = new Setting.Mode("Shape", false, 0, "Circle", "Hexagon", "Star", "DoubleWave");
   public static final Setting.Slider JC_RADIUS = new Setting.Slider("Radius", 0.6F, 2.2F, 0.1F, 1.2F, "");
   public static final Setting.Slider JC_DURATION = new Setting.Slider("Duration", 0.4F, 2.0F, 0.1F, 1.0F, " s");
   public static final Setting.Bool JC_ONLY_SELF = new Setting.Bool("Only self", true);
   public static final Module JUMP_CIRCLES = new Module("JumpCircles", Category.VISUAL, JC_SHAPE, JC_RADIUS, JC_DURATION, JC_ONLY_SELF)
      .desc("Expands glowing 3D rings beneath players when jumping");
   public static final Setting.Mode TESP_STYLE = new Setting.Mode("Style", false, 1, "Souls", "Cube", "Scan", "Ring", "Orbits", "Corners");
   public static final Setting.Slider TESP_DURATION = new Setting.Slider("Duration", 1.0F, 6.0F, 0.5F, 3.0F, " s");
   public static final Setting.Slider TESP_SIZE = new Setting.Slider("Size", 0.6F, 1.8F, 0.1F, 1.0F, "x");
   public static final Module TARGET_ESP = new Module("TargetESP", Category.RENDER, TESP_STYLE, TESP_DURATION, TESP_SIZE)
      .desc("Highlights your current combat target with orbiting 3D effects");
   public static final Setting.Bool PRED_ARROWS = new Setting.Bool("Arrows", true);
   public static final Setting.Bool PRED_PEARLS = new Setting.Bool("Ender pearls", true);
   public static final Setting.Bool PRED_SNOWBALLS = new Setting.Bool("Snowballs", true);
   public static final Setting.Slider PRED_WIDTH = new Setting.Slider("Width", 0.5F, 2.5F, 0.1F, 1.0F, "x");
   public static final Module PREDICTIONS = new Module("Predictions", Category.RENDER, PRED_ARROWS, PRED_PEARLS, PRED_SNOWBALLS, PRED_WIDTH)
      .desc("Simulates real-time projectile arcs and landing markers");
   public static final Setting.Mode PART_SHAPE = new Setting.Mode("Shape", true, 0, "Orb", "Star", "Heart", "Snow", "Cross", "Bolt");
   public static final Setting.Slider PART_THROW = new Setting.Slider("Throw burst", 0.0F, 24.0F, 2.0F, 12.0F, "");
   public static final Setting.Slider PART_IMPACT = new Setting.Slider("Impact burst", 0.0F, 20.0F, 2.0F, 8.0F, "");
   public static final Setting.Bool PART_TRAIL = new Setting.Bool("Trail", true);
   public static final Setting.Slider PART_COUNT = new Setting.Slider("Particle count", 1.0F, 14.0F, 1.0F, 6.0F, "");
   public static final Setting.Slider PART_INTERVAL = new Setting.Slider("Trail interval", 1.0F, 6.0F, 1.0F, 1.0F, " t");
   public static final Setting.Bool PART_HIT = new Setting.Bool("Hit burst", true);
   public static final Setting.Slider PART_SCALE = new Setting.Slider("Particle size", 0.4F, 2.4F, 0.1F, 1.0F, "x");
   public static final Setting.Slider PART_GRAVITY = new Setting.Slider("Gravity", -0.5F, 1.5F, 0.1F, 0.2F, "");
   public static final Setting.Slider PART_LIFE = new Setting.Slider("Lifetime", 0.3F, 2.5F, 0.1F, 1.0F, " s");
   public static final Module PARTICLES = new Module("Particles", Category.VISUAL, PART_SHAPE, PART_THROW, PART_IMPACT, PART_TRAIL, PART_COUNT, PART_INTERVAL, PART_HIT, PART_SCALE, PART_GRAVITY, PART_LIFE)
      .desc("Adds glowing custom particles on ender pearl trails, hits, and impacts");
   public static final Setting.Slider FB_GAMMA = new Setting.Slider("Gamma", 2.0F, 15.0F, 0.5F, 15.0F, "");
   public static final Module FULLBRIGHT = new Module("Fullbright", Category.RENDER, FB_GAMMA).desc("Illuminates caves and night time without placing torches");
   public static final Setting.Bool NR_FOG = new Setting.Bool("Fog", true);
   public static final Setting.Bool NR_DARKNESS = new Setting.Bool("Darkness", true);
   public static final Setting.Bool NR_FIRE = new Setting.Bool("Fire overlay", true);
   public static final Setting.Bool NR_HURT_CAM = new Setting.Bool("Hurt camera", true);
   public static final Setting.Bool NR_VIEW_BOB = new Setting.Bool("View bobbing", true);
   public static final Setting.Bool NR_NAUSEA = new Setting.Bool("Nausea", true);
   public static final Setting.Bool NR_WEATHER = new Setting.Bool("Weather", true);
   public static final Setting.Bool NR_VIGNETTE = new Setting.Bool("Vignette", true);
   public static final Setting.Bool NR_WITHER_HEARTS = new Setting.Bool("Wither hearts", true);
   public static final Setting.Bool NR_ENTITIES = new Setting.Bool("Entity clutter", true);
   public static final Setting.Bool NR_PARTICLES = new Setting.Bool("Clutter particles", true);
   public static final Setting.Bool NR_BOSS_BAR = new Setting.Bool("Boss bar", false);
   public static final Setting.Bool NR_SCOREBOARD = new Setting.Bool("Scoreboard", false);
   public static final Module NO_RENDER = new Module(
         "NoRender",
         Category.RENDER,
         NR_FOG,
         NR_DARKNESS,
         NR_FIRE,
         NR_HURT_CAM,
         NR_VIEW_BOB,
         NR_NAUSEA,
         NR_WEATHER,
         NR_VIGNETTE,
         NR_WITHER_HEARTS,
         NR_ENTITIES,
         NR_PARTICLES,
         NR_BOSS_BAR,
         NR_SCOREBOARD
      )
      .desc("Removes visual clutter, overlays, fog, and screen shake");
   public static final Setting.Slider ZM_FOV = new Setting.Slider("Zoom FOV", 10.0F, 50.0F, 2.0F, 24.0F, "°");
   public static final Setting.Bool ZM_SMOOTH = new Setting.Bool("Smooth camera", true);
   public static final Module ZOOM = new Module("Zoom", Category.RENDER, ZM_FOV, ZM_SMOOTH).desc("Smooth cinematic camera zoom with optional mouse damping");
   public static final Setting.Slider AR_RATIO = new Setting.Slider("Ratio", 0.8F, 2.2F, 0.05F, 1.35F, "");
   public static final Module ASPECT_RATIO = new Module("AspectRatio", Category.RENDER, AR_RATIO)
      .desc("Adjusts world projection aspect ratio for stretched PvP view");
   public static final Setting.Slider CC_DIST = new Setting.Slider("Distance", 3.0F, 8.0F, 0.5F, 4.5F, " m");
   public static final Setting.Bool CC_NO_CLIP = new Setting.Bool("Through walls", true);
   public static final Module CAMERA_CLIP = new Module("CameraClip", Category.RENDER, CC_DIST, CC_NO_CLIP)
      .desc("Lets third-person camera pass through walls with custom distance");
   public static final Setting.Slider VM_MAIN_X = new Setting.Slider("Main X", -1.0F, 1.0F, 0.05F, 0.0F, "");
   public static final Setting.Slider VM_MAIN_Y = new Setting.Slider("Main Y", -1.0F, 1.0F, 0.05F, 0.0F, "");
   public static final Setting.Slider VM_MAIN_Z = new Setting.Slider("Main Z", -1.0F, 1.0F, 0.05F, 0.0F, "");
   public static final Setting.Slider VM_OFF_X = new Setting.Slider("Off X", -1.0F, 1.0F, 0.05F, 0.0F, "");
   public static final Setting.Slider VM_OFF_Y = new Setting.Slider("Off Y", -1.0F, 1.0F, 0.05F, 0.0F, "");
   public static final Setting.Slider VM_OFF_Z = new Setting.Slider("Off Z", -1.0F, 1.0F, 0.05F, 0.0F, "");
   public static final Setting.Slider VM_SCALE = new Setting.Slider("Hand scale", 0.4F, 1.4F, 0.05F, 1.0F, "x");
   public static final Module VIEW_MODEL = new Module("ViewModel", Category.VISUAL, VM_MAIN_X, VM_MAIN_Y, VM_MAIN_Z, VM_OFF_X, VM_OFF_Y, VM_OFF_Z, VM_SCALE)
      .desc("Customizes main-hand and off-hand position and item scale");
   public static final Setting.Mode SW_STYLE = new Setting.Mode(
      "Style", true, 0, "Smooth", "Slash", "Spin", "Bonk", "Side", "Swipe", "Block", "Push", "Flip", "Wave"
   );
   public static final Setting.Slider SW_SPEED = new Setting.Slider("Speed", 0.4F, 2.5F, 0.1F, 1.0F, "x");
   public static final Setting.Slider SW_SMOOTH = new Setting.Slider("Smoothness", 0.2F, 2.0F, 0.1F, 1.0F, "x");
   public static final Module SWING_ANIMATIONS = new Module("SwingAnimations", Category.VISUAL, SW_STYLE, SW_SPEED, SW_SMOOTH)
      .desc("Custom first-person attack swing animations with 10 sleek styles");
   public static final Setting.Slider TRL_LENGTH = new Setting.Slider("Length", 0.3F, 1.5F, 0.1F, 0.8F, " s");
   public static final Setting.Slider TRL_HEIGHT = new Setting.Slider("Height", 0.2F, 1.6F, 0.1F, 0.9F, "");
   public static final Setting.Bool TRL_FIRST_PERSON = new Setting.Bool("First person", false);
   public static final Module TRAILS = new Module("Trails", Category.VISUAL, TRL_LENGTH, TRL_HEIGHT, TRL_FIRST_PERSON)
      .desc("Draws a sleek themed ribbon trail behind your character");
   public static final Setting.Slider BC_POINTS = new Setting.Slider("Max points", 40.0F, 300.0F, 20.0F, 140.0F, "");
   public static final Module BREADCRUMBS = new Module("Breadcrumbs", Category.VISUAL, BC_POINTS)
      .desc("Leaves a glowing 3D path line showing where you walked");
   public static final Setting.Slider CH_RADIUS = new Setting.Slider("Hat radius", 0.45F, 0.95F, 0.05F, 0.65F, "");
   public static final Setting.Slider CH_HEIGHT = new Setting.Slider("Hat height", 0.15F, 0.5F, 0.05F, 0.3F, "");
   public static final Setting.Bool CH_FRIENDS = new Setting.Bool("On friends", true);
   public static final Module CHINA_HAT = new Module("ChinaHat", Category.VISUAL, CH_RADIUS, CH_HEIGHT, CH_FRIENDS)
      .desc("Renders a translucent themed cone hat on you and friends");
   public static final Setting.Slider HC_ALPHA = new Setting.Slider("Flash alpha", 0.2F, 0.9F, 0.05F, 0.55F, "");
   public static final Module HIT_COLOR = new Module("HitColor", Category.VISUAL, HC_ALPHA).desc("Highlights damaged entities with a themed 3D impact pulse");
   public static final Setting.Bool ST_CHESTS = new Setting.Bool("Chests", true);
   public static final Setting.Bool ST_ENDER = new Setting.Bool("Ender chests", true);
   public static final Setting.Bool ST_SHULKERS = new Setting.Bool("Shulkers", true);
   public static final Setting.Bool ST_BARRELS = new Setting.Bool("Barrels", true);
   public static final Setting.Slider ST_RANGE = new Setting.Slider("Chunk radius", 2.0F, 8.0F, 1.0F, 5.0F, "");
   public static final Module STORAGE_ESP = new Module("StorageESP", Category.RENDER, ST_CHESTS, ST_ENDER, ST_SHULKERS, ST_BARRELS, ST_RANGE)
      .desc("Highlights chests, ender chests, shulkers, and barrels in 3D");
   public static final Setting.Slider HE_RANGE = new Setting.Slider("Range", 4.0F, 16.0F, 2.0F, 10.0F, " m");
   public static final Setting.Bool HE_FILL = new Setting.Bool("Fill", true);
   public static final Module HOLE_ESP = new Module("HoleESP", Category.RENDER, HE_RANGE, HE_FILL)
      .desc("Marks safe bedrock and obsidian 1x1 holes for Crystal PvP");
   public static final Setting.Slider FC_SPEED = new Setting.Slider("Fly speed", 0.2F, 2.0F, 0.1F, 0.7F, "");
   public static final Module FREE_CAM = new Module("FreeCam", Category.RENDER, FC_SPEED)
      .desc("Detaches camera to fly freely while your character stays still");
   public static final Setting.Mode XH_STYLE = new Setting.Mode("Style", false, 0, "Cross", "Circle", "Dot");
   public static final Setting.Slider XH_SIZE = new Setting.Slider("Size", 2.0F, 10.0F, 0.5F, 4.5F, "");
   public static final Setting.Slider XH_GAP = new Setting.Slider("Gap", 1.0F, 6.0F, 0.5F, 2.5F, "");
   public static final Setting.Bool XH_DYNAMIC = new Setting.Bool("Dynamic", true);
   public static final Setting.Bool XH_COOLDOWN = new Setting.Bool("Attack ring", true);
   public static final Module CROSSHAIR = new Module("Crosshair", Category.RENDER, XH_STYLE, XH_SIZE, XH_GAP, XH_DYNAMIC, XH_COOLDOWN)
      .desc("Custom dynamic crosshair with attack cooldown ring");
   public static final Setting.Bool BO_FILL = new Setting.Bool("Fill", true);
   public static final Setting.Slider BO_WIDTH = new Setting.Slider("Line width", 0.5F, 2.5F, 0.1F, 1.0F, "x");
   public static final Module BLOCK_OVERLAY = new Module("BlockOverlay", Category.RENDER, BO_FILL, BO_WIDTH)
      .desc("Renders a crisp themed 3D outline and fill on aimed blocks");
   public static final Setting.Slider CB_HEIGHT = new Setting.Slider("Grid height", 8.0F, 48.0F, 4.0F, 24.0F, "");
   public static final Module CHUNK_BORDERS = new Module("ChunkBorders", Category.RENDER, CB_HEIGHT)
      .desc("Draws a clean 3D chunk boundary grid around your position");
   public static final Setting.Mode CT_PRESET = new Setting.Mode("Preset", true, 2, "Custom", "Morning", "Noon", "Sunset", "Night", "Midnight");
   public static final Setting.Slider CT_TIME = new Setting.Slider("Time", 0.0F, 24000.0F, 500.0F, 6000.0F, "");
   public static final Module CLIENT_TIME = new Module("ClientTime", Category.RENDER, CT_PRESET, CT_TIME)
      .desc("Overrides client sky time locally with presets or slider");
   public static final Setting.Mode WC_MODE = new Setting.Mode("Weather", false, 0, "Clear", "Rain", "Thunder");
   public static final Module WEATHER_CONTROL = new Module("WeatherControl", Category.RENDER, WC_MODE)
      .desc("Overrides client weather visually (Clear, Rain, or Thunder)");
   public static final Setting.Bool TOOL_SWITCH_BACK = new Setting.Bool("Switch back", true);
   public static final Module AUTO_TOOL = new Module("AutoTool", Category.PLAYER, TOOL_SWITCH_BACK)
      .desc("Selects the fastest hotbar tool automatically when mining");
   public static final Setting.Slider FP_DELAY = new Setting.Slider("Delay", 0.0F, 3.0F, 1.0F, 0.0F, " t");
   public static final Setting.Bool FP_BLOCKS_ONLY = new Setting.Bool("Blocks only", true);
   public static final Module FAST_PLACE = new Module("FastPlace", Category.PLAYER, FP_DELAY, FP_BLOCKS_ONLY)
      .desc("Reduces block placement cooldown for rapid building");
   public static final Setting.Slider FB_SPEED = new Setting.Slider("Break speed", 1.1F, 2.0F, 0.1F, 1.3F, "x");
   public static final Setting.Bool FB_NO_DELAY = new Setting.Bool("No break delay", true);
   public static final Module FAST_BREAK = new Module("FastBreak", Category.PLAYER, FB_SPEED, FB_NO_DELAY)
      .desc("Accelerates block mining progress and removes break cooldown");
   public static final Setting.Slider FARM_RANGE = new Setting.Slider("Range", 2.0F, 5.0F, 1.0F, 4.0F, " m");
   public static final Setting.Bool FARM_REPLANT = new Setting.Bool("Auto replant", true);
   public static final Module AUTO_FARM = new Module("AutoFarm", Category.PLAYER, FARM_RANGE, FARM_REPLANT)
      .desc("Harvests mature crops nearby and optionally replants seeds");
   public static final Setting.Slider AE_HUNGER = new Setting.Slider("Hunger", 6.0F, 19.0F, 1.0F, 14.0F, "");
   public static final Setting.Slider AE_HEALTH = new Setting.Slider("Health", 4.0F, 18.0F, 1.0F, 10.0F, " hp");
   public static final Module AUTO_EAT = new Module("AutoEat", Category.PLAYER, AE_HUNGER, AE_HEALTH)
      .desc("Automatically switches to food and eats when hunger or HP drops");
   public static final Setting.Slider AF_RECAST = new Setting.Slider("Recast delay", 5.0F, 30.0F, 1.0F, 12.0F, " t");
   public static final Module AUTO_FISH = new Module("AutoFish", Category.PLAYER, AF_RECAST)
      .desc("Automatically reels in biting fish and recasts the fishing rod");
   public static final Setting.Slider AR_DELAY = new Setting.Slider("Delay", 0.0F, 40.0F, 5.0F, 5.0F, " t");
   public static final Module AUTO_RESPAWN = new Module("AutoRespawn", Category.PLAYER, AR_DELAY)
      .desc("Instantly respawns after death without waiting on death screen");
   public static final Setting.Slider CS_DELAY = new Setting.Slider("Delay", 30.0F, 300.0F, 15.0F, 90.0F, " ms");
   public static final Setting.Bool CS_CLOSE = new Setting.Bool("Auto close", true);
   public static final Module CHEST_STEALER = new Module("ChestStealer", Category.PLAYER, CS_DELAY, CS_CLOSE)
      .desc("Quickly loots open chests and closes them when emptied");
   public static final Setting.Slider IC_DELAY = new Setting.Slider("Delay", 60.0F, 300.0F, 20.0F, 120.0F, " ms");
   public static final Setting.Bool IC_ONLY_INV = new Setting.Bool("Only in inventory", true);
   public static final Module INV_CLEANER = new Module("InvCleaner", Category.PLAYER, IC_DELAY, IC_ONLY_INV)
      .desc("Drops junk blocks and weaker duplicate gear from inventory");
   public static final Setting.Slider MLG_HEIGHT = new Setting.Slider("Min fall", 4.0F, 12.0F, 1.0F, 5.0F, " m");
   public static final Setting.Bool MLG_PICKUP = new Setting.Bool("Pickup water", true);
   public static final Module AUTO_MLG = new Module("AutoMLG", Category.PLAYER, MLG_HEIGHT, MLG_PICKUP)
      .desc("Places a water bucket beneath you before impact and picks it up");
   public static final Setting.Mode AGG_MSG = new Setting.Mode("Message", false, 0, "gg", "gf", "good game!");
   public static final Setting.Slider AGG_DELAY = new Setting.Slider("Delay", 5.0F, 40.0F, 5.0F, 15.0F, " t");
   public static final Module AUTO_GG = new Module("AutoGG", Category.PLAYER, AGG_MSG, AGG_DELAY)
      .desc("Sends a friendly GG message automatically after match victories");
   public static final Module MCF = new Module("MiddleClickFriend", Category.PLAYER).desc("Adds or removes the aimed player from Friends via middle click");
   public static final Setting.Mode ASW_MODE = new Setting.Mode("Open mode", false, 0, "Hold", "Toggle");
   public static final Setting.Mode ASW_TARGET = new Setting.Mode("Swap to", false, 0, "Offhand", "Mainhand");
   public static final Setting.Bool ASW_EMPTY_SLOT = new Setting.Bool("Prefer empty slot", true);
   public static final Setting.Bool ASW_TOTEM = new Setting.Bool("Totem", true);
   public static final Setting.Bool ASW_SPHERE = new Setting.Bool("Sphere", true);
   public static final Setting.Bool ASW_GAPPLE = new Setting.Bool("GApple", true);
   public static final Setting.Bool ASW_SHIELD = new Setting.Bool("Shield", true);
   public static final Setting.Bool ASW_PEARL = new Setting.Bool("Pearl", true);
   public static final Setting.Bool ASW_UTILITY = new Setting.Bool("Crystal", true);
   public static final Setting.Slider ASW_DELAY = new Setting.Slider("Legit delay", 25.0F, 150.0F, 5.0F, 55.0F, " ms");
   public static final Setting.Bool ASW_KEEP_OPEN = new Setting.Bool("Show labels", true);
   public static final Module AUTO_SWAP = new Module(
         "AutoSwap",
         Category.COMBAT,
         ASW_MODE,
         ASW_TARGET,
         ASW_EMPTY_SLOT,
         ASW_TOTEM,
         ASW_SPHERE,
         ASW_GAPPLE,
         ASW_SHIELD,
         ASW_PEARL,
         ASW_UTILITY,
         ASW_DELAY,
         ASW_KEEP_OPEN
      )
      .desc("Flexible GTA-style radial wheel to smoothly swap PvP items to offhand or free hotbar slot");
   public static final Setting.Bool AB_TAB = new Setting.Bool("Tab list check", true);
   public static final Setting.Bool AB_UUID = new Setting.Bool("UUID check", true);
   public static final Setting.Bool AB_PING = new Setting.Bool("Ping check", false);
   public static final Module ANTI_BOT = new Module("AntiBot", Category.COMBAT, AB_TAB, AB_UUID, AB_PING)
      .desc("Passively filters out anticheat fake NPC bots from combat and ESP modules");
   public static final Setting.Slider BA_FOV = new Setting.Slider("FOV", 15.0F, 180.0F, 5.0F, 70.0F, "°");
   public static final Setting.Slider BA_SPEED = new Setting.Slider("Speed", 1.0F, 10.0F, 0.5F, 5.0F, "");
   public static final Setting.Slider BA_SMOOTH = new Setting.Slider("Smoothness", 1.0F, 10.0F, 0.5F, 5.5F, "");
   public static final Setting.Bool BA_PREDICT = new Setting.Bool("Lead velocity", true);
   public static final Setting.Bool BA_FRIENDS = new Setting.Bool("Ignore friends", true);
   public static final Module BOW_AIM = new Module("BowAim", Category.COMBAT, BA_FOV, BA_SPEED, BA_SMOOTH, BA_PREDICT, BA_FRIENDS)
      .desc("Legit smooth bow and crossbow aim assist with gravity and target motion lead");
   public static final Setting.Slider INV_ALPHA = new Setting.Slider("Opacity", 0.25F, 0.85F, 0.05F, 0.50F, "");
   public static final Module INVISIBLES = new Module("Invisibles", Category.RENDER, INV_ALPHA)
      .desc("Renders invisible players with their normal skin, semi-transparent and gray-tinted");
   public static final Setting.Bool IP_SPIN = new Setting.Bool("Air spin", true);
   public static final Module ITEM_PHYSICS = new Module("ItemPhysics", Category.RENDER, IP_SPIN)
      .desc("Makes dropped items lie flat on the ground and tumble naturally when falling");
   public static final Setting.Mode CSKY_PRESET = new Setting.Mode("Preset", false, 0, "Theme", "Space", "Sunset", "Midnight");
   public static final Setting.Bool CSKY_FOG = new Setting.Bool("Fog tint", true);
   public static final Setting.Slider CSKY_STRENGTH = new Setting.Slider("Intensity", 0.2F, 1.0F, 0.05F, 0.75F, "");
   public static final Module CUSTOM_SKY = new Module("CustomSky", Category.RENDER, CSKY_PRESET, CSKY_FOG, CSKY_STRENGTH)
      .desc("Tints sky ambience and distance fog with sleek color presets");
   public static final Setting.Mode AMB_PRESET = new Setting.Mode("Preset", true, 0, "Auto", "Sunset", "Night", "Space", "Aurora", "Crimson");
   public static final Setting.Slider AMB_SKY = new Setting.Slider("Intensity", 0.0F, 1.0F, 0.05F, 0.65F, "");
   public static final Setting.Slider AMB_MOTES = new Setting.Slider("Motes", 0.0F, 160.0F, 8.0F, 64.0F, "");
   public static final Setting.Mode AMB_MOTE_SHAPE = new Setting.Mode("Mote shape", false, 0, "Orbs", "Hearts", "Snowflakes", "Sparks");
   public static final Setting.Slider AMB_MOTE_SIZE = new Setting.Slider("Mote size", 0.4F, 2.0F, 0.1F, 1.0F, "x");
   public static final Setting.Slider AMB_RADIUS = new Setting.Slider("Radius", 8.0F, 48.0F, 2.0F, 20.0F, " m");
   public static final Setting.Slider AMB_SUN = new Setting.Slider("Sun & moon", 0.5F, 2.5F, 0.1F, 1.0F, "x");
   public static final Setting.Slider AMB_STARS = new Setting.Slider("Stars", 0.0F, 250.0F, 10.0F, 100.0F, "%");
   public static final Module AMBIENCE = new Module(
         "Ambience", Category.VISUAL, AMB_PRESET, AMB_SKY, AMB_MOTES, AMB_MOTE_SHAPE, AMB_MOTE_SIZE, AMB_RADIUS, AMB_SUN, AMB_STARS
      )
      .desc("Living atmosphere: gradient sky, ambient motes, custom sun and star density");
   public static final Setting.Mode CAPE_STYLE = new Setting.Mode("Style", false, 0, "Cape", "Wings");
   public static final Setting.Bool CAPE_FRIENDS = new Setting.Bool("On friends", true);
   public static final Module CUSTOM_CAPE = new Module("CustomCape", Category.VISUAL, CAPE_STYLE, CAPE_FRIENDS)
      .desc("Renders an animated themed cape or angel wings on you and friends");
   public static final Setting.Slider HM_SIZE = new Setting.Slider("Size", 3.0F, 10.0F, 0.5F, 5.5F, "");
   public static final Setting.Slider HM_DURATION = new Setting.Slider("Duration", 0.15F, 0.6F, 0.05F, 0.28F, " s");
   public static final Module HIT_MARKER = new Module("HitMarker", Category.VISUAL, HM_SIZE, HM_DURATION)
      .desc("Flashes a crisp diagonal crosshair hitmarker when your attacks land");
   public static final Setting.Mode HS_SOUND = new Setting.Mode(
      "Sound", true, 0, "Skeet", "Neverlose", "Fatality", "Osu", "Bubble", "Crystal", "Rust", "Laser", "Bell", "Click"
   );
   public static final Setting.Bool HS_KILL_SOUND = new Setting.Bool("Kill sound", true);
   public static final Setting.Slider HS_VOLUME = new Setting.Slider("Volume", 0.1F, 1.5F, 0.1F, 0.8F, "");
   public static final Setting.Slider HS_PITCH = new Setting.Slider("Pitch", 0.5F, 2.0F, 0.05F, 1.2F, "");
   public static final Module HIT_SOUNDS = new Module("HitSounds", Category.VISUAL, HS_SOUND, HS_KILL_SOUND, HS_VOLUME, HS_PITCH)
      .desc("Plays crisp feedback audio on melee hits and enemy eliminations");
   public static final Setting.Bool FPS_ENTITIES = new Setting.Bool("Cull far clutter", true);
   public static final Setting.Bool FPS_PARTICLES = new Setting.Bool("Cull far particles", true);
   public static final Setting.Slider FPS_DIST = new Setting.Slider("Cull distance", 16.0F, 64.0F, 4.0F, 36.0F, " m");
   public static final Module FPS_BOOST = new Module("FpsBoost", Category.CLIENT, FPS_ENTITIES, FPS_PARTICLES, FPS_DIST)
      .desc("Optimizes frame rate by culling distant decorative entities and particles");
   public static final Setting.Mode ACCENT_PALETTE = new Setting.Mode(
      "Accent", true, 0, "Graphite", "Ash", "Steel", "Silver", "Slate", "Zinc", "Nickel", "Pearl", "Pulse"
   );
   public static final Setting.Mode GFX_QUALITY = new Setting.Mode("Quality", false, 0, "Quality", "Balanced", "Performance");
   public static final Setting.Bool UI_SOUNDS = new Setting.Bool("UI sounds", true);
   public static final Setting.Bool CUSTOM_MENUS = new Setting.Bool("Custom menus", false);
   public static final Setting.Bool BLUR = new Setting.Bool("Background blur", true);
   public static final Setting.Bool ANIMATIONS = new Setting.Bool("Animations", true);
   public static final Setting.Button RESET_HUD = new Setting.Button("Reset layout");
   public static final Setting.Button PANIC_OFF = new Setting.Button("Disable all modules");
   public static final Module APPEARANCE = new Module("Appearance", Category.CLIENT, true, ACCENT_PALETTE, GFX_QUALITY, UI_SOUNDS, CUSTOM_MENUS, BLUR, ANIMATIONS, RESET_HUD, PANIC_OFF)
      .desc("Controls accent palette, render quality profile, UI sounds, blur, and animations");
   public static final Setting.Bool PANIC_CLEAR_CHAT = new Setting.Bool("Clear chat", true);
   public static final Module PANIC = new Module("Panic", Category.CLIENT, PANIC_CLEAR_CHAT)
      .desc("Completely hides client like vanilla Minecraft; type your code (default 0909) or set via .panic code <text>");
   public static final List<Module> ALL = List.of(
      TRIGGER_BOT,
      AIM_ASSIST,
      BOW_AIM,
      AUTO_SWAP,
      ANTI_BOT,
      AUTO_CLICKER,
      VELOCITY,
      W_TAP,
      CRITICALS,
      AUTO_TOTEM,
      HITBOXES,
      AUTO_ARMOR,
      AUTO_SHIELD,
      KILL_EFFECT,
      AUTO_SPRINT,
      GUI_MOVE,
      SAFE_WALK,
      EAGLE,
      PARKOUR,
      AIR_STRAFE,
      NO_SLOW,
      NO_FALL,
      HIGH_JUMP,
      NO_JUMP_DELAY,
      STEP,
      SPIDER,
      FAST_LADDER,
      AUTO_TOOL,
      FAST_PLACE,
      FAST_BREAK,
      AUTO_FARM,
      AUTO_EAT,
      AUTO_FISH,
      AUTO_RESPAWN,
      CHEST_STEALER,
      INV_CLEANER,
      AUTO_MLG,
      AUTO_GG,
      MCF,
      ESP,
      NAME_TAGS,
      ARROWS,
      TRACERS,
      WAYPOINTS_3D,
      TARGET_ESP,
      PREDICTIONS,
      STORAGE_ESP,
      HOLE_ESP,
      INVISIBLES,
      ITEM_PHYSICS,
      CUSTOM_SKY,
      CROSSHAIR,
      BLOCK_OVERLAY,
      CHUNK_BORDERS,
      NO_RENDER,
      FULLBRIGHT,
      FREE_CAM,
      ZOOM,
      ASPECT_RATIO,
      CAMERA_CLIP,
      CLIENT_TIME,
      WEATHER_CONTROL,
      HUD,
      JUMP_CIRCLES,
      PARTICLES,
      VIEW_MODEL,
      SWING_ANIMATIONS,
      TRAILS,
      BREADCRUMBS,
      CHINA_HAT,
      CUSTOM_CAPE,
      AMBIENCE,
      HIT_COLOR,
      HIT_MARKER,
      HIT_SOUNDS,
      FPS_BOOST,
      APPEARANCE,
      PANIC
   );

   private Modules() {
   }

   public static Module find(String name) {
      if (name == null) {
         return null;
      }

      String compact = name.replace(" ", "");

      for (Module m : ALL) {
         if (m.name.equalsIgnoreCase(name) || m.name.equalsIgnoreCase(compact)) {
            return m;
         }
      }

      return null;
   }

   public static int enabledCount() {
      int c = 0;

      for (Module m : ALL) {
         if (m.on()) {
            c++;
         }
      }

      return c;
   }

   public static void disableAllGameplay() {
      for (Module m : ALL) {
         if (m != APPEARANCE && m != HUD) {
            m.enabled = false;
         }
      }
   }

   public static float hudScale() {
      return HUD.enabled ? HUD_SCALE.value : 0.85F;
   }

   public static boolean blurOn() {
      return APPEARANCE.enabled && BLUR.value;
   }

   public static boolean customMenusOn() {
      // Раньше возвращал false жёстко, из-за чего переключатель в меню был пустышкой.
      return APPEARANCE.enabled && CUSTOM_MENUS.value && !Module.emergencyOff();
   }

   public static void setBlur(boolean on) {
      BLUR.value = on;
   }

   public static boolean animsOn() {
      return APPEARANCE.enabled && ANIMATIONS.value;
   }

   /** Кнопка «Reset layout»: возвращает все HUD-виджеты в позиции по умолчанию. */
   public static void resetHudLayout() {
      dev.zentrix.core.UiState.resetHudPositions();
      dev.zentrix.core.Config.save();
   }

   /** Кнопка «Disable all modules»: полное аварийное отключение без выхода из игры. */
   public static void panicOff() {
      dev.zentrix.feature.PanicFeature.activate(net.minecraft.client.MinecraftClient.getInstance());
   }
}
