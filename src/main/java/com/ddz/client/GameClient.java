package com.ddz.client;

import com.ddz.common.Card;
import com.ddz.common.Message;
import com.ddz.common.MessageType;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class GameClient {
    private final String host;
    private final int port;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;

    private String playerId;
    private String playerName;
    private List<Card> hand;
    private int myCurrentScore = 0;
    private final UIRenderer uiRenderer = new UIRenderer();

    private boolean inRoom = false;
    private String currentRoomId;
    private String currentRoomName;

    public GameClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void start() {
        try {
            socket = new Socket(host, port);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            Thread listenerThread = new Thread(this::listenToServer);
            listenerThread.setDaemon(true);
            listenerThread.start();

            handleUserInput();

        } catch (UnknownHostException e) {
            System.err.println("找不到主机: " + host);
        } catch (IOException e) {
            System.err.println("无法连接到服务器: " + e.getMessage());
        } finally {
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                // ignore
            }
        }
    }

    private void listenToServer() {
        try {
            String serverMessage;
            while ((serverMessage = in.readLine()) != null) {
                Message msg = Message.fromJson(serverMessage);
                uiRenderer.handleMessage(msg, this);
            }
        } catch (IOException e) {
            System.out.println("\n与服务器的连接已断开。按回车键退出。");
        } catch (Exception e) {
            System.err.println("处理服务器消息时发生严重错误，连接可能已中断: " + e.getMessage());
            e.printStackTrace();
        } finally {
            System.exit(0);
        }
    }

    private void handleUserInput() {
        BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in));
        try {
            System.out.print("成功连接到服务器! 请输入您的昵称: ");
            this.playerName = consoleReader.readLine();
            if (this.playerName == null || this.playerName.trim().isEmpty()) {
                this.playerName = "玩家" + System.currentTimeMillis() % 1000;
            }
            sendMessage(new Message(MessageType.REGISTER, this.playerName));
            System.out.println("已发送注册请求，进入大厅...");

            String userInput;
            while ((userInput = consoleReader.readLine()) != null) {
                processInput(userInput.trim());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void processInput(String input) {
        if (input.isEmpty()) return;

        String[] parts = input.split("\\s+", 2);
        String command = parts[0].toLowerCase();

        if (!inRoom) {
            processLobbyInput(command, parts);
        } else {
            processGameInput(command, parts, input);
        }
    }

    private void processLobbyInput(String command, String[] parts) {
        switch (command) {
            case "create": {
                Map<String, Object> payload = new HashMap<>();
                if (parts.length > 1) {
                    String[] roomParts = parts[1].split("\\s+", 2);
                    payload.put("roomName", roomParts[0]);
                    payload.put("password", roomParts.length > 1 ? roomParts[1] : "");
                } else {
                    payload.put("roomName", "");
                    payload.put("password", "");
                }
                sendMessage(new Message(MessageType.CREATE_ROOM, payload));
                break;
            }
            case "join": {
                if (parts.length < 2) {
                    System.out.println("用法: join <房间ID> [密码]");
                    return;
                }
                String[] joinParts = parts[1].split("\\s+", 2);
                Map<String, Object> payload = new HashMap<>();
                payload.put("roomId", joinParts[0]);
                payload.put("password", joinParts.length > 1 ? joinParts[1] : "");
                sendMessage(new Message(MessageType.JOIN_ROOM, payload));
                break;
            }
            case "list":
                sendMessage(new Message(MessageType.LIST_ROOMS, null));
                break;
            default:
                System.out.println("大厅命令: create [房间名] [密码], join <房间ID> [密码], list");
                break;
        }
    }

    private void processGameInput(String command, String[] parts, String input) {
        switch (command) {
            case "bid":
                try {
                    int score = Integer.parseInt(parts[1]);
                    sendMessage(new Message(MessageType.BID, score));
                } catch (Exception e) {
                    System.out.println("无效的叫分命令. 用法: bid <分数> (例如: bid 1)");
                }
                break;
            case "play":
                if (parts.length < 2) {
                    System.out.println("无效的出牌. 用法: play 34567");
                    return;
                }
                try {
                    List<Card> cards = parseCards(parts[1]);
                    sendMessage(new Message(MessageType.PLAY, cards));
                } catch (Exception e) {
                    System.out.println("无效的牌: " + e.getMessage() + ". 请使用 3456789TJQKASB. 例: play 34567");
                }
                break;
            case "pass":
                sendMessage(new Message(MessageType.PASS, null));
                break;
            case "chat":
                if (parts.length > 1) {
                    sendMessage(new Message(MessageType.CHAT, parts[1]));
                }
                break;
            case "ready":
                sendMessage(new Message(MessageType.READY, null));
                break;
            case "leave":
                sendMessage(new Message(MessageType.LEAVE_ROOM, null));
                break;
            default:
                try {
                    List<Card> cards = parseCards(input);
                    sendMessage(new Message(MessageType.PLAY, cards));
                } catch (Exception e) {
                    System.out.println("无效命令. 可用: play, pass, bid, chat, ready, leave. 或者直接输入牌 (如 34567).");
                }
                break;
        }
    }

    private List<Card> parseCards(String cardStr) {
        return cardStr.toUpperCase().chars()
                .mapToObj(c -> Card.fromChar((char) c))
                .collect(Collectors.toList());
    }

    public void sendMessage(Message message) {
        if (out != null) {
            out.println(message.toString());
        }
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getPlayerName() { return playerName; }
    public List<Card> getHand() { return hand; }
    public void setHand(List<Card> hand) {
        this.hand = hand;
        if (this.hand != null) {
            this.hand.sort(Card.cardComparator());
        }
    }
    public int getMyCurrentScore() { return myCurrentScore; }
    public void setMyCurrentScore(int score) { this.myCurrentScore = score; }

    public boolean isInRoom() { return inRoom; }
    public void setInRoom(boolean inRoom) { this.inRoom = inRoom; }
    public String getCurrentRoomId() { return currentRoomId; }
    public void setCurrentRoomId(String roomId) { this.currentRoomId = roomId; }
    public String getCurrentRoomName() { return currentRoomName; }
    public void setCurrentRoomName(String roomName) { this.currentRoomName = roomName; }
}
