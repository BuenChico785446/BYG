---
title: Fungal Skeleton
sidebar_position: 5
description: The Fungal Skeleton - spawn biome, ranged attack, combat stats and drops.
---

# Fungal Skeleton

<BiomeScreenshot id="fungal_skeleton" name="Fungal Skeleton" />

*A bleached skeleton with mushrooms sprouting from its skull, and a nasty habit of spitting them at you.*

A hostile skeleton variant that never carries a bow. It only appears if Fungal Skeleton content (`fungalSkeletonContentEnabled`) is enabled. See [Creature Settings](../getting-started/configuration.md#creature-settings) and the [Content Settings](../getting-started/configuration.md#content-settings) to adjust its spawn weight or disable it.

| Stat | Value |
|---|---|
| Spawn biome | [Fungal Jungle](../biomes/tropical-and-islands.md#byg_fungal_jungle) |
| Spawn weight | 20 (`fungalSkeletonSpawnWeight`) |
| Group size | 2-3 |
| Health | 24 |
| Movement speed | 0.25 |
| Ranged attack | Mushroom blob, 3 damage |
| Attack range | 12 blocks |
| Experience | 10 |
| Drops | 0-2 Bones; rarely a Purple Glowshroom |

## Behaviour

- **Spits a blob of mushroom from its mouth** instead of shooting arrows. It closes in until you are within 12 blocks and in sight, then stands still and fires roughly every one and a half to three seconds, more often the closer you are.
- Each spit is telegraphed: the skeleton tilts its head back, then snaps it forward and the blob leaves about half a second after the wind-up starts, with a spitting sound. Strafing as the head snaps forward is the moment to dodge.
- The blob is lobbed in a slight arc at your chest, higher the further away you are. It is less accurate on Easy and very accurate on Hard.
- A blob bursts into bits of mushroom on whatever it hits. It never hurts other Fungal Skeletons or [Fungal Zombies](fungal-zombie.md), so a mixed pack can fire through its own ranks.
- Unlike a vanilla skeleton it **does not burn in daylight**, although it still prefers to keep to the shade.
- It swims and wades straight through water to reach you rather than walking around it.
- It is undead, so Smite works on it and Instant Health hurts it.

## Drops

- 0-2 Bones, plus up to one more per level of Looting. It never drops arrows.
- A Purple Glowshroom about 2.5% of the time, only when a player kills it. Each level of Looting adds about 0.5%, for 4% at Looting III. This drop needs glowshroom content (`glowshroomContentEnabled`) to be on.

## Credits

The Fungal Skeleton's model and textures were contributed by Whatevernick.
