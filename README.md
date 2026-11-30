# Carpet Panyaaa Addition

A [Carpet](https://modrinth.com/mod/carpet) extension that adds `/view`, `/simulation`, `/customload` and `/handrestock` commands, rules for fake players and random ticks, and optimizations that keep the results exactly the same as without it.

Built with Stonecutter for Minecraft 1.21.11, 26.1–26.1.2, 26.2 and 26.3.

## Requirements

- [Carpet](https://modrinth.com/mod/carpet)
- [Fabric API](https://modrinth.com/mod/fabric-api)
- Java 21 for 1.21.11, Java 25 for 26.1 and newer

## Common settings

### Mod version

`mod.version` in `stonecutter.properties.toml`.

### Minecraft versions

1. `versions(...)` and `vcsVersion` in `settings.gradle.kts`
2. A table for each version in `stonecutter.properties.toml`
3. `stonecutter active` in `stonecutter.gradle.kts`: the newest version

### Differences between versions

Write the code for the newest version. When a name differs in an older version, add a replacement to `stonecutter.gradle.kts`. It is a plain string replacement over all sources in both directions, so keep the strings specific and one-to-one. Anything else goes in a `//? if` block, kept in one place where possible (for example `ChunkPositions` for `ChunkPos`, which became a record in 26.1).

### Dependency versions

Versions are fixed per Minecraft version in `stonecutter.properties.toml`. Carpet and Lithium come from Modrinth's maven, by version number.

| What | Where to look it up |
|---|---|
| Fabric API, Fabric Loader, Loom | https://fabricmc.net/develop |
| Carpet, Lithium | the mod's "Versions" page on Modrinth, filtered by Minecraft version and Fabric |
| Stonecutter, loom-back-compat | https://maven.kikugie.dev |

When you raise Lithium, check that the explosion grid still matches it (`docs/verification.md`): `LithiumExplosionCompat` reads Lithium's internals.

## Development

```sh
./gradlew build                               # all Minecraft versions
./gradlew buildAndCollect                     # jars into build/libs/<version>/
./gradlew :26.3:runServer                     # one version; run/ is shared, so use a world of that version
./gradlew :26.3:runServer -PselfCheck         # with the self-check of parityOptimizations
./gradlew :26.3:runServer -PwithLithium       # with Lithium, to check the explosion grid against it
./gradlew "Set active project to <version>"
./gradlew "Reset active project"              # before committing
```

## Release

Write the notes for this release in `CHANGELOG.md`, raise `mod.version`, then:

```sh
git tag v<version>
git push origin main v<version>
```

The tag creates a GitHub Release, uploads to Modrinth, updates the Modrinth page from `.github/modrinth/project.json` and `docs/modrinth.md`, and posts to Discord.

To update only the Modrinth page, run the `modrinth-page` workflow from the Actions tab. It uses the files on the branch you choose.

| Repository setting | Value |
|---|---|
| variable `MODRINTH_PROJECT_ID` | Modrinth project ID. Until set, only the GitHub Release is made |
| secret `MODRINTH_TOKEN` | Token with Create, Read, Write versions and Read, Write projects |
| secret `DISCORD_WEBHOOK_URL` | Optional |

Create the Modrinth project before the first upload.

## License

[MIT](LICENSE)
