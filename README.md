# World Backup

A Minecraft Fabric mod that automatically backs up your singleplayer worlds so you never lose progress.

## Features

- **Automatic backups** — Saves your world at configurable intervals (default: every 5 minutes)
- **Manual saves** — Press `K` for a quick save, or open the GUI and name your save
- **Pre-death snapshots** — Automatically saves before you die so you can restore if needed
- **Visual gallery** — Browse backups with screenshot previews, timestamps, and position info
- **One-click restore** — Select any save and restore your world to that exact state
- **Warp** — Teleport to the position where a backup was taken without restoring the full world
- **Configurable** — Adjust intervals, max backups, toggle features, all from the in-game settings

## Usage

| Key | Action |
|-----|--------|
| `J` | Open the World Backup GUI |
| `K` | Quick save the current world |

## Requirements

- Minecraft **1.21.11**
- Fabric Loader **0.18.0+**
- Fabric API

## Installation

1. Install [Fabric Loader](https://fabricmc.net/) for Minecraft 1.21.11
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) and place it in your `mods` folder
3. Download the latest `worldbackup-1.0.0.jar` from [Releases](https://github.com/Uipg9/WorldBackup/releases) and place it in your `mods` folder
4. Launch the game — press `J` to open the backup manager

## Building from Source

```bash
git clone https://github.com/Uipg9/WorldBackup.git
cd WorldBackup
./gradlew build
```

The built JAR will be in `build/libs/`.

## License

[MIT](LICENSE)
