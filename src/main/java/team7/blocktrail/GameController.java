package team7.blocktrail;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/rooms")
public class GameController {
    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public record Action(long revision) {}
    public record Answer(long revision, int option) {}
    public record MapView(int[] boardEvents, java.util.List<Integer> quizSquares, java.util.List<Integer> mudSquares) {}

    @GetMapping("/board")
    public MapView board() {
        return new MapView(Board.events(), Board.QUESTIONS.stream().map(Board.Question::square).toList(), Board.MUD);
    }

    @PostMapping
    public synchronized GameRoom.Join create(@RequestBody GameRoom.Profile profile) {
        GameRoom.validate(profile);
        if (rooms.size() >= 100)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Room limit reached. Restart the classroom server.");
        String code;
        do {
            StringBuilder id = new StringBuilder();
            for (int i = 0; i < 5; i++) id.append(LETTERS.charAt(ThreadLocalRandom.current().nextInt(LETTERS.length())));
            code = id.toString();
        } while (rooms.containsKey(code));
        GameRoom room = new GameRoom(code);
        GameRoom.Join firstPlayer = room.join(profile);
        rooms.put(code, room);
        return firstPlayer;
    }

    @PostMapping("/{code}/join")
    public synchronized GameRoom.Join join(@PathVariable String code, @RequestBody GameRoom.Profile profile) {
        return room(code).join(profile);
    }
    @DeleteMapping("/{code}/seat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public synchronized void leave(@PathVariable String code, @RequestHeader("X-Player-Key") String key) {
        if (room(code).leave(key)) rooms.remove(code.toUpperCase(Locale.ROOT));
    }
    @GetMapping("/{code}")
    public GameRoom.State state(@PathVariable String code, @RequestHeader("X-Player-Key") String key) {
        return room(code).state(key);
    }
    @PutMapping("/{code}/profile")
    public GameRoom.State profile(@PathVariable String code, @RequestHeader("X-Player-Key") String key,
                                  @RequestBody GameRoom.Profile profile) {
        return room(code).profile(key, profile);
    }
    @PostMapping("/{code}/start")
    public GameRoom.State start(@PathVariable String code, @RequestHeader("X-Player-Key") String key,
                                @RequestBody Action action) {
        return room(code).start(key, action.revision());
    }
    @PostMapping("/{code}/roll")
    public GameRoom.State roll(@PathVariable String code, @RequestHeader("X-Player-Key") String key,
                               @RequestBody Action action) {
        return room(code).roll(key, action.revision());
    }
    @PostMapping("/{code}/answer")
    public GameRoom.State answer(@PathVariable String code, @RequestHeader("X-Player-Key") String key,
                                 @RequestBody Answer answer) {
        return room(code).answer(key, answer.revision(), answer.option());
    }

    // A room code lets friends find the lobby. The private key identifies a player's seat.
    private GameRoom room(String code) {
        GameRoom room = rooms.get(code.toUpperCase(Locale.ROOT));
        if (room == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found. Check the code and host address.");
        return room;
    }
    @ExceptionHandler(ResponseStatusException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> error(ResponseStatusException error) {
        return org.springframework.http.ResponseEntity.status(error.getStatusCode())
            .body(Map.of("message", error.getReason() == null ? "Request failed." : error.getReason()));
    }
}
