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
