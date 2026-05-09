import java.sql.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

/**
 * DBConnection.java - Database Connection & Operations Manager
 * Handles MySQL connectivity, user auth, message persistence, and group management.
 * Uses per-call connections for thread safety with proper resource management.
 */
public class DBConnection {

    // ===== Database Configuration =====
    private static final String DB_URL ="jdbc:mysql://localhost:3306/chatapp?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "Sid@2004";

    /** Get a fresh database connection (thread-safe). */
    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC Driver not found. Add mysql-connector-j.jar to classpath.", e);
        }
    }

    /** Initialize database and tables on server startup. */
    public static void initializeDatabase() {
        // Create database if not exists
        try (Connection tempConn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                DB_USER, DB_PASS);
             Statement s = tempConn.createStatement()) {
            Class.forName("com.mysql.cj.jdbc.Driver");
            s.executeUpdate("CREATE DATABASE IF NOT EXISTS chatapp");
        } catch (Exception e) {
            System.err.println("[DB] Could not create database: " + e.getMessage());
            return;
        }

        // Create tables
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS users ("
                + "id INT AUTO_INCREMENT PRIMARY KEY,"
                + "username VARCHAR(50) UNIQUE NOT NULL,"
                + "password VARCHAR(256) NOT NULL,"
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS messages ("
                + "id INT AUTO_INCREMENT PRIMARY KEY,"
                + "sender VARCHAR(50) NOT NULL,"
                + "receiver VARCHAR(50) NOT NULL,"
                + "message TEXT NOT NULL,"
                + "msg_type VARCHAR(20) DEFAULT 'BROADCAST',"
                + "file_name VARCHAR(255) DEFAULT NULL,"
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS chat_groups ("
                + "id INT AUTO_INCREMENT PRIMARY KEY,"
                + "group_name VARCHAR(100) UNIQUE NOT NULL,"
                + "created_by VARCHAR(50) NOT NULL,"
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS group_members ("
                + "id INT AUTO_INCREMENT PRIMARY KEY,"
                + "group_name VARCHAR(100) NOT NULL,"
                + "username VARCHAR(50) NOT NULL,"
                + "joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"
                + "UNIQUE KEY unique_membership (group_name, username))");

            System.out.println("[DB] All tables initialized successfully.");
        } catch (Exception e) {
            System.err.println("[DB] Database initialization error: " + e.getMessage());
        }
    }

    // ==================== Authentication ====================

    /** Register a new user. Returns true if successful. */
    public static boolean registerUser(String username, String password) {
        try (Connection conn = getConnection()) {
            // Check if username exists
            try (PreparedStatement check = conn.prepareStatement("SELECT id FROM users WHERE username = ?")) {
                check.setString(1, username);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) return false; // Username taken
                }
            }
            // Insert new user with hashed password
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO users (username, password) VALUES (?, ?)")) {
                ps.setString(1, username);
                ps.setString(2, hashPassword(password));
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException e) {
            System.err.println("[DB] Registration error: " + e.getMessage());
            return false;
        }
    }

    /** Authenticate user credentials. Returns true if valid. */
    public static boolean authenticateUser(String username, String password) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT password FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("password").equals(hashPassword(password));
                }
            }
            return false;
        } catch (SQLException e) {
            System.err.println("[DB] Auth error: " + e.getMessage());
            return false;
        }
    }

    // ==================== Messages ====================

    /** Save a message to the database. */
    public static void saveMessage(String sender, String receiver, String message, String msgType, String fileName) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO messages (sender, receiver, message, msg_type, file_name) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, sender);
            ps.setString(2, receiver);
            ps.setString(3, message);
            ps.setString(4, msgType);
            ps.setString(5, fileName);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[DB] Save message error: " + e.getMessage());
        }
    }

    /** Get chat history. Returns last 50 messages as [sender, receiver, message, msg_type, timestamp]. */
    public static List<String[]> getChatHistory(String user1, String user2) {
        List<String[]> history = new ArrayList<>();
        String sql;
        boolean isBroadcast = user2.equals("ALL");
        boolean isGroup = user2.startsWith("#");

        if (isBroadcast) {
            sql = "SELECT sender, receiver, message, msg_type, created_at FROM messages "
                + "WHERE receiver = 'ALL' ORDER BY created_at DESC LIMIT 50";
        } else if (isGroup) {
            sql = "SELECT sender, receiver, message, msg_type, created_at FROM messages "
                + "WHERE receiver = ? ORDER BY created_at DESC LIMIT 50";
        } else {
            sql = "SELECT sender, receiver, message, msg_type, created_at FROM messages "
                + "WHERE (sender = ? AND receiver = ?) OR (sender = ? AND receiver = ?) "
                + "ORDER BY created_at DESC LIMIT 50";
        }

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (isBroadcast) {
                // no params
            } else if (isGroup) {
                ps.setString(1, user2);
            } else {
                ps.setString(1, user1);
                ps.setString(2, user2);
                ps.setString(3, user2);
                ps.setString(4, user1);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    history.add(0, new String[]{
                        rs.getString("sender"),
                        rs.getString("receiver"),
                        rs.getString("message"),
                        rs.getString("msg_type"),
                        rs.getTimestamp("created_at").toString()
                    });
                }
            }
        } catch (SQLException e) {
            System.err.println("[DB] History error: " + e.getMessage());
        }
        return history;
    }

    // ==================== Groups ====================

    /** Create a new chat group. */
    public static boolean createGroup(String groupName, String creator) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT INTO chat_groups (group_name, created_by) VALUES (?, ?)")) {
            ps.setString(1, groupName);
            ps.setString(2, creator);
            ps.executeUpdate();
            addGroupMember(groupName, creator);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    /** Add a member to a group. */
    public static void addGroupMember(String groupName, String username) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "INSERT IGNORE INTO group_members (group_name, username) VALUES (?, ?)")) {
            ps.setString(1, groupName);
            ps.setString(2, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[DB] Add member error: " + e.getMessage());
        }
    }

    /** Get all members of a group. */
    public static List<String> getGroupMembers(String groupName) {
        List<String> members = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT username FROM group_members WHERE group_name = ?")) {
            ps.setString(1, groupName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) members.add(rs.getString("username"));
            }
        } catch (SQLException e) {
            System.err.println("[DB] Get members error: " + e.getMessage());
        }
        return members;
    }

    /** Get all groups a user belongs to. */
    public static List<String> getUserGroups(String username) {
        List<String> groups = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT group_name FROM group_members WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) groups.add(rs.getString("group_name"));
            }
        } catch (SQLException e) {
            System.err.println("[DB] Get groups error: " + e.getMessage());
        }
        return groups;
    }

    // ==================== Utility ====================

    /** Hash password using SHA-256. */
    public static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
