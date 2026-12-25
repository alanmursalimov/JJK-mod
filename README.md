# Jujutsu Cursed Fruits (MC 26.1.2 / NeoForge 26.1.2.130)
Install the newest `jjkfruits-<version>.jar` (remove older versions) on the **server and every client**. It works alongside the Elytra Slot mod.

## The story
- **First join:** a full-screen choice, *Stay human* or *Become a sorcerer*. Until you choose you stand still and nothing can
  hurt you. Humans play normal Minecraft and can become sorcerers later (press K). Sorcerers travel to the academy at once, where four
  people next to each other explain everything for somebody who has never seen the anime. *Go back* in the guide book
  returns them home. They get cursed energy, Cursed Energy Infusion and the **guide book** (K, or use the item): story, quests with live progress, travel, all powers and who holds
  them, curses, party and controls.
- **Story quests** start by themselves and every quest is also an achievement. After Awakening you can start power quests in
  the guide book (3 at once). The chapters:
  1. *Prologue*: meet Setsu, Daigo, Mio and Itsuki around the fire at the academy, then a first night at home;
     *First Steps*: small tasks up to Awakening
  2. *An Ancient Power*: earn a first power
  3. *The Exam*: Daigo's three rounds (talk to Daigo; everybody nearby with the quest is taken to the
     ring, and latecomers can still join)
  4. *Shibuya Nightfall*: find five people in hiding (they shine through walls; right click), hold the crossing for 100
     seconds, then face **Suzugama**, a furnace bell with a temper
  5. *The Seamstress*: hear Itsuki out, then meet **Nui** in the ticket hall under the plaza
  6. *The King's Fingers*: five of Sukuna's fingers, burned by Setsu or eaten and beaten, then tell Setsu how it ends
  7. *Finale* on the crossing against both of them, with two endings: **Dawn** (cursed energy returns 40% faster) or **The
     Crown** (curses no longer hunt you; only on offer if you have beaten the king for five fingers or already carry his power).
     Afterwards the chat and the guide book say what you won
- **Boss domains:** in their second phase both bosses open a domain. Suzugama's *Furnace Without a Door* turns the sky into a
  burning iron furnace with a giant bell; Nui's *World Sewn Shut* sews the sky together with red thread (in the ticket hall,
  threads run from wall to wall). They only change how things look: no damage, nobody is trapped.
- **Quest marker:** a panel at the top left shows the quest you follow and what to do now. A golden arrow with name and
  distance points to the place, person or nearest curse, and a column of light stands where you should go. **I** switches to
  the next quest you are on, then turns the marker off. A new quest is followed automatically.
- **Missions** in Shibuya start when you arrive at the right place with the quest. Everybody within about 110 blocks who has
  the quest takes part and gets the credit; bosses get stronger with more players. One mission runs per place at a time. If
  nobody is left for 30 seconds it breaks off; finished objectives stay finished. Peaceful difficulty pauses the story.
- **Tales** (their own tab in the guide book, after your first power): Itsuki's archive keeps books you can walk into. One long
  story of eleven chapters with its own cast, from a letter nobody will open to the fight against the **Hollow King**, plus ten
  short **hunts** with one boss each and twelve **errands** in your own world. Press *Start*, then *Enter the page*. Every scene
  is played where it happens: people talk (Sneak skips a line), then you fight, hold out, rescue or face a boss, often with
  friends from the story at your side, and the next scene follows by itself.
  - Party members on the same tale play it together; whoever starts it later joins at the furthest scene. Bosses and waves
    grow with the number of players. Dying throws you out of the scene, but if the others win it, you get the credit.
  - One tale or hunt at a time and up to three errands. All of them can be played again. Chapters give 800 XP and, the first
    time, one of Sukuna's fingers; hunts give 300 XP and sometimes a finger.
- **Choices** that change something: telling Itsuki about the voice (a ward against Nui) or not (her bargain stays open: an
  easier fight now, a price later), burning or eating the fingers, and the ending.
- **Talking:** right click one of the people at the academy. Answer with the number keys, arrows and Enter, or the mouse.
  Space or a click shows the whole line at once. Esc or walking away ends the talk.
- **Earning a power:** trial (first techniques), mastery (the rest), then the domain for powers that have one. Each trial is
  different; the guide book says exactly what to do.
- **Limits:** up to 3 powers per player, and one holder per power in the world (server config `exclusivePowers`, `maxPowers`, `testCommands`
  in `serverconfig/jjkfruits-server.toml`).
- **Sukuna's power:** cursed spirits killed by a player sometimes drop **Sukuna's fingers** (12% from grade 4, 40% from grade 3 and stronger). There are 20. **Every finger
  you eat starts a fight against him** in the mindscape: 30 HP and slow at the first, 400 HP at the twentieth, with new
  attacks on the way (Spiderweb at 4, a second phase at 6, dashes at 8, Fuga at 11, combos at 13, his domain at 15, the World
  Cutting Slash at 18, his domain twice at 20). Beating the 5th finger lends you Dismantle, the 12th Cleave, the 20th gives
  you his power. If you lose (or need longer than 10 minutes) you live, with the health you came in with, and a minute later you can try for the same finger again (guide book, or use any finger).
- **While you fight inside, he walks outside in your place**, as strong as the finger. He attacks players within 48 blocks
  first, then anything alive, and tears up the terrain within 64 blocks. **That damage is permanent** in normal worlds
  (chests stay, and so does everything when the mob griefing rule is off), so eat fingers far from home. Killing him outside
  only ends the rampage; he vanishes when your fight ends.
- **Party:** `/duo invite <player>`, `/duo accept`, `/duo leave` (up to 4). Members within 64 blocks share quest progress.
- **Cursed spirits** hunt sorcerers at night in the overworld and in Shibuya. Grade 4: **Mumbler** (hops and spits),
  **Stairling** (climbs walls, attacks from behind), **Toothsack** (rolls and bites), **Moldling** (spores, bursts when it dies).
  Grade 3: **Lampwick** (goes dark, slips behind you and flares), **Drownling** (fast in rain and water, pulls you in),
  **Clockwretch** (its ticking speeds up before a rush, slows you). Grade 2, rare and only near players with a power:
  **Doorman** (knocks three times, then comes out of a door behind you), **Crowdcrush** (charges, angrier as it is hurt).
  Grade 1, **Graveveil**, a tall veiled thing that steals light and sound, comes only near the end of holding the crossing.
- **Travel** (its own tab in the guide book, not during a fight): **Kagaribi Academy**, where nothing can be broken, and, after Awakening,
  **Shibuya**, where everything can, even with mob griefing off. Shibuya is rebuilt from the ground up 3 in-game days
  (1 hour of real time) after the first damage, once nobody fights there. Nothing can be built or looted in either place.
  Cursed spirits roam Shibuya at night. *Go back* returns you to where you left.
  Three more places belong to the tales and can be visited too: the **Night School**, the **Mountain Shrine** and **Shinjuku**.
  They are whole again one in-game day after the damage.
- **Music** changes with what happens: academy, night, fights, bosses, the last bosses and sad scenes (Music volume slider).
- **Old worlds:** powers you already had stay, fully mastered. Old fruits are only keepsakes now.
- **Operators:** `/jjk give|remove <power|all> [players]`, `/jjk energy [amount]`, `/jjk cooldowns` (these four can be switched
  off with `testCommands`), `/jjk list`,
  `/jjk quest finish <player> <quest>`, `/jjk quest reset <player>` (back to the start screen), `/jjk free <power>` (when its
  holder no longer plays), `/jjk rebuild now|later` (Shibuya).
- **`/removepowers [power]`** gives up all of your own powers, or one.
- Every closed domain is a room of its own from the inside, much larger than its barrier: an endless well (Gojo), a hall of slot
  machines (Hakari), a high court (Higuruma), a volcano (Jogo), a black sea with giant hands (Megumi), an evening field of
  swords (Yuta), a living hall of hands (Mahito). When a domain breaks, the picture falls apart in shards.
- Client config: `simpleVisuals` (block look instead of domain shaders, for shader packs; also no colour drain in
  Unlimited Void) and `reducedFlashes` (also turns off camera shakes).
- Several powers: hold R for the ring, G/H cycle techniques, V opens the domain. Gojo's and Sukuna's powers together give a
  **new form**: Sukuna's body with white hair and blue eyes.
- Blindfold: craft 3 wool (any colour) across the middle row.

## Controls (change them in Controls > Cursed Techniques)
R = use technique (short press) · **hold R (0.3 s) = character ring** · H = next technique · G = previous technique ·
V = Domain Expansion (press again to release it) · B = Infinity on/off · N = Boogie Woogie: Swap with Marked (Todo) ·
J = Open Weapon Worm (Toji) · K = Guide book · I = Quest marker: next / off
- **Character ring:** hold R and a ring with one segment per character you have opens in the middle of the screen
  (borrowed powers, e.g. from Hakari's jackpot, have a gold rim; the game keeps running). Point the mouse at a
  segment and release R (or click) to select it; Esc closes it without changing anything. A short press of R uses the
  selected technique when you release the key.
- **G / H only cycle through the selected character's techniques** (plus the shared ones, Reverse Cursed Technique and
  Cursed Energy Infusion, at the end of the list). **V** opens the selected character's domain, or tells you that they have
  none (or that you have not mastered it yet). If you have a domain open and the selected character has none, V closes it.
The cursed energy bar, the selected technique and the selected character's name are at the bottom right of the screen.
Max cursed energy: 5000 (regenerates 60 per second).

## Gojo (blue)
- **Lapse: Blue**: press R to send it out, press R again to let it collapse. While it's out it follows your
  crosshair: pulls mobs in, rips blocks out (they drop as items when it collapses; obsidian and bedrock stay).
  Drains energy while it's out. Sneak when starting it for Maximum Output (bigger, drains more).
- **Reversal: Red**: huge knockback, never breaks blocks. Sneak for **Maximum Output**: a 1-second charge, then a
  bigger, faster orb with double the blast radius, damage and knockback.
- **Hollow Purple**: 50 armour-piercing damage, erases blocks. You point up with one finger, a red and a blue orb circle
  above it and become one purple orb, then your arm comes down to where you look and it fires.
- **Hollow Purple 200%** (sneak while casting): needs a **full** cursed energy bar and takes all of it. It kills
  anything it touches in one hit and flies **1000 blocks** (it loads the chunks in front of it as it goes).
  The price: every other active technique stops (Infinity, Float, Blue, Domain Amplification, your domain), and your
  cursed energy stays at 0 until 5 seconds after it is fired. Then it recharges normally.
- **Infinity**: blocks hits. Drains cursed energy while on: a full bar lasts 45 seconds.
- **Float**: fly for 10 seconds, free, then a 30-second cooldown (ending it early also starts the cooldown).
- Blink (teleport) · Six Eyes (techniques cost 25% less; with the blindfold: night vision and see
  everything through walls).
- **Unlimited Void** (domain): victims are frozen and slowly overloaded. For them the colours drain out of the world. An Ender Pearl escapes to a random spot
  inside, left at 2 hearts.

## Sukuna (red)
- 60 HP (survives one normal Purple from full health, but not the 200% one), jumps 2 blocks high, looks taller but keeps a normal hitbox
  (fits through doors), upper arms angled outwards.
- **Four arms**: 2 extra slots for the lower arms. With swords/axes/spears/tridents/maces in the main hand, the
  off hand and the lower arms, **all of them hit with one click**. Pickaxes and other tools in the spare hands do nothing.
- **Dismantle · Cleave · Spiderweb**: no cooldown.
- **Fuga**: a massive explosion and a firestorm that sets everything around it alight (never hurts you). You draw
  a bow of fire and shoot a flame arrow that flies roughly 190 blocks.
- **World Cutting Slash**: goes through Infinity and cuts a thin plane through every block in its path
  (54 blocks long, 14 wide; even obsidian, but not bedrock or chests). Domain Amplification.
- **Malevolent Shrine** (domain): an **open** domain with no barrier. The shrine rises under you and lifts you onto its flat roof, the sky
  turns blood red for everyone near, and its slashes
  hit every living thing within **200 blocks**, except on the shrine platform. Knockback grows near the shrine,
  but every 100 ticks a 2-second lull, announced by a bell, lets you reach it.
  The shrine is a horned skull with glowing eyes over a mouth of fangs; the ring of teeth around its platform marks the safe
  zone. On every beat slashes of light race over the ground, together with those in the sky (dim with `reducedFlashes`, none
  on the ground with `simpleVisuals`).

## Aoi Todo (gold, Boogie Woogie)
- **Passive:** while you hold his power you are stronger and tougher: +4 attack damage, +20% movement speed and
  +4 max health (2 extra hearts).
- **Every technique** starts with a loud clap and a white burst at your hands.
- **Boogie Woogie:** swap places with whatever you look at (range 40): a mob, a player, a dropped item, an arrow or
  other projectile, an armour stand. Each of you keeps your own facing and velocity. Cheap and quick (0.5 s cooldown).
  Boogie Woogie needs something to swap with: with nothing in sight you get a dull clap, grey puffs along your line of
  sight and the message "Nothing to swap with", and no energy is spent.
- **Swap Others:** first use marks the thing you look at (it glows). Look at a second thing and use again to swap the
  marked one with it. A mark fades after 20 seconds. Like Boogie Woogie it gives the "Nothing to swap with" feedback
  when you look at nothing; using it on the marked thing itself does nothing.
- **Boogie Woogie: Mark** (in the technique cycle) + **Swap with Marked** (key **N**, change it in Controls): mark
  the player or mob you look at (range 40; a spinning white ring over it, only you see it). Marking someone else
  replaces the mark; sneak or look at nothing and use it to clear the mark. Then press **N** at any time, with any
  technique selected, to swap places with the marked one instantly. No cooldown, no range limit (same dimension), and
  the mark stays so you can swap back and forth. Costs 5 energy to mark and 10 to swap. The target's area stays loaded
  while it is marked. The swap is refused if the target is gone, in another dimension, riding or ridden, or inside a
  domain that stops teleporting.

## Kento Nanami (yellow, Ratio Technique)
- **Ratio (passive):** while you hold his power, every living thing you look at within 8 blocks shows its **7:3 weak
  point**: a thick glowing yellow band drawn around its body, 70% of its body length down from the top, with a faint
  hit-window sheet, a 10-part ruler beside it and a diamond on the side facing you. It stays bright at night and does
  not show through walls. Only you see it.
  - A melee hit that lands **on the line** (aim at the height of the line; the diamond fills white when your crosshair is
    on it) is always a weak-point crit: double damage, the band flashes white and gold, a crit sound and "7:3 - weak
    point" on your action bar. Hits that land during the target's hit cooldown (spam clicking) do not count.
  - Every **third** melee hit on the same target is a weak-point crit too, wherever it lands. Just before that hit the
    band turns white and gold and pulses, so you know the next hit crits. Switch target or wait about 10 seconds and
    the count starts again.
- **Collapse:** punch the surface you look at (range 8). A 5x5x2 slab of blocks behind the face you hit breaks apart
  into flying debris (it vanishes where it lands: no rubble, no item drops) and a shockwave hits everything within
  3.5 blocks of the impact. Blocks that are unbreakable, or protected by a domain or the mob griefing rule, stay as they
  are, and blocks with inventories are not touched. It also works with nothing to punch: looking at air or something
  far away, it goes off at the end of its reach in the look direction (blast, shockwave and damage, no blocks). A
  yellow line from your hands marks the impact. While Collapse is selected, the 5x5 area on the face you look at (or
  the ring at the end of its reach) is outlined with glowing yellow lines on your screen.
- **Overtime (toggle):** only switchable on after 6 pm (in the evening and at night). While it is on you get
  Strength II, Speed I and extra cursed energy regeneration (about 7 per tick in total). It turns itself off at
  sunrise. Before 6 pm the attempt is refused with "Not overtime yet".
- **Machete Slash:** a short, strong slash in a 4-block, 120 degree cone in front of you. The nearest target always
  takes a weak-point crit. It also swings when nothing is in front of you (the cone is drawn in yellow dust with a
  sweeping slash). While Machete Slash is selected, its cone is outlined with glowing yellow lines on your screen.

### Megumi Fushiguro: Ten Shadows

**Techniques** (cycle with H / G, use with R):

- **Ten Shadows: Divine Dogs**: toggle. Summons the white and black Divine Dogs that hunt your target.
- **Ten Shadows: Nue**: toggle. Summons Nue, a huge owl-like shikigami you can ride to fly; it strikes with lightning.
- **Ten Shadows: Toad**: toggle. The Toad's tongue grabs your target and pulls it to you.
- **Ten Shadows: Max Elephant**: toggle. A heavy elephant that floods the area with a water blast.
- **Ten Shadows: Round Deer**: toggle. Heals you and nearby allies over time.
- **Eight-Handled Sword Divergent Sila Divine General Mahoraga**: sneak and use to perform the ritual. Very expensive, 10 minute cooldown. Mahoraga adapts to the damage that hits it. You have 7 minutes 11 seconds to defeat it, then it leaves and the ritual is lost. Only one ritual can run at a time. Once it has been defeated it goes away and is tamed: from then on this works like the other shikigami (use to call it, use again to send it back), no sneak and no cooldown; it stays for 7 minutes 11 seconds at most.
- **Shadow Sink**: dive into your shadow for 4 seconds (invisible, Speed III, no fall damage), then jump out.
- **Shadow Storage**: opens your ender chest.
- **Domain: Chimera Shadow Garden** (V): a closed domain with a floor of shadow liquid. Enemies sink (Slowness III) and every 3 seconds a shadow hand grabs one of them. You get Speed II, and your Ten Shadows shikigami cost no cursed energy inside.

Shikigami are toggles: use once to summon, use again to send them back. The HUD shows which ones are out.

### Yuta Okkotsu: Copy and Rika

**Techniques** (cycle with H / G, use with R):

- **Copy**: look at a player (range 8) to copy one of their techniques at random, or look at a Blaze (Fireball), a Creeper (Explosion) or an Enderman (Teleport). The copied technique is remembered.
- **Mimicry**: uses the technique you copied. It costs what that technique costs. Some Gojo or Sukuna techniques may not work through Mimicry and say so.
- **Rika: Queen of Curses**: toggle. Calls Rika to fight beside you. Sneak while using it for **Full Manifestation**: Rika becomes huge and stronger. Either form stays at most **5 minutes**, then goes back into the ring and Rika has a 5 minute cooldown (warnings 30 and 10 seconds before). Sending her back yourself (use it again) only costs a 1 minute cooldown.
- **Pure Love Beam**: only while Rika is out. A huge line of cursed energy, 60 blocks long, that hits everything on its path and cuts through blocks near it. Costs half of your whole energy bar.
- **Reverse Cursed Technique: Output**: heals the player or mob you look at (range 10) fully and clears their bad effects. Yuta can heal others.
- **Domain: Authentic Mutual Love** (V): a closed domain. When it finishes building, a field of about 56 big real swords pushes up out of the floor in a wave from the centre, leaning at different angles. Every second or so one sword tears out of the ground, rises, trembles, turns and flies at a trapped enemy (homing, with a glint and a trail in the colour of the technique you copied): 3 domain damage each, a volley of 6 at the start and every 5 seconds. Swords that hit a block stick there and can be thrown again; ones that miss in the air break into light, and new swords keep growing. Only trapped enemies are hit, never you or Rika.

### Kinji Hakari (Idle Death Gamble)

**Techniques**
- **Domain Expansion: Idle Death Gamble** (V, 900 energy): a closed pachinko hall. Ten big red and gold **bingo slot
  machines** (5 per side) pop in near the walls and rush in to line both sides of the line between you and the nearest
  opponent, all facing you. While the hall is open **everyone inside is frozen**: nobody can walk, jump, attack, use
  items, shoot or throw (and the other players can't use techniques). You can still press V to close it.
  Then exactly **2 spins** run, 1 second apart: the reels on the machines and the title tick through 1 to 7 and stop
  one by one. Three equal numbers is the **jackpot** (1 in 4 per spin), and two equal numbers sometimes shows a
  "RIICHI!" tease first. Nobody is hurt.
- **Jackpot** (4 min 11 s): the machines flash and throw confetti, Hakari **dances** for 3 seconds (everybody sees the
  dance), the hall collapses and then every technique costs 0 cursed energy, your energy stays full and you get
  Regeneration V. A hit that would kill you heals you to full instead. The timer shows in the overlay.
- **Miss:** the machines go grey, the hall collapses and you get a **free retry**: casting again within 30 seconds costs
  no energy and has no cooldown, up to **3 attempts in a row** ("Attempt X/3"). After the third miss, or if you don't
  retry in time, the normal 120 second cooldown applies.
- **Theme song:** a looping theme plays while the hall is open (everybody inside hears it, normal music stops) and
  fades out at the jackpot. The song is **not included** (copyright): put your own Ogg Vorbis file at
  `src/main/resources/assets/jjkfruits/sounds/hakari/tucca_donka.ogg` and rebuild the mod. Without the file the hall
  is just silent.
- **Rough Energy** (R): a fast barrage of 8 pachinko balls along your crosshair, 3 damage and knockback each.
- **Shutter Doors** (R): two steel shutters rush in from both sides and slam shut around the target you look at
  (range 16): 14 damage and Slowness for 3 seconds. A moment later they roll up.

### Hiromi Higuruma (Deadly Sentencing)

**Techniques**
- **Domain Expansion: Deadly Sentencing** (V): a courtroom, laid out in the direction you face: wooden panelling,
  a red aisle, a raised judge's bench with gold trim and lamps, a witness stand, your own table, the defendant's dock
  and a gallery with benches behind a rail. The **Judgeman** appears behind the bench: a tall hooded shikigami in a
  black judge's robe with a pale stitched-mouth face and big round eyes, holding the scales of justice. It cannot be
  hurt or pushed and disappears when the court closes. It is a short, **interactive trial** (nobody is hurt):
  - The Judgeman picks the nearest person inside and **places them in the dock** (an invisible wall: they can't walk,
    jump, fly, pearl or chorus out; anyone else standing there is moved behind the dock). Its lines come slowly in chat
    ("JUDGEMAN: ..."), and it reads the **charge** from what the defendant really did: for a player their kills, damage
    dealt and blocks broken (animals bred count in their favour), "loitering" if nothing; mobs by their nature.
  - **Defense:** the defendant gets about 15 seconds to type a defense in chat (the window closes 2 seconds after they
    speak). It is shown as "[DEFENSE] Name: ..." to everyone near the court instead of normal chat. A mob defendant
    says a random mob line.
  - **Prosecution:** you do the same ("[PROSECUTION] ..."). Both sides can speak, up to three statements each.
  - **Verdict:** the Judgeman weighs the evidence first, then the arguments (apologies, alibis, self-defense, numbers
    and so on help or hurt), plus a pinch of chance, and gives a reason. The scales crash down on guilty (its gavel hits
    the bench) or settle level on not guilty. Not guilty ends the court right away.
  - **Guilty:** a **player** has all cursed techniques sealed for 2 minutes and drops what they hold in their main
    hand; a **mob** is Weakened and Slowed for 60 seconds. You receive the **Executioner's Sword** (a big flat
    steel blade) for 60 seconds: one hit on a guilty target kills it, then the sword crumbles. The court stays about 20
    seconds after the sentence so you can use it.
- **Gavel** (R): your own **Higuruma's Gavel** (a wooden gavel with gold bands) appears in your empty hand, and a giant
  gavel rises behind the entity you look at (range 10), swings back and slams down on it: 16 damage and a hard push
  down, dust, a bang and screen shake. With nothing there it slams the looked-at block or the ground.
- **Gavel Growth** (R): for 10 seconds the gavel in your hand grows: +2 melee reach and +6 melee damage.

### Jogo: Disaster Flames

**Passive:** while you hold Jogo's power you take no fire or lava damage.

**Techniques**
- **Ember Insects** (R): six burning insects with wings and legs that hunt the nearest living thing within 20 blocks (hostile mobs first, but also animals, villagers and players; never you, your summons or your pets) and burst on contact: 9 damage each (they stack, up to about 54 on one victim) and set it on fire, no block damage. With no target they keep flying forward for about 3 seconds.
- **Volcano** (R): the ground under your crosshair (25 blocks) cracks for a second, then erupts. A ring of magma and a lava column rise up, launching everything above it with 18 fire damage. The changed blocks go back to normal after 5 seconds.
- **Maximum: Meteor** (sneak + Volcano): a molten ball falls from 40 blocks up over three seconds, then explodes with a radius of 8 (50 damage at the centre, fire, and it breaks blocks when mobGriefing allows). Big cost, 60 second cooldown.
- **Fire Breath** (R): a flamethrower cone six blocks long, sustained for two seconds.
- **Coffin of the Iron Mountain** (V, domain): a closed domain shaped like the inside of a volcano, with black stone walls, a cracked floor over lava and lava falling from the rim. Everyone trapped burns for 3 domain damage per second, and fire resistance does not stop it.

### Hajime Kashimo: Mythical Beast Amber

**Passive: Charge.** Each of Kashimo's melee hits charges the target with electricity. His next lightning technique on a charged target deals double damage.

**Techniques**
- **Lightning Strike** (R): a bolt on the entity you look at (30 blocks), 14 damage. The bolt is a visual effect only, so Kashimo is never hurt by his own lightning.
- **Chain Lightning** (R): an electric arc from your hand to the target that jumps to up to four more nearby enemies, 10 damage each.
- **Mythical Beast Amber** (R, sneak to confirm): for 60 seconds you become lightning. You get Speed III, Jump Boost and Resistance II, a blue electric aura, dashes when you jump in the air (in the air your body is gone and you are lightning itself, for everyone who sees you), and your melee hits call lightning down on the target. When it ends your body breaks: Weakness III, Slowness III and Mining Fatigue for 60 seconds, your energy drops to zero, and Amber goes on cooldown for 20 minutes.

### Choso: Blood Manipulation

Choso does not spend cursed energy. Every technique is paid in **blood**, which is taken straight from his health. A technique is refused when it would leave him below two hearts.

- **Piercing Blood** (R): an instant compressed blood beam, 50 blocks long. It pierces up to five living things (22 damage each) and stops at solid blocks. Costs 3 hearts.
  - **Convergence** (sneak, then R): charge for one second longer, then a 35-damage beam per target. Costs 4 hearts.
- **Supernova**: eight blood orbs circle Choso and then burst outward. Each orb explodes on the first living thing it hits for 8 damage. Costs 2 hearts.
- **Slicing Exorcism**: your arm swings out and throws a spinning, toothed disk of blood. It flies 20 blocks forward and comes back like a boomerang, cutting everything it passes for 10 damage. Costs 1.5 hearts.
- **Flowing Red Scale** (toggle): Strength II, Speed II and Haste II while it is on. It drains 1 health every 3 seconds.
- **Blood Edge**: hardens the blood on his hand. The next melee hit within 5 seconds deals +10 damage and gives Wither I for 3 seconds. Costs 1 heart.

Passive: Choso's body makes blood fast. While he is out of combat, he regenerates 1 health every 2 seconds, and he is immune to Poison.

### Toge Inumaki: Cursed Speech

Inumaki's words are law. Every command is its own technique (cycle with H / G, use with R) and costs **throat strain** instead of cursed energy. A **new command cancels his previous one** on the spot: freezes, holds, slows and the like end right away and the effects his old command gave are removed. A command is shown in chat, as a big title on the screen of Inumaki and of every player it hits, and is spoken with a deep, distorted layered voice. The voice is visible: expanding purple and black rings of sound travel out along the cone with cursed glyphs (enchanting-table symbols) riding in them, and sonic booms ripple through. Players hit get a purple flash and a violent screen shake.

**Reach:** every living thing in an 80 degree cone in front of him, up to **30 blocks**. **Sneak while speaking** and the voice goes out in all directions (360 degrees, 14 blocks), at 25% more strain. He is never hit by his own words. Players and bosses (Ender Dragon, Wither, Warden, Sukuna's shadow) are affected at roughly half strength and cost 50% more strain.

**Throat strain** is shown as a bar with a percentage in the overlay while it is above 0 (purple, then gold above 45%, red above 75%; at 75%+ his throat visibly bleeds). It eases by 2 per second. A honey bottle (throat syrup) clears 50. **Throat Medicine** clears all of it (see below). At 100 he coughs blood (6 damage) and cannot speak for 20 seconds.

| Command | Strain | Effect (mobs / players and bosses) |
|---|---|---|
| **Don't move!** | 8 | Frozen, no mining, no hitting: 7 s / 3 s. Mobs lose their AI. |
| **Blast away!** | 10 | Huge knockback and 8 / 4 damage; hitting a wall deals 12 / 6 more. |
| **Crush!** | 12 | 24 / 10 damage and an invisible weight pins them to the ground (Slowness IV) for 4 s / 2 s. |
| **Sleep!** | 10 | Blindness, heavy Slowness, Weakness, Mining Fatigue for 12 s / 5 s (players also get Nausea). Mobs stop moving and fighting. |
| **Run away!** | 8 | Mobs flee for 12 s. Players are forced to run away from him for 2.5 s. Everyone gets Speed III. |
| **Explode!** | 20 | A blast at each victim (no block damage): 18 / 10 damage, fire, a shove. |
| **Twist!** | 14 | 20 / 12 damage and the victim is spun around for 1.5 s (players' view is rotated), Nausea and Slowness. |
| **Plummet!** | 14 | The victim is thrown up and slammed into the ground. Damage grows with the height (up to 38 / 20), plus a shockwave that hurts everyone next to the impact. |
| **Come here!** | 8 | Victims are dragged through the air straight to Inumaki, then briefly slowed. |
| **Stop!** | 6 | Every projectile in the cone hangs frozen in mid-air for 3 s (fireballs and the like are cancelled afterwards, arrows drop). Living things are halted for 2.5 s / 1.5 s. |
| **Die!** | 70 | The strongest word: 40 damage (14 and Wither for players and bosses, so it never one-shots a boss). Only usable while strain is **25% or less**; it hurts Inumaki (6) and takes his voice for 6 seconds. 20 s cooldown. |

Every command works even with nobody there: the words still ring out with all the visuals (useful to scare, or to set up Stop against arrows).

**Throat Medicine:** craft a water bottle with any small flower (dandelion, poppy, cornflower...), shapeless; other potions don't work. Stacks to 16, found in the Food & Drinks creative tab. Drinking it resets throat strain to 0, ends a coughing-fit mute (Inumaki), gives Regeneration I for 5 seconds and returns the glass bottle. Anyone can drink it for the Regeneration.

---

## Toji Fushiguro (Heavenly Restriction)

Toji has no cursed energy at all. His techniques cost nothing; his power is his body. With only his power there is **no cursed energy bar** and no Reverse Cursed Technique or Cursed Energy Infusion in his cycle (they come back if he also owns another fruit).

**Passive, Heavenly Restriction:** +10 max health, +6 attack damage, +35% movement speed, +1 step height, higher jumps, half fall damage.
Slowness and Weakness from techniques can't touch him. **Very durable:** every hit he takes (mobs, fire, magic, explosions, techniques, falls) is cut to 25%, and he gets strong knockback resistance; only the void and `/kill` get through. Sprinting still widens the view normally.
The **Weapon Worm** is worn on his body for everyone to see: a segmented purple-grey worm with a toothed mouth, its head on his right shoulder, its body wrapped across his chest and back.

**Techniques** (cycle with H / G, use with R):
- **Inverted Spear of Heaven**: puts the spear into your main hand. There is only ever **one** spear per player: if
  you already have it in your inventory or in the Weapon Worm, that one is moved to your hand (whatever you held goes
  to your inventory); a new one is made only when you have none. Use again to stow it into the Weapon Worm. If a spare
  copy turns up (a creative copy, or an old one from a chest or the ground after you made a new one) it is deleted as
  soon as it is seen in an inventory or on the ground. Its hits cancel Infinity and switch off the victim's active
  toggles.
- **Playful Cloud**: the same for the three-section staff: one per player, summoning moves the existing one to your
  hand. Hits deal extra damage and launch the target far back.
- **Weapon Worm** (also key **J**, change it in Controls): opens a personal 27-slot (three rows) storage that stays with you through closing, relogging and
  death. Weapons you stow go in here first.
- **Heavenly Dash**: a lightning lunge of 12 blocks in the direction you face. Everything on the way is hit.

## Mahito (Idle Transfiguration)

Mahito reshapes souls. Nothing is safe from his touch, except those who carry Sukuna's power: Sukuna protects their soul.

**Techniques** (cycle with H / G, use with R):
- **Idle Transfiguration**: primes your hand for 5 seconds. Your next melee hit reshapes the victim's soul for 20 damage
  that ignores armor. A common mob of up to 30 max health is turned into a transfigured human that fights for you.
- **Self-Transfiguration: Blade Arms** (toggle): both your arms turn into long blades of flesh and bone, +8 attack damage and
  a longer reach. They drain cursed energy while they are out, and turn back into hands for a moment while you eat or use an item.
- **Polymorphic Soul Isomer**: throws a ball of compressed transfigured souls that bursts into four fragments.
- **Instant Spirit Body of Distorted Killing**: the true form for 30 seconds: Resistance III, Strength III, Speed II.
  Everything done to Mahito heals him a little. Long cooldown (8 minutes).
- **Self-Embodiment of Perfection** (domain, V): a closed hall of flesh. Every living thing trapped inside (players and
  mobs, not Mahito's summons) gets five giant grey stitched hands that rise from the floor, follow it around and open
  one by one. The victim sees "Soul touch in 5..." counting down. At 5 seconds the hands close over its head and hold it
  while its body twists, swells and shrinks, then bursts for 61 damage (armor reduces it, no block damage). You can
  escape by switching Infinity on, casting your own domain, or killing Mahito (the domain closes). Gojo owners (Infinity)
  and Sukuna owners are immune. The hands are fully modelled: stitched skin, nails, bending fingers.

## Itsuki Mori, the Ink Archivist (blue, original character)
Weaken cursed spirits, write them into scrolls and command them. No domain; highest mastery 2.
- **Ink Seal** (trial): seals a cursed spirit below special grade that has 35% health or less, within 12 blocks. Up to 12
  scrolls. Counts as exorcising it, but a sealed curse drops no finger. Curses of a story mission cannot be sealed.
- **Release Scroll** (trial): calls the selected curse, up to 4 at once. Sneak: call all of them back. They follow you and
  guard you, never harm your party, and their kills count as yours.
- **Open Archive** (trial): pick, release, call back or tear up scrolls.
- **Binding Stroke** (mastery): a 10 block brush stroke, light damage, holds enemies for 2 s.
- **Black Tide** (mastery): spends 3 or more scrolls on one wave of ink, up to 60 damage before armour. Sneak: only the
  three weakest.
- A destroyed curse's scroll is lost. Curses on paper heal in about 3 minutes. Scrolls survive death and restarts.

## Summons (shikigami, Rika, transfigured humans)

Everything that fights beside a sorcerer is a *summon*. All of them follow their owner, defend him (they go for whatever
hurt him or whatever he hits), never attack him or his other summons, never drop loot or XP and leave in a puff of
shadow when they are dismissed, when the owner dies, logs out or changes dimension. Only one of each kind can be out
at a time. Summons are not saved: they are gone after a restart.

- **Divine Dogs** (Megumi): a white and a black shadow dog. Fast pack hunters: they circle the target on opposite sides
  and take turns leaping in. If one dies, the survivor inherits its power (stronger, faster, tougher).
- **Nue** (Megumi): a huge owl-like shikigami with a white owl mask, enormous grey-white wings with black shadow tips,
  a fanned tail and black talons. It glides on slow wing beats, flaps hard when climbing, and sweeps its wings back
  and throws its talons forward when it dives.
  - **Riding**: right-click it to ride it: look to steer, jump to climb, look down and move forward to dive, sneak to
    get off (a short slow fall protects you). While you ride, Nue fires a **lightning arc every 2 seconds** into the
    enemy you are looking at (up to 16 blocks: monsters, players, or anything fighting you), or into whatever you
    just hit or whatever just hurt you. Passive animals and villagers are never zapped just because you looked at them.
  - **Without a rider** it circles above its target, **dive-bombs** it and discharges on impact: a bolt from the sky,
    arcs into every enemy within 4 blocks and a thunder crack. Between dives it also shoots lightning arcs at targets
    within 16 blocks.
  - Every shock: zig-zag lightning arc with sparks and a flash, damage, and a stun (Slowness IV + Mining Fatigue for
    3 seconds, the target's movement is cut off).
- **Toad** (Megumi): shoots its tongue at the target (up to 12 blocks) and yanks it to you. When you are nearly dead it
  hops away from the danger and pulls you out.
- **Max Elephant** (Megumi): huge, slow and extremely tanky. Sprays a water torrent from its trunk (damage, knockback,
  puts out fires) and drops its weight on enemies (stomp and leap shockwave).
- **Round Deer** (Megumi): never fights. Heals you and your summons with green pulses and cleanses harmful effects.
- **Mahoraga** (Megumi): the Eight-Handled Sword Divergent Sila Divine General is an exorcism: it is hostile to
  everyone, **you included**. It looks like in the anime: a towering pale muscular body, dark hakama with a rope belt,
  four small white wings over its eyes, a segmented tail from the back of its head that swings as it moves, the golden eight-handled dharma wheel lying flat above its head, and the
  Sword of Extermination as a short blade along the outside of its right forearm. It has a boss bar, 1000 health, strong armour, a telegraphed Sword of Extermination (2.5x damage to the undead) that often comes twice in a row, and a leap. Its sword hits just as hard on every difficulty (about 8 hearts through full netherite without enchantments, 4 for a leap), and at least a fifth of each blow always gets through armour, enchantments and Toji's toughness; a raised shield still blocks it. **Adaptation:** every kind of damage that hits it (a damage type,
  projectiles, explosions, fire, each cursed technique) turns the wheel above its head. Weak hits are learned after 2 turns, normal ones after 3 and
  very strong ones after 5; then that kind of damage does nothing at all. The wheel holds 5 kinds: a new one pushes out the
  oldest, so bring at least 6 different ways to attack and keep changing. Against someone whose defence blocks its blows (Gojo's Infinity) it adapts its own blade
  so it cuts through. When it is low on health it falls back and regenerates while the wheel catches up.
  Holes and caves do not hold it: if it gets no closer to its target for about 3 seconds it crouches, leaps very high (straight through
  rock and roofs, without breaking them) and comes down next to its target; a red ring on the ground shows where. Pillars and walls are no safe place either.
  With nobody to chase it leaves a cave for the surface. Only a closed domain keeps it in or out.
  The untamed Mahoraga only attacks players and their summons (never ordinary mobs) and glows, so it can be seen
  through walls. It does not go away when its summoner dies, logs out or changes dimension, and it is saved with the
  world. The ritual ends when it is defeated, or after 7 minutes 11 seconds: then it leaves and nobody has won. **Taming:** when anyone defeats it, it does not die: it
  kneels to its summoner and goes away. After that the summoner can call it and send it back any time with no cooldown; it follows
  them, attacks whatever attacks them or what they attack, and leaves after 7 minutes 11 seconds. If the
  tamed Mahoraga is killed it can simply be called again. Removing Megumi's power forgets the taming.
- **Rika** (Yuta): a huge pale curse (about 4 blocks tall) with a white shell over the top of her head, two bulging red
  eyes just under it, a distended grin full of big sharp teeth, white tendrils streaming from the back of her head, a
  bony white upper body with bulging ribs that ends in a black shadow tail, and two long lanky arms with long black
  nails. She follows Yuta like a tamed wolf: she trails after him and stops about 3 blocks away on whichever side she
  came from (she does not swing around when he turns), idles and drifts around him, glancing at him or around, floats
  through blocks, and teleports to a random side of him (facing him) if she gets more than about 14 blocks away (22
  while fighting). She stays out for at most 5 minutes. She only
  fights what attacks Yuta (or her) and what Yuta attacks, and she is very fast.
  - **Claw swipes**: quick alternating swipes with both hands.
  - **Grab and throw**: catches a mob (or player) with both hands, lifts it high and hurls it in a high arc (about 19
    blocks, 25 for Full Rika), aimed at another enemy if there is one, otherwise away from Yuta. It takes damage at
    the throw and again on landing or when it hits something, with a shockwave around the impact. She holds one victim
    at a time. Throws are mixed with claw swipes.
  - **Hammer blow**: bosses and creatures too big to grab get a two-handed overhead slam instead.
  - **Roar**: when Yuta is in trouble or many enemies are close, her mouth opens wide and she screams: a shockwave
    that hurts, slows, weakens and blows back everything around her.
  - **Full Rika** (about 6 blocks tall, darker skin with purple glowing cracks): much more damage and health, even
    faster attacks, and a ground smash that hits everything within 10 blocks when several enemies are close.
- **Transfigured Human** (Mahito): a grotesque creature made from a mob. Fights for Mahito for two minutes, then collapses.

## Cursed Guardian (extra, preview only)
- An original hovering curse, about 3.6 blocks tall: wisp tail, round eyeless bone skull, crown of horns, very long
  clawed arms (chains around the left one), ragged shroud. It only floats in place and watches nearby players: no
  fruit and no powers. Preview it with `/summon jjkfruits:cursed_guardian`.

## Shared
### Cursed Energy Infusion (every sorcerer with cursed energy, so not Toji alone)

A shared technique in everybody's cycle (after Reverse Cursed Technique). It is a toggle: press R once to run your
cursed energy through your weapon, press again to stop.

- While on, melee hits with a weapon (swords, axes, spears, tridents, maces and the mod's weapons such as the
  Executioner's Sword, Inverted Spear of Heaven and Playful Cloud) deal **+60% damage and +4 extra**.
- Costs 50 CE to switch on, **40 CE per infused hit**, and 8 CE per second while it is on. It turns off by itself
  when your cursed energy runs out.
- The weapon burns with a cursed energy aura: sparks in your power's colour and dark blue / black cursed flames along
  the blade (everyone nearby sees it). Infused hits burst with soul flames and a dark slash trace.
- Works with Sukuna's four arms: the whole four-arm strike is infused (an off-hand weapon counts for Sukuna).
- Mining tools (pickaxes, shovels, hoes) are not weapons.

### Hand signs
Every domain starts with its sorcerer's own hand sign, held for 1.5 seconds and seen by everyone near. While you form
yours the camera slowly closes in, and it snaps wide when the domain opens. Everyone near sees the domain's name painted across
the screen. You are slow and can use
nothing else meanwhile. Dying, being paralysed or leaving the dimension breaks the sign; it then costs nothing.

### Releasing a domain
Press **V** again while your domain is open to release it: it crumbles from the outside in over about a second (free, with
a flash and a light shake) and everyone trapped is freed. The cast cooldown still applies, at least 10 seconds. A domain
that runs out now crumbles the same way. This works for every domain, including Malevolent Shrine and a borrowed
Unlimited Void.

### Domain perfection (domain clashes)

Casting a domain while standing inside someone else's domain starts a clash. The **more perfect** domain survives
and the other one shatters (both casters get a message, the loser's barrier explodes in its colour and the winner's
energy swallows it). Two domains of equal rank both shatter.
If you own two powers with a domain each and open the second while the first is still up, they clash by rank too: the
higher rank stays, a lower new domain fails, and an equal one replaces the old.

| Rank | Domain | Sorcerer |
| --- | --- | --- |
| 10 | Malevolent Shrine | Sukuna |
| 10 | Unlimited Void | Gojo |
| 8 | Self-Embodiment of Perfection | Mahito |
| 7 | Authentic Mutual Love | Yuta |
| 6 | Coffin of the Iron Mountain | Jogo |
| 5 | Idle Death Gamble | Hakari |
| 5 | Deadly Sentencing | Higuruma |
| 3 | Chimera Shadow Garden (incomplete) | Megumi |

A domain borrowed through Hakari's jackpot keeps its own rank (Unlimited Void is rank 10).

### Hakari's jackpot borrows Limitless and Fuga

When Idle Death Gamble hits the jackpot (4 min 11 s), Hakari also gets **all of Gojo's power** and **Sukuna's Fuga**
for as long as the jackpot lasts ("Jackpot! Limitless and Fuga borrowed"):

- Blue, Red / Max Red, Hollow Purple / 200% Purple, Blink and Float appear in the technique cycle, plus Fuga.
- Infinity on B, the Six Eyes passive (blindfold sight, cheaper techniques) and Unlimited Void: during the jackpot
  V casts Unlimited Void.
- Everything stays free like the rest of the jackpot. When the jackpot ends the borrowed techniques disappear,
  Infinity, Float and Blue switch off, and a borrowed Unlimited Void collapses.
- Only Fuga is borrowed from Sukuna: no other Sukuna techniques, no extra arms, no extra health.
- If Hakari already owns Gojo's (or Sukuna's) power, nothing changes for it.
- The HUD shows one small coloured pip per power; borrowed powers blink with a gold rim.

### Techniques that now fire without a target

These attacks no longer refuse to work when nothing is in the crosshair. They go off at the looked-at block, or at the maximum-range point in the look direction, with full visuals and sound and their area effect.

- **Kashimo, Lightning Strike:** with no entity in the crosshair the bolt strikes the looked-at block (or the ground under the point 30 blocks away) and hits everything within 3 blocks of the impact, with a scorched ring and sparks.
- **Kashimo, Chain Lightning:** with no target the arc (now a jagged, crackling line) runs into the looked-at block or ends in the air at 30 blocks. Anything within 5 blocks of that point is caught and the chain continues from it.
- **Jogo, Volcano / Meteor (sneak):** with no block in the crosshair the eruption or meteor lands on the ground below the point at 25 blocks. Over a bottomless void a Volcano still erupts in the air (damage and fire, no blocks changed).
- **Hakari, Shutter Doors:** the two shutters close in and slam shut on the spot you look at (range 16): the entity, the looked-at block, or the point at max range. Everything between them takes 14 damage and Slowness. It still slams when nothing is there.
- **Higuruma, Gavel:** range 10 (was 6). With no entity it smashes the looked-at block or the max-range point: debris of the block, dust rings and a shockwave. Everything within 2.5 blocks takes damage (16 to the main target, 10 to the rest).
- **Yuta, Copy:** still needs someone to copy, but now has aim assist (the nearest player, Blaze, Creeper or Enderman within 8 blocks and about 30 degrees of your view is picked) and a clear message plus a fizzle effect when there is nobody.
- **Yuta, Reverse Cursed Technique: Output:** with nobody in the crosshair he mends himself (now with a message and a healing ring).
- **Choso:** Piercing Blood, Supernova, Slicing Exorcism, Flowing Red Scale and Blood Edge already needed no target. The beam now splashes blood where it ends (block or max range).
- **Megumi, Mahito:** nothing required a target already (summons, Shadow Sink / Storage, touch, blade arms, Soul Isomer, true form).

**Steady camera:** with any power your field of view only widens for a normal sprint, as in vanilla. It no longer widens further when you get faster (Toji, Todo, Speed effects) or fly; drawing a bow still zooms in.

Reverse Cursed Technique (heals **all** your health, clears bad effects) · Black Flash (7% chance on a melee hit:
×2.5 damage) · Domain Clash (open a domain inside another domain's reach: the more perfect one wins, see above). Blocks are always
restored when a domain ends.

Block destruction by techniques (Blue, Purple, World Cutting Slash, Fuga's explosion and fire) follows the `mob_griefing` game rule:
turn it off to protect builds.
