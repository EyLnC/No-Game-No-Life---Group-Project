# Network protocol — Team 7 Snake & Ladder

Default port: **5050** (macOS AirPlay Receiver already uses 5000).

One message is one line of UTF-8 text. Fields are separated by `|`.
The server is **authoritative**: the client never rolls a dice, never moves a
token and never decides a turn. It sends a command and draws what comes back.

## Client -> Server

| Message | Meaning |
|---|---|
| `JOIN\|nickname` | join the room. Server replies `WELCOME` + `BOARD`. |
| `START` | start the match (needs at least 2 players). Also starts a rematch after a finish. |
| `ROLL` | roll the dice. Rejected unless it is your turn. |
| `CHAT\|text` | send a chat message |
| `QUIT` | leave |

## Server -> Client

| Message | Meaning |
|---|---|
| `WELCOME\|index\|name\|color` | who you are. Colour is assigned by join order. |
| `BOARD\|bottom:top,...\|head:tail,...` | ladders, then snakes. Sent once, because the board is random per game. |
| `PLAYERS\|name:color:pos,...` | full roster + positions. Sent after every change. |
| `BEGIN\|currentPlayerName` | the match has started |
| `TURN\|name\|dice\|old\|final\|event\|next\|state` | one played turn. `event` is NONE / LADDER / SNAKE / OVERSHOOT. `next` is empty when the game is over. |
| `CURRENT\|name` | the turn moved without a roll (the player who had it left) |
| `RANKING\|1st,2nd,3rd` | final standings. Sent once per game. |
| `CHAT\|sender\|text` | a chat message (sender `SERVER` for notices) |
| `LEAVE\|name` | a player disconnected |
| `ERROR\|message` | your last command was refused; nothing changed |

## Rules of the protocol

1. The client applies `PLAYERS` to the board. It never computes a position itself.
2. `ERROR` never changes game state — just show it.
3. `|`, `\n` and `\r` are stripped from nicknames and chat text, so a player
   cannot break the protocol by typing a separator. Nicknames also lose `:` and
   `,`, because they travel inside the `PLAYERS` list.
4. Both sides use `StandardCharsets.UTF_8` explicitly. Without it, Korean text
   arrives as `???` when the server and the client run on different machines.
