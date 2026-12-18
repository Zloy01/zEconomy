# zEconomy

A lightweight economy plugin for Spigot / Paper with SQLite or MySQL storage. Placeholders work **without PlaceholderAPI**. Compatible with Minecraft 1.8 through the latest versions.

Author: [t.me/x_zloy](https://t.me/x_zloy)

---

## Features

- **SQLite and MySQL** — switch with one config key, drivers are shaded into the jar
- **Placeholders without PlaceholderAPI** — other plugins integrate via ServicesManager; with PAPI installed the same placeholders work through it too
- **/pay** — player-to-player transfers (minimum amount, no self-pay)
- **Balance top** with caching and per-position placeholders
- **Balance by nickname** — including offline players
- **Asynchronous DB writes** — single-threaded background queue, server main thread is never blocked
- **Offline balance cache** (TTL) — frequent queries don't hit the database
- **Keep-alive** — MySQL connection check in the autosave task, automatic reconnect
- **Operation history** — stored in the database and in `logs/economy.log`, viewable with pagination
- **Database migration** — `/zeconomy migrate` moves players and history between SQLite and MySQL
- **CSV export / import** — backup and transfer of balances
- **Limits** — starting balance, max balance, minimum for set
- **Autosave** of all online balances
- Everything visible to players (messages, error texts, currency names) is configurable in `config.yml`

## Commands

| Command | Description | Permission |
|---|---|---|
| `/zbalance` | Your balance | — |
| `/zbalance [player]` | Another player's balance | `zeconomy.balance` (op) |
| `/zbalance top` | Top 10 richest | `zeconomy.top` (everyone) |
| `/zbalance pay <player> <amount>` | Send money | `zeconomy.pay` (everyone) |
| `/zeconomy give <player> <amount>` | Give money | `zeconomy.admin` (op) |
| `/zeconomy take <player> <amount>` | Take money | `zeconomy.admin` (op) |
| `/zeconomy set <player> <amount>` | Set balance | `zeconomy.admin` (op) |
| `/zeconomy giveall <amount>` | Give to everyone online | `zeconomy.admin` (op) |
| `/zeconomy history <player> [page]` | Operation history | `zeconomy.admin` (op) |
| `/zeconomy migrate <sqlite\|mysql>` | Migrate the database | `zeconomy.admin` (op) |
| `/zeconomy export` | Export balances to CSV | `zeconomy.admin` (op) |
| `/zeconomy import` | Import balances from CSV | `zeconomy.admin` (op) |
| `/zeconomy reload` | Reload the config | `zeconomy.admin` (op) |

Aliases: `/zbalance` → `coins`, `zbal`, `zmoney`, ...; `/zeconomy` → `ecoz`, `zloyeco`.

## Placeholders

Work without PlaceholderAPI (via ServicesManager); with PAPI installed they are also available as `%zeconomy_...%`:

| Placeholder | Value |
|---|---|
| `%zeconomy_balance%` | Player's balance (1234567) |
| `%zeconomy_balance_formatted%` | Formatted balance (1.234.567) |
| `%zeconomy_balance_<nickname>%` | Balance by nickname, including offline |
| `%zeconomy_balance_formatted_<nickname>%` | Formatted balance by nickname |
| `%zeconomy_have_<amount>%` | `allow` / `deny` — enough money or not |
| `%zeconomy_top_position%` | Player's position in the top |
| `%zeconomy_top_name_<n>%` | Name at top position n |
| `%zeconomy_top_balance_<n>%` | Balance at top position n |

The top is cached (`top-cache-seconds`); `<n>` is any number from 1 up to the cache size.

## Installation

1. Download `zEconomy-3.0.1.jar` (or build it yourself, see below)
2. Put the jar into the server's `plugins/` folder
3. Restart the server — `plugins/zEconomy/config.yml` will be created
4. If needed, switch to MySQL (`database.type: mysql`) and restart the server

Soft dependencies (optional): **PlaceholderAPI**.

## Building from source

Requires JDK 17+ and [Maven](https://maven.apache.org/download.cgi).

- Windows: run **`build.bat`** — it builds the jar and places it in the project root
- Any OS: `mvn clean package`, the jar is in `target/`

The plugin targets Java 8 and runs on servers with Java 8+.

## Notes

- **Migration** (`/zeconomy migrate`) clears the target tables before copying
- **CSV import** replaces balances from `balances-import.csv` (format: `nickname,balance`, lines starting with `#` are comments)
- `/zbalance pay` works with online players only
- Changing `database.type` requires a server restart (or use migrate)
