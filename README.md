# 🎡 Spell Wheel

A client-side Fabric mod for Minecraft 1.20.1 that adds a toggleable radial **Spell Wheel** and a compact vanilla-style spell bar for **Spell Engine**.

> [!IMPORTANT]
> **Compatibility Notice:** This mod **only** supports **Spell Engine `0.15.12+1.20.1`** (exact version required). Newer versions of Spell Engine are not supported.

## ✨ Features

- **Radial Spell Selection**: Hold the wheel keybind (default `V`) to open the spell wheel, aim at a spell, and release to select it. Right-click to cancel.
- **Unified Use-Key Casting**: While enabled, the selected spell is automatically bound to your vanilla **Use Item** key (default right-click), removing the need for separate spell hotkeys.
- **Pagination & Details Panel**: Automatically paginates when you have many spells—use the **mouse wheel** to turn pages and hover over a spell to inspect its details panel.
- **Vanilla-Style Spell Bar**: Replaces the spell hotbar with a compact vanilla-inspired bar that highlights the active spell and displays its name.

## ⚙️ Configuration

### Keybinds

Customize the keybind under **Options -> Controls -> Key Binds -> Spell Wheel**:

- **Open spell wheel**: `V` (default)

### Config File

Located at `config/spell_wheel.json` (generated automatically on first launch):

```json
{
  "enabled": true,
  "wheelTransition": true,
  "showDetailsPanel": true
}
```

| Option | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Enables or disables spell wheel casting (disabling reverts to native Spell Engine keybinds). |
| `wheelTransition` | `true` | Enables or disables open, close, and page-turn transition animations. |
| `showDetailsPanel` | `true` | Shows or hides the spell details panel in the wheel UI. |

### Client Commands

Toggle or set options in-game via chat commands (changes are saved automatically; omit `true|false` to toggle):

- `/spell_wheel enabled [true|false]` — Enable or disable spell wheel casting
- `/spell_wheel transition [true|false]` — Enable or disable wheel transition animations
- `/spell_wheel details [true|false]` — Enable or disable the spell details panel
