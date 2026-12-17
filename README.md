# Ya.Rover

[![Modrinth](https://img.shields.io/badge/Java-Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/ya.rover)
[![CurseForge](https://img.shields.io/badge/Bedrock-CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft-bedrock/addons/ya-rover)
[![Build](https://github.com/BigTows/ya.rover-minecraft/actions/workflows/build.yml/badge.svg)](https://github.com/BigTows/ya.rover-minecraft/actions/workflows/build.yml)
![AI-generated: code, model and textures](https://img.shields.io/badge/AI--generated-code%2C%20model%2C%20textures-8A63D2)

A tameable delivery rover for Minecraft. It follows you, swims with folded wheels and carries your stuff.

![A rover on a path next to a pond](docs/rover.png)

## Download

- **Java**: [Modrinth](https://modrinth.com/mod/ya.rover)
- **Bedrock**: [CurseForge](https://www.curseforge.com/minecraft-bedrock/addons/ya-rover)

Both are also attached to every [GitHub release](https://github.com/BigTows/ya.rover-minecraft/releases).

| Minecraft | Loaders |
|---|---|
| Java 26.3, 26.2, 1.21.11, 1.21.1 | Fabric, NeoForge |
| Java 1.20.1 | Fabric, Forge |
| Bedrock 26.30 and newer | Add-on, in testing |
| Bedrock 1.21.0 | Separate add-on with `1.21.0` in the file name, not tested in game yet |

> Unofficial fan project. Not affiliated with, endorsed by or sponsored by Yandex. The Yandex name and logo belong to their owner and are not covered by this project's license.

## In game

| Action | Result |
|---|---|
| Right click a wild rover with an iron ingot | Tame it (1 in 3 chance) |
| Right click | Open the trunk, 27 slots |
| Sneak + right click | Wait here / follow me |
| Right click with an iron ingot | Repair a damaged rover |
| Music from a jukebox nearby | It dances |

The rover never fights: it drives away when hit. Players cannot hurt it.

From December 17 to January 10 it wears a New Year garland with running lights.

At night it lights up the ground around it.

Rovers do not spawn in the world. Craft one and put it down, it is yours right away:

![Crafting recipe: iron ingots on both sides, redstone, chest and minecart down the middle](docs/recipe.png)

In creative there is also a spawn egg, which makes a wild rover.

The Java mod requires [GeckoLib](https://modrinth.com/mod/geckolib), plus [Fabric API](https://modrinth.com/mod/fabric-api) on Fabric.

## Development

Run Gradle on JDK 25. JDK 21 and 17 are also needed for the older game versions. Every command builds one game version: the default is in `gradle.properties`, pick another with `-Pmc=1.21.1`.

| Command | What it does |
|---|---|
| `./gradlew build` | Build the jars for both loaders and run the rule tests |
| `./gradlew :rover-fabric:runClient` | Start the game with the mod, also `:rover-neoforge` and `:rover-forge` |
| `./gradlew :rover-fabric:runSmoke` | Play through the mod in a real client, works on every loader and version |
| `./gradlew :rover-fabric:runClientGameTest` | Longer playthrough, 1.21.11 on Fabric only |

- `versions/`: libraries and source folders for each game version
- `model/`: Blockbench geometry and animations, packed into every jar
- `rover-core/`: rules without Minecraft classes
- `rover-common/src/main/`: the mob, shared by all versions
- `rover-common/src/mc*/`: code and data that differ between game versions
- `rover-fabric/`, `rover-neoforge/`, `rover-forge/`: loader entry points
- `rover-bedrock/`: add-on for Bedrock; `./gradlew :rover-bedrock:build` makes the `.mcaddon`

## Release

Change `mod_version` in `gradle.properties` and push to `main`. Once every game version has been built, CI creates the matching tag, such as `v0.2.0`, attaches the jars to a GitHub release and uploads them to [Modrinth](https://modrinth.com/mod/ya.rover). The Bedrock add-on goes to the GitHub release and to [CurseForge](https://www.curseforge.com/minecraft-bedrock/addons/ya-rover). Pushes that keep the version are only built.

The uploads need the `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN` repository secrets. CI cannot open the game, so run the in-game scenario locally before changing the version.
