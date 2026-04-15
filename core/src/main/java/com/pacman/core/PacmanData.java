package com.pacman.core;

public class PacmanData {
    public enum Direction {
        NONE, UP, DOWN, LEFT, RIGHT
    }

    private int id;
    private float x;
    private float y;
    private int targetX;
    private int targetY;
    private boolean moving;
    private float animationTime;
    private Direction direction;

    public PacmanData() {
        this.direction = Direction.NONE;
        this.moving = false;
        this.animationTime = 0;
    }

    public PacmanData(int id, int x, int y) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.targetX = x;
        this.targetY = y;
        this.direction = Direction.NONE;
        this.moving = false;
        this.animationTime = 0;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public float getX() { return x; }
    public void setX(float x) { this.x = x; }

    public float getY() { return y; }
    public void setY(float y) { this.y = y; }

    public int getTargetX() { return targetX; }
    public void setTargetX(int targetX) { this.targetX = targetX; }

    public int getTargetY() { return targetY; }
    public void setTargetY(int targetY) { this.targetY = targetY; }

    public boolean isMoving() { return moving; }
    public void setMoving(boolean moving) { this.moving = moving; }

    public float getAnimationTime() { return animationTime; }
    public void setAnimationTime(float animationTime) { this.animationTime = animationTime; }

    public Direction getDirection() { return direction; }
    public void setDirection(Direction direction) { this.direction = direction; }
}
