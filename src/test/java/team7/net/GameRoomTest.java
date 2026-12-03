package team7.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import team7.db.LeaderboardRow;
import team7.db.MatchRecord;
import team7.db.MatchRepository;
import team7.db.NoOpMatchRepository;
import team7.model.GameState;
import team7.model.Player;
import team7.service.GameService;

//Tests the server logic with no sockets at all: FakeSession stands in for a connected client. 
 //This is only possible because GameRoom depends on the ClientSession and MatchRepository interfaces 
class GameRoomTest {

    // A pretend client that just remembers what the server sent it
    static class FakeSession implements ClientSession {
        final List<String> received = new ArrayList<>();
        private Player player;

        @Override
        public synchronized void send(String line) {
            received.add(line);
        }

        @Override
        public Player getPlayer() {
            return player;
        }

        @Override
        public void setPlayer(Player player) {
            this.player = player;
        }

        synchronized String last() {
            return received.get(received.size() - 1);
        }

        synchronized long count(String command) {
            return received.stream().filter(l -> l.startsWith(command + "|") || l.equals(command)).count();
        }
    }

    // A pretend database that keeps saved matches in a list
    static class FakeRepository implements MatchRepository {
        final List<MatchRecord> saved = new ArrayList<>();
        List<LeaderboardRow> top = List.of();

        @Override
        public void saveMatch(MatchRecord match) {
            saved.add(match);
        }

        @Override
        public List<LeaderboardRow> findTopPlayers(int limit) {
            return top;
        }
    }

    private FakeRepository repository;
    private GameRoom room;

    @BeforeEach
    void setUp() {
        repository = new FakeRepository();
        room = buildRoom(repository);
    }

    private static GameRoom buildRoom(MatchRepository repository) {
        GameRoom room = new GameRoom(new GameService(), new MatchRecorder(repository, "TEST"));
        room.register(Protocol.JOIN, new JoinCommand());
        room.register(Protocol.START, new StartCommand());
        room.register(Protocol.ROLL, new RollCommand());
        
        // Runnable::run = answer immediately on this thread so the test can check it.
        room.register(Protocol.CHAT, new ChatCommand(
                Map.of("/top", new LeaderboardCommand(repository, 5, Runnable::run))));
        return room;
    }

    private FakeSession join(String name, String color) {
        FakeSession session = new FakeSession();
        room.connect(session);
        room.handle(session, Protocol.line(Protocol.JOIN, name, color));
        return session;
    }

    // ---------- joining ----------
    @Test
    void nameDifferingOnlyInCaseIsRefused() {
        join("Eya", "blue");
        FakeSession copy = join("eya", "red");
        assertNull(copy.getPlayer());
        assertTrue(copy.last().startsWith("ERROR|"));
    }

    @Test
    void joinSendsWelcomeAndBoard() {
        FakeSession eya = join("Eya", "blue");
        assertEquals("WELCOME|0|Eya|blue", eya.received.get(0));
        assertTrue(eya.received.get(1).startsWith("BOARD|"));
        assertNotNull(eya.getPlayer());
    }

    @Test
    void oldClientWithoutColorGetsFirstFreeColor() {
        join("Eya", "blue");
        FakeSession old = new FakeSession();
        room.connect(old);
        room.handle(old, "JOIN|Sarah");
        assertEquals("WELCOME|1|Sarah|red", old.received.get(0));
    }

    @Test
    void takenColorIsRefused() {
        join("Eya", "blue");
        FakeSession sarah = join("Sarah", "blue");
        assertNull(sarah.getPlayer());
        assertTrue(sarah.last().startsWith("ERROR|That pawn is unavailable"));
    }

    @Test
    void duplicateNameIsRefused() {
        join("Eya", "blue");
        FakeSession copy = join("Eya", "red");
        assertNull(copy.getPlayer());
        assertTrue(copy.last().startsWith("ERROR|"));
    }

    @Test
    void serverNameIsReserved() {
        FakeSession fake = join("server", "blue");
        assertNull(fake.getPlayer());
        assertTrue(fake.last().contains("reserved"));
    }

    @Test
    void fifthPlayerIsRefused() {
        join("A", "blue");
        join("B", "red");
        join("C", "green");
        join("D", "yellow");
        FakeSession e = join("E", "");
        assertEquals("ERROR|The room is full.", e.last());
    }

    // ---------- starting and rolling ----------
    @Test
    void onlyHostCanStart() {
        join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        room.handle(sarah, "START");
        assertEquals("ERROR|Only the host can start the match.", sarah.last());
    }

    @Test
    void cannotStartAlone() {
        FakeSession eya = join("Eya", "blue");
        room.handle(eya, "START");
        assertTrue(eya.last().startsWith("ERROR|At least 2"));
    }

    @Test
    void outOfTurnRollIsRefused() {
        FakeSession eya = join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        room.handle(eya, "START");
        assertEquals("BEGIN|Eya", eya.last());

        room.handle(sarah, "ROLL");
        assertEquals("ERROR|It is not your turn.", sarah.last());
    }

    @Test
    void concurrentRollsFromTheSamePlayerAdvanceOnlyOnce() throws Exception {
        FakeSession eya = join("Eya", "blue");
        join("Sarah", "red");
        room.handle(eya, "START");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Runnable roll = () -> {
            ready.countDown();
            try {
                if (!go.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("roll test did not start");
                }
                room.handle(eya, "ROLL");
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AssertionError(exception);
            }
        };

        try {
            var first = executor.submit(roll);
            var second = executor.submit(roll);

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(1, eya.count(Protocol.TURN));
        assertEquals(1, eya.count(Protocol.ERROR));
        assertEquals(1, room.recorder().getTurnCount());
        assertEquals("Sarah", room.game().getCurrentPlayer().getName());
    }

    @Test
    void unknownCommandGetsError() {
        FakeSession eya = join("Eya", "blue");
        room.handle(eya, "DANCE");
        assertEquals("ERROR|Unknown command: DANCE", eya.last());
    }

    // ---------- chat ----------
    @Test
    void chatReachesEveryoneWithSenderName() {
        FakeSession eya = join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        room.handle(eya, "CHAT|안녕하세요 👋");
        assertEquals("CHAT|Eya|안녕하세요 👋", eya.last());
        assertEquals("CHAT|Eya|안녕하세요 👋", sarah.last());
    }

    @Test
    void chatBeforeJoinIsRefused() {
        FakeSession guest = new FakeSession();
        room.connect(guest);
        room.handle(guest, "CHAT|hi");
        assertEquals("ERROR|Join before chatting.", guest.last());
    }

    @Test
    void longChatIsShortenedWithoutSplittingCharacters() {
        FakeSession eya = join("Eya", "blue");
        room.handle(eya, "CHAT|" + "가".repeat(ChatCommand.MAX_LENGTH + 50));
        String text = Protocol.parse(eya.last())[2];
        assertEquals(ChatCommand.MAX_LENGTH + 1, text.codePointCount(0, text.length()));
        assertTrue(text.endsWith("…"));
    }

    @Test
    void emptyChatIsIgnored() {
        FakeSession eya = join("Eya", "blue");
        int before = eya.received.size();
        room.handle(eya, "CHAT|   ");
        assertEquals(before, eya.received.size());
    }

    @Test
    void topShowsLeaderboardOnlyToAsker() {
        repository.top = List.of(new LeaderboardRow("Eya", 3), new LeaderboardRow("지은", 1));
        FakeSession eya = join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        int sarahBefore = sarah.received.size();

        room.handle(eya, "CHAT|/top");

        assertEquals("CHAT|SERVER|Top players: 1. Eya (3 wins), 2. 지은 (1 win)", eya.last());
        assertEquals(sarahBefore, sarah.received.size());
    }

    @Test
    void topWithoutDatabaseSaysSo() {
        room = buildRoom(new NoOpMatchRepository());
        FakeSession eya = join("Eya", "blue");
        room.handle(eya, "CHAT|/top");
        assertTrue(eya.last().startsWith("CHAT|SERVER|No database"));
    }

    @Test
    void unknownSlashCommandListsTheKnownOnes() {
        FakeSession eya = join("Eya", "blue");
        room.handle(eya, "CHAT|/dance");
        assertEquals("CHAT|SERVER|Unknown command /dance. Try: /top", eya.last());
    }

    // ---------- finishing and recording ----------

    // Rolls for whoever's turn it is until the match ends
    private void playToTheEnd(Map<String, FakeSession> byName) {
        for (int i = 0; i < 20_000 && room.game().getState() == GameState.PLAYING; i++) {
            String current = room.game().getCurrentPlayer().getName();
            room.handle(byName.get(current), "ROLL");
        }
        assertEquals(GameState.FINISHED, room.game().getState());
    }

    @Test
    void fullMatchIsSavedExactlyOnce() {
        Map<String, FakeSession> byName = new HashMap<>();
        byName.put("Eya", join("Eya", "blue"));
        byName.put("Sarah", join("Sarah", "red"));
        byName.put("지은", join("지은", "green"));
        room.handle(byName.get("Eya"), "START");

        playToTheEnd(byName);

        assertEquals(1, repository.saved.size());
        MatchRecord record = repository.saved.get(0);
        assertEquals("TEST", record.roomCode());
        assertEquals(3, record.standings().size());
        assertEquals(room.recorder().getTurnCount(), record.turnCount());
        assertNotNull(record.winnerName());
        assertNotNull(record.startedAt());
        for (MatchRecord.Standing s : record.standings()) {
            assertTrue(s.rank() >= 1 && s.rank() <= 3, "everyone is ranked: " + s);
        }
        // The winner is the one ranked 1 and stands on 100
        MatchRecord.Standing first = record.standings().stream().filter(s -> s.rank() == 1).findFirst().orElseThrow();
        assertEquals(record.winnerName(), first.playerName());
        assertEquals(100, first.finalPosition());

        // Every client saw exactly one ranking
        for (FakeSession s : byName.values()) {
            assertEquals(1, s.count(Protocol.RANKING));
        }
    }

    @Test
    void colourAndChatAreSavedWithTheMatch() {
        Map<String, FakeSession> byName = new HashMap<>();
        byName.put("Eya", join("Eya", "yellow"));
        byName.put("Sarah", join("Sarah", "red"));

        room.handle(byName.get("Sarah"), "CHAT|lobby hi");  // before START: belongs to this match
        room.handle(byName.get("Eya"), "START");
        room.handle(byName.get("Eya"), "CHAT|안녕하세요");
        room.handle(byName.get("Eya"), "CHAT|/top");   // command: answered and not saved
        playToTheEnd(byName);

        MatchRecord record = repository.saved.get(0);
        assertEquals(List.of("lobby hi", "안녕하세요"),
                record.chat().stream().map(MatchRecord.ChatLine::message).toList());
        assertEquals(List.of("Sarah", "Eya"),
                record.chat().stream().map(MatchRecord.ChatLine::playerName).toList());

        Map<String, String> colours = new HashMap<>();
        for (MatchRecord.Standing s : record.standings()) {
            colours.put(s.playerName(), s.color());
        }
        assertEquals(Map.of("Eya", "yellow", "Sarah", "red"), colours);
    }

    @Test
    void eachMatchOnlyGetsItsOwnChat() {
        Map<String, FakeSession> byName = new HashMap<>();
        byName.put("Eya", join("Eya", "blue"));
        byName.put("Sarah", join("Sarah", "red"));
        room.handle(byName.get("Eya"), "START");
        room.handle(byName.get("Eya"), "CHAT|first game");
        playToTheEnd(byName);

        room.handle(byName.get("Sarah"), "CHAT|rematch?");
        room.handle(byName.get("Eya"), "START");
        playToTheEnd(byName);

        assertEquals(List.of("first game"),
                repository.saved.get(0).chat().stream().map(MatchRecord.ChatLine::message).toList());
        assertEquals(List.of("rematch?"),
                repository.saved.get(1).chat().stream().map(MatchRecord.ChatLine::message).toList());
    }

    @Test
    void rematchIsSavedAsASecondMatch() {
        Map<String, FakeSession> byName = new HashMap<>();
        byName.put("Eya", join("Eya", "blue"));
        byName.put("Sarah", join("Sarah", "red"));
        room.handle(byName.get("Eya"), "START");
        playToTheEnd(byName);

        room.handle(byName.get("Eya"), "START"); // "Play again"
        playToTheEnd(byName);

        assertEquals(2, repository.saved.size());
    }

    @Test
    void leavingPassesTheTurn() {
        FakeSession eya = join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        FakeSession jieun = join("지은", "green");
        room.handle(eya, "START");

        room.leave(eya);   // Eya had the turn

        assertFalse(sarah.received.isEmpty());
        assertEquals("CURRENT|Sarah", sarah.last());
        assertEquals(GameState.PLAYING, room.game().getState());
        assertTrue(jieun.received.contains("LEAVE|Eya"));
    }

    @Test
    void lastOpponentLeavingEndsAndSavesTheMatch() {
        FakeSession eya = join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        room.handle(eya, "START");

        room.leave(sarah);

        assertEquals(GameState.FINISHED, room.game().getState());
        assertEquals(1, repository.saved.size());
        assertEquals("Eya", repository.saved.get(0).winnerName());
        assertEquals("RANKING|Eya", eya.last());
    }

    @Test
    void brokenDatabaseDoesNotBreakTheGame() {
        MatchRepository broken = new FakeRepository() {
            @Override
            public void saveMatch(MatchRecord match) {
                throw new IllegalStateException("disk on fire");
            }
        };
        room = buildRoom(broken);
        FakeSession eya = join("Eya", "blue");
        FakeSession sarah = join("Sarah", "red");
        room.handle(eya, "START");
        room.leave(sarah);
        assertEquals("RANKING|Eya", eya.last());
    }
}
