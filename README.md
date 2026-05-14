# Epic Fight Mob Disabler

A NeoForge 1.21.1 mod that disables Epic Fight combat patches on selected mobs.

- **Minecraft:** 1.21.1
- **Loader:** NeoForge 21.1.219
- **Java:** 21
- **Required dependency:** [Epic Fight](https://modrinth.com/mod/epic-fight) ≥ 21.17.0

## Setup

Run `./gradlew runClient` to launch a dev client with Epic Fight loaded.
The Modrinth version id for Epic Fight 21.17.1 / NeoForge 1.21.1 is already
pinned in `gradle/libs.versions.toml` (`BWo6bwu3`). Bump it there when you
upgrade Epic Fight — look up the new id via `GET https://api.modrinth.com/v2/project/epic-fight/version`.

## Project layout

```
build.gradle                   ModDevGradle, runs, deps
settings.gradle                Plugin management + project name
gradle.properties              Mod identity (id, version, authors…)
gradle/libs.versions.toml      Version catalog (MC, NeoForge, Epic Fight)
src/main/java/com/payangar/efmobdisabler/EpicFightMobDisabler.java
src/main/resources/META-INF/neoforge.mods.toml
src/main/resources/pack.mcmeta
```
