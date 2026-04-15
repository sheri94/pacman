package com.pacman.core;

import java.io.Serializable;

public class Wall implements Serializable {
    private static final long serialVersionUID = 1L;

    private int x, y;

    public Wall() {
    }

    public Wall(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() { return x; }
    public void setX(int x) { this.x = x; }

    public int getY() { return y; }
    public void setY(int y) { this.y = y; }
}
