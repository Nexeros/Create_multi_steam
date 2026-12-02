# Building **Create: Multi-Steam** — A Complete Beginner's Guide to NeoForge + Create Mixins

Welcome! If you have **never written a Minecraft mod before**, you are in the exact right place.

This guide walks you through every single piece of **Create: Multi-Steam** (`create_multi_steam`), a real **Minecraft 1.21.1 (NeoForge)** addon for **Create 6.0.11-346** that lets up to **four Steam Engines** attach to and power the **exact same Shaft**—allowing **180° boxer engines**, **90° V-engines**, **3-way T-engines**, and **4-way radial engines**.

We won't skip steps, and we won't throw scary words at you without explaining what they mean in plain English first.

---

## Table of Contents

1. [What We Built & How It Works (The 30-Second Version)](#1-what-we-built--how-it-works-the-30-second-version)
2. [Prerequisites & Environment Setup](#2-prerequisites--environment-setup)
3. [Project Anatomy (Every File Explained)](#3-project-anatomy-every-file-explained)
4. [How to Spy on Create's Code](#4-how-to-spy-on-creates-code)
5. [Code Walkthrough (Line by Line)](#5-code-walkthrough-line-by-line)
6. [How to Compile & Install](#6-how-to-compile--install)
7. [Troubleshooting (Top 5 Beginner Pitfalls)](#7-troubleshooting-top-5-beginner-pitfalls)

---

## 1. What We Built & How It Works (The 30-Second Version)

Before touching any code, let's translate the core mod-making vocabulary into plain English:

- **NeoForge**: The mod loader. Think of vanilla Minecraft as a TV with no HDMI ports, and NeoForge as the smart hub plugged into it so mods can safely attach features without tearing Minecraft's files apart.
- **Bytecode**: The compact, machine-friendly instructions inside compiled `.class` files that Java actually runs. Think of `.java` source code as sheet music written for humans, and **bytecode** as the punch-card holes fed into a player piano.
- **Mixin**: A surgical patching tool for Java mods. Suppose Create is a published cookbook. Copying Create's cookbook, scribbling edits inside, and sharing the whole book would break compatibility with updates and violate Create's license. Instead, a **Mixin** lets us stick **clear sticky-note corrections** onto specific pages of Create's cookbook *in memory* right as Minecraft boots up. Create's `.jar` stays untouched!
- **Stress Units (SU) & RPM**: In Create, **RPM** (Revolutions Per Minute) is *how fast* a shaft spins, and **SU** (Stress Units) is *how much muscle* (capacity) the shaft network has to drive machines without overstressing. One fully heated Create Steam Engine produces **16,384 SU at 64 RPM**.
- **Client vs. Server**: Even in singleplayer, Minecraft runs two separate halves:
  - **Server** (the referee): Tracks block positions, boiler heat, SU math, and saves your world to disk.
  - **Client** (the camera & speakers): Draws animated pistons, spawns steam puff particles, and plays hissing sounds.
- **NBT (Named Binary Tag)**: Minecraft's save-file format—basically labeled shoeboxes (`CompoundTag`, `ListTag`, integers, floats, strings) stored on disk so blocks remember their state when you log out and back in.

### Why Vanilla Create Blocks 2+ Steam Engines on One Shaft

When you place a Steam Engine in Create `6.0.11-346`, the engine looks two blocks straight ahead and turns a regular `ShaftBlock` into a special `PoweredShaftBlock` (backed by a `PoweredShaftBlockEntity`).

In vanilla Create's `PoweredShaftBlockEntity`, Create tracks the connected engine using **one single variable**:

```java
public BlockPos enginePos;
```

And whenever an engine asks, *"Hey shaft, can I connect to you?"* via `canBePoweredBy(BlockPos globalPos)`, vanilla Create checks:

```java
return initialTicks == 0 && (enginePos == null || isPoweredBy(globalPos));
```

That's a **one-car parking space**.
- Engine #1 pulls in and claims `enginePos`.
- Engine #2 asks `canBePoweredBy(...)` and gets `false` because `enginePos` is already occupied!

### How Create: Multi-Steam Solves It

Instead of one parking space (`enginePos`), our Mixin upgrades `PoweredShaftBlockEntity` into a **parking lot** (`Map<BlockPos, EngineData> cms$engines`) that supports up to **4 perpendicular engines** around the shaft (the four directions at right angles to the shaft's axis):

```text
          [Engine North]
                │
                │ (2 blocks)
[Engine West] ──┼── [Powered Shaft] ──┼── [Engine East]
                │
                │ (2 blocks)
          [Engine South]
```

What does that give you in-game?
- **1 full engine:** `16,384 SU` at `64 RPM`
- **2 full engines** (180° boxer or 90° V-engine): `32,768 SU` at `64 RPM`
- **3 full engines** (T-layout): `49,152 SU` at `64 RPM`
- **4 full engines** (radial / cross): `65,536 SU` at `64 RPM`

Each engine still obeys its own boiler's heat and water efficiency, opposing engines auto-align their rotation so pistons never fight each other, breaking one engine leaves the remaining engines spinning smoothly, and cold engines attached to a hot spinning shaft stay quiet instead of faking steam particles.

---

## 2. Prerequisites & Environment Setup

### JDK vs. JRE (And Why Most Beginners Hit a Wall Here)

Before installing Java, know the difference between a **JRE** and a **JDK**:
- **JRE (Java Runtime Environment)** is like a **microwave**: it can *heat up and run* pre-built Java apps (like the Minecraft game client), and nothing else.
- **JDK (Java Development Kit)** is the **full kitchen**: it includes everything in the JRE *plus* `javac` (the compiler that turns your `.java` code into `.class` bytecode) and `javap` (an X-ray tool for inspecting compiled `.class` files).

**You MUST install a full JDK 21**—not a JRE, not Java 17 (too old for Minecraft 1.21.1), and not Java 25 (too new for parts of Gradle 9.2.1 / Mixin tooling).

> [!IMPORTANT]
> **Watch out for the #1 Environment Trap (`JRE_HOME` & wrong system Java)!**
> Many Linux systems (and some Windows setups) have a newer or older Java installed globally (like Java 25 or Java 17) *and* an environment variable called `JRE_HOME` set by the OS. If `JRE_HOME` is set—or if `JAVA_HOME` isn't pointing to JDK 21—Gradle can accidentally pick the wrong Java and crash with `Unsupported class file major version` or complain that `javac` is missing. Always run `unset JRE_HOME` (or clear `JRE_HOME` on Windows) and explicitly point `JAVA_HOME` at **JDK 21**.

### Installing JDK 21

Pick whichever method matches your operating system:

#### Option A: SDKMAN! (Recommended on Linux & macOS)

```bash
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"
sdk list java | grep "21\..*-tem"
sdk install java 21.0.5-tem
```

#### Option B: Linux Package Managers

- **Ubuntu / Debian:**
  ```bash
  sudo apt update
  sudo apt install -y openjdk-21-jdk
  ```
- **Fedora / RHEL:**
  ```bash
  sudo dnf install -y java-21-openjdk-devel
  ```
- **openSUSE:**
  ```bash
  sudo zypper install -y java-21-openjdk-devel
  ```

#### Option C: macOS (Homebrew)

```bash
brew install --cask temurin@21
```

#### Option D: Windows (Winget)

Open PowerShell and run:

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
```

*(Or download the Windows `.msi` installer for **Temurin 21 (LTS)** from [adoptium.net](https://adoptium.net/) and make sure "Set JAVA_HOME variable" and "Add to PATH" are checked during install.)*

### Setting `JAVA_HOME` and Verifying Both `java` and `javac`

On **Linux / macOS**:

```bash
unset JRE_HOME
export JAVA_HOME=/path/to/your/jdk-21   # e.g. ~/.sdkman/candidates/java/current or /usr/lib/jvm/java-21-openjdk
export PATH="$JAVA_HOME/bin:$PATH"

java -version
javac -version
```

On **Windows (PowerShell)**:

```powershell
$env:JRE_HOME = $null
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

java -version
javac -version
```

Both commands **must** print version `21.x.x`. If `javac -version` says `command not found`, you either installed a JRE instead of a JDK or forgot to put `$JAVA_HOME/bin` at the front of `PATH`.

### Gradle (`9.2.1`) and Opening the Project in an IDE

**Gradle** is the build automation robot for Java projects. It reads `build.gradle`, downloads NeoForge, Minecraft, and Create into a local cache, compiles your code, and packages your mod `.jar`.

You do **not** need to install Gradle separately! This project includes the **Gradle Wrapper** (`./gradlew` on Linux/macOS, `gradlew.bat` on Windows), which automatically downloads and uses the exact Gradle version (`9.2.1`) specified in `gradle/wrapper/gradle-wrapper.properties`. Our `settings.gradle` also enables `org.gradle.toolchains.foojay-resolver-convention` (`1.0.0`) and `build.gradle` sets `java.toolchain.languageVersion = JavaLanguageVersion.of(21)` so Gradle always compiles with Java 21 bytecode.

- **IntelliJ IDEA (Recommended):**
  1. Choose **File → Open** and select the `create_multi_steam/` folder (or `build.gradle` → "Open as Project").
  2. Wait for the initial Gradle sync to finish (it will download Minecraft `1.21.1`, NeoForge `21.1.268`, Parchment mappings `2024.11.17`, Create `6.0.11-346`, Ponder, Flywheel, and Registrate).
  3. Open **Settings → Build, Execution, Deployment → Build Tools → Gradle** and ensure **Gradle JVM** is set to **JDK 21**.
  4. **Never manually edit or delete files inside `.gradle/`**—let Gradle manage its own cache.
- **VS Code:**
  1. Install **Extension Pack for Java** and **Gradle for Java**.
  2. Set `JAVA_HOME` to JDK 21 before launching VS Code (or configure `java.jdt.ls.java.home` to your JDK 21 folder).
  3. Open the `create_multi_steam/` folder and let the Java/Gradle extensions import the project without modifying `.gradle/` caches.

---

## 3. Project Anatomy (Every File Explained)

Here is the complete layout of the `create_multi_steam/` repository:

```text
create_multi_steam/
├── LICENSE
├── README.md
├── TEMPLATE_LICENSE.txt
├── TUTORIAL.md
├── build.gradle
├── gradle.properties
├── gradlew
├── gradlew.bat
├── settings.gradle
├── .github/
│   └── workflows/
│       ├── build.yml
│       └── release.yml
├── docs/
│   └── logo.png
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── src/
│   └── main/
│       ├── java/
│       │   └── com/
│       │       └── createmultisteam/
│       │           ├── CreateMultiSteam.java
│       │           ├── mixin/
│       │           │   ├── PoweredShaftBlockEntityMixin.java
│       │           │   ├── SteamEngineBlockEntityClientMixin.java
│       │           │   └── SteamEngineBlockEntityMixin.java
│       │           └── shaft/
│       │               ├── EngineData.java
│       │               └── MultiSteamShaftAccess.java
│       ├── resources/
│       │   ├── create_multi_steam.mixins.json
│       │   └── logo.png
│       └── templates/
│           └── META-INF/
│               └── neoforge.mods.toml
└── build/
    └── libs/
        └── create_multi_steam-1.0.0.jar   (created after running ./gradlew build)
```

Let's explain what **every single project file** actually does:

### Build, Metadata & Repo Files

1. **`settings.gradle`**
   - Tells Gradle which plugin repositories to search (`gradlePluginPortal()`), enables the `org.gradle.toolchains.foojay-resolver-convention` plugin (`1.0.0`) so Gradle can locate JDK 21 toolchains cleanly, and sets the project name (`rootProject.name = 'create_multi_steam'`).
2. **`gradle/wrapper/gradle-wrapper.properties`** *(alongside `gradlew`, `gradlew.bat`, and `gradle-wrapper.jar`)*
   - Pins the Gradle Wrapper to `gradle-9.2.1-bin.zip` so every developer builds with the exact same Gradle `9.2.1` version.
3. **`gradle.properties`**
   - The central "settings dial" file. Holds Gradle tuning flags (`org.gradle.jvmargs=-Xmx3G`, `org.gradle.daemon=false`, `parallel=true`, `caching=true`, `configuration-cache=true`), Parchment mapping versions (`1.21.1` / `2024.11.17`—Parchment adds human-friendly parameter names and Javadocs on top of Mojang's official names), Minecraft & NeoForge versions (`minecraft_version=1.21.1`, `minecraft_version_range=[1.21.1,1.21.2)`, `neo_version=21.1.268`, `neo_version_range=[21.1,)`, `loader_version_range=[1,)`), our mod metadata (`mod_id=create_multi_steam`, `mod_name=Create: Multi-Steam`, `mod_license=MIT`, `mod_version=1.0.0`, `mod_group_id=com.createmultisteam`, `mod_authors=Nexeros`, `mod_display_url`, `mod_issue_tracker`, `mod_description`), and Create's exact dependency versions (`create_version=6.0.11-346`, `ponder_version=1.0.92`, `flywheel_version=1.0.7`, `registrate_version=MC1.21-1.3.0+67`).
4. **`build.gradle`**
   - The main build recipe. Uses the `net.neoforged.moddev` (`2.0.149`) plugin (ModDevGradle), declares the Create/Ithundxr/DevOS Maven repositories, enforces Java 21 (`JavaLanguageVersion.of(21)`), configures NeoForge `client`/`server`/`gameTestServer`/`data` run configs, pulls in Create (`transitive = false` so we pin exact versions of Ponder, Flywheel API/runtime, and Registrate explicitly), turns on `idea.module.downloadSources = true`, bundles `LICENSE` into the final JAR, and runs the `generateModMetadata` task to fill placeholders inside `neoforge.mods.toml`.
5. **`src/main/templates/META-INF/neoforge.mods.toml`**
   - Your mod's **ID card and passport** that NeoForge reads on startup. Because it lives in `src/main/templates/`, Gradle's `generateModMetadata` task swaps `${mod_id}`, `${mod_version}`, `${neo_version_range}`, `${mod_display_url}`, `${mod_issue_tracker}`, etc. with values from `gradle.properties` and outputs the finished file to `build/generated/sources/modMetadata/META-INF/neoforge.mods.toml` inside the final JAR. It also sets `logoFile="logo.png"` and `logoBlur=false` (so the pixel-art/crisp mod icon stays sharp in NeoForge's Mods screen), `credits="Powered by Create and NeoForge"`, and crucially contains:
     - `[[mixins]]` with `config="${mod_id}.mixins.json"` (tells NeoForge to load our Mixin config!).
     - Required dependencies for `neoforge` (`[21.1,)`), `minecraft` (`[1.21.1,1.21.2)`), and `create` (`[6.0.0,7.0.0)` with `ordering="AFTER"` so Create loads before us).
6. **`src/main/resources/create_multi_steam.mixins.json`**
   - The checklist telling the Mixin engine *which* sticky-note patches to apply and *where* they are allowed to run:
     - `"package": "com.createmultisteam.mixin"`
     - `"compatibilityLevel": "JAVA_21"`
     - `"mixins"`: `["PoweredShaftBlockEntityMixin", "SteamEngineBlockEntityMixin"]` (runs on **both** client and server).
     - `"client"`: `["SteamEngineBlockEntityClientMixin"]` (runs **only** on the Minecraft client so dedicated servers never crash trying to patch client-only visual code).
     - `"injectors": { "defaultRequire": 1 }` (fail loudly right away if a Mixin target isn't found, rather than silently breaking in-game!).
   - **What about a Refmap?** In older Minecraft/Forge versions (1.20.1 and earlier) and Fabric, Minecraft shipped with scrambled names like `m_12345_` in production, so Mixin needed a **refmap** (`*.refmap.json`) translation dictionary to convert readable names (`update`) into scrambled production names. In **NeoForge 1.21.1** using ModDevGradle `2.0.149`, NeoForge ships Mojang's official names in *both* dev and production—so **no refmap file is needed or generated** inside `create_multi_steam-1.0.0.jar`!
7. **`src/main/resources/logo.png` & `docs/logo.png`**
   - `src/main/resources/logo.png` gets packed into the root of the mod JAR so NeoForge displays it in Minecraft's in-game **Mods** menu (matching `logoFile="logo.png"` and `logoBlur=false` in `neoforge.mods.toml`). `docs/logo.png` is used on the GitHub `README.md` page.
8. **`LICENSE`, `README.md`, `TEMPLATE_LICENSE.txt` & `TUTORIAL.md`**
   - `LICENSE` contains the project's MIT License (`Copyright (c) 2026 Nexeros`, bundled into the JAR by `build.gradle`), `README.md` is the repository/CurseForge/Modrinth overview page, `TEMPLATE_LICENSE.txt` is the original NeoForge MDK template license, and `TUTORIAL.md` is this guide.
9. **`.github/workflows/build.yml` & `.github/workflows/release.yml`**
   - GitHub Actions CI workflows: `build.yml` automatically runs `./gradlew build` with JDK 21 on every push or pull request, and `release.yml` runs `./gradlew clean build` and uploads the drop-in `build/libs/create_multi_steam-*.jar` to the GitHub Release whenever a Release is published (or triggered manually via `workflow_dispatch` for an existing release tag).

### Java Source Files

10. **`src/main/java/com/createmultisteam/CreateMultiSteam.java`**
    - The mod entry point annotated with `@Mod(CreateMultiSteam.MOD_ID)`. NeoForge instantiates it on startup and logs `"Create: Multi-Steam initialized"`.
11. **`src/main/java/com/createmultisteam/shaft/EngineData.java`**
    - An immutable Java `record` holding the per-engine state for one attached Steam Engine: its rotation `direction`, `efficiency` (`0.0f` to `1.0f`), and `capacityKey` (`Block`, e.g., `AllBlocks.STEAM_ENGINE.get()`), plus clean math methods (`isActive()`, `combinedCapacity()`, `speedModifier()`, `generatedSpeed()`, `stressCapacityPerRpm()`, `generatedSpeedMagnitude()`, `totalStressUnits()`).
12. **`src/main/java/com/createmultisteam/shaft/MultiSteamShaftAccess.java`**
    - A "walkie-talkie" (duck) interface defining 5 helper methods (`cms$isPoweredBy`, `cms$getEngineEfficiency`, `cms$getActiveDirectionOtherThan`, `cms$setPreferredDirection`, `cms$getAttachedEngineCount`) so `SteamEngineBlockEntityMixin` and `SteamEngineBlockEntityClientMixin` can talk safely to `PoweredShaftBlockEntity` after our Mixin attaches to it.
13. **`src/main/java/com/createmultisteam/mixin/PoweredShaftBlockEntityMixin.java`**
    - The brain of the mod. Patches Create's `PoweredShaftBlockEntity` to store a `LinkedHashMap<BlockPos, EngineData>` (`cms$engines`), accept up to 4 perpendicular engines at distance 2, sum their Stress Unit capacities without exceeding 64 RPM, clean up broken/removed engines safely across chunk boundaries, and save/load all engines via NBT (`MultiSteamEngines`, with backward-compatible upgrade from vanilla single-engine worlds).
14. **`src/main/java/com/createmultisteam/mixin/SteamEngineBlockEntityMixin.java`**
    - Patches Create's `SteamEngineBlockEntity` (common server+client logic) so multiple engines recognize the same shaft (`getShaft`), a broken boiler only zeroes its own engine instead of breaking neighbors (`tick`), opposing/V engines auto-sync rotation direction on placement while letting manual wrench/scroll flips update the whole shaft (`onDirectionChanged` + `@Redirect` on `tick`), and breaking an engine unregisters only itself (`remove`).
15. **`src/main/java/com/createmultisteam/mixin/SteamEngineBlockEntityClientMixin.java`**
    - Client-only patch on `SteamEngineBlockEntity.spawnParticles()`. Redirects reads of `PoweredShaftBlockEntity.engineEfficiency` so each engine checks *its own* efficiency (`cms$getEngineEfficiency(this.worldPosition)`) rather than the shaft's global efficiency—preventing unheated engines on a hot shaft from puffing fake steam.

---

## 4. How to Spy on Create's Code

Before you can write a Mixin for another mod, you have to read how that mod actually works under the hood. Never guess a method name, field name, or parameter type! Here is how to inspect Create `6.0.11-346` yourself.

### Step 1: Locate Create in Gradle's Cache

Once you've synced or built the project once with Gradle, Create's JAR is saved inside Gradle's local cache:

- **Default Linux / macOS cache:**
  ```text
  ~/.gradle/caches/modules-2/files-2.1/com.simibubi.create/create-1.21.1/6.0.11-346/<hash>/create-1.21.1-6.0.11-346.jar
  ```
- **Default Windows cache:**
  ```text
  %USERPROFILE%\.gradle\caches\modules-2\files-2.1\com.simibubi.create\create-1.21.1\6.0.11-346\<hash>\create-1.21.1-6.0.11-346.jar
  ```
- **Custom `GRADLE_USER_HOME`:** If you set `GRADLE_USER_HOME` (for example `.toolchain/gradle-home`), replace `~/.gradle` with `$GRADLE_USER_HOME`.

Quick command to find it automatically on Linux/macOS:

```bash
find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/com.simibubi.create" -name "*create-1.21.1*.jar"
```

Create also publishes a sources JAR (`create-1.21.1-6.0.11-346-sources.jar`) on `https://maven.createmod.net`, and our `build.gradle` already sets `idea { module { downloadSources = true } }` so IntelliJ IDEA can fetch it during Gradle sync.

### Step 2A: The Easy GUI Way (IntelliJ IDEA)

1. Press `Shift` twice (**Search Everywhere**).
2. Type `PoweredShaftBlockEntity` or `SteamEngineBlockEntity` and check **"Include non-project items"**.
3. Open the class. If IntelliJ shows a decompiled stub, click **"Download Sources"** in the banner at the top right—IntelliJ downloads `create-1.21.1-6.0.11-346-sources.jar` and shows Create's real Java source code!

### Step 2B: The Command-Line Way (`jar tf`, `unzip -p`, `javap`, and Vineflower)

Even when you have source code, **bytecode verification with `javap`** is a superpower because Mixin injects into *compiled bytecode*, not `.java` text.

1. **List classes inside Create's JAR with `jar tf`:**
   ```bash
   jar tf path/to/create-1.21.1-6.0.11-346.jar | grep -i steamEngine
   ```
   You'll see entries like:
   ```text
   com/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity.class
   com/simibubi/create/content/kinetics/steamEngine/SteamEngineBlockEntity.class
   ```

2. **Extract a single `.java` file from Create's sources JAR with `unzip -p`:**
   ```bash
   unzip -p path/to/create-1.21.1-6.0.11-346-sources.jar \
     com/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity.java | less
   ```

3. **Decompile if a mod didn't publish `-sources.jar` (Vineflower):**
   Create publishes sources, but many smaller mods don't. Download **Vineflower** (the modern Java decompiler used by modern modding toolchains) and run:
   ```bash
   java -jar vineflower.jar some-mod.jar ./decompiled_out/
   ```
   You'll get clean, readable `.java` files in `./decompiled_out/`.

4. **Inspect exact JVM signatures and bytecode calls with `javap -p -s -c`:**
   The flags mean:
   - `-p`: show **private** and protected fields/methods too (critical for Mixins!).
   - `-s`: print internal **signatures/descriptors** (what Mixin `target = "..."` strings demand).
   - `-c`: print disassembled **bytecode instructions** (shows exact `INVOKE` and `GETFIELD` targets and ordinals).

   Let's run it on `PoweredShaftBlockEntity` and `SteamEngineBlockEntity`:
   ```bash
   javap -p -s -c -cp path/to/create-1.21.1-6.0.11-346.jar \
     com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity
   ```
   Look at the actual `javap` output from Create `6.0.11-346`:
   ```text
     public float engineEfficiency;
       descriptor: F

     public void update(net.minecraft.core.BlockPos, int, float);
       descriptor: (Lnet/minecraft/core/BlockPos;IF)V
   ```
   And inside `SteamEngineBlockEntity`'s `tick()` bytecode, `javap -p -s -c` revealed:
   ```text
     45: aload_2
     46: invokevirtual #109 // Method com/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity.getBlockPos:()Lnet/minecraft/core/BlockPos;
     ...
     106: aload_2
     113: invokevirtual #158 // Method com/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity.update:(Lnet/minecraft/core/BlockPos;IF)V
     ...
     397: aload_2
     406: invokevirtual #158 // Method com/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity.update:(Lnet/minecraft/core/BlockPos;IF)V
   ```
   And inside `SteamEngineBlockEntity.spawnParticles()`:
   ```text
     32: aload_2
     33: getfield #131 // Field com/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity.engineEfficiency:F
   ```

   **How to decode JVM descriptors (it's easier than it looks!):**
   - `Lpackage/ClassName;` = any object type (always starts with `L`, uses `/` instead of `.`, and **ends with `;`**)
   - `I` = `int`
   - `F` = `float`
   - `Z` = `boolean`
   - `V` = `void`

   So when you see `Lcom/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity;update(Lnet/minecraft/core/BlockPos;IF)V` in our Mixin, read it as:
   > *"On `PoweredShaftBlockEntity`, call the method `update(BlockPos, int, float)` that returns `void`."*

   And notice `update` was called **twice** inside `tick()`! Call `0` clears an invalid engine with `(worldPosition, 0, 0)`, while call `1` (at bytecode offset `406`) is the normal active engine update—which is why `SteamEngineBlockEntityMixin` uses `ordinal = 1`! Without `javap`, you'd be guessing blind.

---

## 5. Code Walkthrough (Line by Line)

### First: Your Mixin Keyword Cheat Sheet

Before diving into our Java files, here are the 7 Mixin tools used in this project:

| Annotation / Pattern | Plain-English Meaning |
| :--- | :--- |
| `@Mixin(Target.class)` | "Attach everything inside this class onto `Target` when Minecraft loads." |
| `@Shadow` | "Declare a field or method that *already exists* on `Target` so my Mixin code can read/write/call it." |
| `@Unique` | "Add a brand-new field or helper method of my own. Naming everything `cms$...` avoids colliding with Create or other mods." |
| `@Inject(..., at = @At("HEAD"), cancellable = true)` | "Run my code at the very **start** (`HEAD`) of `Target`'s method. Because `cancellable = true`, calling `ci.cancel()` or `cir.setReturnValue(...)` skips the rest of Create's original method!" |
| `@Inject(..., at = @At("TAIL"))` | "Let Create's method finish first, then run my code right before it returns (`TAIL`)." |
| `@Inject(..., at = @At(value = "INVOKE", target = "..."))` | "Pause right before `Target` calls a specific method inside its body, and run my code there." |
| `@Redirect(..., at = @At(...))` | "Intercept one specific method call (`INVOKE`) or field read (`FIELD` + `Opcodes.GETFIELD`) inside a method and replace just that one step with my helper." |
| `CallbackInfo ci` vs `CallbackInfoReturnable<T> cir` | `ci` is passed to injections into `void` methods (`ci.cancel()`). `cir` is passed to injections into methods that return a value (`cir.setReturnValue(result)`). |
| **Duck Interface** (`MultiSteamShaftAccess`) | Mixin merges our fields/methods into `PoweredShaftBlockEntity` at runtime, *not* at compile time. Putting an interface on `PoweredShaftBlockEntityMixin` lets other classes cast `shaft instanceof MultiSteamShaftAccess` and call our `cms$...` methods cleanly. |

> [!NOTE]
> **Why `"mixins"` vs. `"client"` in `create_multi_steam.mixins.json` matters:**
> `SteamEngineBlockEntity.spawnParticles()` is marked `@OnlyIn(Dist.CLIENT)` in Create. When you run a **dedicated Minecraft server**, NeoForge strips `@OnlyIn(Dist.CLIENT)` methods completely—they literally do not exist in server memory! By putting `SteamEngineBlockEntityClientMixin` inside `"client": [ ... ]` instead of `"mixins": [ ... ]` in `create_multi_steam.mixins.json`, dedicated servers skip loading it and never crash.

---

### File 1: `CreateMultiSteam.java`

Path: `src/main/java/com/createmultisteam/CreateMultiSteam.java`

```java
@Mod(CreateMultiSteam.MOD_ID)
public class CreateMultiSteam {
    public static final String MOD_ID = "create_multi_steam";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateMultiSteam() {
        LOGGER.info("Create: Multi-Steam initialized");
    }
}
```

- `@Mod(CreateMultiSteam.MOD_ID)` tells NeoForge's Java FML loader that this class is the main entry point for mod ID `"create_multi_steam"`.
- Notice how clean it is: we don't register any new blocks or items—our Mixins automatically upgrade Create's existing Steam Engines and Shafts!

---

### File 2: `EngineData.java`

Path: `src/main/java/com/createmultisteam/shaft/EngineData.java`

```java
public record EngineData(int direction, float efficiency, @Nullable Block capacityKey) {

    public boolean isActive() {
        return efficiency > 0f && capacityKey != null;
    }

    public double combinedCapacity() {
        return capacityKey == null || efficiency <= 0f
                ? 0.0
                : efficiency * BlockStressValues.getCapacity(capacityKey);
    }

    public int speedModifier() {
        return (int) (1 + (efficiency >= 1f ? 3 : Math.min(2, Math.floor(efficiency * 4f))));
    }

    public float generatedSpeed() {
        return combinedCapacity() > 0.0 ? direction * 16f * speedModifier() : 0f;
    }

    public float stressCapacityPerRpm() {
        return isActive() ? (float) (combinedCapacity() / speedModifier()) : 0f;
    }

    public float generatedSpeedMagnitude() {
        return isActive() ? 16f * speedModifier() : 0f;
    }

    public double totalStressUnits() {
        return (double) stressCapacityPerRpm() * generatedSpeedMagnitude();
    }
}
```

- A Java `record` is a compact immutable data bundle—like a mini scoreboard card for one Steam Engine:
  - `direction`: `+1` or `-1` (or `0` when inactive).
  - `efficiency`: `0.0f` to `1.0f` from the engine's boiler (`tank.boiler.getEngineEfficiency(...)`).
  - `capacityKey`: the block type supplying stress capacity (`AllBlocks.STEAM_ENGINE.get()`), whose base capacity in Create `6.0.11-346` is `1024.0`.
- `speedModifier()` matches Create's exact vanilla formula:
  - Efficiency `1.0` (100% heat/water/size) → `1 + 3 = 4` → `16 * 4 = 64 RPM`.
  - Efficiency `< 1.0` (e.g., `0.5`) → `1 + min(2, floor(0.5 * 4)) = 1 + 2 = 3` → `16 * 3 = 48 RPM`.
  - Efficiency `0.25` → `1 + min(2, floor(0.25 * 4)) = 1 + 1 = 2` → `16 * 2 = 32 RPM`.
  - Passive boiler (`0.125` = 1/8) → `1 + min(2, floor(0.125 * 4)) = 1 + 0 = 1` → `16 * 1 = 16 RPM`.
- `combinedCapacity()` returns `efficiency * 1024.0` for a Steam Engine (`1024.0` at full power, `0.0` if off).
- `stressCapacityPerRpm()` returns this single engine's per-RPM stress contribution (`combinedCapacity() / speedModifier()` when active, `0f` otherwise—e.g. `1024.0 / 4 = 256.0 SU/RPM` at full power).
- `generatedSpeedMagnitude()` returns how fast this individual engine runs in RPM (`16f * speedModifier()`, ignoring direction sign—e.g. `64f` at full heat or `32f` at `0.25f` efficiency).
- `totalStressUnits()` multiplies `stressCapacityPerRpm() * generatedSpeedMagnitude()` to get this engine's true Stress Units (`256.0 × 64 = 16,384.0 SU` at full power, or `128.0 × 32 = 4,096.0 SU` at `0.25f` efficiency).

---

### File 3: `MultiSteamShaftAccess.java`

Path: `src/main/java/com/createmultisteam/shaft/MultiSteamShaftAccess.java`

```java
public interface MultiSteamShaftAccess {
    boolean cms$isPoweredBy(BlockPos engineGlobalPos);
    float cms$getEngineEfficiency(BlockPos engineGlobalPos);
    int cms$getActiveDirectionOtherThan(BlockPos engineGlobalPos);
    void cms$setPreferredDirection(int direction);
    int cms$getAttachedEngineCount();
}
```

This lives in `com.createmultisteam.shaft` (intentionally **outside** `com.createmultisteam.mixin`—we explain why in [Troubleshooting #4](#4-missing-cancellable--true-or-putting-helper-classes-inside-the-mixin-package)). It lets `SteamEngineBlockEntityMixin` and `SteamEngineBlockEntityClientMixin` ask the shaft questions cleanly via `(MultiSteamShaftAccess) shaft`.

---

### File 4: `PoweredShaftBlockEntityMixin.java`

Path: `src/main/java/com/createmultisteam/mixin/PoweredShaftBlockEntityMixin.java`

This is where vanilla Create's single-engine bottleneck gets replaced. Let's walk through it section by section:

#### A. Class Header, Shadows, and Our Parking Lot Map

```java
@Mixin(PoweredShaftBlockEntity.class)
public abstract class PoweredShaftBlockEntityMixin extends GeneratingKineticBlockEntity implements MultiSteamShaftAccess {

    @Shadow public BlockPos enginePos;
    @Shadow public float engineEfficiency;
    @Shadow public int movementDirection;
    @Shadow public int initialTicks;
    @Shadow public Block capacityKey;

    @Unique
    private static final String CMS_ENGINES_TAG = "MultiSteamEngines";

    @Unique
    private final Map<BlockPos, EngineData> cms$engines = new LinkedHashMap<>();

    @Unique
    private boolean cms$pendingNetworkRefresh = false;
```

- We extend `GeneratingKineticBlockEntity` (the same superclass `PoweredShaftBlockEntity` already extends) so we can directly call inherited methods like `this.updateGeneratedRotation()`, `this.sendData()`, `this.hasSource()`, `this.getBlockState()`, `this.getOrCreateNetwork()`, and assign `this.lastCapacityProvided`.
- `@Shadow` links us to Create's original fields (`enginePos`, `engineEfficiency`, `movementDirection`, `initialTicks`, `capacityKey`). We keep those vanilla fields synchronized via `cms$syncLegacyFields()` so anything else inspecting `PoweredShaftBlockEntity` sees sensible values!
- `cms$engines` is a `LinkedHashMap<BlockPos, EngineData>` storing each attached engine keyed by its **relative offset** from the shaft (`this.worldPosition.subtract(sourcePos)`), matching how Create's `enginePos` stores relative offsets. Using `LinkedHashMap` guarantees deterministic iteration order when saving/syncing.
- `cms$pendingNetworkRefresh` is a safety flag for **chunk loading**: if an engine updates the shaft *before* Create finishes calling `KineticBlockEntity.initialize()` on tick 1, we defer refreshing the `KineticNetwork` until `cms$onTickTail` runs safely after `initialize()`.

#### B. Updating an Engine (`cms$onUpdate`)

```java
@Inject(method = "update", at = @At("HEAD"), cancellable = true)
private void cms$onUpdate(BlockPos sourcePos, int direction, float efficiency, CallbackInfo ci) {
    ci.cancel();
    if (this.level == null) {
        return;
    }

    BlockPos key = this.worldPosition.subtract(sourcePos);
    EngineData prevEntry = this.cms$engines.get(key);
    ...
    double prevTotalSU = this.cms$getTotalStressUnits();
    int prevSpeedMod = this.cms$getAggregateSpeedModifier();
    int prevDirection = this.movementDirection;
    float prevAddedCapacity = this.lastCapacityProvided;
    ...
    double newTotalSU = this.cms$getTotalStressUnits();
    int newSpeedMod = this.cms$getAggregateSpeedModifier();
    int newDirection = this.movementDirection;
    float expectedSpeedMag = (newTotalSU > 0.0 && newDirection != 0) ? 16f * newSpeedMod : 0f;
    float newAddedCapacity = expectedSpeedMag > 0f ? (float) (newTotalSU / expectedSpeedMag) : 0f;
    boolean networkOutOfSync = !this.hasSource()
            && ((expectedSpeedMag > 0f
                    && (!this.hasNetwork() || !Mth.equal(this.speed, newDirection * expectedSpeedMag)))
                    || (expectedSpeedMag == 0f && this.speed != 0f));

    if (!Mth.equal((float) prevTotalSU, (float) newTotalSU)
            || prevSpeedMod != newSpeedMod
            || prevDirection != newDirection
            || !Mth.equal(prevAddedCapacity, newAddedCapacity)
            || networkOutOfSync) {
        if (!this.level.isClientSide && this.hasNetwork() && !this.getOrCreateNetwork().initialized) {
            // Defer until KineticBlockEntity.initialize() completes on the first tick after chunk load.
            this.cms$pendingNetworkRefresh = true;
        } else {
            this.cms$refreshKineticNetwork();
        }
    } else if (entryChanged && !this.level.isClientSide) {
        this.sendData();
    }
}
```

1. Immediately calls `ci.cancel()` so vanilla's `update(...)` (which would overwrite `enginePos` with just the latest caller) never runs.
2. Preserves `capacityKey` if an engine shuts off (`efficiency <= 0f` or `sourceBlock == Blocks.AIR`) and remembers `prevEntry.direction()` when `direction == 0`, so turning off heat doesn't erase what block type or spin direction the engine had.
3. Snapshots `prevTotalSU`, `prevSpeedMod`, `prevDirection`, and `prevAddedCapacity` (`this.lastCapacityProvided`) *before* inserting `nextEntry` into `this.cms$engines`.
4. **Smart `movementDirection` rules (lines 106–115):**
   - If the shaft has no direction yet (`movementDirection == 0`) and an active engine spins up (`efficiency > 0f`), adopt its direction.
   - If this is the sole engine (`size == 1`), adopt its direction.
   - If no *other* active engine exists (`!hadOtherActive && efficiency > 0f`), don't let a sleeping/default engine lock out the only active engine!
   - If the shaft is already being driven externally (`this.hasSource()`), obey the active engine's aligned direction.
5. Calls `this.cms$syncLegacyFields()`, then checks **both** whether the output changed (`newTotalSU`, `newSpeedMod`, `newDirection`, `newAddedCapacity`) **and** `networkOutOfSync`.
   - **What does `networkOutOfSync` catch?** Sometimes a neighbor block update (like `KineticBlock.updateIndirectNeighbourShapes`) clears a shaft's kinetic network or resets `this.speed` to `0` even though the boilers are steady! Normally `prevTotalSU == newTotalSU`, so skipping a refresh would leave the shaft stuck dead. `networkOutOfSync` spots whenever `this.hasNetwork()` is `false` or `this.speed` doesn't match `newDirection * expectedSpeedMag` (when `!this.hasSource()`) and forces a recovery!
6. **Chunk-load `initialize()` safety:** If we're on the server, already attached to a `KineticNetwork`, and `!this.getOrCreateNetwork().initialized`, we set `this.cms$pendingNetworkRefresh = true` instead of refreshing immediately—avoiding a race with `KineticBlockEntity.initialize()` (`network.initFromTE(...)`). Otherwise we call `this.cms$refreshKineticNetwork()` right away (or `this.sendData()` if only metadata changed).

#### C. Removing an Engine (`cms$onRemove`)

```java
@Inject(method = "remove", at = @At("HEAD"), cancellable = true)
private void cms$onRemove(BlockPos sourcePos, CallbackInfo ci) {
    ci.cancel();
    BlockPos key = this.worldPosition.subtract(sourcePos);
    if (this.cms$engines.remove(key) == null) {
        return;
    }
    this.cms$syncLegacyFields();
    this.cms$refreshKineticNetwork();
    if (this.cms$engines.isEmpty()
            && this.level != null
            && !this.level.isClientSide
            && AllBlocks.POWERED_SHAFT.has(this.getBlockState())) {
        this.level.scheduleTick(this.worldPosition, this.getBlockState().getBlock(), 1);
    }
}
```

- Removes **only** the engine at `key`, calls `this.cms$refreshKineticNetwork()` so remaining engines keep driving the network at the updated SU (or zero it cleanly if empty), and **only schedules the 1-tick block update** (which converts `PoweredShaftBlock` back into a normal `ShaftBlock`) when `this.cms$engines.isEmpty()`!

#### D. Checking Attachments (`cms$onIsPoweredBy` and `cms$onCanBePoweredBy`)

- `cms$onIsPoweredBy`: Checks `this.cms$engines.containsKey(this.worldPosition.subtract(globalPos))`.
- `cms$onCanBePoweredBy`:
  1. Rejects during warmup (`if (this.initialTicks != 0)` → `false`).
  2. Accepts immediately if already registered (`this.cms$isPoweredBy(globalPos)` → `true`).
  3. Checks `PoweredShaftBlock.AXIS` and validates geometry:
     ```java
     boolean validOffset = shaftAxis.choose(dx, dy, dz) == 0
             && (dx + dy + dz == 2)
             && (dx == 2 || dy == 2 || dz == 2);
     ```
     That single expression enforces Create's exact geometry: the engine must sit **exactly 2 blocks away** along a cardinal axis **perpendicular** to the shaft (`shaftAxis.choose(dx, dy, dz) == 0`)—never diagonally and never inline with the shaft's rotation axis!

#### E. Speed, SU Summation & `KineticNetwork` Refresh (`cms$onGetGeneratedSpeed`, `cms$onCalculateAddedStressCapacity`, `cms$getTotalStressUnits`, `cms$refreshKineticNetwork`)

Here are the four methods inside `PoweredShaftBlockEntityMixin` that make multi-engine Stress Units work accurately:

```java
@Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
private void cms$onGetGeneratedSpeed(CallbackInfoReturnable<Float> cir) {
    if (this.cms$getTotalStressUnits() <= 0.0 || this.movementDirection == 0) {
        cir.setReturnValue(0f);
        return;
    }
    cir.setReturnValue((float) (this.movementDirection * 16 * this.cms$getAggregateSpeedModifier()));
}

@Inject(method = "calculateAddedStressCapacity", at = @At("HEAD"), cancellable = true)
private void cms$onCalculateAddedStressCapacity(CallbackInfoReturnable<Float> cir) {
    float generatedSpeed = Math.abs(this.getGeneratedSpeed());
    double totalSU = this.cms$getTotalStressUnits();
    float capacity = (generatedSpeed > 0f && totalSU > 0.0) ? (float) (totalSU / generatedSpeed) : 0f;
    this.lastCapacityProvided = capacity;
    cir.setReturnValue(capacity);
}

@Unique
private double cms$getTotalStressUnits() {
    double total = 0.0;
    for (EngineData entry : this.cms$engines.values()) {
        total += entry.totalStressUnits();
    }
    return total;
}

@Unique
private void cms$refreshKineticNetwork() {
    this.cms$pendingNetworkRefresh = false;
    this.updateGeneratedRotation();
    float generatedSpeed = this.getGeneratedSpeed();
    if (generatedSpeed == 0f) {
        this.lastCapacityProvided = 0f;
    }
    if (this.level != null && !this.level.isClientSide && this.hasNetwork()) {
        float addedCapacity = generatedSpeed != 0f ? this.calculateAddedStressCapacity() : 0f;
        KineticNetwork network = this.getOrCreateNetwork();
        network.updateCapacityFor(this, addedCapacity);
        network.updateNetwork();
        this.sendData();
    }
}
```

#### Deep Dive: How Create Calculates SU & Why We Refresh `KineticNetwork`

1. **How Create calculates SU (`capacity × |speed|`)**:
   Inside Create's `KineticNetwork.java`, Create stores a per-RPM capacity number (`sources.get(be)`, returned by `calculateAddedStressCapacity()`) for every generator. Whenever Create computes a generator's total Stress Units in `KineticNetwork.getActualCapacityOf(KineticBlockEntity be)`, it runs:

   $$\text{ActualCapacity}(be) = \text{sources.get}(be) \times \left|\text{be.getGeneratedSpeed}()\right|$$

   Create's `AllBlocks.STEAM_ENGINE` registers a base capacity factor of **`1024.0`**. Look at what happens when all engines run at the same `64 RPM`:

   | Full Engines (`efficiency = 1.0f`) | `totalSU` (`∑ totalStressUnits()`) | `aggregateSpeedModifier` | `getGeneratedSpeed()` | `calculateAddedStressCapacity()` (`totalSU / speed`) | `KineticNetwork` Capacity (`cap × |speed|`) |
   | :---: | :---: | :---: | :---: | :---: | :---: |
   | **1** | `16,384.0` | `4` | `64 RPM` | `256.0 SU/RPM` | **16,384 SU** |
   | **2** (Boxer / V) | `32,768.0` | `4` | `64 RPM` | `512.0 SU/RPM` | **32,768 SU** |
   | **3** (T-layout) | `49,152.0` | `4` | `64 RPM` | `768.0 SU/RPM` | **49,152 SU** |
   | **4** (Radial / Cross) | `65,536.0` | `4` | `64 RPM` | `1,024.0 SU/RPM` | **65,536 SU** |

   **What if attached engines have different boiler levels / speeds?**
   Suppose **Engine A** sits on a quarter-power boiler (`efficiency = 0.25f`) and **Engine B** sits on a full-power boiler (`efficiency = 1.0f`):
   - **Engine A:** `speedModifier = 2` (`32 RPM`), `stressCapacityPerRpm = (0.25 × 1024) / 2 = 128.0 SU/RPM` → `totalStressUnits() = 128.0 × 32 = 4,096.0 SU`.
   - **Engine B:** `speedModifier = 4` (`64 RPM`), `stressCapacityPerRpm = (1.0 × 1024) / 4 = 256.0 SU/RPM` → `totalStressUnits() = 256.0 × 64 = 16,384.0 SU`.
   - **Total SU (`cms$getTotalStressUnits()`):** $\sum (\text{capacity}_i \times |\text{speed}_i|) = 4{,}096 + 16{,}384 = \mathbf{20{,}480.0\text{ SU}}$.
   - **Shaft Speed (`cms$getAggregateSpeedModifier()`):** `max(2, 4) = 4` → `getGeneratedSpeed() = ±64.0 RPM`.
   - **Per-RPM Capacity (`calculateAddedStressCapacity()`):** `20,480.0 / 64.0 = 320.0 SU/RPM`.
   - **Result in Create's `KineticNetwork`:** `320.0 × 64.0 = 20,480.0 SU` (**exact to the last Stress Unit!**).

2. **Why we explicitly refresh Create's `KineticNetwork` (`cms$refreshKineticNetwork()`):**
   - Just updating our `cms$engines` map isn't enough! When a second `64 RPM` engine attaches to a shaft already spinning at `64 RPM`, the **speed doesn't change**, or if speed drops to `0` while externally powered (`hasSource()`), `updateGeneratedRotation()` alone skips resetting `lastCapacityProvided = 0f`.
   - Furthermore, after chunk loads (`cms$pendingNetworkRefresh`) or neighbor block updates (`networkOutOfSync`), Stressometers and Goggle tooltips only display the new total once Create's `KineticNetwork` recalculates and broadcasts its `sync()` packet.
   - `cms$refreshKineticNetwork()` handles every case cleanly in one place: it clears `cms$pendingNetworkRefresh`, runs `this.updateGeneratedRotation()`, ensures `lastCapacityProvided = 0f` if stopped, and on the server explicitly tells Create's `KineticNetwork` to run `network.updateCapacityFor(this, addedCapacity)` → `network.updateNetwork()` → `this.sendData()`, so **Stressometers and Engineer's Goggle tooltips update immediately**!

#### F. Stale-Engine Pruning & Deferred Refresh (`cms$onTickTail`)

Injects at `@At("TAIL")` on `tick()` (server side only):
- If `initialTicks == 0` and `cms$engines` is non-empty, loops over each entry and reconstructs `globalPos = this.worldPosition.subtract(entry.getKey())`:
  - **Chunk safety check:** `if (!this.level.isLoaded(globalPos)) continue;` — if the engine sits across a chunk border in an unloaded chunk, we **do not** mistakenly delete it!
  - Otherwise checks that the block at `globalPos` is still a `SteamEngineBlock`, still points at `this.worldPosition`, and still satisfies `SteamEngineBlock.isShaftValid(...)`.
  - If any engine disappeared (e.g., broken by `/setblock`, TNT, or a contraption), prunes it, syncs legacy fields, calls `this.cms$refreshKineticNetwork()`, and schedules revert to a regular `ShaftBlock` if empty.
- **Deferred chunk-load refresh (`else if (this.cms$pendingNetworkRefresh)`):** If `cms$onUpdate` had to wait for `KineticBlockEntity.initialize()` on tick 1 after chunk load, `cms$onTickTail` runs `this.cms$refreshKineticNetwork()` as soon as `tick()` completes!

#### G. Saving & Loading NBT (`cms$onWrite` & `cms$onRead`)

- **`cms$onWrite` (`@At("TAIL")` on `write`)**: Writes a `ListTag` named `"MultiSteamEngines"` (`CMS_ENGINES_TAG`) where each element is a `CompoundTag` containing:
  - `"Pos"`: relative offset (`NbtUtils.writeBlockPos(entry.getKey())`)
  - `"Direction"`: `int`
  - `"Power"`: `float` efficiency
  - `"Type"`: block registry ID string (e.g. `"create:steam_engine"` via `RegisteredObjectsHelper.getKeyOrThrow(...)`)
- **`cms$onRead` (`@At("TAIL")` on `read`)**:
  - Resets `if (!clientPacket) { this.cms$pendingNetworkRefresh = false; }` and clears `this.cms$engines`.
  - If `"MultiSteamEngines"` (`Tag.TAG_LIST`) exists, reads every entry (using `NBTHelper.readBlockPos(tag, "Pos")` and `ResourceLocation.tryParse(...)` + `BuiltInRegistries.BLOCK.get(rl)` with `Blocks.AIR` fallback guard).
  - **Legacy upgrade path (`else if (this.enginePos != null && this.capacityKey != null)`):** If you load an older pre-mod world save that only has Create's vanilla single-engine tags (`EnginePos` / `EnginePower` / `EngineType`), our `read` Mixin automatically imports that engine into `this.cms$engines`!
  - Ends with `this.cms$syncLegacyFields()`.

---

### File 5: `SteamEngineBlockEntityMixin.java`

Path: `src/main/java/com/createmultisteam/mixin/SteamEngineBlockEntityMixin.java`

#### A. Tracking Manual Player Flips (`cms$onDirectionChanged`)

```java
@Unique private boolean cms$userChangedDirection = false;
@Unique private boolean cms$syncingDirection = false;

@Inject(method = "onDirectionChanged", at = @At("HEAD"))
private void cms$onDirectionChanged(CallbackInfo ci) {
    if (!this.cms$syncingDirection && this.level != null && !this.level.isClientSide) {
        this.cms$userChangedDirection = true;
    }
}
```

Why track two booleans? Because there are two ways an engine's scroll-box direction changes:
1. **A player scrolls the value box on the side of an engine** (`cms$syncingDirection` is `false`, so `cms$userChangedDirection` becomes `true`).
2. **Our own mod auto-flips a newly attached engine** to match an existing engine on the shaft (`cms$syncingDirection` is `true`, so it doesn't pretend the player clicked it!).

#### B. Letting Multiple Engines Find the Same Shaft (`cms$getShaft`)

Injects at `@At("HEAD")` on `getShaft()` with `cancellable = true`:
- Checks `AllBlocks.STEAM_ENGINE.has(engineState)` first.
- Validates any cached `WeakReference<PoweredShaftBlockEntity>` using `SteamEngineBlock.isShaftValid(engineState, shaft.getBlockState())` **and** `shaft.canBePoweredBy(this.worldPosition)`.
- If invalid or null, checks `this.worldPosition.relative(facing, 2)` for a `PoweredShaftBlockEntity` and caches it in `this.target`.

#### C. Fixing Invalid-Tank / Broken-Boiler Zeroing (`cms$onTickInvalidShaft`)

Inside Create's `SteamEngineBlockEntity.tick()`, when `tank == null || shaft == null || !isValid()`, vanilla Create runs:

```java
if (!shaft.getBlockPos().subtract(worldPosition).equals(shaft.enginePos))
    return;
if (shaft.engineEfficiency == 0)
    return;
...
shaft.update(worldPosition, 0, 0);
```

Notice the bug if we left that alone: in a 2-engine setup, `shaft.enginePos` only matches *one* of the engines, and `shaft.engineEfficiency` is the *max* efficiency! So if Engine #2's tank broke, vanilla Create could ignore Engine #2 (leaving **ghost SU** on the shaft!).

Our Mixin injects right at the `INVOKE` of `PoweredShaftBlockEntity;getBlockPos()Lnet/minecraft/core/BlockPos;` with `cancellable = true`:
- Checks `multiShaft.cms$isPoweredBy(this.worldPosition)` and `multiShaft.cms$getEngineEfficiency(this.worldPosition) == 0f` **for this specific engine**.
- If this engine is still active in the map while its boiler broke (and the tank chunk `isLoaded`), calls `shaft.update(this.worldPosition, 0, 0)` to zero out **only** this engine, leaving all other engines on the shaft running normally, and cancels the rest of `tick()`.

#### D. Auto-Aligning Boxer 180° & V-Engine 90° Directions (`cms$redirectShaftUpdate`)

Why do opposing 180° engines need direction alignment? In Create, `GeneratingKineticBlockEntity.convertToDirection(1, facing)` flips sign based on which direction the engine faces (`NORTH` vs `SOUTH`, `EAST` vs `WEST`). So two opposing engines both set to "Clockwise" by default actually want to push the shaft in **opposite** directions!

Our `@Redirect` intercepts the active `update` call (`ordinal = 1`) at the end of `SteamEngineBlockEntity.tick()`:
- Reads and clears `boolean userFlipped = this.cms$userChangedDirection`.
- If `efficiency > 0f && conveyedSpeedLevel != 0 && !shaft.hasSource()`:
  - **If the player manually flipped this engine (`userFlipped == true`):** pushes `multiShaft.cms$setPreferredDirection(conveyedSpeedLevel)` so the whole shaft reverses smoothly!
  - **Otherwise (`userFlipped == false`):** asks `int otherDir = multiShaft.cms$getActiveDirectionOtherThan(sourcePos)`. If another active engine is already spinning in the opposite sign (`(otherDir > 0) != (conveyedSpeedLevel > 0)`), we flip this engine's `movementDirection` scroll box (wrapped in `cms$syncingDirection = true/false`) and negate `conveyedSpeedLevel` so all pistons work together in harmony!
- Finally invokes `shaft.update(sourcePos, conveyedSpeedLevel, efficiency)`.

#### E. Cleaning Up on Block Removal (`cms$onRemove`)

```java
@Inject(method = "remove", at = @At("HEAD"))
private void cms$onRemove(CallbackInfo ci) {
    PoweredShaftBlockEntity cached = this.target.get();
    if (cached != null && !cached.isRemoved()) {
        cached.remove(this.worldPosition);
    }
}
```

When a Steam Engine block is broken, we ensure its cached `PoweredShaftBlockEntity` immediately receives `cached.remove(this.worldPosition)` right before `SmartBlockEntity.remove()` tears down the engine.

---

### File 6: `SteamEngineBlockEntityClientMixin.java`

Path: `src/main/java/com/createmultisteam/mixin/SteamEngineBlockEntityClientMixin.java`

```java
@Mixin(SteamEngineBlockEntity.class)
public abstract class SteamEngineBlockEntityClientMixin extends SmartBlockEntity {
    ...
    @Redirect(
            method = "spawnParticles",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity;engineEfficiency:F",
                    opcode = Opcodes.GETFIELD
            )
    )
    private float cms$getOwnEfficiency(PoweredShaftBlockEntity shaft) {
        return ((MultiSteamShaftAccess) shaft).cms$getEngineEfficiency(this.worldPosition);
    }
}
```

In vanilla Create, `spawnParticles()` checks `if (!ste.isPoweredBy(worldPosition) || ste.engineEfficiency == 0) return;`.
If Engine A is hot (`1.0f`) and Engine B on the same shaft is attached to a cold/unheated boiler (`0.0f`), `ste.engineEfficiency` on the shaft is `1.0f`—so Engine B would puff fake steam! This client-only `@Redirect` swaps that single `GETFIELD` read for `cms$getEngineEfficiency(this.worldPosition)`, keeping cold engines silent while hot engines puff normally.

---

## 6. How to Compile & Install

### Building the `.jar`

Open a terminal inside the `create_multi_steam/` folder.

**Linux / macOS:**

```bash
cd create_multi_steam
unset JRE_HOME
export JAVA_HOME=/path/to/your/jdk-21
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew build
```

**Windows (PowerShell):**

```powershell
cd create_multi_steam
$env:JRE_HOME = $null
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

.\gradlew.bat build
```

When the build finishes with `BUILD SUCCESSFUL`, your compiled mod JAR is right here:

```text
build/libs/create_multi_steam-1.0.0.jar
```

### Installing into Minecraft

Your mod requires:
- **Minecraft:** `1.21.1` (`[1.21.1,1.21.2)`)
- **NeoForge:** `21.1+` (built against `21.1.268`)
- **Create:** `6.0.x` (`[6.0.0,7.0.0)`, built against `6.0.11-346`)

Install `create_multi_steam-1.0.0.jar` alongside **Create 6.0.x** in your launcher's `mods/` folder:
- **Prism Launcher:** Select your NeoForge `1.21.1` instance → **Edit** → **Mods** → **Add file** → pick `build/libs/create_multi_steam-1.0.0.jar` (alongside Create 6.0.x).
- **CurseForge App:** Right-click your NeoForge `1.21.1` profile → **Open Folder** → drop `create_multi_steam-1.0.0.jar` into `mods/`.
- **Official Minecraft Launcher:** Put `create_multi_steam-1.0.0.jar` and Create 6.0.x into `~/.minecraft/mods/` (Linux), `~/Library/Application Support/minecraft/mods/` (macOS), or `%APPDATA%\.minecraft\mods\` (Windows).

### Quick In-Game Test Recipe (Creative Mode)

1. **Build Boiler #1 (Baseline):**
   - Place a `2×2` base of **Blaze Burners** (use **Creative Blaze Cakes** or feed them fuel—a `2×2×2` Fluid Tank gives up to boiler level 2, which runs 1–2 engines at full 100% efficiency, while a `2×2×4` Fluid Tank gives level 4+) with a **Mechanical Pump** supplying Water.
   - Attach **1 Steam Engine** on the side of the boiler tank, and place **1 Shaft** 2 blocks away in front of the engine (perpendicular to the engine).
   - Equip **Engineer's Goggles** and look at the Steam Engine (or attach a Stressometer to the shaft): you should read **`16,384 SU`** at **`64 RPM`**.
2. **Add Engine #2 (Boxer 180° or V-Engine 90°):**
   - Build Boiler #2 either on the **exact opposite side** of that same Shaft (180° boxer—2 blocks away on the other side) or at a **90° right angle** (V-engine—2 blocks away from the shaft, perpendicular to its spin axis).
   - Attach **Steam Engine #2** facing the **same existing Powered Shaft**.
   - Look with Engineer's Goggles: both pistons animate smoothly in sync, and the capacity jumps to **`32,768 SU`** at **`64 RPM`**!
3. **Optional 4-Way Radial Test:**
   - Attach engines on all **4 perpendicular faces** around one horizontal (or vertical!) shaft → **`65,536 SU`** at **`64 RPM`**.
   - Break one engine or extinguish one boiler: the remaining engines keep running without ghost SU, and an unheated engine stops puffing steam particles!

> [!TIP]
> **Why does a Level-2+ Blaze-Cake Boiler's tooltip say `32,768 su`, while 1 Steam Engine only outputs `16,384 SU`?**
> In vanilla Create, **one Steam Engine block is hard-capped at `16,384 SU`** (`SteamEngineBlockEntity.tick()` clamps per-engine `efficiency` to `0..1`), whereas a boiler tank's Goggle tooltip (`BoilerData.addToGoggleTooltip`) displays the boiler's *potential* heat capacity (`Math.max(boilerLevel, attachedEngines)`—so a Level-2 Blaze-Cake boiler with 1 engine attached says `32,768 su via 1 engine` because it can support **2** full engines).
>
> - Attaching **1 engine each from two Level-2 boilers** onto one shaft gives **`16,384 + 16,384 = 32,768 SU`** on the Stressometer (and breaking one drops it cleanly to **`16,384 SU`**).
> - To harvest the full potential of two Level-2 boilers onto one shaft, attach **2 engines to each Level-2 boiler (4 engines total)** for **`65,536 SU`**!

---

## 7. Troubleshooting (Top 5 Beginner Pitfalls)

### 1. Wrong Java Version / `Unsupported class file major version` / Missing `javac`

- **Symptoms:**
  - `Unsupported class file major version 69` (that's Java 25!) or `52` / `61` (Java 8 / 17).
  - `Cannot find a Java installation on your machine ... matching {languageVersion=21}`.
  - `javac: command not found`.
- **Why it happens:** Gradle picked up a system JRE, Java 17, or Java 25 (often via a pre-set `JRE_HOME` environment variable).
- **Exact Fix:**
  1. Install a full **JDK 21** (not a JRE).
  2. Run `unset JRE_HOME` (Linux/macOS) or `$env:JRE_HOME = $null` (Windows PowerShell).
  3. Set `JAVA_HOME` to your JDK 21 folder and prepend `$JAVA_HOME/bin` to `PATH`.
  4. Verify both `java -version` and `javac -version` output `21.x.x`.
  5. In IntelliJ IDEA, also check **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JVM** is set to **JDK 21**.

### 2. Mixin Silently Does Nothing or Crashes with `MixinApplyError` / `InvalidInjectionException`

- **Symptoms:**
  - Game boots, but a second engine still refuses to connect (Mixin never loaded!).
  - Crash on startup saying `InvalidInjectionException: @At("INVOKE") on ... could not find target` or `MixinApplyError`.
- **Why it happens:**
  1. Missing `[[mixins]]` block (`config="${mod_id}.mixins.json"`) in `src/main/templates/META-INF/neoforge.mods.toml`.
  2. Typo in `"package"` or class list inside `src/main/resources/create_multi_steam.mixins.json`.
  3. Wrong method/field descriptor string (e.g., forgetting the trailing `;` in `Lnet/minecraft/core/BlockPos;` or passing the wrong `ordinal`).
- **Exact Fix:**
  - Confirm `neoforge.mods.toml` has `[[mixins]]` pointing to `"${mod_id}.mixins.json"`.
  - Confirm `create_multi_steam.mixins.json` lists `"PoweredShaftBlockEntityMixin"` and `"SteamEngineBlockEntityMixin"` under `"mixins"`.
  - Re-run `javap -p -s -c` on Create's `.class` file to copy the **exact** target descriptor and verify the `ordinal` index (remember `ordinal` starts at `0`!).

### 3. Dedicated Server Crash: `InvalidMixinException: Cannot find method spawnParticles` (or `ClassNotFoundException`)

- **Symptoms:** Singleplayer works fine, but starting `./gradlew runServer` or uploading the `.jar` to a multiplayer server crashes during startup with `Cannot find method spawnParticles` (or missing client rendering classes).
- **Why it happens:** `spawnParticles()` is marked `@OnlyIn(Dist.CLIENT)` in Create, so dedicated servers remove it completely. If a Mixin targeting it is listed under `"mixins"` instead of `"client"`, the dedicated server tries to inject into a method that doesn't exist!
- **Exact Fix:** In `src/main/resources/create_multi_steam.mixins.json`, keep client-only Mixins strictly inside `"client"`:
  ```json
  "mixins": [
    "PoweredShaftBlockEntityMixin",
    "SteamEngineBlockEntityMixin"
  ],
  "client": [
    "SteamEngineBlockEntityClientMixin"
  ]
  ```

### 4. Missing `cancellable = true` OR Putting Helper Classes Inside the `.mixin` Package

- **Symptoms:**
  - Runtime crash: `org.spongepowered.asm.mixin.injection.callback.CancellationException: The call ... is not cancellable`.
  - Startup crash: `IllegalClassLoadError` or `MixinTransformerError: Invalid mixin package ... EngineData / MultiSteamShaftAccess is not a @Mixin`.
- **Why it happens:**
  - Calling `ci.cancel()` or `cir.setReturnValue(...)` is forbidden unless `@Inject(..., cancellable = true)` explicitly permits cancellation.
  - Mixin claims **exclusive ownership** over the package listed in `"package": "com.createmultisteam.mixin"`. Regular non-`@Mixin` classes, records, and duck interfaces **cannot** live inside `com.createmultisteam.mixin`!
- **Exact Fix:**
  - Always include `cancellable = true` on any `@Inject` that calls `ci.cancel()` or `cir.setReturnValue(...)`.
  - Keep non-mixin classes and duck interfaces (`EngineData`, `MultiSteamShaftAccess`) in a separate package like `com.createmultisteam.shaft`.

### 5. Create / NeoForge / Ponder / Flywheel Version Mismatch or Stale Gradle Cache

- **Symptoms:**
  - Compile errors inside `build.gradle` sync (`Could not find ...`), `NoSuchMethodError` in-game, or NeoForge refusing to launch with *"Mod create_multi_steam requires create [6.0.0,7.0.0)"*.
- **Why it happens:**
  - In `build.gradle`, Create (`6.0.11-346`) has `transitive = false`, so changing `create_version` in `gradle.properties` without updating matching `ponder_version` (`1.0.92`), `flywheel_version` (`1.0.7`), and `registrate_version` (`MC1.21-1.3.0+67`) causes mismatches.
  - Or a player dropped an older Create `0.5.x` JAR into `mods/` instead of Create `6.0.x`.
  - Or an interrupted download left a corrupted file inside `.gradle/caches`.
- **Exact Fix:**
  - Double-check Create's `.pom` / `.module` in Gradle's cache if you ever bump `create_version`, and keep `neoforge.mods.toml` aligned (`[6.0.0,7.0.0)` for Create `6.0.x`, `[21.1,)` for NeoForge).
  - To recover from a stale or broken Gradle dependency cache, run:
    ```bash
    ./gradlew --refresh-dependencies clean build
    ```

---

Congratulations—you now understand how **Create: Multi-Steam** works from `gradle.properties` all the way down to JVM bytecode! Try experimenting next by tweaking `speedModifier()` in `EngineData.java` or inspecting other Create blocks with `javap -p -s -c` to build your own addon.
