package com.example;

import java.io.*;
import java.net.*;
import java.util.*;
import javax.xml.parsers.*;

import org.w3c.dom.*;
import com.example.model.Message;
import com.example.model.User;
import com.example.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.query.Query;

public class ChatServer {
    private static final int PORT = 12345;
    private static Set<ClientHandler> clients = Collections.synchronizedSet(new HashSet<>());
    private static Map<String, ClientHandler> userMap = Collections.synchronizedMap(new HashMap<>());

    public static void main(String[] args) throws IOException {
        ServerSocket serverSocket = new ServerSocket(PORT);
        System.out.println("Chat Server started on port " + PORT);
        while (true) {
            Socket socket = serverSocket.accept();
            ClientHandler handler = new ClientHandler(socket);
            clients.add(handler);
            handler.start();
        }
    }

    static class ClientHandler extends Thread {
        private Socket socket;
        private PrintWriter out;
        private String username;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try {
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                // Yêu cầu client gửi username
                out.println("LOGIN_REQUEST");
                username = in.readLine();

                if (username != null && !username.isEmpty()) {
                    // Kiểm tra xem user đã đăng nhập ở máy khác chưa
                    if (userMap.containsKey(username)) {
                        // User đã đăng nhập ở máy khác, từ chối đăng nhập
                        out.println(
                                "LOGIN_DENIED|Tài khoản này đã đăng nhập ở máy khác. Vui lòng đăng xuất trước khi đăng nhập lại.");
                        return;
                    }

                    // Kiểm tra trong database xem user có online không
                    try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                        Query<User> qUser = session.createQuery("FROM User WHERE username = :username", User.class);
                        qUser.setParameter("username", username);
                        User user = qUser.uniqueResult();

                        if (user != null && user.getIsOnline() != null && user.getIsOnline()) {
                            // User đã online trong database, từ chối đăng nhập
                            out.println(
                                    "LOGIN_DENIED|Tài khoản này đã đăng nhập ở máy khác. Vui lòng đăng xuất trước khi đăng nhập lại.");
                            return;
                        }

                        // Cập nhật trạng thái online trong database
                        if (user != null) {
                            org.hibernate.Transaction tx = session.beginTransaction();
                            user.setIsOnline(true);
                            session.update(user);
                            tx.commit();
                        }
                    }

                    userMap.put(username, this);
                    out.println("LOGIN_SUCCESS");

                    // Gửi trạng thái online cho bạn bè
                    notifyFriendsStatus(username, "online");
                    // Gửi trạng thái online của bạn bè cho user vừa đăng nhập
                    try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                        Query<User> qUser = session.createQuery("FROM User WHERE username = :username", User.class);
                        qUser.setParameter("username", username);
                        User me = qUser.uniqueResult();
                        if (me != null) {
                            Query<com.example.model.Friend> qF = session.createQuery(
                                    "FROM Friend WHERE (userId = :uid OR friendId = :uid) AND status = 'accepted'",
                                    com.example.model.Friend.class);
                            qF.setParameter("uid", me.getId());
                            List<com.example.model.Friend> friends = qF.list();
                            for (com.example.model.Friend f : friends) {
                                Long fid = f.getUserId().equals(me.getId()) ? f.getFriendId() : f.getUserId();
                                User friendUser = session.get(User.class, fid);
                                if (friendUser != null && userMap.containsKey(friendUser.getUsername())) {
                                    // Gửi trạng thái online của bạn bè cho user vừa đăng nhập
                                    String xml = "<system><type>status_update</type><user>" + friendUser.getUsername()
                                            + "</user><status>online</status></system>";
                                    out.println(xml);
                                }
                            }
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                    // Gửi danh sách bạn bè online về client này
                    sendOnlineFriendsList();
                }

                String xmlMessage;
                while ((xmlMessage = in.readLine()) != null) {
                    if (xmlMessage.startsWith("<logout>")) {
                        String logoutUser = xmlMessage.replaceAll("<logout>|</logout>", "");
                        userMap.remove(logoutUser);
                        // Cập nhật trạng thái offline trong database
                        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                            Query<User> qUser = session.createQuery("FROM User WHERE username = :username", User.class);
                            qUser.setParameter("username", logoutUser);
                            User user = qUser.uniqueResult();
                            if (user != null) {
                                org.hibernate.Transaction tx = session.beginTransaction();
                                user.setIsOnline(false);
                                session.update(user);
                                tx.commit();
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                        notifyFriendsStatus(logoutUser, "offline");
                        break; // Thoát khỏi vòng lặp, sẽ vào finally để đóng socket
                    }
                    if (xmlMessage.startsWith("<message>")) {
                        processMessage(xmlMessage);
                    }
                    if (xmlMessage.startsWith("<call>")) {
                        processCall(xmlMessage);
                    }
                    if (xmlMessage.startsWith("<friend>")) {
                        processFriendRequest(xmlMessage);
                    }
                    if (xmlMessage.startsWith("<system>") && xmlMessage.contains("<type>get_online_friends</type>")) {
                        sendOnlineFriendsList();
                    }
                }
            } catch (IOException e) {
                System.out.println("Client disconnected: " + username);
            } finally {
                try {
                    if (username != null) {
                        userMap.remove(username);
                        // Cập nhật trạng thái offline trong database khi client disconnect
                        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                            Query<User> qUser = session.createQuery("FROM User WHERE username = :username", User.class);
                            qUser.setParameter("username", username);
                            User user = qUser.uniqueResult();
                            if (user != null) {
                                org.hibernate.Transaction tx = session.beginTransaction();
                                user.setIsOnline(false);
                                session.update(user);
                                tx.commit();
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                        // Gửi trạng thái offline cho bạn bè
                        notifyFriendsStatus(username, "offline");
                    }
                    socket.close();
                } catch (IOException ignored) {
                }
                clients.remove(this);
            }
        }

        private void processMessage(String xmlMessage) {
            try {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                DocumentBuilder builder = factory.newDocumentBuilder();
                Document doc = builder.parse(new ByteArrayInputStream(xmlMessage.getBytes()));

                String type = getElementText(doc, "type");
                String from = getElementText(doc, "from");
                String to = getElementText(doc, "to");
                String content = getElementText(doc, "content");
                String fileName = getElementText(doc, "fileName");

                // Lưu vào database
                try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                    Query<User> qFrom = session.createQuery("FROM User WHERE username = :username", User.class);
                    qFrom.setParameter("username", from);
                    User fromUser = qFrom.uniqueResult();
                    Query<User> qTo = session.createQuery("FROM User WHERE username = :username", User.class);
                    qTo.setParameter("username", to);
                    User toUser = qTo.uniqueResult();
                    if (fromUser != null && toUser != null) {
                        org.hibernate.Transaction tx = session.beginTransaction();
                        Message msg = new Message(fromUser.getId(), toUser.getId(), content, fileName);
                        session.save(msg);
                        tx.commit();
                    }
                }

                // Gửi realtime nếu online
                ClientHandler targetClient = userMap.get(to);
                if (targetClient != null) {
                    targetClient.out.println(xmlMessage);
                    sendFriendUpdate(to);
                    sendFriendUpdate(from);
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private void processCall(String xmlMessage) {
            try {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                DocumentBuilder builder = factory.newDocumentBuilder();
                Document doc = builder.parse(new ByteArrayInputStream(xmlMessage.getBytes()));

                String action = getElementText(doc, "action");
                String from = getElementText(doc, "from");
                String to = getElementText(doc, "to");
                String isVideo = getElementText(doc, "isVideo");

                // Gửi thông báo cuộc gọi đến người nhận
                ClientHandler receiverHandler = userMap.get(to);
                if (receiverHandler != null) {
                    receiverHandler.out.println(xmlMessage);
                } else {
                    // Người nhận không online, gửi thông báo lỗi
                    sendErrorMessage(from, "Người dùng không online");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private String getElementText(Document doc, String tagName) {
            NodeList nodeList = doc.getElementsByTagName(tagName);
            if (nodeList.getLength() > 0) {
                return nodeList.item(0).getTextContent();
            }
            return "";
        }

        private void sendErrorMessage(String to, String errorMessage) {
            ClientHandler targetClient = userMap.get(to);
            if (targetClient != null) {
                String errorXml = "<error><message>" + errorMessage + "</message></error>";
                targetClient.out.println(errorXml);
            }
        }

        private void broadcastSystemMessage(String message) {
            String systemXml = "<system><message>" + message + "</message></system>";
            synchronized (clients) {
                for (ClientHandler client : clients) {
                    client.out.println(systemXml);
                }
            }
        }

        private void sendFriendUpdate(String username) {
            ClientHandler targetClient = userMap.get(username);
            if (targetClient != null) {
                String systemXml = "<system><type>friend_update</type><to>" + username + "</to></system>";
                targetClient.out.println(systemXml);
            }
        }

        // Gửi thông báo trạng thái online/offline cho bạn bè
        private void notifyFriendsStatus(String user, String status) {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                Query<User> qUser = session.createQuery("FROM User WHERE username = :username", User.class);
                qUser.setParameter("username", user);
                User me = qUser.uniqueResult();
                if (me != null) {
                    Query<com.example.model.Friend> qF = session.createQuery(
                            "FROM Friend WHERE (userId = :uid OR friendId = :uid) AND status = 'accepted'",
                            com.example.model.Friend.class);
                    qF.setParameter("uid", me.getId());
                    List<com.example.model.Friend> friends = qF.list();
                    for (com.example.model.Friend f : friends) {
                        Long fid = f.getUserId().equals(me.getId()) ? f.getFriendId() : f.getUserId();
                        User friendUser = session.get(User.class, fid);
                        if (friendUser != null && userMap.containsKey(friendUser.getUsername())) {
                            ClientHandler friendHandler = userMap.get(friendUser.getUsername());
                            String xml = "<system><type>status_update</type><user>" + user + "</user><status>" + status
                                    + "</status></system>";
                            friendHandler.out.println(xml);
                        }
                    }
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        // Gửi danh sách bạn bè online về client này khi đăng nhập
        private void sendOnlineFriendsList() {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                Query<User> qUser = session.createQuery("FROM User WHERE username = :username", User.class);
                qUser.setParameter("username", username);
                User me = qUser.uniqueResult();
                if (me != null) {
                    Query<com.example.model.Friend> qF = session.createQuery(
                            "FROM Friend WHERE (userId = :uid OR friendId = :uid) AND status = 'accepted'",
                            com.example.model.Friend.class);
                    qF.setParameter("uid", me.getId());
                    List<com.example.model.Friend> friends = qF.list();
                    StringBuilder sb = new StringBuilder();
                    sb.append("<system><type>online_friends</type>");
                    for (com.example.model.Friend f : friends) {
                        Long fid = f.getUserId().equals(me.getId()) ? f.getFriendId() : f.getUserId();
                        User friendUser = session.get(User.class, fid);
                        if (friendUser != null && userMap.containsKey(friendUser.getUsername())) {
                            sb.append("<user>").append(friendUser.getUsername()).append("</user>");
                        }
                    }
                    sb.append("</system>");
                    out.println(sb.toString());
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        private void sendFriendUpdateToUsername(Long userId) {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                User user = session.get(User.class, userId);
                if (user != null && userMap.containsKey(user.getUsername())) {
                    sendFriendUpdate(user.getUsername());
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        private void processFriendRequest(String xmlMessage) {
            try {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                DocumentBuilder builder = factory.newDocumentBuilder();
                Document doc = builder.parse(new ByteArrayInputStream(xmlMessage.getBytes()));
                String action = getElementText(doc, "action");
                String userIdStr = getElementText(doc, "userId");
                String friendIdStr = getElementText(doc, "friendId");
                if ("accept".equals(action) && userIdStr != null && friendIdStr != null) {
                    Long userId = Long.parseLong(userIdStr);
                    Long friendId = Long.parseLong(friendIdStr);
                    String userUsername = null;
                    String friendUsername = null;
                    try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                        Query<com.example.model.Friend> qF = session.createQuery(
                                "FROM Friend WHERE userId = :uid AND friendId = :fid AND status = 'pending'",
                                com.example.model.Friend.class);
                        qF.setParameter("uid", userId);
                        qF.setParameter("fid", friendId);
                        com.example.model.Friend friendRequest = qF.uniqueResult();
                        if (friendRequest != null) {
                            org.hibernate.Transaction tx = session.beginTransaction();
                            friendRequest.setStatus("accepted");
                            session.update(friendRequest);
                            tx.commit();
                        }
                        // Lấy username của cả hai phía
                        User user = session.get(User.class, userId);
                        User friend = session.get(User.class, friendId);
                        if (user != null)
                            userUsername = user.getUsername();
                        if (friend != null)
                            friendUsername = friend.getUsername();
                    }
                    // Gửi friend_update cho cả hai phía
                    sendFriendUpdateToUsername(userId);
                    sendFriendUpdateToUsername(friendId);
                    // Gửi status_update online cho cả hai phía
                    if (userUsername != null && friendUsername != null) {
                        notifyFriendsStatus(userUsername, "online");
                        notifyFriendsStatus(friendUsername, "online");
                    }
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }
}