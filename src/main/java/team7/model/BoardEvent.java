package team7.model;

public interface BoardEvent {
    int start(); //square with event
    int destination();
    TurnEvent type(); //ladder, snake

    default boolean startsAt(int position) {
        return position == start();
    }
}
