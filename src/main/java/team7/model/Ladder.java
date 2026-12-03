package team7.model;

//Represents a ladder on the board
//A ladder moves a player from a lower square to a higher one
public class Ladder implements BoardEvent{
    private final int bottom;
    private final int top;

    //create a ladder
    public Ladder(int bottom, int top) {
        if (bottom >= top) {
            throw new IllegalArgumentException("Ladder top must be higher than its bottom!");
        }

        this.bottom = bottom;
        this.top = top;
    }

    //for GUI
    public int getBottom() {
        return bottom;
    }

    public int getTop() {
        return top;
    }

        //for interface of Board Event
    @Override 
    public int start(){
        return bottom;
    }
    @Override 
    public int destination(){
        return top;
    }
    @Override 
    public TurnEvent type(){
        return TurnEvent.LADDER;
    }
}