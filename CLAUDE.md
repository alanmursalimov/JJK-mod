# Jujutsu Cursed Fruits (jjkfruits)

Minecraft 26.1.2, NeoForge 26.1.2.130, Java 25. Mojang names (unobfuscated), `Identifier` not ResourceLocation.
Player-facing feature list and controls: `README.md` (keep it up to date when gameplay changes).

## Workflow
- Only compile/build. Do NOT run runServer, runClient or GameTests: the user tests in game himself.
- Build: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build --no-daemon -q` -> `build/libs/jjkfruits-1.0.0.jar`.
- Deliver the jar by uploading it to the user's Google Drive (new file), and rename the previous upload to "OLD - ...".
- Keep this repo private-friendly: the mod is a surprise for a friend.

## Layout (`src/main/java/com/jjkfruits/`)
- `core/`: CursedData (energy, toggles, cooldowns; synced attachment), CursedPowers (tryUse, damage keys,
  canTechniqueBreak), CursedEvents (regen, Black Flash, chest -> fruit in water/lava), CursedFruitItem +
  FruitRegistry (one valid fruit of each kind, secret token; /give copies crumble), Technique/Techniques.
- `gojo/`: GojoTechniques (Blue toggle, Red/Max Red, Purple/200% Purple, Infinity, Blink, Float, Unlimited Void),
  GojoEvents (Infinity drain, Float timer, Six Eyes), `tech/` tasks.
- `sukuna/`: techniques, four arms, mindscape trial + boss, Malevolent Shrine (open domain, radius 200).
- `chars/<name>/`: the newer characters (Todo, Nanami, Megumi, Yuta, Hakari, Higuruma, Jogo, Kashimo, Choso, Inumaki,
  Toji, Mahito), each self-contained; fruit born from chest + catalyst item in water (`core/FruitBirth`).
- `summons/`: summon entities + AI (shikigami, Mahoraga with adaptation, Rika, transfigured humans); API `Summons`.
- Lang: `src/main/lang/<name>.json` per character, merged into en_us.json by processResources.
- `domain/`: shared domain framework (closed barrier domains and open domains).
- `client/`: HUD (bottom right), keys (R use, H next, G previous, V domain, B Infinity).
- Mixins: `jjkfruits.mixins.json` and `jjkfruits_sukuna.mixins.json`.
- Vanilla sources for reference can be generated from the NeoForge build cache; check signatures there before guessing.
