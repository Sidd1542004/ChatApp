# 💬 ChatApp - Professional Real-Time Chat Application

A WhatsApp-style desktop chat application built with Java, Socket Programming, Swing GUI, and MySQL.

## ✨ Features
- 🔐 **User Authentication** - Register/Login with SHA-256 hashed passwords
- 💬 **Real-Time Messaging** - Broadcast, private, and group chat
- 📱 **WhatsApp-Style UI** - Chat bubbles, modern dark theme, responsive layout
- 🌙 **Dark/Light Mode** - Toggle themes with one click
- 👀 **Typing Indicator** - Real-time "Alice is typing..." display
- 😊 **Emoji Support** - 30+ emoji picker + text-to-emoji conversion (`:)` → 😊)
- 📎 **File Sharing** - Send txt, pdf, jpg, png files (up to 2MB)
- 👥 **Group Chat** - Create groups and chat with multiple users
- 🟢 **Online Status** - See who's online in the sidebar
- 📜 **Chat History** - Messages stored in MySQL, loaded on login
- 🔄 **Auto Reconnect** - Automatically reconnects if server drops
- 🔔 **Notifications** - Join/leave alerts in chat
- ✓✓ **Read Receipts** - Checkmarks on sent messages

## 🛠️ Tech Stack
Java | Swing | Socket Programming | Multithreading | MySQL | JDBC

## 📁 Project Structure
```
ChatApp/
├── Server.java          # Chat server (accepts connections, routes messages)
├── ClientHandler.java   # Per-client thread (protocol handling, auth, messaging)
├── ClientGUI.java       # WhatsApp-style chat interface
├── LoginForm.java       # Login screen (entry point)
├── RegisterForm.java    # Registration screen
├── DBConnection.java    # MySQL database operations
├── database_setup.sql   # Database schema
└── mysql-connector-j-8.2.0.jar
```

## 🚀 How to Run

### 1. Setup MySQL
```sql
-- Run database_setup.sql in MySQL, or let the server auto-create tables
CREATE DATABASE IF NOT EXISTS chatapp;
```

### 2. Configure Database
Edit `DBConnection.java` line 16-17 with your MySQL credentials:
```java
private static final String DB_USER = "root";
private static final String DB_PASS = "";  // Your MySQL password
```

### 3. Compile
```bash
javac -cp ".;mysql-connector-j-8.2.0.jar" -encoding UTF-8 *.java
```

### 4. Start Server
```bash
java -cp ".;mysql-connector-j-8.2.0.jar" Server
```

### 5. Start Client(s)
```bash
java -cp ".;mysql-connector-j-8.2.0.jar" LoginForm
```
Launch multiple clients in separate terminals to chat!

## 📡 Protocol Format
```
COMMAND|||PARAM1|||PARAM2|||...
```
Examples: `LOGIN|||alice|||pass123`, `MSG|||ALL|||Hello everyone!`
