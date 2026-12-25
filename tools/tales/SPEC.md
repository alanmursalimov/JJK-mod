# Tales: rules for everybody working on this (version 1.0.16)

Itsuki, the archivist of Kagaribi Academy, keeps books whose pages can be entered. The players step into a page as themselves.
Everything here is ORIGINAL: own people, own plot, own words. Nothing may retell, copy or imitate an existing manga, anime, film
or game: no characters, scenes, powers or lines from one under another name. "Curse" (a monster made of bad feelings), "cursed
energy" and "domain" (a room a strong curse builds around you) are the mod's general words and may be used.

## Rules
- Project: /Users/alanmursalimov/Desktop/JJK-mod. Touch only your own files. Do not commit, push, build the jar or start the game.
- Compile check: `TMPDIR=<your own new folder in the scratchpad> handoff/tools/check.sh | grep -v '^ok'`. Errors in other people's files are theirs.
- Client code only in `client` packages. Do not send anything about this project to a website.

## The people (`boss/Role.java`; key = lower case name)
Friends
- `haru` Haru, 16, bicycle courier. Yellow rain cape, messenger bag, short brown hair. Fights with a heavy bicycle chain. Never late, talks fast, delivers a letter nobody will open.
- `tetsu` Tetsu, a huge gentle baker. White apron, flour on dark skin, red headscarf, a long iron oven peel. Thinks every problem is a hungry person.
- `beni` Beni, 17, festival drummer. Crimson happi coat with white waves, two drumsticks, hair in two buns. Beats shock waves. Loud, brave, afraid of silence.
- `koyomi` Koyomi, calendar maker. Moss green long coat covered in little paper dates, round glasses, grey braid. Throws calendar leaves; a leaf pins a moment down. Precise and dry.
- `nagi` Nagi, salvage diver. Teal diving suit, brass collar, wet black bob, a hook on a rope. Says little, all of it true.
- `roku` Roku, retired ferryman, 70. Straw hat, grey beard, patched brown coat, an oar with an iron edge. Tells jokes nobody understands.
- `sora` Sora, kite maker, tall and thin. Pale blue scarf that never hangs down, white jacket with ribs of bamboo. Steps on the wind. Cannot stand still.
- `yuno` Yuno, 9, lantern girl in a big orange coat. Lost her own name once and found it again. Does not fight.
Enemies
- `husk` Husk, a scarecrow left on a field nobody owns. Sack face, straw, broken rake. Can hardly speak.
- `tallow` Tallow, a fat man of candle wax with a burning wick, born from the fear of the dark. Polite host, terrible temper. Domain "The Long Dinner".
- `silt` Silt, a curse of canal mud with shopping trolleys and boots in it. Slow, sulky, collects lost things.
- `moth_mother` Moth Mother, grey wings like curtains, long feelers, a lamp for a heart. Calls everybody her child. Domain "Ten Thousand Porch Lights".
- `marrow` Marrow, a gardener who plants bones and waters them. Wheelbarrow voice, straw gloves. Proud of his roses.
- `glass` Glass, a thin lady of broken mirrors who always shows somebody else's face. Vain, sad. Domain "The Wrong Side".
- `railman` The Railman, conductor of a train that never arrived. Blue uniform, lamp for a head. Obsessed with tickets. Domain "Last Service".
- `rime` Rime, a skater under the ice of a lake. White dress of frost, blades for feet. Counts the winters. Domain "No Shore".
- `squall` Squall, a storm caught in a yellow raincoat with nobody inside. Shouts, forgets what about.
- `sable` Sable, a human sword-for-hire in a dark red coat with one silver sleeve. Has rules, breaks one of them.
- `paper_eater` The Paper Eater, a tall thing of torn pages with ink for blood, born from the fear of being forgotten. Eats stories. Clever, greedy, a bad critic. Domain "The Unwritten Library".
- `hollow_king` The Hollow King, an empty suit of black armour with a crown of stolen name tags and violet light inside. Nobody remembers him, so he takes the names of everybody else. Domain "The Empty Throne".

## Tale files: `src/main/resources/jjkfruits_tales/<id>.json`
Keys: `id`, `title`, `text` (what it is about), `after` (what became of everybody), hunts also `"side": true`, `scenes`. A scene:
```json
{ "goal": "Reach the cell block", "hint": "What to do, one short sentence.", "site": "school", "spot": "cellar", "type": "fight",
  "cast": ["yuno"], "allies": ["haru"], "waves": [["4","4","4"], ["4","3","3"]],
  "open": [["haru", "Stay close to me."], ["", "Told by the narrator."]], "during": [["haru", "Behind you!"]],
  "close": [["@Old Neighbour", "@ and a name: somebody only heard."]] }
```
- `type`: `talk` (`cast` stands there), `fight` (`waves` of grades "4" weak, "3", "2" hard, "1" very hard; two to four waves of
  two to five; alone a player can just manage ["2"] or ["3","3","4"]), `boss` (`foes`: one or two enemies; `"strong": true` at most
  for the last fight of a tale), `survive` (`seconds` 60 to 120), `rescue` (`count` 3 to 5 hidden people to right-click).
- `cast` 0 to 3 who only talk; `allies` 0 to 2 who fight along (not yuno). Whoever speaks with a role is in cast, allies or foes, or far away.
- `open` 2 to 7 lines, `during` 0 to 3, `close` 1 to 5.
- Places: school: `yard`, `gym`, `cellar`, `bridge` (riverbank below a road bridge). shrine: `court` (temple courtyard on a mountain),
  `forest`, `tomb` (underground hall with a giant old tree). shibuya: `crossing`, `hall` (underground ticket hall). shinjuku: `avenue`
  (wide ruined avenue), `roof`, `park` (lawn and pond), `theatre`. campus: `ring` (at the academy).
- Lengths: title 30, text 260, after 300, goal 40, hint 110, every line 120 characters.
- Simple English for teenagers, short sentences, explain new words once. Everybody has an own voice. Dry humour where it fits.
- `python3 tools/tales/check.py` checks all files.
