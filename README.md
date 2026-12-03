<div align="center">

# 🐍🎲 Snakes & Ladders Online 🪜✨

### *by Team 7 — **No Game No Life***

*A cozy board game from overseas built in Java Swing with real-time networking & a match-history database.*

---

## 🌸 Table of Contents

- [What is this?](#-what-is-this)
- [Sneak Peek](#-sneak-peek)
- [Features](#-features)
- [How to Play](#-how-to-play)
- [Getting Started](#-getting-started)
- [How It Works](#-how-it-works)
- [Testing](#-testing)
- [Bumps Along the Way](#-bumps-along-the-way)
- [Meet the Team](#-meet-the-team)

---

## 🎀 What is this?

This is our team project for **Java Programming Lab 2 (자바프로그래밍실습 2)**.
We took the classic board game everyone played as a kid and gave it a little upgrade:

- 🏠 **Play together on one computer** (Local mode), or
- 🌐 **Play with friends on different computers** over the network (Host / Join),
- 💾 and every finished match is **saved to a database** — winners, rankings, pawn colours, and even the chat!

---

## 📸 Sneak Peek

<!-- Replace the paths below with your own screenshots. A GIF of a full turn is extra cute! -->

<table>
  <tr>
    <td align="center"><img src="docs/images/launcher.png" width="300"/><br/><b>🚪 Launcher</b><br/><sub>Host, Join, or play Local</sub></td>
    <td align="center"><img src="docs/images/lobby.png" width="300"/><br/><b>🛋️ Lobby</b><br/><sub>Waiting for friends to join</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/gameplay.png" width="300"/><br/><b>🎲 Gameplay</b><br/><sub>Roll, climb, slide, repeat</sub></td>
    <td align="center"><img src="docs/images/winner.png" width="300"/><br/><b>🏆 Winner!</b><br/><sub>Final ranking + play again</sub></td>
  </tr>
</table>

<div align="center">
<!-- Optional: a short GIF of a ladder climb or snake slide -->
<img src="docs/images/demo.gif" width="560"/>
</div>

---

## ✨ Features

| | Feature | |
|---|---|---|
| 🎲 | **Classic rules** | Roll the dice, climb ladders 🪜, slide down snakes 🐍 |
| 👯 | **2–4 players** | Each with their own pawn colour 🔴🟡🟢🔵 |
| 🏠 | **Local mode** | Pass-and-play on one computer |
| 🌐 | **Online mode** | One player hosts, the others join with the host's IP |
| 💬 | **Live chat** | Talk while you play, 한국어 OK 🇰🇷 |
| 🔁 | **Rematch** | "Play again" without leaving the room |
| 🏅 | **Leaderboard** | Type `/top` in chat to see the best players |
| 💾 | **Match history** | Results, rankings, colours and chat saved to MariaDB |
| 🛟 | **Drop-safe** | If someone disconnects mid-game, the turn passes on — no freezing! |

---

## 🎮 How to Play

1. 🚪 Open the game and choose **Host**, **Join**, or **Local**.
2. 🛋️ Wait in the lobby until everyone's in, then press **Start game**.
3. 🎲 On your turn, press **Roll dice** — your pawn moves that many squares.
4. 🪜 Land at the bottom of a ladder? **Climb up!**
5. 🐍 Land on a snake's head? **Slide down…** 😭
6. 🏆 First to reach square **100** wins!

## Rules 
!!! Must get an exact dice roll to get to 100 !!!


---

## 🚀 Getting Started

### 🧺 What you need

- ☕ **Java** (JDK 21)
- 📦 **Maven** (or Eclipse with Maven support)
- 🐬 **MariaDB** — *optional*, and only the **host** needs it. Without it the game still runs; matches just aren't saved.

### 🏃 Run it

**Option A — Eclipse**

```text
Right-click team7.Main → Run As → Java Application
```

**Option B — Terminal**

```bash
git clone https://github.com/EyLnC/No-Game-No-Life---Group-Project.git
cd No-Game-No-Life---Group-Project
mvn package
java -jar target/<your-jar-name>.jar
```

<!-- ✏️ Replace <your-jar-name> after running mvn package, or link a ready-made .jar from the Releases page -->

### 🌐 Playing online

1. 👑 **Host** chooses *Host a game* — your LAN IP shows up in the chat panel.
2. 🙋 **Friends** choose *Join a game* and type that IP.
3. 🔌 Everyone must be on the **same network**. The server uses port **5050**.

### 💾 Setting up the database (host only, optional)

1. Run `schema.sql` in MariaDB to create the tables.
2. Already have tables from an older version? Run `upgrade-color-chat.sql` too (safe to run twice).
3. Create your own `application-local.properties` with your DB login — see [`docs/network-db-setup.md`](docs/network-db-setup.md) §3.3.
   *(This file is git-ignored, so your password never ends up on GitHub 🔒)*

---

## 🧩 How It Works

```mermaid
flowchart LR
    A["🎮 Player 1<br/>Swing GUI"] <-->|TCP socket| S
    B["🎮 Player 2<br/>Swing GUI"] <-->|TCP socket| S
    C["🎮 Player 3<br/>Swing GUI"] <-->|TCP socket| S
    S["🖥️ GameServer<br/>port 5050<br/>one thread per player"] -->|JDBC, at match end| D[("🐬 MariaDB<br/>match history")]
```

**The server is the boss 👑** — it owns the rules, decides whose turn it is, and tells every player what happened. Players just send commands and draw what the server says.

### 📁 Project structure

```text
src/main/java/team7/
├── Main.java        🚪 launcher (Host / Join / Local)
├── gui/             🎨 Swing screens: GameFrame, BoardPanel, ControlPanel
├── model/           🧱 Board, players, snakes & ladders
├── service/         🎲 game logic: GameService, DiceService, BoardEventService
├── net/             🌐 GameServer, GameClient, Protocol, commands
└── db/              💾 GameDao, DatabaseConnector, MatchRecorder
docs/                📚 protocol, setup guide, design notes
```

<!-- ✏️ Adjust folder names if yours differ -->

### 🪄 Design patterns we used

| Pattern | Where | Why it's cute 💡 |
|---|---|---|
| **Command** | `ServerCommand` (Join, Start, Roll, Chat, Leaderboard) | Adding `/top` took **one new class + one line** — no giant `if/else`! |
| **Observer** | `ServerMessageListener` | The GUI just *listens* for server messages |
| **Singleton** | `DatabaseConnector` | One shared way to connect to the DB |
| **Simple Factory** | `MatchRepositoryFactory` | Picks the real DB or a "do-nothing" one |
| **Null Object** | `NoOpMatchRepository` | No DB? No crash — it quietly does nothing |
| **Decorator** | `AsyncMatchRepository` | Saves matches in the background so the game never freezes |

Plus **SOLID** principles throughout — e.g. `GameServer` went from **713 → 123 lines** by giving each class one job. ✂️

---

## 🧪 Testing

We wrote **JUnit tests** covering server logic, real socket connections, and real database saves 🧪

What we test:
- 🙅 rolling when it's not your turn
- 👥 duplicate or weird nicknames
- 🔌 a player disconnecting mid-game
- 🐬 the database being down
- 💬 chat with special characters

```bash
mvn test
```

---

## 🩹 Bumps Along the Way

Every project has its dramas. Here are some of ours 🫠

| 😵 Problem | 🔍 Cause | ✅ Fix |
|---|---|---|
| Project wouldn't compile | `GameClient.join(...)` was declared twice | Removed the duplicate |
| MariaDB wouldn't start on Mac | Old Homebrew MySQL files were left over | Moved the old config/data aside, reinstalled MariaDB |
| Chat messages showed the wrong sender | Local chat used the current-turn player | Chat now goes through the server, which knows who sent it |
| "Connection refused" | Joined before anyone was hosting | Start the Host first! 😅 |

<!-- ✏️ Add your teammates' favourite bugs too! -->

---

## 💖 Meet the Team

<div align="center">

| <img src="docs/images/avatar-eya.png" width="100"/> | <img src="docs/images/avatar-2.png" width="100"/> | <img src="docs/images/avatar-3.png" width="100"/> | <img src="docs/images/avatar-4.png" width="100"/> |
|:---:|:---:|:---:|:---:|
| **Eya** | **Sarah** | **Zhansaya** | **Anastasiya** |
| 🌐 Networking & 💾 Database | ✏️ *role* | ✏️ *role* | ✏️ *role* |
| [@EyLnC](https://github.com/EyLnC) | ✏️ *@github* | ✏️ *@github* | ✏️ *@github* |

</div>

<!-- Avatars can be cartoon/pixel versions of yourselves, or your pawn colours! -->

### 🤖 About AI use

We used AI tools as a helper for debugging, design discussions and translation (Korean ↔ English).
Every design decision was made by the team, and each of us can explain our own part of the code.

---

<div align="center">

Made with ☕, 🎲 and a lot of 🐍 by **Team 7 — No Game No Life**

*Java Programming Lab 2 · 2026*

⭐ *If you made it to square 100, leave us a star!* ⭐

</div>
