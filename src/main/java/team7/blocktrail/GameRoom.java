package team7.blocktrail;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class GameRoom {
    record Avatar(String color, String hair, String accessory) {}
    record Profile(String name, Avatar avatar) {}
    record PlayerView(String name, Avatar avatar, int square, boolean shield, boolean mud) {}
    record QuizView(String prompt, List<String> options) {}
    record Move(int player, int die, int from, int landed, int to, String effect) {}
    record State(String code, String phase, int you, int turn, int winner, long revision,
                 List<PlayerView> players, int[] boardEvents, List<Integer> quizSquares,
                 List<Integer> mudSquares, QuizView quiz, boolean quizPending,
                 Move move, List<String> log) {}
    record Join(String code, String key, State state) {}

    private static final Set<String> COLORS = Set.of("lime", "blue", "pink", "orange", "purple", "cream");
    private static final Set<String> HAIR = Set.of("crop", "bob", "spikes");
    private static final Set<String> ACCESSORIES = Set.of("none", "glasses", "band");
    private static class Player {
        final String key = UUID.randomUUID().toString();
        Profile profile;
        int square = 1;
        boolean shield, mud;
        Player(Profile profile) { this.profile = profile; }
    }

    private final String code;
    private final List<Player> players = new ArrayList<>();
    private final List<String> log = new ArrayList<>();
    private String phase = "LOBBY";
    private int turn;
    private int winner = -1;
    private long revision;
    private Board.Question pending;
    private Move move;

    GameRoom(String code) { this.code = code; }

    // All requests for this room share one lock. Two simultaneous clicks cannot both roll.
    synchronized Join join(Profile profile) {
        require(phase.equals("LOBBY"), "This match has already started.");
        require(players.size() < 4, "This room is full.");
        Player p = new Player(validate(profile));
        players.add(p);
        note(p.profile.name() + " joined the crew.");
        revision++;
        return new Join(code, p.key, state(p.key));
    }

    synchronized State profile(String key, Profile profile) {
        int seat = seat(key);
        require(phase.equals("LOBBY"), "Customize your avatar in the lobby.");
        players.get(seat).profile = validate(profile);
        revision++;
        return state(key);
    }

    synchronized boolean leave(String key) {
        int seat = seat(key);
        note(players.remove(seat).profile.name() + " left the room.");
        if (!phase.equals("LOBBY")) {
            phase = "FINISHED";
            winner = -1;
            pending = null;
            note("Match ended early. The host can start a rematch with at least two players.");
        }
        turn = 0;
        move = null;
        revision++;
        return players.isEmpty();
    }

    synchronized State start(String key, long expectedRevision) {
        int seat = seat(key);
        require(seat == 0, "Only the host can start the match.");
        require(phase.equals("LOBBY") || phase.equals("FINISHED"), "A match is already running.");
        checkRevision(expectedRevision);
        require(players.size() >= 2, "At least two players must join.");
        for (Player p : players) {
            p.square = 1;
            p.shield = false;
            p.mud = false;
        }
        turn = 0;
        winner = -1;
        pending = null;
        move = null;
        phase = "PLAYING";
        log.clear();
        note("The race is on. " + players.get(0).profile.name() + " rolls first.");
        revision++;
        return state(key);
    }

    // Adapted from the professor's handleDiceRoll(). The server alone calculates movement.
    synchronized State roll(String key, long expectedRevision) {
        int seat = seat(key);
        checkTurn(seat, expectedRevision);
        require(pending == null, "Answer or skip the riddle first.");
        Player p = players.get(seat);
        int die = ThreadLocalRandom.current().nextInt(1, 7);
        int from = p.square;
        int steps = p.mud ? Math.max(1, die - 2) : die;
        boolean slowed = p.mud;
        p.mud = false;
        int landed = from + steps;
        String effect = "MOVE";
        if (landed > 100) {
            landed = from;
            effect = "OVERSHOOT";
            note(p.profile.name() + " rolled " + die + ". An exact landing on 100 is required.");
        } else {
            p.square = landed;
            int destination = Board.destination(landed);
            if (destination > 0) {
                if (destination < landed && p.shield) {
                    p.shield = false;
                    effect = "SHIELD";
                } else {
                    p.square = destination;
                    effect = destination > landed ? "LADDER" : "SNAKE";
                }
            } else if (Board.MUD.contains(landed)) {
                p.mud = true;
                effect = "MUD";
            } else {
                pending = Board.questionAt(landed);
                if (pending != null) effect = "QUIZ";
            }
            note(p.profile.name() + " rolled " + die + (slowed ? " (mud: " + steps + " steps)" : "")
                + " → " + p.square + switch (effect) {
                    case "LADDER" -> " · ladder!";
                    case "SNAKE" -> " · snake!";
                    case "SHIELD" -> " · shield blocked the snake!";
                    case "MUD" -> " · mud slows the next roll!";
                    case "QUIZ" -> " · riddle unlocked!";
                    default -> ".";
                });
        }
        move = new Move(seat, die, from, landed, p.square, effect);
        if (p.square == 100) {
            winner = seat;
            phase = "FINISHED";
            note(p.profile.name() + " reached the summit!");
        } else if (pending == null) {
            advanceTurn();
        }
        revision++;
        return state(key);
    }

    synchronized State answer(String key, long expectedRevision, int option) {
        int seat = seat(key);
        checkTurn(seat, expectedRevision);
        require(pending != null, "There is no active riddle.");
        require(option >= -1 && option < pending.options().size(), "Choose a listed answer.");
        Player p = players.get(seat);
        if (option == pending.answer()) {
            p.shield = true;
            note(p.profile.name() + " solved the riddle and earned a shield.");
        } else {
            note(p.profile.name() + (option == -1 ? " skipped the riddle." : " missed the riddle."));
        }
        pending = null;
        advanceTurn();
        revision++;
        return state(key);
    }

    // Return immutable views. Never expose player keys or the answer to an active riddle.
    synchronized State state(String key) {
        int you = seat(key);
        List<PlayerView> views = players.stream()
            .map(p -> new PlayerView(p.profile.name(), p.profile.avatar(), p.square, p.shield, p.mud))
            .toList();
        QuizView quiz = pending != null && you == turn ? new QuizView(pending.prompt(), pending.options()) : null;
        return new State(code, phase, you, turn, winner, revision, views, Board.events(),
            Board.QUESTIONS.stream().map(Board.Question::square).toList(), Board.MUD,
            quiz, pending != null, move, List.copyOf(log));
    }

    private int seat(String key) {
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).key.equals(key)) return i;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Join the room first.");
    }
    private void checkTurn(int seat, long expectedRevision) {
        require(phase.equals("PLAYING"), "Start a match first.");
        require(seat == turn, "Wait for your turn.");
        checkRevision(expectedRevision);
    }
    private void checkRevision(long expectedRevision) {
        require(revision == expectedRevision, "The game changed. Try again after it refreshes.");
    }
    private void advanceTurn() { turn = (turn + 1) % players.size(); }
    private void note(String text) {
        log.add(text);
        if (log.size() > 20) log.remove(0);
    }

    static Profile validate(Profile profile) {
        if (profile == null || profile.name() == null || profile.avatar() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a name and choose an avatar.");
        String name = profile.name().strip();
        Avatar a = profile.avatar();
        if (name.isEmpty() || name.length() > 18 || name.codePoints().anyMatch(Character::isISOControl)
            || a.color() == null || a.hair() == null || a.accessory() == null
            || !COLORS.contains(a.color()) || !HAIR.contains(a.hair()) || !ACCESSORIES.contains(a.accessory()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a name of 1–18 characters and listed avatar options.");
        return new Profile(name, a);
    }
    private static void require(boolean ok, String message) {
        if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
