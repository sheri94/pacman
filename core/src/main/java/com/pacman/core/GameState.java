package com.pacman.core;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GameState implements Serializable {
    private static final long serialVersionUID = 1L;

    private Map<Integer, PacmanData> pacmen;
    private List<Wall> walls;
    private Set<String> eatenDots;
    private int width;
    private int height;

    public GameState() {
        this.pacmen = new HashMap<>();
        this.walls = new ArrayList<>();
        this.eatenDots = new HashSet<>();
    }

    public Map<Integer, PacmanData> getPacmen() {
        if (pacmen == null) pacmen = new HashMap<>();
        return pacmen;
    }
    public void setPacmen(Map<Integer, PacmanData> pacmen) { this.pacmen = pacmen; }

    public List<Wall> getWalls() {
        if (walls == null) walls = new ArrayList<>();
        return walls;
    }
    public void setWalls(List<Wall> walls) { this.walls = walls; }

    public Set<String> getEatenDots() {
        if (eatenDots == null) eatenDots = new HashSet<>();
        return eatenDots;
    }
    public void setEatenDots(Set<String> eatenDots) { this.eatenDots = eatenDots; }

    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }

    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
}
