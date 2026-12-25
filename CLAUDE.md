# Jujutsu Cursed Fruits (jjkfruits)

Minecraft 26.1.2, NeoForge 26.1.2.130, Java 25. Mojang names (unobfuscated), `Identifier` not ResourceLocation.
Player-facing feature list and controls: `README.md` (keep it up to date when gameplay changes).

## Workflow
- Only compile/build. Do NOT run runServer, runClient or GameTests: the user tests in game himself.
- Build: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build --no-daemon -q` -> `build/libs/jjkfruits-<mod_version>.jar`.
- Deliver: bump the patch number of `mod_version` in gradle.properties (1.0.1 -> 1.0.2 ...), build, upload the jar to the
  user's Google Drive as a new file and trash the previous upload(s). No need to ask before uploading or deleting jars there.
- The project folder is synced by iCloud, which leaves numbered copies ("X 2.class") in build/. build.gradle keeps them out of
  the jar; check `unzip -l` for " 2." after changing the build.
- Keep this repo private-friendly: the mod is a surprise for a friend.

## Layout (`src/main/java/com/jjkfruits/`)
- `core/`: CursedData (energy, toggles, cooldowns; synced attachment), CursedPowers (tryUse, damage keys,
  canTechniqueBreak, earn = quest reward with limits, grant = unchecked), CursedEvents, FruitRegistry (who holds each power),
  Technique/Techniques (tierOf: 1 trial, 2 mastery, 3 domain; a power without a saved tier is fully mastered).
- `quest/` (Quests = all definitions, QuestTrackers = world events to progress keys, Parties), `start/` (start screen hold,
  guide book, StoryActions = every button, server-checked), `relic/`, `curse/` (CurseBase, spawner), `client/story/`,
  `client/fx/` (domains drawn by shaders: RoomVisual = inside of every closed domain, one fragment shader each with
  include/domain.glsl; BloodSkyVisual = skies of the open shrine and of the bosses; ShrineCutsVisual, DomainCard = name of a
  domain, SignCamera, ColorDrain; `util/Vfx` on the server -> VfxPayload -> VfxRenderer, things with a body in VfxBodies: arrow, bow,
  shutter, insect, disk; arm movements of techniques: GesturePayload -> HandSigns/Gestures, needs a pose for others (onBody) and for
  the own eyes (inView); AmberLightning = Kashimo's body in the air, BladeArms = Mahito's arms). In GLSL use `ramp`/`square` for falling edges and squares: smoothstep/pow are undefined there.
- `world/`: the story dimension `kagaribi`. Site = one place (academy, Shibuya) drawn by a Blueprint into a Canvas (no block
  entities); SiteGenerator writes it into chunks; SiteKeeper protects, notices every change (LevelChunkMixin) and rebuilds
  from the blueprint; SiteTravel = guide book journeys. Changing a blueprint reaches chunks not generated yet; `/jjk rebuild now` updates the rest.
- `story/`: Dialogue (server-side conversations), Talks (all lines and choices), Missions (exam, Shibuya stages, boss fights,
  endings), StoryPerson (people at the academy), Speech (subtitles). `boss/`: TalkingBoss, Suzugama, Nui. Texts: lang/chapters.json.
  Tale = the archive's chapters, hunts and errands, read from resources/jjkfruits_tales/*.json (rules: tools/tales/SPEC.md,
  check: tools/tales/check.py), TaleRunner plays them (one per Site, never together with a mission). Its cast is `boss/Role`,
  all original people of this mod: one entity `Duelist` with the moves of `Move`; lines in lang/roles.json. Tale texts are literal, not in lang.
  A curse can obey a player (CurseBase.bindTo, Bond); area attacks of curses ask `isPrey`, never look for players.
- `gojo/`: GojoTechniques (Blue toggle, Red/Max Red, Purple/200% Purple, Infinity, Blink, Float, Unlimited Void),
  GojoEvents (Infinity drain, Float timer, Six Eyes), `tech/` tasks.
- `sukuna/`: techniques, four arms, one mindscape trial per finger (FingerStrength = the 20 difficulties) + the same boss as a rampage outside, Malevolent Shrine (open domain, radius 200).
- `chars/<name>/`: the newer characters (Todo, Nanami, Megumi, Yuta, Hakari, Higuruma, Jogo, Kashimo, Choso, Inumaki,
  Toji, Mahito, Mori the Ink Archivist), each self-contained.
- `summons/`: summon entities + AI (shikigami, Mahoraga with adaptation, Rika, transfigured humans); API `Summons`.
  A summon whose chunk unloads is dismissed (SummonManager.onLeave), only the ritual's Mahoraga stays. Mahoraga: leaves after 7:11
  (LIFE_TICKS), needs more turns of the wheel for stronger hits (turnsFor) and remembers 5 kinds (MEMORY), otherwise nobody could win.
  Stuck in a hole or cave (no closer for 3 s, no walkable path) it leaps to its target with noPhysics (burstIfStuck).
- Lang: `src/main/lang/<name>.json` per character, merged into en_us.json by processResources.
- `domain/`: shared domain framework (closed barrier domains and open domains), HandSign (1.5 s sign before every domain technique).
- `client/`: HUD (bottom right), keys (R use, H next, G previous, V domain, B Infinity, K guide book, J weapon worm, N marked swap, I quest marker).
- Mixins: `jjkfruits.mixins.json` and `jjkfruits_sukuna.mixins.json`.
- Vanilla sources for reference can be generated from the NeoForge build cache; check signatures there before guessing.
