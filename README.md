# Biome Preserves

A NeoForge mod for Minecraft 1.21.1. Jar a biome, carry it home, and open the lid.

## How it works

1. Place an empty Preserve Jar and right-click it to draw out the biome around it. The land dies and becomes Barren Land: the ground dries up, plants vanish and trees lose their leaves.
2. Place the filled jar somewhere else and open it. The biome spreads outward one ring at a time, changing natural ground, snow and small plants.
3. The jar refills with the biome it replaced, so you can switch it back. Spread over Barren Land, it revives the land and the jar ends up empty.

Don't break a jar while it's open, or the biome is lost. Set `barrenLand` to `false` in the config to collect biomes without harming the land.

A redstone signal also opens jars.

| Jar | Default radius | Key ingredients |
|---|---|---|
| Preserve Jar | 8 blocks | 1 netherite ingot |
| Large Preserve Jar | 20 blocks | 2 netherite ingots, 1 nether star |

Craft a filled jar by itself to empty it. Nether biomes, End biomes and the Deep Dark can't be jarred.

## Compatibility

Biomes from other mods work automatically. The Pale Garden and Dappled Forest from Vanilla Backport have their own ground and plants. Vanilla Backport is optional.

## Datapacks

- `data/biomepreserves/data_maps/worldgen/biome/surface.json`: ground (`top`, `under`, optional `patch`) and `plants` for each biome
- `data/biomepreserves/tags/worldgen/biome/cannot_be_jarred.json`: biomes jars can't hold
- `data/biomepreserves/tags/worldgen/biome/protected.json`: biomes that can't be jarred or replaced
- `data/biomepreserves/tags/block/convertible.json`: ground blocks a spreading biome may change
- `data/biomepreserves/tags/block/wild_plants.json`: extra plants that die when a biome is collected

## Building

Requires Java 21. Run `./gradlew build` (`gradlew.bat build` on Windows). The mod jar appears in `build/libs`.

## License

[MIT](LICENSE)
