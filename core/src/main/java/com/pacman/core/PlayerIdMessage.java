package com.pacman.core;

import java.io.Serializable;

public class PlayerIdMessage implements Serializable {
    private static final long serialVersionUID = 1L;
    private int playerId;

    public PlayerIdMessage() {}

    public PlayerIdMessage(int playerId) {
        this.playerId = playerId;
    }

    public int getPlayerId() { return playerId; }
    public void setPlayerId(int playerId) { this.playerId = playerId; }
}
