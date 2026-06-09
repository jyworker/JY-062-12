package com.ddz.server;

import cn.hutool.core.util.IdUtil;
import com.ddz.common.Message;
import com.ddz.common.MessageType;
import com.ddz.common.RoomInfo;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

public class RoomLobby {
    private final ConcurrentHashMap<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<ClientHandler> lobbySubscribers = new CopyOnWriteArrayList<>();

    public GameRoom createRoom(ClientHandler creator, String roomName, String password) {
        String roomId = IdUtil.simpleUUID().substring(0, 6).toUpperCase();
        GameRoom room = new GameRoom(roomId, roomName, password, this);
        rooms.put(roomId, room);
        broadcastRoomUpdate(roomId, "CREATE");
        return room;
    }

    public GameRoom joinRoom(ClientHandler handler, String roomId, String password) {
        GameRoom room = rooms.get(roomId);
        if (room == null) {
            handler.sendMessage(new Message(MessageType.ROOM_JOIN_FAILED, "房间不存在"));
            return null;
        }
        if (room.isPasswordProtected() && !room.checkPassword(password)) {
            handler.sendMessage(new Message(MessageType.ROOM_JOIN_FAILED, "房间密码错误"));
            return null;
        }
        if (room.getPlayerCount() >= room.getMaxPlayers()) {
            handler.sendMessage(new Message(MessageType.ROOM_JOIN_FAILED, "房间已满"));
            return null;
        }
        return room;
    }

    public void leaveRoom(ClientHandler handler) {
        GameRoom room = handler.getCurrentRoom();
        if (room == null) return;
        room.removePlayer(handler.getPlayer().getId());
        handler.setCurrentRoom(null);
        if (room.getPlayerCount() == 0) {
            rooms.remove(room.getRoomId());
            broadcastRoomUpdate(room.getRoomId(), "REMOVE");
        } else {
            broadcastRoomUpdate(room.getRoomId(), "UPDATE");
        }
    }

    public List<RoomInfo> getRoomList() {
        return rooms.values().stream()
                .map(GameRoom::getRoomInfo)
                .collect(Collectors.toList());
    }

    public void subscribeLobby(ClientHandler handler) {
        lobbySubscribers.add(handler);
        handler.sendMessage(new Message(MessageType.ROOM_LIST, getRoomList()));
    }

    public void unsubscribeLobby(ClientHandler handler) {
        lobbySubscribers.remove(handler);
    }

    void broadcastRoomUpdate(String roomId, String action) {
        GameRoom room = rooms.get(roomId);
        RoomInfo info = room != null ? room.getRoomInfo() : null;
        Map<String, Object> payload = new HashMap<>();
        payload.put("action", action);
        payload.put("roomId", roomId);
        if (info != null) {
            payload.put("roomInfo", info);
        }
        Message msg = new Message(MessageType.ROOM_LIST_UPDATE, payload);
        for (ClientHandler subscriber : lobbySubscribers) {
            subscriber.sendMessage(msg);
        }
    }

    public void onRoomStateChanged(String roomId) {
        broadcastRoomUpdate(roomId, "UPDATE");
    }

    public int getRoomCount() {
        return rooms.size();
    }
}
