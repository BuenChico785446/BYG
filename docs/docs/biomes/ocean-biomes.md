---
title: Ocean Biomes
sidebar_position: 9
description: Ocean biomes.
---

Ocean biomes.

## Dead Sea {#byg_dead_sea}

<BiomeScreenshot id="byg_dead_sea" name="Dead Sea" />

The Dead Sea is a hot ocean with dark water and a floor of black sand. Its sparse seafloor has rocky arches, stone pillars and spikes, caves, scattered bones, and occasional [shipwrecks](../structures.md#dead-sea-shipwreck). Small beds of [Mineral Sand](../blocks/sand-and-soil.md#mineral-sand) lie half buried in the seabed and along the shore, and break into salts that heal in water or brew Regeneration. Guardians are the biome's listed spawn, unless [Fishes! Undead, Rise Ye](#fishes-undead-rise-ye) is installed.

| | |
|---|---|
| Registry ID | `byg:byg_dead_sea` |
| Climate group | Desert |
| Default weight | 4 |
| Temperature | <TempBadge value={2.0} /> |
| Rainfall | 0.2 |
| Base height | -0.6 |
| Height variation | 0.3 |

### Fishes! Undead, Rise Ye

With the **Fishes! Undead, Rise Ye** mod installed, its undead fish haunt the Dead Sea in place of the guardians:

| Fish | How common | Group size |
|---|---|---|
| Fishbones | Most common | 3-6 |
| Bone Trout | Common | 1-3 |
| Guulfish | Rare | Alone |
| Fossor's Lure | Rare | Alone |

They count as hostile mobs and spawn by day as well as at night. Only a handful gather in one area at a time, and fish the Dead Sea spawned despawn like ordinary monsters once no player is nearby. A fish turned off in that mod's own config stays out of the Dead Sea too.

To keep the guardians instead, turn off `undeadFishInDeadSea` in the [Creature Settings](../getting-started/configuration.md#creature-settings).
