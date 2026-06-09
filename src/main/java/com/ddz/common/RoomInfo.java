package com.ddz.common;

public class RoomInfo {
    private String roomId;
    private String roomName;
    private boolean hasPassword;
    private int playerCount;
    private int maxPlayers;
    private String gameState;
    private String hostName;

    public RoomInfo() {}

    public RoomInfo(String roomId, String roomName, boolean hasPassword,
                    int playerCount, int maxPlayers, String gameState, String hostName) {
        this.roomId = roomId;
        this.roomName = roomName;
        this.hasPassword = hasPassword;
        this.playerCount = playerCount;
        this.maxPlayers = maxPlayers;
        this.gameState = gameState;
        this.hostName = hostName;
    }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public boolean isHasPassword() { return hasPassword; }
    public void setHasPassword(boolean hasPassword) { this.hasPassword = hasPassword; }
    public int getPlayerCount() { return playerCount; }
    public void setPlayerCount(int playerCount) { this.playerCount = playerCount; }
    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }
    public String getGameState() { return gameState; }
    public void setGameState(String gameState) { this.gameState = gameState; }
    public String getHostName() { return hostName; }
    public void setHostName(String hostName) { this.hostName = hostName; }
}
