# Network & database: design (SOLID and design patterns)

Packages `team7.net` and `team7.db` (Eya). The GUI, model and service
packages are unchanged; the wire protocol is unchanged, so `GameFrame`
works exactly as before.

## Before → after

Before, `GameServer` (713 lines) did five jobs: open sockets, decide every
command, build every protocol line, collect match statistics and write them
to the database. `ClientHandler` chose the command with an `if / else if`
chain, and the server held a `GameDao` that could be `null`.

```mermaid
classDiagram
    direction LR
    class GameServer {
        sockets + threads only
    }
    class ClientHandler {
        reads/writes one socket
    }
    class ClientSession {
        <<interface>>
        +send()
        +getPlayer()
        +setPlayer()
    }
    class GameRoom {
        players, game state, broadcast, dispatch
    }
    class ServerCommand {
        <<interface>>
        +execute(room, sender, args)
    }
    class JoinCommand
    class StartCommand
    class RollCommand
    class ChatCommand
    class LeaderboardCommand
    class ServerMessages {
        builds protocol lines
    }
    class MatchRecorder {
        match stats to MatchRecord
    }
    class MatchRepository {
        <<interface>>
        +saveMatch()
        +findTopPlayers()
    }
    class GameDao {
        JDBC + PreparedStatement
    }
    class NoOpMatchRepository
    class AsyncMatchRepository
    class ConnectionProvider {
        <<interface>>
        +getConnection()
    }
    class DatabaseConnector {
        Singleton
    }

    GameServer --> GameRoom
    GameServer ..> ClientHandler : creates
    ClientHandler ..|> ClientSession
    ClientHandler --> GameRoom : handle(line)
    GameRoom --> ServerCommand : Map~String, ServerCommand~
    JoinCommand ..|> ServerCommand
    StartCommand ..|> ServerCommand
    RollCommand ..|> ServerCommand
    ChatCommand ..|> ServerCommand
    LeaderboardCommand ..|> ServerCommand
    ChatCommand --> ServerCommand : "/top" etc.
    GameRoom --> MatchRecorder
    MatchRecorder --> MatchRepository
    LeaderboardCommand --> MatchRepository
    GameDao ..|> MatchRepository
    NoOpMatchRepository ..|> MatchRepository
    AsyncMatchRepository ..|> MatchRepository
    AsyncMatchRepository --> MatchRepository : wraps
    GameDao --> ConnectionProvider
    DatabaseConnector ..|> ConnectionProvider
```

| Class | One job | Lines |
|---|---|---|
| `GameServer` | open the port, one thread per client | 123 (was 713) |
| `ClientHandler` | move text over one socket | 80 |
| `GameRoom` | who is in the room, run commands one at a time | 155 |
| `JoinCommand` … `ChatCommand` | one request type each | 35–104 |
| `ServerMessages` | the server→client wire format | 111 |
| `MatchRecorder` | statistics + chat log of the current match, save at the end | 119 |
| `GameDao` | SQL | 150 |

## SOLID, where and why

**S — Single Responsibility.** Each class above has one reason to change.
Changing the message format touches only `ServerMessages`; changing the
tables touches only `GameDao`; changing the port logic touches only
`GameServer`.

**O — Open/Closed.** Adding a request type used to mean editing the
`if / else if` chain in `ClientHandler`. Now `GameRoom` looks the word up in
a `Map<String, ServerCommand>`. *Test of the claim:* the `/top` leaderboard
was added after the refactor as `LeaderboardCommand` + one line in
`GameRoom.createDefault()`; no existing command, handler or GUI file was
edited. The same holds for storage: a new `MatchRepository` needs no change
in the server.

**L — Liskov Substitution.** `GameDao`, `NoOpMatchRepository`,
`AsyncMatchRepository` and the test fake can each replace any other wherever
a `MatchRepository` is expected, and the game behaves correctly with every
one of them (the tests run the same room with a fake, with no database, and
with one that throws). `ClientHandler` and the test `FakeSession` are
likewise interchangeable as `ClientSession`.

**I — Interface Segregation.** `ClientSession` exposes 3 methods; the room
and commands never see `Socket`, streams or threads. `MatchRepository`
exposes only what the server uses — no `Connection`, no SQL.

**D — Dependency Inversion.** High-level classes depend on interfaces and
receive them through the constructor (DI): `GameServer(GameRoom)`,
`GameRoom(GameService, MatchRecorder)`, `MatchRecorder(MatchRepository, …)`,
`GameDao(ConnectionProvider)`. The only place that names concrete classes
is the composition root, `GameRoom.createDefault()` /
`GameServer.createDefault()`. This is what makes `GameRoomTest` possible
with no network and no database.

## Design patterns

| Pattern | Where | Problem it solves here |
|---|---|---|
| **Command** | `ServerCommand` + `JoinCommand`, `StartCommand`, `RollCommand`, `ChatCommand`, `LeaderboardCommand` | each request is an object kept in a map → no growing if/else (OCP) |
| **Null Object** | `NoOpMatchRepository` | no more `if (gameDao == null)`; a teammate without MariaDB still plays |
| **Decorator** | `AsyncMatchRepository` wraps any `MatchRepository` | saving runs on a background thread, so a slow DB cannot freeze the game, without changing `GameDao` |
| **Singleton** (holder idiom) | `DatabaseConnector.getInstance()` | settings file read once; class-loading makes it thread-safe, avoiding the race of the lazy `if (instance == null)` version |
| **Simple Factory** | `MatchRepositoryFactory.create()` | the "is the database reachable?" decision lives in one place |
| **Observer** | `ServerMessageListener` (client side), `GameRoom.broadcast()` (server side) | the network code notifies whoever displays the game (Swing window, console client, tests) without knowing it |
| **DAO** | `GameDao` | all SQL in one class, as in week 11 |

## Thread safety (unchanged idea, simpler code)

Every client has its own thread. `GameRoom.handle()` and `leave()` are
`synchronized`, so exactly one command runs at a time — the same guarantee
the old `synchronized handleXxx()` methods gave. Database work leaves that
lock: saves go to the `db-writer` thread, `/top` queries run on the common
pool, and `ClientHandler.send()` is `synchronized` so two threads never mix
characters on one line.

## Behaviour changes in this pass

- Chat requires `JOIN` first, is limited to 300 characters (cut by code
  point, so Korean and emoji are never split), and `/word` messages are chat
  commands answered only to the sender.
- The nickname `SERVER` is refused — the GUI draws `SERVER` lines as system
  notices, so a player with that name could fake them.
- A bug inside one command now answers `ERROR|Server error: …` instead of
  killing that player's connection thread.
- The output stream is created in the `ClientHandler` constructor, so a
  broadcast arriving before the thread starts is no longer dropped.
- `GameDao.saveMatch` uses try-with-resources, so a failing rollback can no
  longer hide the original error or leave the connection open.
- Fixed: `GameClient.join(String, String)` was declared twice, so the
  project did not compile.

## What is stored

| Table | One row per | Notes |
|---|---|---|
| `player` | nickname | created the first time a name is seen |
| `game` | finished match | room, start/end time, winner, turn count |
| `game_player` | player in a match | final square, rank, **pawn colour** (per match, since a player can pick a different pawn each game) |
| `chat_message` | player chat message | linked to the match's `game_id`, `sent_at` with milliseconds |

Everything for one match is written by `GameDao.saveMatch` in **one
transaction**: either the game, its standings and its chat are all saved, or
none of them. `ChatCommand` hands each broadcast message to
`MatchRecorder.chatSent()`; the recorder adds it to the `MatchRecord`, and
clears its log once the match is saved. SRP holds: the chat command does not
know about the database, and `GameDao` does not know about chat commands.

## Tests

`mvn test` (or run them in Eclipse):

- `GameRoomTest` — 24 tests, no network: joining rules, host-only start,
  out-of-turn roll, chat rules, `/top`, full match saved exactly once,
  rematch saved again, leaving passes the turn, last opponent leaving ends and
  saves the match, a throwing database does not break the game, pawn colours
  and chat (lobby chat included, `/top` excluded) are saved with the right
  match.
- `NetworkGameTest` — real sockets: 3 clients, Korean chat with a `|` in it,
  full game to a winner; a client closed mid-game does not affect the others.
- `GameDaoTest` — real MariaDB: Korean nicknames, colours and chat saved, leaderboard counts,
  a failing match is rolled back completely, factory falls back without a DB.
