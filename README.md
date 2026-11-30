# Core (Paper plugin)

Mythic weapons, power ranks, and gems for a custom SMP.
Works for Java (keyboard or controller) and Bedrock (touch/controller) players through Geyser + Floodgate.

## Build (no PC needed)
1. Make a GitHub repo, upload this whole folder (keep `.github/workflows/build.yml`).
2. Repo -> Actions -> "Build plugin" -> open the latest run -> download the `Core` artifact (contains `Core.jar`).
   Or locally: `mvn package` -> `target/Core.jar`.

## Install
- Paper 1.21.4+ (built against 1.21.4 API). Drop the jar in `plugins/`.
- For Bedrock players: install Geyser + Floodgate on the same server (optional for the plugin itself).

## What's in it
- **48 mythics + 8 admin items** ported from BoogieX Mythics v7: unbreakable, max-enchanted, same abilities.
  They only spawn inside vanilla structure chests (dungeons, temples, mineshafts...). No world border.
- **Power ranks** (Strength-SMP style): kill players = +power, rank up for passive buffs, rank in chat + tab.
- **Gems** (Bliss-SMP style): random soulbound gem on first join, energy 0-5, passives + right-click ability.

## Controls (same on every platform)
- Use Item (right-click / LT): wands, staffs, compass, gem ability
- Attack: on-hit mythics
No F-key / scroll-wheel features, so controller + touch players aren't left out.

## Commands (admin = op or `core.admin`)
- `/mythic give <id> [player]`, `/mythic giveall [player]` (shulker boxes, no admin gear), `/mythic giveadmin [player]`, `/mythic list`
- `/gem` (info), `/gem set <player> <type>`, `/gem energy <player> <0-5>`
- `/power [player]`, `/power set|add <player> <n>`
- `/core reload`

Everything is tweakable in `plugins/Core/config.yml`.
