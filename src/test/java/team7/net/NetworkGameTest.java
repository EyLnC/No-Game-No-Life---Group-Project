package team7.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import team7.service.GameService;

//End-to-end over real sockets on localhost: the same GameClient class the GUI uses, against a real GameServer. 
 //Port 0 = "any free port", so it never clashes with a running server 
 
class NetworkGameTest {

    // Collects every line a client receives
    static class Inbox implements ServerMessageListener {
        final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
        final List<String> all = new CopyOnWriteArrayList<>();
        volatile boolean disconnected;

        @Override
        public void onServerMessage(String line) {
            lines.add(line);
            all.add(line);
        }

        @Override
        public void onDisconnected() {
            disconnected = true;
        }

        // Next chat line from a player 
        String awaitPlayerChat() throws InterruptedException {
            String chat;
            do {
                chat = await("CHAT");
            } while (chat.startsWith("CHAT|" + Protocol.SERVER_NAME + "|"));
            return chat;
        }

        // Waits for the next line starting with the given command
        String await(String command) throws InterruptedException {
            while (true) {
                String line = lines.poll(5, TimeUnit.SECONDS);
                if (line == null) {
                    throw new AssertionError("timed out waiting for " + command + "; got " + all);
                }
                if (line.startsWith(command + "|") || line.equals(command)) {
                    return line;
                }
            }
        }
    }

    private GameServer server;
    private GameRoomTest.FakeRepository repository;

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }
    }

    private GameClient connect(Inbox inbox) throws Exception {
        return new GameClient("localhost", server.getPort(), inbox);
    }

    private void startServer() throws Exception {
        repository = new GameRoomTest.FakeRepository();
        GameRoom room = new GameRoom(new GameService(), new MatchRecorder(repository, "NET"));
        room.register(Protocol.JOIN, new JoinCommand());
        room.register(Protocol.START, new StartCommand());
        room.register(Protocol.ROLL, new RollCommand());
        room.register(Protocol.CHAT, new ChatCommand(Map.of()));
        server = new GameServer(room).listenInBackground(0);
    }

    @Test
    void threeClientsChatInKoreanAndPlayToAWinner() throws Exception {
        startServer();

        Inbox eyaIn = new Inbox();
        Inbox sarahIn = new Inbox();
        Inbox jieunIn = new Inbox();
        GameClient eya = connect(eyaIn);
        GameClient sarah = connect(sarahIn);
        GameClient jieun = connect(jieunIn);

        eya.join("Eya", "blue");
        assertEquals("WELCOME|0|Eya|blue", eyaIn.await("WELCOME"));
        sarah.join("Sarah", "red");
        sarahIn.await("WELCOME");
        jieun.join("지은", "green");
        assertEquals("WELCOME|2|지은|green", jieunIn.await("WELCOME"));

        // Chat: everyone gets the same line, Korean intact, '|' cannot break the protocol.
        jieun.chat("안녕! a|b");
        for (Inbox in : List.of(eyaIn, sarahIn, jieunIn)) {
            assertEquals("CHAT|지은|안녕! a/b", in.awaitPlayerChat());
        }

        eya.start();
        String begin = eyaIn.await("BEGIN");
        assertEquals("BEGIN|Eya", begin);

        Map<String, GameClient> byName = Map.of("Eya", eya, "Sarah", sarah, "지은", jieun);
        String current = "Eya";
        String state = "PLAYING";
        int turns = 0;
        while (state.equals("PLAYING")) {
            byName.get(current).roll();
            String[] turn = Protocol.parse(eyaIn.await("TURN"));
            current = turn[6];
            state = turn[7];
            turns++;
            assertTrue(turns < 20_000, "game never ended");
        }

        String ranking = eyaIn.await("RANKING");
        assertEquals(2, Protocol.parse(ranking).length, "RANKING has one field");
        assertEquals(3, Protocol.parse(ranking)[1].split(",").length);

        // Saving happens in the room, right after the ranking is sent.
        for (int i = 0; i < 50 && repository.saved.isEmpty(); i++) {
            Thread.sleep(20);
        }
        assertEquals(1, repository.saved.size());
        assertEquals(turns, repository.saved.get(0).turnCount());

        eya.close();
        sarah.close();
        jieun.close();
    }

    @Test
    void killedClientDoesNotAffectTheOthers() throws Exception {
        startServer();
        Inbox aIn = new Inbox();
        Inbox bIn = new Inbox();
        Inbox cIn = new Inbox();
        GameClient a = connect(aIn);
        GameClient b = connect(bIn);
        GameClient c = connect(cIn);
        a.join("A", "blue");
        aIn.await("WELCOME");
        b.join("B", "red");
        bIn.await("WELCOME");
        c.join("C", "green");
        cIn.await("WELCOME");
        a.start();
        aIn.await("BEGIN");

        b.close();   // like closing the window mid-game

        assertEquals("LEAVE|B", aIn.await("LEAVE"));
        c.chat("still here");
        assertEquals("CHAT|C|still here", aIn.awaitPlayerChat());

        a.close();
        c.close();
    }

    @Test
    void currentPlayerDisconnectPassesTurnToTheNextClient() throws Exception {
        startServer();
        Inbox aIn = new Inbox();
        Inbox bIn = new Inbox();
        Inbox cIn = new Inbox();
        GameClient a = connect(aIn);
        GameClient b = connect(bIn);
        GameClient c = connect(cIn);

        try {
            a.join("A", "blue");
            aIn.await("WELCOME");
            b.join("B", "red");
            bIn.await("WELCOME");
            c.join("C", "green");
            cIn.await("WELCOME");

            a.start();
            assertEquals("BEGIN|A", aIn.await("BEGIN"));

            // A is the current player. Closing its socket must pass the turn to B.
            a.close();

            assertEquals("LEAVE|A", bIn.await("LEAVE"));
            assertEquals("CURRENT|B", bIn.await("CURRENT"));
            assertEquals("LEAVE|A", cIn.await("LEAVE"));
            assertEquals("CURRENT|B", cIn.await("CURRENT"));
        } finally {
            a.close();
            b.close();
            c.close();
        }
    }
}
