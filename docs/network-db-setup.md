# Running the networked game, and setting up the database

## 1. Run the server

```bash
mvn -q compile
java -cp target/classes team7.net.GameServer 5000
```

## 2. Test it without the GUI

Open three more terminals:

```bash
java -cp target/classes team7.net.ConsoleClient localhost 5000 Eya
java -cp target/classes team7.net.ConsoleClient localhost 5000 Sarah
java -cp target/classes team7.net.ConsoleClient localhost 5000 지은
```

Type `start` in one of them, then `roll` on your turn. Anything else you type
is chat. This proves the server works before anyone touches `GameFrame`.

To play across two laptops, use the server machine's LAN address instead of
`localhost` and allow inbound TCP 5000 through the firewall.

## 3. Database (MariaDB / MySQL)

```bash
mysql -u root -p < src/main/resources/schema.sql
cp src/main/resources/application-local.properties.example \
   src/main/resources/application-local.properties
# then edit the password in application-local.properties
```

Add the driver to `pom.xml`:

```xml
<dependency>
    <groupId>org.mariadb.jdbc</groupId>
    <artifactId>mariadb-java-client</artifactId>
    <version>3.5.1</version>
</dependency>
```

Add to `.gitignore`:

```
src/main/resources/application-local.properties
```

The server records a match **once, when it finishes** — never per turn.
If no database is reachable the server prints a warning and the game runs
normally, so a teammate without MariaDB is never blocked.

## 4. Wiring the GUI (for Sarah, or whoever owns GameFrame)

`GameFrame` currently creates its own `GameService`, adds 4 local players and
calls `startGame()` in the constructor. In network mode it must stop owning the
game. Four changes:

1. **Constructor** — take a `GameClient` and a nickname instead of building a
   `GameService`. Keep the local `GameService` only as a fallback "offline mode",
   chosen by a dialog at launch.

2. **`handleDiceRoll()`** — replace the whole body with one line:
   ```java
   client.roll();
   ```
   Everything the method does now happens when `TURN` arrives.

3. **`executeSendMessage()`** — replace `appendChatLog(...)` with
   `client.chat(text)` and clear the field. The message is only displayed when
   it comes back from the server, so everyone sees the same chat in the same
   order. (It also fixes a real bug: the sender is currently taken from
   `getCurrentPlayer()`, i.e. whoever's turn it is, not who typed.)

4. **Add `onServerMessage`** — implement `ServerMessageListener`. The reader
   thread is not the Swing thread, so every body must be wrapped:
   ```java
   @Override
   public void onServerMessage(String line) {
       SwingUtilities.invokeLater(() -> applyServerMessage(line));
   }
   ```
   In `applyServerMessage`, switch on the command: `BOARD` fills `boardEvents[]`
   and refreshes the info panel, `PLAYERS` drives `updatePlayerUI()`, `TURN`
   updates the dice icon and the status label, `CHAT` calls `appendChatLog`,
   `ERROR` shows the message, `RANKING` prints the standings.

Forgetting `invokeLater` causes random painting corruption that is very hard
to debug later — it is the single most common mistake in Swing + socket code.
