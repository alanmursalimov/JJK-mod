# Jujutsu Cursed Fruits (MC 26.1.2 / NeoForge 26.1.2.130)
Install `jjkfruits-1.0.0.jar` on the **server and every client**. It works alongside the Elytra Slot mod.

## The fruits (not craftable, not in creative, not obtainable with commands, hidden from JEI)
- Powers come **only** from eating a fruit. There are no admin commands any more.
- **`/removepowers`** removes all of **your own** powers; `/removepowers <fruit>` (e.g. `/removepowers gojo`, tab
  completes the ones you have) removes just one. It never affects other players. The fruit is freed, so a new one can
  be born again from a chest.
- Each fruit is **unique**: only one copy of each can exist in the world, and only one person can ever eat it.
  Any extra copy crumbles to dust as soon as it lands in someone's inventory. If the one copy is destroyed
  (lava, the void, despawning), a new one can appear again.
- **How to get them:** throw a normal chest into **water** and it turns into Gojo's fruit; throw a chest into
  **lava** and it turns into Sukuna's fruit. Every other fruit: throw a chest into water **together with that
  character's catalyst item** (note block = Todo, clock = Nanami, bone = Megumi, diamond = Yuta, gold ingot = Hakari,
  book = Higuruma, magma cream = Jogo, lightning rod = Kashimo, redstone = Choso, honey bottle = Inumaki,
  iron chain = Toji, soul sand = Mahito). The chest and one catalyst are used up. This only works while that fruit doesn't exist yet and nobody has its
  power; otherwise the chest stays a chest (and burns in lava). The fruits can't burn in lava.
- A fruit made any other way (`/give`, creative tricks) crumbles to dust right away, and the fruits don't show up
  in command suggestions.
- One player can eat several fruits (all their techniques are in the cycle; V opens the domain of the fruit whose
  technique is selected). One player can eat both Gojo's and Sukuna's. That gives a **new form**: Sukuna's body (taller, four arms) with white hair and Gojo's blue eyes.
- Sukuna's fruit first takes you into your mindscape to beat Sukuna's shadow (220 HP boss). If you lose you don't die:
  you come back and the fruit drops so you can try again. Nobody else can eat it while your trial runs.
- Blindfold: craft 3 wool (any colour) across the middle row.

## Controls (change them in Controls > Cursed Techniques)
R = use technique · H = next technique · G = previous technique · V = Domain Expansion · B = Infinity on/off
The cursed energy bar and the selected technique are at the bottom right of the screen.
Max cursed energy: 5000 (regenerates 60 per second).

## Gojo (blue)
- **Lapse: Blue**: press R to send it out, press R again to let it collapse. While it's out it follows your
  crosshair: pulls mobs in, rips blocks out (they drop as items when it collapses; obsidian and bedrock stay).
  Drains energy while it's out. Sneak when starting it for Maximum Output (bigger, drains more).
- **Reversal: Red**: huge knockback, never breaks blocks. Sneak for **Maximum Output**: a 1-second charge, then a
  bigger, faster orb with double the blast radius, damage and knockback.
- **Hollow Purple**: 50 armour-piercing damage, erases blocks.
- **Hollow Purple 200%** (sneak while casting): needs a **full** cursed energy bar and takes all of it. It kills
  anything it touches in one hit and flies **1000 blocks** (it loads the chunks in front of it as it goes).
  The price: every other active technique stops (Infinity, Float, Blue, Domain Amplification, your domain), and your
  cursed energy stays at 0 until 5 seconds after it is fired. Then it recharges normally.
- **Infinity**: blocks hits. Drains cursed energy while on: a full bar lasts 45 seconds.
- **Float**: fly for 10 seconds, free, then a 30-second cooldown (ending it early also starts the cooldown).
- Blink (teleport) · Six Eyes (techniques cost 25% less; with the blindfold: night vision and see
  everything through walls).
- **Unlimited Void** (domain): victims are frozen and slowly overloaded. An Ender Pearl escapes to a random spot
  inside, left at 2 hearts.

## Sukuna (red)
- 60 HP (survives one normal Purple from full health, but not the 200% one), jumps 2 blocks high, looks taller but keeps a normal hitbox
  (fits through doors), upper arms angled outwards.
- **Four arms**: 2 extra slots for the lower arms. With swords/axes/spears/tridents/maces in the main hand, the
  off hand and the lower arms, **all of them hit with one click**. Pickaxes and other tools in the spare hands do nothing.
- **Dismantle · Cleave · Spiderweb**: no cooldown.
- **Fuga**: a massive explosion and a firestorm that sets everything around it alight (never hurts you).
- **World Cutting Slash**: goes through Infinity and cuts a thin plane through every block in its path
  (40 blocks long, 14 wide; even obsidian, but not bedrock or chests). Domain Amplification.
- **Malevolent Shrine** (domain): an **open** domain with no barrier. The shrine appears around you and its slashes
  hit every living thing within **200 blocks**, except on the shrine platform. Knockback grows near the shrine,
  but every 100 ticks a 2-second lull, announced by a bell, lets you reach it.

## Aoi Todo (gold, Boogie Woogie)
- **How to get the fruit:** throw a chest into water together with a **note block**. Chests in water still give Gojo's
  fruit when no note block is thrown with them.
- **Passive:** while you hold his power you are stronger and tougher: +4 attack damage, +20% movement speed and
  +4 max health (2 extra hearts).
- **Every technique** starts with a loud clap and a white burst at your hands.
- **Boogie Woogie:** swap places with whatever you look at (range 40): a mob, a player, a dropped item, an arrow or
  other projectile, an armour stand. Each of you keeps your own facing and velocity. Cheap and quick (0.5 s cooldown).
- **Feint Clap:** a clap that makes mobs which are targeting you lose you for 2 seconds (within 16 blocks). Players
  close by get a brief flicker of nausea.
- **Swap Others:** first use marks the thing you look at (it glows). Look at a second thing and use again to swap the
  marked one with it. A mark fades after 20 seconds, and using it on the marked thing itself does nothing.

## Kento Nanami (yellow, Ratio Technique)
- **How to get the fruit:** throw a chest into water together with a **clock**.
- **Ratio (passive):** while you hold his power, every third melee hit on the same target is a **7:3 weak point**:
  double damage, a yellow line drawn across the target and a crit sound. Switch target or wait about 10 seconds
  without hitting and the count starts again.
- **Collapse:** punch the surface you look at (range 6). A 5x5x2 slab of blocks there breaks apart into flying debris
  and hits everything in front of the wall. Blocks that are unbreakable, or protected by a domain or the mob griefing
  rule, stay as they are. Blocks with inventories are not touched.
- **Overtime (toggle):** only switchable on after 6 pm (in the evening and at night). While it is on you get
  Strength II, Speed I and extra cursed energy regeneration (about 7 per tick in total). It turns itself off at
  sunrise. Before 6 pm the attempt is refused with "Not overtime yet".
- **Machete Slash:** a short, strong slash in a 4-block cone in front of you. The nearest target always takes a
  weak-point crit.

### Megumi Fushiguro: Ten Shadows

**How the fruit is born:** throw a chest and a **bone** into water together. The shadow fruit appears.

**Techniques** (cycle with H / G, use with R):

- **Ten Shadows: Divine Dogs**: toggle. Summons the white and black Divine Dogs that hunt your target.
- **Ten Shadows: Nue**: toggle. Summons Nue, a bird you can ride to fly; it shocks enemies below.
- **Ten Shadows: Toad**: toggle. The Toad's tongue grabs your target and pulls it to you.
- **Ten Shadows: Max Elephant**: toggle. A heavy elephant that floods the area with a water blast.
- **Ten Shadows: Round Deer**: toggle. Heals you and nearby allies over time.
- **Eight-Handled Sword Divergent Sila Divine General Mahoraga**: sneak and use to perform the ritual. Very expensive, 10 minute cooldown. Mahoraga adapts to the damage that hits it.
- **Shadow Sink**: dive into your shadow for 4 seconds (invisible, Speed III, no fall damage), then jump out.
- **Shadow Storage**: opens your ender chest.
- **Domain: Chimera Shadow Garden** (V): a closed domain with a floor of shadow liquid. Enemies sink (Slowness III) and every 3 seconds a shadow hand grabs one of them. You get Speed II, and your Ten Shadows shikigami cost no cursed energy inside.

Shikigami are toggles: use once to summon, use again to send them back. The HUD shows which ones are out.

### Yuta Okkotsu: Copy and Rika

**How the fruit is born:** throw a chest and a **diamond** into water together. The white fruit appears.

**Techniques** (cycle with H / G, use with R):

- **Copy**: look at a player (range 8) to copy one of their techniques at random, or look at a Blaze (Fireball), a Creeper (Explosion) or an Enderman (Teleport). The copied technique is remembered.
- **Mimicry**: uses the technique you copied. It costs what that technique costs. Some Gojo or Sukuna techniques may not work through Mimicry and say so.
- **Rika: Queen of Curses**: toggle. Calls Rika to fight beside you. Sneak while using it for **Full Manifestation**: Rika becomes huge and stronger for at most 5 minutes, then goes back. Full Manifestation has a 10 minute cooldown after it ends.
- **Pure Love Beam**: only while Rika is out. A huge line of cursed energy, 60 blocks long, that hits everything on its path and cuts through blocks near it. Costs half of your whole energy bar.
- **Reverse Cursed Technique: Output**: heals the player or mob you look at (range 10) fully and clears their bad effects. Yuta can heal others.
- **Domain: Authentic Mutual Love** (V): a closed domain covered with swords. Every 2 seconds one sword fires at a random enemy: 12 domain damage, with a beam in the colour of the technique you copied.

### Kinji Hakari (Idle Death Gamble)

**How the fruit is born:** throw a chest and a **Gold Ingot** into water together.

**Techniques**
- **Domain Expansion: Idle Death Gamble** (V): a closed pachinko hall. Everyone inside is lit up and a little
  nauseous, but nobody gets hurt. Every 12 seconds a slot roll plays: three reels tick through 1 to 7 and stop.
  Three equal numbers is the **jackpot** (1 in 4), and two equal numbers sometimes shows a "RIICHI!" tease first.
- **Jackpot** (4 min 11 s): every technique costs 0 cursed energy, your energy stays full and you get
  Regeneration V. A hit that would kill you heals you to full instead. The hall closes when it starts; the timer
  shows in the overlay.
- **Rough Energy** (R): a fast barrage of 8 pachinko balls along your crosshair, 3 damage and knockback each.
- **Shutter Doors** (R): two steel shutters slam onto the target you look at (range 12): 14 damage and Slowness
  for 3 seconds.

### Hiromi Higuruma (Deadly Sentencing)

**How the fruit is born:** throw a chest and a **Book** into water together.

**Techniques**
- **Domain Expansion: Deadly Sentencing** (V): a courtroom. The Judgeman picks the nearest person inside, reads the
  charge and gives a verdict. Nobody is hurt. Guilty means someone who has killed (a player with player or mob
  kills, or any hostile mob):
  - a **player** has all cursed techniques sealed for 2 minutes and drops what they hold in their main hand;
  - a **mob** is Weakened and Slowed for 60 seconds;
  - you receive the **Executioner's Sword** for 60 seconds. One hit on a guilty target kills it, then the sword
    crumbles. Not guilty ends the court at once.
- **Gavel** (R): a giant gavel smashes the entity you look at (range 6): 16 damage and a hard push down.
- **Gavel Growth** (R): for 10 seconds your gavel grows: +2 melee reach and +6 melee damage.

### Jogo: Disaster Flames

**How the fruit is born:** throw a chest and a **Magma Cream** into water together. The Strange Molten Fruit appears.

**Passive:** while you hold Jogo's power you take no fire or lava damage.

**Techniques**
- **Ember Insects** (R): six small fire insects that hunt the nearest enemy within 20 blocks and burst on contact (6 damage and set on fire, no block damage).
- **Volcano** (R): the ground under your crosshair (25 blocks) cracks for a second, then erupts. A ring of magma and a lava column rise up, launching everything above it with 18 fire damage. The changed blocks go back to normal after 5 seconds.
- **Maximum: Meteor** (sneak + Volcano): a molten ball falls from 40 blocks up over three seconds, then explodes with a radius of 8 (50 damage at the centre, fire, and it breaks blocks when mobGriefing allows). Big cost, 60 second cooldown.
- **Fire Breath** (R): a flamethrower cone six blocks long, sustained for two seconds.
- **Coffin of the Iron Mountain** (V, domain): a closed domain shaped like the inside of a volcano, with black stone walls, basalt and magma floor and lava falling from the rim. Everyone trapped burns for 3 domain damage per second, and fire resistance does not stop it.

### Hajime Kashimo: Mythical Beast Amber

**How the fruit is born:** throw a chest and a **Lightning Rod** into water together. The Strange Sparking Fruit appears.

**Passive: Charge.** Each of Kashimo's melee hits charges the target with electricity. His next lightning technique on a charged target deals double damage.

**Techniques**
- **Lightning Strike** (R): a bolt on the entity you look at (30 blocks), 14 damage. The bolt is a visual effect only, so Kashimo is never hurt by his own lightning.
- **Chain Lightning** (R): an electric arc from your hand to the target that jumps to up to four more nearby enemies, 10 damage each.
- **Mythical Beast Amber** (R, sneak to confirm): for 60 seconds you become lightning. You get Speed III, Jump Boost and Resistance II, a blue electric aura, dashes when you jump in the air, and your melee hits call lightning down on the target. When it ends your body breaks: Weakness III, Slowness III and Mining Fatigue for 60 seconds, your energy drops to zero, and Amber goes on cooldown for 20 minutes.

### Choso: Blood Manipulation

Choso does not spend cursed energy. Every technique is paid in **blood**, which is taken straight from his health. A technique is refused when it would leave him below two hearts.

- **Piercing Blood** (R): an instant compressed blood beam, 50 blocks long. It pierces up to five living things (22 damage each) and stops at solid blocks. Costs 3 hearts.
  - **Convergence** (sneak, then R): charge for one second longer, then a 35-damage beam per target. Costs 4 hearts.
- **Supernova**: eight blood orbs circle Choso and then burst outward. Each orb explodes on the first living thing it hits for 8 damage. Costs 2 hearts.
- **Slicing Exorcism**: a spinning blood disk flies 20 blocks forward and comes back like a boomerang, cutting everything it passes for 10 damage. Costs 1.5 hearts.
- **Flowing Red Scale** (toggle): Strength II, Speed II and Haste II while it is on. It drains 1 health every 3 seconds.
- **Blood Edge**: hardens the blood on his hand. The next melee hit within 5 seconds deals +10 damage and gives Wither I for 3 seconds. Costs 1 heart.

Passive: Choso's body makes blood fast. While he is out of combat, he regenerates 1 health every 2 seconds, and he is immune to Poison.

**How the fruit is born:** throw a chest and a redstone into water together.

### Toge Inumaki: Cursed Speech

Inumaki speaks his commands. Each one is shown as a chat line in his colour, as a title on the screen of every player it hits, and with a megaphone-like sound. It hits every living thing in a 60 degree cone in front of him, up to 20 blocks away (he is never hit by his own words).

Every command builds **throat strain** (shown as a percentage in the overlay). Strain eases slowly over time. A honey bottle (throat syrup) clears 50 strain. At 100 strain he coughs blood (6 damage) and cannot speak for 30 seconds. Players and bosses cost double strain and are affected for half the duration.

- **Don't move!**: the targets are frozen for 3 seconds. Mobs lose their AI for the time.
- **Blast away!**: a huge knockback away from Inumaki.
- **Crush!**: 15 damage and a slam toward the ground.
- **Sleep!**: Blindness and Slowness for 6 seconds. Mobs stop attacking.
- **Run away!**: mobs flee from Inumaki for 8 seconds. Players are pushed back and get Speed II.
- **Explode!**: a small blast at each target (no block damage), 10 damage. The most strain of all.

**How the fruit is born:** throw a chest and a honey bottle into water together.

## Toji Fushiguro (Heavenly Restriction)

Toji has no cursed energy at all. His techniques cost nothing; his power is his body.

**How the fruit is born:** throw a chest and an iron chain into water together.

**Passive, Heavenly Restriction:** +10 max health, +6 attack damage, +35% movement speed, +1 step height,
higher jumps, half fall damage. Slowness and Weakness from techniques can't touch him.

**Techniques** (cycle with H / G, use with R):
- **Inverted Spear of Heaven**: summons the spear into your main hand (from the Weapon Worm if it is stored there).
  Use again to stow it. Its hits cancel Infinity and switch off the victim's active toggles.
- **Playful Cloud**: summons a three-section staff. Hits deal extra damage and launch the target far back.
- **Weapon Worm**: opens a personal nine-slot storage that stays with you, even through death.
- **Heavenly Dash**: a lightning lunge of 12 blocks in the direction you face. Everything on the way is hit.

## Mahito (Idle Transfiguration)

Mahito reshapes souls. Nothing is safe from his touch, except those who carry the Sukuna fruit: Sukuna protects their soul.

**How the fruit is born:** throw a chest and soul sand into water together.

**Techniques** (cycle with H / G, use with R):
- **Idle Transfiguration**: primes your hand for 5 seconds. Your next melee hit reshapes the victim's soul for 20 damage
  that ignores armor. A common mob of up to 30 max health is turned into a transfigured human that fights for you.
- **Self-Transfiguration: Blade Arms** (toggle): your arms become blades, +8 attack damage and a longer reach.
  They drain cursed energy while they are out.
- **Polymorphic Soul Isomer**: throws a ball of compressed transfigured souls that bursts into four fragments.
- **Instant Spirit Body of Distorted Killing**: the true form for 30 seconds: Resistance III, Strength III, Speed II.
  Everything done to Mahito heals him a little. Long cooldown (8 minutes).
- **Self-Embodiment of Perfection** (domain, V): a closed hall of flesh and hands. Everyone inside is touched every
  second for soul damage that ignores armor.

## Summons (shikigami, Rika, transfigured humans)

Everything that fights beside a sorcerer is a *summon*. All of them follow their owner, defend him (they go for whatever
hurt him or whatever he hits), never attack him or his other summons, never drop loot or XP and leave in a puff of
shadow when they are dismissed, when the owner dies, logs out or changes dimension. Only one of each kind can be out
at a time. Summons are not saved: they are gone after a restart.

- **Divine Dogs** (Megumi): a white and a black shadow dog. Fast pack hunters: they circle the target on opposite sides
  and take turns leaping in. If one dies, the survivor inherits its power (stronger, faster, tougher).
- **Nue** (Megumi): a huge bird of lightning. Right-click it to ride it: look to steer, jump to climb, look down and move
  forward to dive, sneak to get off (a short slow fall protects you). Without a rider it hovers over the target,
  dive-bombs it and shocks everything around the impact (damage + Slowness).
- **Toad** (Megumi): shoots its tongue at the target (up to 12 blocks) and yanks it to you. When you are nearly dead it
  hops away from the danger and pulls you out.
- **Max Elephant** (Megumi): huge, slow and extremely tanky. Sprays a water torrent from its trunk (damage, knockback,
  puts out fires) and drops its weight on enemies (stomp and leap shockwave).
- **Round Deer** (Megumi): never fights. Heals you and your summons with green pulses and cleanses harmful effects.
- **Mahoraga** (Megumi): the Eight-Handled Sword Divergent Sila Divine General is an exorcism: it is hostile to
  everyone, **you included**. It has a boss bar, about 400 health, a telegraphed Sword of Extermination (2.5x damage to the undead) and a leap. **Adaptation:** every kind of damage that hits it (a damage type,
  projectiles, explosions, fire, each cursed technique) turns the wheel on its head; after three turns that kind of
  damage does nothing at all. Against someone whose defence blocks its blows (Gojo's Infinity) it adapts its own blade
  so it cuts through. When it is low on health it falls back and regenerates while the wheel catches up. It disappears
  when it kills its summoner or is killed; its adaptations die with it.
- **Rika** (Yuta): floats beside Yuta, grabs enemies and slams them into the ground, roars to blow everything back.
  **Full Rika** is bigger, much stronger and smashes the whole ground around her.
- **Transfigured Human** (Mahito): a grotesque creature made from a mob. Fights for Mahito for two minutes, then collapses.

## Shared
Reverse Cursed Technique (heals **all** your health, clears bad effects) · Black Flash (7% chance on a melee hit:
×2.5 damage) · Domain Clash (open a domain inside another domain's reach and both shatter). Blocks are always
restored when a domain ends.

Block destruction by techniques (Blue, Purple, World Cutting Slash, Fuga's explosion and fire) follows the `mob_griefing` game rule:
turn it off to protect builds.
