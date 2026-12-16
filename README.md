# Ya.Rover

[![Modrinth](https://img.shields.io/badge/Modrinth-Ya.Rover-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/ya.rover)
[![Build](https://github.com/BigTows/ya.rover-minecraft/actions/workflows/build.yml/badge.svg)](https://github.com/BigTows/ya.rover-minecraft/actions/workflows/build.yml)
![AI-generated: code, model and textures](https://img.shields.io/badge/AI--generated-code%2C%20model%2C%20textures-8A63D2)

A tameable delivery rover for Minecraft 1.21.11 (Fabric and NeoForge). It follows you, swims with folded wheels and carries your stuff.

> Unofficial fan project. Not affiliated with, endorsed by or sponsored by Yandex. The Yandex name and logo belong to their owner and are not covered by this project's license.

## In game

| Action | Result |
|---|---|
| Right click a wild rover with an iron ingot | Tame it (1 in 3 chance) |
| Right click | Open the trunk, 27 slots |
| Sneak + right click | Wait here / follow me |
| Right click with an iron ingot | Repair a damaged rover |
| Music from a jukebox nearby | It dances |

The rover never fights: it drives away when hit.

Rovers do not spawn in the world. Craft one and put it down, it is yours right away:

![Crafting recipe: iron ingots on both sides, redstone, chest and minecart down the middle](docs/recipe.png)

In creative there is also a spawn egg, which makes a wild rover.

Requires [GeckoLib](https://modrinth.com/mod/geckolib), plus [Fabric API](https://modrinth.com/mod/fabric-api) on Fabric.

## Development

Run Gradle on JDK 25.

| Command | What it does |
|---|---|
| `./gradlew build` | Build both jars and run the rule tests |
| `./gradlew :rover-fabric:runClient`, `:rover-neoforge:runClient` | Start the game with the mod |
| `./gradlew :rover-fabric:runClientGameTest` | Full playthrough in a real client |
| `./gradlew :rover-neoforge:runSmoke` | Short in-game check on NeoForge |

- `model/`: Blockbench geometry and animations, packed into both jars
- `rover-core/`: rules without Minecraft classes
- `rover-common/`: the mob, its trunk and renderer
- `rover-fabric/`, `rover-neoforge/`: loader entry points

## Release

1. Set `mod_version` in `gradle.properties` and commit.
2. Push a matching tag, such as `v0.1.0`.

The release workflow attaches both jars to a GitHub release. It also uploads them to [Modrinth](https://modrinth.com/project/ya.rover), which needs the `MODRINTH_TOKEN` repository secret.
