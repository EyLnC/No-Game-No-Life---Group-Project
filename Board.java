package team7.blocktrail;

import java.util.List;

final class Board {
    // Professor's setupBoardEvents(): index = landing square, value = destination.
    private static final int[] EVENTS = new int[101];
    static {
        EVENTS[2] = 22;
        EVENTS[8] = 26;
        EVENTS[15] = 29;
        EVENTS[50] = 75;
        EVENTS[70] = 91;
        EVENTS[9] = 5;
        EVENTS[17] = 12;
        EVENTS[40] = 34;
        EVENTS[62] = 42;
        EVENTS[88] = 60;
    }

    record Question(int square, String prompt, List<String> options, int answer) {}
    static final List<Question> QUESTIONS = List.of(
        new Question(13, "Which number comes next? 2, 4, 8, 16, …",
            List.of("24", "32", "30"), 1),
        new Question(36, "I have hands but cannot clap. What am I?",
            List.of("A clock", "A ladder", "A snake"), 0),
        new Question(67, "Two dice each show 6. What is their total?",
            List.of("10", "11", "12"), 2)
    );
    static final List<Integer> MUD = List.of(45, 79);

    static int destination(int square) { return EVENTS[square]; }
    static int[] events() { return EVENTS.clone(); }

    static Question questionAt(int square) {
        for (Question q : QUESTIONS) {
            if (q.square() == square) return q;
        }
        return null;
    }
}
