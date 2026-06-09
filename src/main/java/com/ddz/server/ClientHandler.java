package com.ddz.server;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.ddz.common.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final RoomLobby lobby;
    private PrintWriter out;
    private BufferedReader in;

    private final Player player;
    private GameRoom currentRoom;

    public ClientHandler(Socket socket, RoomLobby lobby) {
        this.socket = socket;
        this.lobby = lobby;
        this.player = new Player();
    }

    @Override
    public void run() {
        try {
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            String registrationLine = in.readLine();
            if (registrationLine == null) {
                return;
            }

            Message regMsg = Message.fromJson(registrationLine);
            if (regMsg.getType() == MessageType.REGISTER) {
                String playerName = regMsg.a(String.class);
                this.player.setName(playerName);
                lobby.subscribeLobby(this);
            } else {
                System.out.println("收到非法连接（第一条消息不是REGISTER），已关闭。");
                socket.close();
                return;
            }

            String line;
            while ((line = in.readLine()) != null) {
                Message msg = Message.fromJson(line);
                handleMessage(msg);
            }
        } catch (IOException e) {
            String playerName = (player.getName() != null) ? player.getName() : "[未注册]";
            String playerId = (player.getId() != null) ? player.getId() : "[未知ID]";
            System.out.println("玩家 " + playerName + "(" + playerId + ") 连接异常: " + e.getMessage());
        } finally {
            if (currentRoom != null && player.getId() != null) {
                lobby.leaveRoom(this);
            }
            lobby.unsubscribeLobby(this);
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void handleMessage(Message msg) {
        switch (msg.getType()) {
            case CREATE_ROOM: {
                JSONObject payload = JSON.parseObject(msg.getContent());
                String roomName = payload.getString("roomName");
                String password = payload.getString("password");
                if (roomName == null || roomName.trim().isEmpty()) {
                    roomName = player.getName() + "的房间";
                }
                GameRoom room = lobby.createRoom(this, roomName, password);
                currentRoom = room;
                room.addPlayer(this);

                Map<String, Object> result = new HashMap<>();
                result.put("roomId", room.getRoomId());
                result.put("roomName", room.getRoomName());
                sendMessage(new Message(MessageType.ROOM_CREATED, result));
                lobby.unsubscribeLobby(this);
                break;
            }
            case JOIN_ROOM: {
                JSONObject payload = JSON.parseObject(msg.getContent());
                String roomId = payload.getString("roomId");
                String password = payload.getString("password");
                GameRoom room = lobby.joinRoom(this, roomId, password);
                if (room != null) {
                    room.addPlayer(this);
                    Map<String, Object> result = new HashMap<>();
                    result.put("roomId", room.getRoomId());
                    result.put("roomName", room.getRoomName());
                    sendMessage(new Message(MessageType.ROOM_JOINED, result));
                    lobby.unsubscribeLobby(this);
                }
                break;
            }
            case LEAVE_ROOM: {
                if (currentRoom != null && player.getId() != null) {
                    lobby.leaveRoom(this);
                    Map<String, Object> result = new HashMap<>();
                    result.put("roomId", currentRoom != null ? currentRoom.getRoomId() : "");
                    sendMessage(new Message(MessageType.ROOM_LEFT, result));
                    currentRoom = null;
                    lobby.subscribeLobby(this);
                }
                break;
            }
            case LIST_ROOMS: {
                sendMessage(new Message(MessageType.ROOM_LIST, lobby.getRoomList()));
                break;
            }
            default:
                if (currentRoom != null && player.getId() != null) {
                    handleGameMessage(msg);
                }
                break;
        }
    }

    private void handleGameMessage(Message msg) {
        switch (msg.getType()) {
            case BID:
                int bid = msg.a(Integer.class);
                currentRoom.handleBid(player.getId(), bid);
                break;
            case PLAY:
                List<Card> cardsToPlay = JSON.parseArray(msg.getContent(), Card.class);
                currentRoom.handlePlay(player.getId(), cardsToPlay);
                break;
            case PASS:
                currentRoom.handlePass(player.getId());
                break;
            case CHAT:
                String chatText = msg.a(String.class);
                currentRoom.handleChat(player.getId(), chatText);
                break;
            case READY:
                currentRoom.handleReady(player.getId());
                break;
            default:
                System.out.println("收到来自 " + player.getId() + " 的未知类型消息: " + msg.getType());
                break;
        }
    }

    public void sendMessage(Message message) {
        if (out != null && !socket.isClosed()) {
            out.println(message.toString());
        }
    }

    public Player getPlayer() {
        return player;
    }

    public List<Card> getHand() {
        return player.getHand();
    }

    public void setHand(List<Card> hand) {
        player.setHand(hand);
    }

    public void setLandlord(boolean isLandlord) {
        player.setLandlord(isLandlord);
    }

    public Socket getSocket() {
        return this.socket;
    }

    public GameRoom getCurrentRoom() {
        return currentRoom;
    }

    public void setCurrentRoom(GameRoom room) {
        this.currentRoom = room;
    }
}
