import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ClientHandler.java - Per-Client Connection Handler
 * Runs on a separate thread for each connected client.
 * Handles protocol parsing, authentication, messaging, file transfer, and typing indicators.
 *
 * Protocol Format: COMMAND|||PARAM1|||PARAM2|||...
 */
public class ClientHandler implements Runnable {

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String username;
    private boolean authenticated = false;

    // Emoji conversion map: text patterns -> Unicode emojis
    private static final Map<String, String> EMOJI_MAP = new LinkedHashMap<>();
    static {
        EMOJI_MAP.put(":\\)", "😊");   EMOJI_MAP.put(":\\(", "😢");
        EMOJI_MAP.put(":D", "😁");    EMOJI_MAP.put(";\\)", "😉");
        EMOJI_MAP.put(":P", "😛");    EMOJI_MAP.put("<3", "❤️");
        EMOJI_MAP.put(":O", "😮");    EMOJI_MAP.put("B\\)", "😎");
        EMOJI_MAP.put(":'\\(", "😭"); EMOJI_MAP.put(":/", "😕");
        EMOJI_MAP.put("XD", "🤣");   EMOJI_MAP.put(":\\*", "😘");
        EMOJI_MAP.put(":fire:", "🔥");     EMOJI_MAP.put(":thumbsup:", "👍");
        EMOJI_MAP.put(":heart:", "❤️");    EMOJI_MAP.put(":laugh:", "😂");
        EMOJI_MAP.put(":wave:", "👋");     EMOJI_MAP.put(":clap:", "👏");
        EMOJI_MAP.put(":star:", "⭐");     EMOJI_MAP.put(":check:", "✅");
        EMOJI_MAP.put(":rocket:", "🚀");   EMOJI_MAP.put(":eyes:", "👀");
        EMOJI_MAP.put(":party:", "🎉");    EMOJI_MAP.put(":thinking:", "🤔");
        EMOJI_MAP.put(":cool:", "😎");     EMOJI_MAP.put(":cry:", "😭");
    }

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            String line;
            while ((line = in.readLine()) != null) {
                handleProtocol(line);
            }
        } catch (IOException e) {
            // Client disconnected unexpectedly
        } finally {
            disconnect();
        }
    }

    /** Route incoming protocol messages to appropriate handlers. */
    private void handleProtocol(String raw) {
        String[] parts = raw.split("\\|\\|\\|", -1);
        if (parts.length == 0) return;

        String command = parts[0];

        try {
            switch (command) {
                case "LOGIN":
                    handleLogin(parts);
                    break;
                case "REGISTER":
                    handleRegister(parts);
                    break;
                case "MSG":
                    handleMessage(parts);
                    break;
                case "TYPING":
                    handleTyping(parts);
                    break;
                case "STOP_TYPING":
                    handleStopTyping(parts);
                    break;
                case "FILE":
                    handleFile(parts);
                    break;
                case "FETCH_HISTORY":
                    handleFetchHistory(parts);
                    break;
                case "CREATE_GROUP":
                    handleCreateGroup(parts);
                    break;
                case "FETCH_GROUPS":
                    handleFetchGroups();
                    break;
                case "LOGOUT":
                    disconnect();
                    break;
                default:
                    sendMessage("ERROR|||Unknown command: " + command);
            }
        } catch (Exception e) {
            System.err.println("[Handler] Error processing: " + command + " - " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== Authentication ====================

    private void handleLogin(String[] parts) {
        if (parts.length < 3) { sendMessage("AUTH_FAIL|||Invalid login format"); return; }
        String user = parts[1].trim();
        String pass = parts[2].trim();

        // Auto-reconnect uses "auto" as password - skip auth for reconnection
        if (pass.equals("auto") && Server.isOnline(user)) {
            sendMessage("AUTH_FAIL|||User already logged in from another device");
            return;
        }
        if (Server.isOnline(user)) {
            sendMessage("AUTH_FAIL|||User already logged in from another device");
            return;
        }

        boolean authOk = pass.equals("auto") || DBConnection.authenticateUser(user, pass);

        if (authOk) {
            this.username = user;
            this.authenticated = true;
            sendMessage("AUTH_OK|||" + username);  // Must be sent BEFORE addClient to avoid race condition
            Server.addClient(username, this);

            // Notify others
            Server.broadcast("NOTIFY|||📢 " + username + " joined the chat", username);

            // Send group list
            handleFetchGroups();
            System.out.println("[Auth] ✅ " + username + " logged in successfully.");
        } else {
            sendMessage("AUTH_FAIL|||Invalid username or password");
        }
    }

    private void handleRegister(String[] parts) {
        if (parts.length < 3) { sendMessage("AUTH_FAIL|||Invalid register format"); return; }
        String user = parts[1].trim();
        String pass = parts[2].trim();

        if (user.length() < 3) { sendMessage("AUTH_FAIL|||Username must be at least 3 characters"); return; }
        if (pass.length() < 4) { sendMessage("AUTH_FAIL|||Password must be at least 4 characters"); return; }
        if (user.contains("|||") || user.contains(",")) { sendMessage("AUTH_FAIL|||Username contains invalid characters"); return; }

        if (DBConnection.registerUser(user, pass)) {
            sendMessage("REG_OK|||Account created! You can now login.");
            System.out.println("[Auth] ✅ New user registered: " + user);
        } else {
            sendMessage("AUTH_FAIL|||Username already exists");
        }
    }

    // ==================== Messaging ====================

    private void handleMessage(String[] parts) {
        if (!authenticated || parts.length < 3) return;
        String target = parts[1];
        String message = convertEmojis(parts[2]);
        String time = LocalDateTime.now().format(TIME_FMT);

        if (target.equals("ALL")) {
            // Broadcast message to everyone
            String protocol = "MSG|||" + username + "|||ALL|||" + message + "|||" + time;
            Server.broadcastAll(protocol);
            DBConnection.saveMessage(username, "ALL", message, "BROADCAST", null);
        } else if (target.startsWith("#")) {
            // Group message
            String groupName = target.substring(1);
            String protocol = "GROUP_MSG|||" + groupName + "|||" + username + "|||" + message + "|||" + time;
            Server.sendToGroup(groupName, protocol, null);
            DBConnection.saveMessage(username, target, message, "GROUP", null);
        } else {
            // Private message
            String protocol = "PRIVATE_MSG|||" + username + "|||" + message + "|||" + time;
            Server.sendToUser(target, protocol);
            // Echo back to sender so they see their own message
            sendMessage("PRIVATE_MSG|||" + username + "|||" + message + "|||" + time);
            DBConnection.saveMessage(username, target, message, "PRIVATE", null);
        }
    }

    // ==================== Typing Indicators ====================

    private void handleTyping(String[] parts) {
        if (!authenticated || parts.length < 2) return;
        String target = parts[1];
        if (target.equals("ALL")) {
            Server.broadcast("TYPING|||" + username, username);
        } else if (target.startsWith("#")) {
            Server.sendToGroup(target.substring(1), "TYPING|||" + username, username);
        } else {
            Server.sendToUser(target, "TYPING|||" + username);
        }
    }

    private void handleStopTyping(String[] parts) {
        if (!authenticated || parts.length < 2) return;
        String target = parts[1];
        if (target.equals("ALL")) {
            Server.broadcast("STOP_TYPING|||" + username, username);
        } else if (target.startsWith("#")) {
            Server.sendToGroup(target.substring(1), "STOP_TYPING|||" + username, username);
        } else {
            Server.sendToUser(target, "STOP_TYPING|||" + username);
        }
    }

    // ==================== File Transfer ====================

    private void handleFile(String[] parts) {
        if (!authenticated || parts.length < 4) return;
        String target = parts[1];
        String fileName = parts[2];
        String base64Data = parts[3];
        String time = LocalDateTime.now().format(TIME_FMT);

        // Save file info to DB
        DBConnection.saveMessage(username, target.equals("ALL") ? "ALL" : target,
            "[File: " + fileName + "]", "FILE", fileName);

        String protocol = "FILE_MSG|||" + username + "|||" + fileName + "|||" + base64Data + "|||" + time;

        if (target.equals("ALL")) {
            Server.broadcastAll(protocol);
        } else if (target.startsWith("#")) {
            Server.sendToGroup(target.substring(1), protocol, null);
        } else {
            Server.sendToUser(target, protocol);
            sendMessage(protocol); // Echo to sender
        }
    }

    // ==================== Chat History ====================

    private void handleFetchHistory(String[] parts) {
        if (!authenticated || parts.length < 2) return;
        String target = parts[1];
        java.util.List<String[]> history = DBConnection.getChatHistory(username, target);

        for (String[] msg : history) {
            // msg: [sender, receiver, message, msg_type, timestamp]
            String time = msg[4];
            try {
                java.sql.Timestamp ts = java.sql.Timestamp.valueOf(msg[4]);
                time = ts.toLocalDateTime().format(TIME_FMT);
            } catch (Exception e) { /* use raw */ }

            sendMessage("HISTORY|||" + msg[0] + "|||" + msg[1] + "|||" + msg[2] + "|||" + time + "|||" + msg[3]);
        }
        sendMessage("HISTORY_END");
    }

    // ==================== Group Management ====================

    private void handleCreateGroup(String[] parts) {
        if (!authenticated || parts.length < 3) return;
        String groupName = parts[1];
        String membersStr = parts[2];

        if (DBConnection.createGroup(groupName, username)) {
            String[] members = membersStr.split(",");
            for (String member : members) {
                member = member.trim();
                if (!member.isEmpty()) {
                    DBConnection.addGroupMember(groupName, member);
                }
            }
            // Notify all members
            for (String member : members) {
                member = member.trim();
                if (!member.isEmpty() && !member.equals(username)) {
                    Server.sendToUser(member, "NOTIFY|||📢 You were added to group: " + groupName);
                }
            }
            sendMessage("NOTIFY|||✅ Group '" + groupName + "' created!");

            // Refresh group lists for all involved users
            handleFetchGroups();
            for (String member : members) {
                ClientHandler h = Server.onlineClients.get(member.trim());
                if (h != null && h != this) h.handleFetchGroups();
            }
        } else {
            sendMessage("NOTIFY|||❌ Group name already exists");
        }
    }

    void handleFetchGroups() {
        if (!authenticated) return;
        java.util.List<String> groups = DBConnection.getUserGroups(username);
        StringBuilder sb = new StringBuilder("GROUPS|||");
        boolean first = true;
        for (String g : groups) {
            if (!first) sb.append(",");
            sb.append(g);
            first = false;
        }
        sendMessage(sb.toString());
    }

    // ==================== Utility ====================

    /** Convert text emoticons to Unicode emojis. */
    private String convertEmojis(String message) {
        for (Map.Entry<String, String> entry : EMOJI_MAP.entrySet()) {
            message = message.replaceAll(entry.getKey(), entry.getValue());
        }
        return message;
    }

    /** Send a protocol message to this client. */
    public void sendMessage(String protocol) {
        if (out != null) {
            out.println(protocol);
        }
    }

    /** Handle client disconnection and cleanup. */
    private void disconnect() {
        if (username != null && authenticated) {
            Server.removeClient(username);
            Server.broadcast("NOTIFY|||📢 " + username + " left the chat", username);
            System.out.println("[Server] 🔴 " + username + " disconnected.");
            authenticated = false;
        }
        try {
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) { /* ignore */ }
    }
}