package team7.model;

//Represents a ladder on the board
//A ladder moves a player from a lower square to a higher one
public class Ladder {

    //The bottom of the ladder
    private final int bottom;

    //The top of the ladder
    private final int top;

    //Let's create a ladder
    public Ladder(int bottom, int top) {
        if (bottom >= top) {
            throw new IllegalArgumentException("Ladder top must be higher than its bottom!");
        }

        this.bottom = bottom;
        this.top = top;
    }

    public int getBottom() {
        return bottom;
    }

    public int getTop() {
        return top;
    }
    //Checks if the player landed on the bottom of the ladder
    public boolean startsAt(int position) {
        return position == bottom;
    }
}