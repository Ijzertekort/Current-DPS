# Current DPS

A PvM-only RuneLite plugin for Old School RuneScape that calculates and displays your real-time DPS against attackable monsters — both in a mouse-hover tooltip and in an interactive OSRS-style sidebar calculator.

## Features

### Live Hover Tooltip
- Hover over any attackable NPC to see your real-time **DPS**, **Max Hit**, **Accuracy (%)**, and **Expected TTK**.
- Automatically reads your worn equipment (including ornament kits, Bounty Hunter variants, Clue scroll kits, and League overrides), boosted combat levels, active prayers (including Zeal, Piety, Rigour, Augury, Deadeye, Mystic Vigour), attack style, autocast spell, Slayer task, Wilderness status, and live **Soulreaper axe** soul stacks.
- **Live Solo & Party Defence Drain Tracking**: automatically tracks defence-draining special attacks landed by you and your RuneLite Party members (`Elder maul`, `Dragon warhammer`, `Bandos godsword`, `Bone dagger`, `Dorgeshuun crossbow`, `Arclight`, `Emberlight`, `Tonalztics of Ralos`, `Accursed sceptre`, `Seercull`, `Eye of Ayak`), including boss defence floors.
- **Fully customizable tooltip settings**:
  - Toggle `Show Tooltip on Hover` and `Add 'View DPS' to right click menu`.
  - Optional configurable **Tooltip Hotkey** with both **Hold** and **Press to Toggle** modes.
  - Independently toggle **DPS**, **Max Hit**, **Accuracy**, **Expected TTK**, **Weapon Info**, and **Active Bonuses**.

### Interactive Sidebar DPS Calculator
- Right-click any attackable monster and select **`View DPS`** (or click **`Sync`** while in combat) to load your character and target in `[Live]` mode.
- Switch to any OSRS monster, toggle monster property tags (`On Task`, `Demon`, `Dragon`, `Undead`, elemental weaknesses, etc.), and edit your loadout in `[Custom]` mode:
  - **Gear**: interactive 11-slot OSRS Worn Equipment grid with searchable item picker and weapon-relevant total attack/strength bonuses.
  - **Style**: authentic OSRS combat style buttons with icons + autocast spell selector.
  - **Stats**: editable Base & Boosted combat stats (including Defence & Hitpoints) with one-click potion presets.
  - **Prayers**: compact OSRS prayer icon grid with automatic mutual-exclusivity rules.
  - **Def Drain**: full OSRS defence-reduction simulator with boss defence floor caps and live flat/% readout.
  - **Extra**: Wilderness, Charge spell, Mark of Darkness, Kandarin Hard Diary, and Soulreaper axe stacks.

## Accuracy & Combat Mechanics
Calculations follow the Old School RuneScape Wiki / `weirdgloop/osrs-dps-calc` integer-truncation formulas, including:
- Post-Project Rebalance elemental spell scaling & elemental weaknesses, Flat Armour, and accurate `0 -> 1` hit clamping.
- Weapon & set passives: Slayer helmet / Black mask, Salve amulet, Demonbane (`Emberlight`, `Arclight`, `Scorching bow`, `Purging staff`), Dragonbane (`DHL`, `DHCB`, `DHW`), `Osmumten's fang`, `Twisted bow`, `Tumeken's shadow`, `Scythe of vitur`, `Obligator` (size scaling & best-of-4 rolls), `Eye of Ayak`, `Soulreaper axe`, `Confliction gauntlets`, `Void / Elite Void`, `Crystal`, `Inquisitor's`, `Obsidian`, `Virtus`, `Blood Moon`, `Dharok's`, `Verac's`, `Karil's`, and `Ahrim's`.

## Credits
- Monster, equipment, alias, and spell datasets sourced from the [OSRS Wiki DPS Calculator](https://github.com/weirdgloop/osrs-dps-calc).
