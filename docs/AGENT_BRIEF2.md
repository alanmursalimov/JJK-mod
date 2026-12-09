# Round 2 brief (fixes after the user's first in-game test)

Setup: your worktree may start on an old commit. FIRST run `git merge --no-edit claude/eloquent-edison-ejb2jn`
(shared local branch) and check that `src/main/java/com/jjkfruits/chars/` exists. Then read `CLAUDE.md`, `README.md`,
`docs/AGENT_BRIEF.md` (general framework + build/source-jar notes; its file-ownership list is replaced by the one in
your prompt) and the code you are changing.

Rules:
- Only edit the files your prompt gives you. Several agents work in parallel in other areas. If you need a change
  outside your area, report it with the exact change instead.
- Designs matter a lot to the user: models, textures, particles, sounds and animations must look good and readable
  in game (JJK anime style). Generate textures with Python PIL at a sensible resolution (64x64 or 128x128 for entities,
  hand-painted look: shading, outlines, details, not flat fills). Custom entity models follow the existing
  `sukuna/client/SukunaShadowModel` / `summons/client/*Model` patterns (Minecraft 26.1.2 render states, Mojang names).
- Keep README text in sync: write the player-facing text for what you changed to `docs/readme2/<your-agent-area>.md`
  (the orchestrator merges it into README.md). Lang: edit the existing `src/main/lang/<char>.json` of your area.
- Build: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build --no-daemon -q` must pass. Never run the
  client, server or GameTests. Commit in your worktree when done; report the branch name, what you changed, and
  anything you could not do.
