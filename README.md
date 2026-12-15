# Reality Tear

A Fabric mod for **Minecraft 1.21.11** (single-player survival). Needs **Fabric API**.

> A tear in reality opens in front of you, and snaps shut before you can go through.
> Now you have to figure out how that even happened, and how to make it happen again.

## How to install
1. Open the **Releases** page of this repo (the `latest` release) and download `reality-tear-1.0.0.jar`.
2. Put it in your `.minecraft/mods` folder, next to Fabric API.

## The story (spoilers!)
1. **The Tear.** After about two in-game days of normal play, a tear in reality rips open in front of you
   (cutscene: glitching screen, sparks, floating chunks of ground, another world on the other side).
   When you get close, it **snaps shut** in a white flash and a shockwave. It leaves a **Reality Scar**,
   cracked **Fractured Stone** and **Rift Shards**.
2. **Rift residue.** Right-click residue items to **study** them and have a **vision** (story + what to do next):
   - Rift Shard → "The Window"
   - Bottled Static (Glass Bottle on the Reality Scar, it recharges over time) → "The Knocking"
   - Fracture Dust (mine Fractured Stone) → "The Stitching"
   - Resonant Shard (crafted) → "The Frequency"
3. **How it happened.** Use a **Seam Lens** near the Reality Scar to watch a replay of the tear: lightning,
   the seam splitting, and a dark figure on the other side that looks just like you.
4. **Rebuild it.** Place a **Rift Anchor** within 16 blocks of the Scar, put **4 Seam Pylons** within 6 blocks of it,
   and use a **Tear Key** on the Anchor. Ritual cutscene: pylons light up, beams, lightning, the sky dims,
   and the tear is ripped open for good.
5. **The Fracture.** Walk into the tear. A new dimension of broken floating islands, upside-down trees and
   stolen bits of the Overworld. Take the **4 Seam Cores** from the outer islands (guardians appear!).
   Falling into the void just throws you back to the arrival island.
6. **Escape.** Put all four cores into the **Seam Heart** in the middle. Ending cutscene and credits.

## Recipes
| Item | Recipe |
|---|---|
| Resonant Shard ×2 | Rift Shard in the middle, 4 Amethyst Shards on the sides, 4 Fracture Dust in the corners |
| Seam Lens | top row: Resonant Shard, Spyglass, Resonant Shard; middle: Bottled Static |
| Rift Anchor | Crying Obsidian in the corners, Resonant Shards top and bottom middle, Ender Eyes left/right, Diamond Block center |
| Seam Pylon | Resonant Shard on top, Obsidian + End Rod + Obsidian, then 3 Obsidian |
| Tear Key | Gold Ingots in the corners, Bottled Static top/bottom, Resonant Shards left/right, Rift Shard center |

## Commands
- `/realitytear status` – how far along you are
- `/realitytear trigger` *(cheats)* – make the tear happen right now
- `/realitytear fracture` / `/realitytear home` *(cheats)* – jump to / from the Fracture
- `/realitytear reset` *(cheats)* – start the story over

## Building
GitHub Actions builds the jar on every push to `main` and puts it on the `latest` release.
It also runs the game, plays through the whole story and saves screenshots to the `fx-test` branch.
