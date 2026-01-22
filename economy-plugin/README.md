# 💵 Economy Plugin

Full-featured economy system for Hytale servers with commands, GUI, and player management.

***

## 📦 Features

### Player Commands

| Command | Aliases | Description | Permission |
|---------|---------|-------------|------------|
| `/balance [player]` | `/bal`, `/money` | Check balance | `economy.balance` |
| `/pay <player> <amount>` | `/send` | Send money | `economy.pay` |
| `/baltop [page]` | - | Top richest players | `economy.baltop` |

### Admin Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/eco reload` | Reload configuration | `economy.admin.reload` |
| `/eco rebuildcache` | Rebuild player cache | `economy.admin` |
| `/eco set <player> <amount>` | Set exact balance | `economy.admin` |
| `/eco give <player> <amount>` | Give money to player | `economy.admin.give` |
| `/eco take <player> <amount>` | Take money from player | `economy.admin.take` |
| `/eco reset <player>` | Reset to starting balance | `economy.admin.reset` |

***

## 🚀 Installation

### Requirements

- **Vault Plugin** 1.0.0+ (required dependency)
- **Hytale Server** 1.0+
- **Java** 17+

### Step-by-Step Installation

1. Install Vault first:
   - Copy Vault-1.0.0.jar to server/mods/
2. Install Economy:
   - Copy Economy-1.0.0.jar to server/mods/
3. Start server and configure:
   - Edit vault-plugin/config.yml and economy-plugin/config.yml

# 💵 Economy Plugin

Full-featured economy system for Hytale servers with commands, GUI, and player management.

***

## 📦 Features

- Player Commands: `/balance`, `/pay`, `/baltop`
- Admin Commands: `/eco set/give/take/reset`, `/eco reload`, `/eco rebuildcache`
- Async database operations and caching
- Transaction logging and permissions

## Installation

Place built jar in `server/mods/` alongside `Vault-1.0.0.jar` and start the server.

***

## Configuration

See `economy-plugin/config.yml` for options (currency, starting balance, baltop, payments).

## LICENSE
MIT

# 💵 Economy Plugin

Full-featured economy system for Hytale servers with commands, GUI, and player management.

## Features

- Player commands: `/balance`, `/pay`, `/baltop`
- Admin commands: `/eco set/give/take/reset/reload`
- Async DB operations via Vault
- Balance caching and leaderboards

## Installation

Copy `economy-plugin/build/libs/*.jar` to `server/mods/` and ensure Vault is installed.

## Configuration
See `economy-plugin/config.yml`.

## License
MIT

