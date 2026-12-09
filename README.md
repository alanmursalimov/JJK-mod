# Jujutsu Cursed Fruits (MC 26.1.2 / NeoForge 26.1.2.130)
Install `jjkfruits-1.0.0.jar` on the **server and every client**. It works alongside the Elytra Slot mod.

## The fruits (not craftable, not in creative, not obtainable with commands, hidden from JEI)
- Powers come **only** from eating a fruit. There are no admin commands any more.
- Each fruit is **unique**: only one copy of each can exist in the world, and only one person can ever eat it.
  Any extra copy crumbles to dust as soon as it lands in someone's inventory. If the one copy is destroyed
  (lava, the void, despawning), a new one can appear again.
- **How to get them:** throw a normal chest into **water** and it turns into Gojo's fruit; throw a chest into
  **lava** and it turns into Sukuna's fruit. This only works while that fruit doesn't exist yet and nobody has its
  power; otherwise the chest stays a chest (and burns in lava). The fruits can't burn in lava.
- A fruit made any other way (`/give`, creative tricks) crumbles to dust right away, and the fruits don't show up
  in command suggestions.
- One player can eat both. That gives a **new form**: Sukuna's body (taller, four arms) with white hair and Gojo's blue eyes.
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

## Yuta (work in progress)
- **Cursed Guardian**: Yuta's guardian curse, about 3.6 blocks tall. It hovers on a wisp tail, has a cracked bone mask with
  one glowing eye, a crown of horns, very long clawed arms (chains around the left one) and a ragged shroud.
  For now it only has its model: it floats in place and watches nearby players. Preview it with
  `/summon jjkfruits:cursed_guardian`. Its fruit, the summon and its powers come later.

## Shared
Reverse Cursed Technique (heals **all** your health, clears bad effects) · Black Flash (7% chance on a melee hit:
×2.5 damage) · Domain Clash (open a domain inside another domain's reach and both shatter). Blocks are always
restored when a domain ends.

Block destruction by techniques (Blue, Purple, World Cutting Slash, Fuga's explosion and fire) follows the `mob_griefing` game rule:
turn it off to protect builds.
