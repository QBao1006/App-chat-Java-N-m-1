package com.example.ui;

import java.io.*;
import java.net.*;
import java.util.function.Consumer;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import java.util.Base64;

public class ChatConnection {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Thread receiveThread;
    private Consumer<String> onMessageReceived;
    private String username;
    private boolean loginSuccessful = false;

    public ChatConnection(String host, int port, String username, Consumer<String> onMessageReceived)
            throws IOException {
        this.username = username;
        this.onMessageReceived = onMessageReceived;
        socket = new Socket(host, port);
        out = new PrintWriter(socket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

        // Nhận LOGIN_REQUEST từ server và gửi username
        String loginRequest = in.readLine();
        if ("LOGIN_REQUEST".equals(loginRequest)) {
            out.println(username);

            // Đợi phản hồi từ server về việc đăng nhập
            String loginResponse;
            while ((loginResponse = in.readLine()) != null) {
                if (loginResponse.startsWith("LOGIN_DENIED|")) {
                    String errorMessage = loginResponse.substring("LOGIN_DENIED|".length());
                    throw new IOException("Đăng nhập bị từ chối: " + errorMessage);
                } else if ("LOGIN_SUCCESS".equals(loginResponse)) {
                    loginSuccessful = true;
                    break;
                }
            }
        }

        if (!loginSuccessful) {
            throw new IOException("Không thể xác thực đăng nhập với server");
        }

        receiveThread = new Thread(() -> {
            String xmlMessage;
            try {
                while ((xmlMessage = in.readLine()) != null) {
                    if (onMessageReceived != null) {
                        // Parse XML và gọi callback với thông tin đã parse
                        String parsedMessage = parseXmlMessage(xmlMessage);
                        if (parsedMessage != null) {
                            onMessageReceived.accept(parsedMessage);
                        }
                    }
                }
            } catch (IOException e) {
                if (onMessageReceived != null) {
                    onMessageReceived.accept("[SYSTEM] Mất kết nối tới server.");
                }
            }
        });
        receiveThread.setDaemon(true);
        receiveThread.start();
    }

    public void sendTextMessage(String to, String content) {
        String xmlMessage = createTextXmlMessage(to, content);
        send(xmlMessage);
    }

    public void sendImageMessage(String to, String imagePath, String fileName) {
        try {
            // Đọc file ảnh và encode base64
            File imageFile = new File(imagePath);
            byte[] imageBytes = new byte[(int) imageFile.length()];
            FileInputStream fis = new FileInputStream(imageFile);
            fis.read(imageBytes);
            fis.close();

            String base64Image = Base64.getEncoder().encodeToString(imageBytes);
            String xmlMessage = createImageXmlMessage(to, base64Image, fileName);
            send(xmlMessage);
        } catch (IOException e) {
            if (onMessageReceived != null) {
                onMessageReceived.accept("[ERROR] Không thể gửi ảnh: " + e.getMessage());
            }
        }
    }

    public void sendFileMessage(String to, String filePath, String fileName) {
        try {
            // Đọc file và encode base64
            File file = new File(filePath);
            byte[] fileBytes = new byte[(int) file.length()];
            FileInputStream fis = new FileInputStream(file);
            fis.read(fileBytes);
            fis.close();

            String base64File = Base64.getEncoder().encodeToString(fileBytes);
            String xmlMessage = createFileXmlMessage(to, base64File, fileName);
            send(xmlMessage);
        } catch (IOException e) {
            if (onMessageReceived != null) {
                onMessageReceived.accept("[ERROR] Không thể gửi file: " + e.getMessage());
            }
        }
    }

    public void sendCallRequest(String to, boolean isVideoCall) {
        String xmlMessage = createCallXmlMessage(to, "call_request", isVideoCall);
        send(xmlMessage);
    }

    public void sendCallResponse(String to, String response, boolean isVideoCall) {
        String xmlMessage = createCallXmlMessage(to, response, isVideoCall);
        send(xmlMessage);
    }

    public void sendCallEnd(String to) {
        String xmlMessage = createCallXmlMessage(to, "call_end", false);
        send(xmlMessage);
    }

    public void sendCustomMessage(String message) {
        send(message);
    }

    private String createTextXmlMessage(String to, String content) {
        return "<message>" +
                "<type>text</type>" +
                "<from>" + username + "</from>" +
                "<to>" + to + "</to>" +
                "<content>" + escapeXml(content) + "</content>" +
                "</message>";
    }

    private String createImageXmlMessage(String to, String base64Content, String fileName) {
        return "<message>" +
                "<type>image</type>" +
                "<from>" + username + "</from>" +
                "<to>" + to + "</to>" +
                "<fileName>" + escapeXml(fileName) + "</fileName>" +
                "<content>" + escapeXml(base64Content) + "</content>" +
                "</message>";
    }

    private String createFileXmlMessage(String to, String base64Content, String fileName) {
        return "<message>" +
                "<type>file</type>" +
                "<from>" + username + "</from>" +
                "<to>" + to + "</to>" +
                "<fileName>" + escapeXml(fileName) + "</fileName>" +
                "<content>" + escapeXml(base64Content) + "</content>" +
                "</message>";
    }

    private String createCallXmlMessage(String to, String action, boolean isVideoCall) {
        return "<call>" +
                "<action>" + action + "</action>" +
                "<from>" + username + "</from>" +
                "<to>" + to + "</to>" +
                "<isVideo>" + isVideoCall + "</isVideo>" +
                "</call>";
    }

    private String escapeXml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String parseXmlMessage(String xmlMessage) {
        try {
            if (xmlMessage.startsWith("<message>")) {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                DocumentBuilder builder = factory.newDocumentBuilder();
                Document doc = builder.parse(new ByteArrayInputStream(xmlMessage.getBytes()));

                String type = getElementText(doc, "type");
                String from = getElementText(doc, "from");
                String content = getElementText(doc, "content");
                String fileName = getElementText(doc, "fileName");

                // Trả về format: TYPE|FROM|CONTENT|FILENAME
                return type + "|" + from + "|" + content + "|" + fileName;

            } else if (xmlMessage.startsWith("<call>")) {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                DocumentBuilder builder = factory.newDocumentBuilder();
                Document doc = builder.parse(new ByteArrayInputStream(xmlMessage.getBytes()));

                String action = getElementText(doc, "action");
                String from = getElementText(doc, "from");
                String to = getElementText(doc, "to");
                String isVideo = getElementText(doc, "isVideo");

                // Trả về format: CALL|ACTION|FROM|TO|ISVIDEO
                return "CALL|" + action + "|" + from + "|" + to + "|" + isVideo;

            } else if (xmlMessage.startsWith("<system>")) {
                return xmlMessage; // Trả về nguyên XML cho MainWindow xử lý
            } else if (xmlMessage.startsWith("<error>")) {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                DocumentBuilder builder = factory.newDocumentBuilder();
                Document doc = builder.parse(new ByteArrayInputStream(xmlMessage.getBytes()));

                String message = getElementText(doc, "message");
                return "[ERROR] " + message;
            }
        } catch (Exception e) {

        }
        return xmlMessage; // Trả về nguyên bản nếu không parse được
    }

    private String getElementText(Document doc, String tagName) {
        NodeList nodeList = doc.getElementsByTagName(tagName);
        if (nodeList.getLength() > 0) {
            return nodeList.item(0).getTextContent();
        }
        return "";
    }

    public void send(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    public void close() {
        try {
            if (socket != null)
                socket.close();
        } catch (IOException ignored) {
        }
    }

    public void sendLogout() {
        if (out != null) {
            out.println("<logout>" + username + "</logout>");
        }
        close();
    }

    public boolean isLoginSuccessful() {
        return loginSuccessful;
    }
}