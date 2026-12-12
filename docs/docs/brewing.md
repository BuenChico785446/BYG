---
title: Brewing
sidebar_position: 10
description: brewing
---

# Brewing

## Potion of Clarity

If Baobab content and the Clarity brewing option are both on, you can brew the **Potion of Clarity**. It uses the normal brewing stand:

| Step | Base | Ingredient | Result |
|---|---|---|---|
| 1 | Water bottle | Baobab Powder | Potion of Clarity |
| 2 | Potion of Clarity | Gunpowder | Splash Potion of Clarity |
| 3 | Splash Potion of Clarity | Dragon's Breath | Lingering Potion of Clarity |

The potion lasts 300 ticks (15 seconds). While Clarity is active you **cannot receive any other potion effect**, and drinking it removes all effects you already have. Baobab Powder is crafted from Baobab Fruit (1 fruit gives 1 powder).

The option is `clarityPotionBrewingEnabled` in the [item settings](getting-started/configuration.md#item-settings).

## Potion of Regeneration

[Rich Mineral Salts](items-and-food/misc-items.md#mineral-salts) from the Dead Sea give a second way to brew the vanilla **Potion of Regeneration**, without a Ghast Tear:

| Base | Ingredient | Result |
|---|---|---|
| Awkward Potion | Rich Mineral Salts | Potion of Regeneration |

It also works on splash and lingering Awkward Potions. The result is the ordinary vanilla potion, so Redstone, Glowstone Dust, Gunpowder and Dragon's Breath work on it as usual.

The option is `regenerationBrewingEnabled` in the [item settings](getting-started/configuration.md#item-settings). It does nothing while `mineralSandContentEnabled` is off.
