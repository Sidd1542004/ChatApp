import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server.java - Main Chat Server
 * Accepts client connections, manages online users, and routes messages.
 * Uses multithreading for handling multiple clients simultaneously.
 */
public class Server {

    // Server configuration
    private static final int PORT = 12345;

    // Thread-safe map of online clients: username -> ClientHandler
    static ConcurrentHashMap<String, ClientHandler> onlineClients = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║       🚀 ChatApp Server Starting...      ║");
        System.out.println("║       Port: " + PORT + "                       ║");
        System.out.println("╚══════════════════════════════════════════╝");

        // Initialize database tables
        DBConnection.initializeDatabase();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("[Server] ✅ Listening on port " + PORT);
            System.out.println("[Server] ⏳ Waiting for connections...\n");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("[Server] 🔗 New connection from: " + clientSocket.getInetAddress());
                // Create a new handler thread for each client
                ClientHandler handler = new ClientHandler(clientSocket);
                Thread thread = new Thread(handler);
                thread.setDaemon(true);
                thread.start();
            }
        } catch (IOException e) {
            System.err.println("[Server] ❌ Fatal error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== Broadcasting ====================

    /** Broadcast a message to all online clients except one. */
    public static void broadcast(String protocol, String excludeUser) {
        for (Map.Entry<String, ClientHandler> entry : onlineClients.entrySet()) {
            if (!entry.getKey().equals(excludeUser)) {
                entry.getValue().sendMessage(protocol);
            }
        }
    }

    /** Broadcast to all online clients including sender. */
    public static void broadcastAll(String protocol) {
        for (ClientHandler handler : onlineClients.values()) {
            handler.sendMessage(protocol);
        }
    }

    /** Send a message to a specific user. */
    public static void sendToUser(String username, String protocol) {
        ClientHandler handler = onlineClients.get(username);
        if (handler != null) {
            handler.sendMessage(protocol);
        }
    }

    /** Send message to all members of a group who are online. */
    public static void sendToGroup(String groupName, String protocol, String excludeUser) {
        List<String> members = DBConnection.getGroupMembers(groupName);
        for (String member : members) {
            if (excludeUser == null || !member.equals(excludeUser)) {
                ClientHandler handler = onlineClients.get(member);
                if (handler != null) {
                    handler.sendMessage(protocol);
                }
            }
        }
    }

    // ==================== User Management ====================

    /** Register a client as online. */
    public static void addClient(String username, ClientHandler handler) {
        onlineClients.put(username, handler);
        broadcastUserList();
        System.out.println("[Server] 🟢 " + username + " is now online. Total: " + onlineClients.size());
    }

    /** Remove a client (went offline). */
    public static void removeClient(String username) {
        onlineClients.remove(username);
        broadcastUserList();
        System.out.println("[Server] 🔴 " + username + " went offline. Total: " + onlineClients.size());
    }

    /** Send updated online user list to all clients. */
    public static void broadcastUserList() {
        StringBuilder sb = new StringBuilder("USERS|||");
        boolean first = true;
        for (String user : onlineClients.keySet()) {
            if (!first) sb.append(",");
            sb.append(user);
            first = false;
        }
        broadcastAll(sb.toString());
    }

    /** Check if a user is currently online. */
    public static boolean isOnline(String username) {
        return onlineClients.containsKey(username);
    }

    /** Get all online usernames. */
    public static Set<String> getOnlineUsers() {
        return onlineClients.keySet();
    }
}