# Running the networked game, and setting up the database

## 1. Run the server

```bash
mvn -q compile
java -cp target/classes team7.net.GameServer 5050
```

## 2. Test it without the GUI

Open three more terminals:

```bash
java -cp target/classes team7.net.ConsoleClient localhost 5050 Eya
java -cp target/classes team7.net.ConsoleClient localhost 5050 Sarah
java -cp target/classes team7.net.ConsoleClient localhost 5050 지은
```

Type `start` in one of them, then `roll` on your turn. Anything else you type
is chat. This proves the server works before anyone touches `GameFrame`.

To play across two laptops, use the server machine's LAN address instead of
`localhost` and allow inbound TCP 5050 through the firewall.

### LAN and firewall checklist

- Put both computers on the same ordinary Wi-Fi network. Guest Wi-Fi often
  blocks computer-to-computer connections.
- On the host, allow Java/Eclipse/IntelliJ to accept incoming connections and
  allow inbound **TCP 5050** in the operating-system firewall.
- In the joining window, enter the host's displayed address and the same port.
- On macOS/Linux, test the port from the other computer with:

  ```bash
  nc -vz 192.168.1.15 5050
  ```

- A timeout usually means a firewall, wrong IP, or isolated Wi-Fi network.
  A refused connection usually means that the server is not running or the
  port is wrong.
- If the host shows `localhost`, it did not find a shareable LAN address;
  find the computer's IPv4 address manually and enter it on the joining side.

## 3. Database (MariaDB)

Only the person who **hosts** needs a database: the server is the only part
that writes to it. Players who join never touch it.

### 3.1 Install and start MariaDB (macOS, once)

```bash
brew install mariadb
brew services start mariadb
```

Homebrew's MariaDB lets your macOS account in through `sudo mariadb` with no
password, but Java connects over TCP and cannot use that. So make a small
user just for the game.

### 3.2 Create the tables and a game user

```bash
sudo mariadb < src/main/resources/schema.sql
sudo mariadb -e "CREATE USER IF NOT EXISTS 'team7'@'localhost' IDENTIFIED BY 'pick-a-password';
                 GRANT ALL PRIVILEGES ON snakeladder.* TO 'team7'@'localhost';"
```

**Already created the tables before pawn colours and chat were saved?** Run
`src/main/resources/upgrade-color-chat.sql` once (DBeaver: open it in an SQL
editor, Option+X). It adds `game_player.color` and the `chat_message` table, and
is safe to run twice. A fresh `schema.sql` already includes both.

### 3.3 Tell the game how to connect

In Eclipse: right-click `src/main/resources` → New → File →
`application-local.properties`, with your own password:

```
db.url=jdbc:mariadb://localhost:3306/snakeladder?connectTimeout=3000
db.user=team7
db.password=your-password
```

This file is in `.gitignore`, so it never reaches GitHub — every teammate who
hosts makes their own.

The driver (`mariadb-java-client`) is already in `pom.xml`. In Eclipse,
right-click the project → Maven → Update Project once so it is downloaded.

### 3.4 Check it

Host a game. The console must print:

```
[db] connected, matches will be recorded
```

(`[db] no database, the game will not be recorded: …` means the properties
file, the password or the server is wrong — the game still runs.)

Play to the end. You should see `[db] match saved (ROOM-5050)`. Then type
`/top` in the chat for the leaderboard, or look at the rows:

```sql
USE snakeladder;
SELECT g.id, g.turn_count, w.nickname AS winner, g.started_at, g.ended_at
FROM game g LEFT JOIN player w ON w.id = g.winner_id;

SELECT gp.game_id, p.nickname, gp.color, gp.final_position, gp.final_rank
FROM game_player gp JOIN player p ON p.id = gp.player_id
ORDER BY gp.game_id, gp.final_rank;

-- the chat of every saved match, in the order it was typed
SELECT m.game_id, p.nickname, gp.color, m.message, m.sent_at
FROM chat_message m
JOIN player p       ON p.id = m.player_id
LEFT JOIN game_player gp ON gp.game_id = m.game_id AND gp.player_id = m.player_id
ORDER BY m.game_id, m.sent_at, m.id;
```

Chat is kept in memory and saved **with** the match, in the same transaction,
so every message is linked to its `game_id`. Lobby chat and chat after a
finish (before "Play again") belong to the next match that is saved. Chat
commands like `/top` and server notices are not saved. If a session ends
without any finished match, its chat is not saved.

(`gp.color` can be empty for a message whose author left before the match
ended, because they have no `game_player` row - that is why it is a
`LEFT JOIN`.)

The server writes a match **once, when it finishes** (a winner, or everyone
else left) — never per turn — together with each player's pawn colour and
the chat, in one transaction, on a background thread so a
slow database never freezes the game.

### 3.5 Running the server from the terminal with the database

`target/classes` alone does not contain the driver, so add its jar
(Maven stores it in `~/.m2` after the first build):

```bash
java -cp "target/classes:$HOME/.m2/repository/org/mariadb/jdbc/mariadb-java-client/3.5.1/mariadb-java-client-3.5.1.jar" \
     team7.net.GameServer 5050
```

### 3.6 Tests

`src/test/java` has JUnit tests for the server (no network needed), a real
socket game, and the DAO. `GameDaoTest` uses the real database from your
properties file and only touches nicknames starting with `it_`; without a
database it is skipped, not failed.

## 4. Playing with the GUI

Run `team7.Main` (in Eclipse: right-click `Main.java` → Run As → Java Application).
A dialog asks how to play:

| Choice | What happens |
|---|---|
| **Host a game** | starts the server inside this program on port 5050, then joins it. The chat panel shows the address the others must type. |
| **Join a game** | asks for the host's IP, then a nickname. |
| **Local (one screen)** | the original four-players-on-one-screen game, no network. |

In the lobby the button reads **Start game**; anyone can press it once 2+ players
are in. During the game the button is only active on your own turn. After the
winner, it becomes **Play again** (same board, same players).

To test alone, run `Main` twice on the same Mac: Host in the first, Join
`localhost` in the second. (Eclipse: allow several launches of the same program.)

The host's window **is** the server: if the host closes it, the others get a
"connection lost" message.

### How the window works in network mode

`GameFrame` implements `ServerMessageListener`. Messages arrive on the socket
thread and are handed to the Swing thread with `SwingUtilities.invokeLater`, then
`applyServerMessage()` switches on the command and `refreshNetworkUI()` redraws.
`BoardPanel` no longer knows `GameService`: the window pushes data into it with
`setBoardEvents(...)` and `setPlayers(...)`, from the `GameService` in local mode
and from the server's messages in network mode.

### Across two laptops

Same Wi-Fi, host's IP from the chat panel (or `ipconfig getifaddr en0`). If macOS
asks whether Java may accept incoming connections, click **Allow**. Campus Wi-Fi
often blocks laptop-to-laptop traffic; a phone hotspot avoids that.
