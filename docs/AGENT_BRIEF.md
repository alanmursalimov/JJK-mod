# Brief for the agents adding the "Quick picks" characters

Read `CLAUDE.md`, `README.md` and section 7 + the character sections of `docs/jjk-abilities.md` first.
Study the existing Gojo (`gojo/`) and Sukuna (`sukuna/`) code: copy their patterns (techniques, tasks, FX, domains).

## Hard rules (parallel work: other agents are editing other packages at the same time)
- Only create/edit files that belong to YOUR characters:
  - Java: `src/main/java/com/jjkfruits/chars/<character>/**` (stubs `<Name>Content.init` and `client/<Name>Client.init`
    already exist and are already called from JJKFruits / JJKClient).
  - Lang: `src/main/lang/<character>.json` (flat JSON map; merged into en_us.json at build time). Do NOT edit en_us.json.
  - Assets: files whose names start with your character's name, e.g. `assets/jjkfruits/textures/item/todo_fruit.png`,
    `items/todo_fruit.json`, `models/item/todo_fruit.json`; data files likewise (`data/jjkfruits/damage_type/jogo_*.json`).
  - Readme text: write it to `docs/readme/<character>.md` (the orchestrator merges it into README.md). Do NOT edit README.md.
- Do NOT edit anything in `core/`, `gojo/`, `sukuna/`, `domain/`, `client/`, `util/`, `network/`, `registry/`, `summons/`,
  mixin json files, build.gradle, or other characters' packages. If you truly need a core hook, say so in your final
  report instead (with the exact change) and work around it meanwhile.
- No new mixins unless unavoidable; if you add one, put it in your own json `jjkfruits_<character>.mixins.json` and
  report that it must be registered in `neoforge.mods.toml` (do not edit that file).
- Build: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build --no-daemon -q` must pass. Never runClient/runServer/GameTests.
- Commit your work in your worktree when the build passes (one or a few commits, clear message). Report the branch name.

## Framework you get
- `core/Sorcerer.java`: your enum entry already exists (TODO, NANAMI, MEGUMI, YUTA, HAKARI, HIGURUMA, JOGO, KASHIMO,
  CHOSO, INUMAKI, TOJI, MAHITO) with a color. `Sorcerer#key()` = lower-case name.
- Techniques: subclass `core/Technique` and `Techniques.register(...)` in your init (owner = your Sorcerer).
  Cycle order = registration order. `isDomain()` = cast with V. Toggles: `isToggle/isToggledOn`.
  Energy pool is shared (5000 max, 60/s regen). Costs in CE, cooldowns in ticks.
- Fruit item: register a `CursedFruitItem` in your own `DeferredRegister.Items` (see `gojo/GojoContent`):
  `ITEMS.registerItem("<key>_fruit", p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.X, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.X)))`.
  Add it to `data/c/tags/item/hidden_from_recipe_viewers.json`? NO (shared file) -> report it, the orchestrator adds it.
  Make a 16x16 item texture with Python PIL (fruit shape, character colors, swirl pattern like the Devil Fruits),
  plus `items/<key>_fruit.json` and `models/item/<key>_fruit.json` like gojo_fruit.
- How the fruit is born: `FruitBirth.register(Sorcerer.X, Items.<CATALYST>)` in your init. Player throws a chest AND the
  catalyst item into water together -> your fruit appears. Catalysts are assigned below; use exactly those.
- Lang keys you must provide: `item.jjkfruits.<key>_fruit`, `title.jjkfruits.<key>`, `subtitle.jjkfruits.<key>`,
  `technique.jjkfruits.<id>` for every technique, plus your own messages.
- Per-player state: `CursedData.getVar/setVar/removeVar` with keys prefixed by your character ("hakari.jackpot_end").
  Saved and synced to the client. Cooldowns: `data.setCooldown/onCooldown`.
- Hooks: `CursedPowers.addRefreshHook`, `addCostModifier` (multiply costs), `addUseBlocker` (forbid technique use with a message),
  damage keys in `CursedPowers` (CURSED_TECHNIQUE, DOMAIN, SLASH, FLAME ...). Your own damage types: add
  `data/jjkfruits/damage_type/<key>_*.json` and lang `death.attack.jjkfruits.<...>`.
- FX helpers: `util/FX.java` (dust, burst, explode, sphere, flash). Domains: `domain/Domain` + `DomainManager`
  (see `gojo/UnlimitedVoid` for a closed barrier domain, `sukuna/domain/MalevolentShrineDomain` for an open one).
- Block breaking must use `CursedPowers.canTechniqueBreak` and respect the `mob_griefing` game rule like Blue/Purple do.
- Summons (shikigami, Rika, transfigured humans) are built by a separate agent in `summons/`. Call ONLY the API in
  `summons/Summons.java` + `summons/SummonKind.java` (currently stubs returning false; they will be filled in).
- Vanilla/NeoForge sources: check real signatures before guessing (Minecraft 26.1.2, Mojang names, `Identifier`).
  Sources jars (read with `unzip -p <jar> net/minecraft/world/entity/Mob.java`):
  `/home/user/JJK-mod/build/moddev/artifacts/minecraft-patched-26.1.2.130-sources.jar` (Minecraft + NeoForge patches) and
  `/root/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/26.1.2.130/185773ed18da64dcc2a961ae09a2b73ce6f62903/neoforge-26.1.2.130-sources.jar`.

## Catalysts (chest + this item into water)
TODO: NOTE_BLOCK · NANAMI: CLOCK · MEGUMI: BONE · YUTA: DIAMOND · HAKARI: GOLD_INGOT · HIGURUMA: BOOK ·
JOGO: MAGMA_CREAM · KASHIMO: LIGHTNING_ROD · CHOSO: REDSTONE · INUMAKI: HONEY_BOTTLE · TOJI: IRON_CHAIN · MAHITO: SOUL_SAND
