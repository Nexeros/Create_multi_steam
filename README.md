<p align="center">
  <img src="docs/logo.png" alt="Create: Multi-Steam Logo" width="200"/>
</p>

<h1 align="center">Create: Multi-Steam</h1>

<p align="center">
  <em>Power a single Create Powered Shaft with multiple Steam Engines — boxer, V-engine, T, or 4-way radial layouts with full Stress Unit summation.</em>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=for-the-badge" alt="Minecraft 1.21.1"/>
  <img src="https://img.shields.io/badge/NeoForge-21.1%2B-E06D3B?style=for-the-badge" alt="NeoForge 21.1+"/>
  <img src="https://img.shields.io/badge/Create-6.x-C79D45?style=for-the-badge" alt="Create 6.x"/>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-3B82F6?style=for-the-badge" alt="MIT License"/></a>
</p>

---

## Overview & Features

In vanilla **Create**, each `PoweredShaftBlockEntity` only tracks a single `enginePos` slot—blocking a second Steam Engine from connecting to the same shaft. **Create: Multi-Steam** removes that single-slot restriction cleanly so you can build compact, realistic multi-cylinder steam engines around one shared shaft.

- **2 to 4 Steam Engines per Shaft:** Build **180° boxer (opposed)**, **90° V-engine**, **3-way T**, or **4-way radial/cross** layouts on either a **horizontal** or **vertical** shaft.
- **Exact Stress Unit (SU) Summation:** Automatically sums Stress Units across every attached engine—even with mixed boiler heat levels, efficiencies, and engine speeds (`16,384 SU` × 4 full engines = **`65,536 SU`** at **`64 RPM`**).
- **Auto-Aligned Rotation:** Opposing and perpendicular engines automatically sync rotation direction when attached so pistons animate smoothly together, while still letting you reverse the entire assembly with a Wrench or direction scroll box.
- **Pure Mixin-Based:** Adds **zero** new blocks, items, recipes, or custom 3D models.
- **World-Safe & Drop-In:** Saves multi-engine state in `MultiSteamEngines` NBT with graceful fallback for legacy single-engine saves. You can safely add or remove the mod from existing worlds, and breaking one engine subtracts only its SU while leaving the remaining engines running.

| Full-Power Engines (`efficiency = 1.0`) | Typical Layout | Shaft Speed | Total Stress Capacity |
| :---: | :---: | :---: | :---: |
| **1 Engine** | Single (Vanilla) | `64 RPM` | `16,384 SU` |
| **2 Engines** | 180° Boxer / 90° V-Engine | `64 RPM` | `32,768 SU` |
| **3 Engines** | 3-Way T-Engine | `64 RPM` | `49,152 SU` |
| **4 Engines** | 4-Way Radial / Cross | `64 RPM` | `65,536 SU` |

> **Tip:** In vanilla Create, a single `SteamEngine` block is hard-capped at `16,384 SU` (`efficiency` clamped to `0..1`), even if a Level-2+ boiler's own tooltip displays a higher *potential* capacity (`32,768 su via 1 engine`). To extract `32,768 SU` from two Level-2 boilers, attach 1 engine per boiler (`16,384 + 16,384`); to extract all `65,536 SU`, attach 2 engines to each boiler (4 engines total onto the shared shaft).

---

## Requirements

- **Minecraft:** `1.21.1`
- **NeoForge:** `21.1+` (built against `21.1.268`)
- **Create:** `6.0.x` (`[6.0.0,7.0.0)`, built against `6.0.11-346`)

---

## Installation

1. Download the latest `create_multi_steam-*.jar` from [**GitHub Releases**](https://github.com/Nexeros/Create_multi_steam/releases) (or CurseForge / Modrinth).
2. Make sure **NeoForge `21.1+`** for Minecraft `1.21.1` and **Create `6.0.x`** are installed.
3. Add the JAR to your mods folder:
   - **CurseForge App / Modrinth App / Prism Launcher:** Open your `1.21.1` NeoForge instance's **Mods** view (or **Open Folder → `mods/`**) and drop `create_multi_steam-1.0.0.jar` in alongside Create.
   - **Manual (`mods/` folder):** Copy `create_multi_steam-1.0.0.jar` into `.minecraft/mods/` (client and/or dedicated server).

---

## Known Visual Note

When 2 or more Steam Engines share the exact same `PoweredShaft` block, Create's per-engine connecting rods (`ENGINE_CONNECTOR` / linkage arms) may slightly overlap or z-fight right at the shaft center. This is purely cosmetic and has **zero impact** on kinetics, rotation synchronization, or Stress Unit math.

---

## Building from Source

Requires **JDK 21** (full JDK with `javac`, not just a JRE).

```bash
git clone https://github.com/Nexeros/Create_multi_steam.git
cd Create_multi_steam
./gradlew build
```

*(On Windows, run `.\gradlew.bat build`.)*

The compiled mod JAR is output to:

```text
build/libs/create_multi_steam-1.0.0.jar
```

Want to learn how every Mixin, NBT tag, and Stress Unit calculation works line by line? Check out the beginner-friendly [**`TUTORIAL.md`**](TUTORIAL.md) walkthrough!

---

## License & Credits

- **License:** [MIT License](LICENSE) — Copyright (c) 2026 Nexeros
- **Credits:**
  - Built for [**Create**](https://github.com/Creators-of-Create/Create) by the **Creators of Create** (including **Ponder** and **Flywheel**).
  - Powered by [**NeoForge**](https://neoforged.net/) and the **NeoForged** team.
