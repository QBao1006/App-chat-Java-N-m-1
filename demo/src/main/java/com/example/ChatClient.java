package com.example;

import java.io.*;
import java.net.*;

public class ChatClient {
    public static void main(String[] args) throws IOException {
        String serverAddress = "localhost";
        int port = 12345;
        Socket socket = new Socket(serverAddress, port);
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
        BufferedReader userInput = new BufferedReader(new InputStreamReader(System.in));

        // Thread nhận tin nhắn từ server
        Thread receiveThread = new Thread(() -> {
            String msg;
            try {
                while ((msg = in.readLine()) != null) {

                }
            } catch (IOException e) {

            }
        });
        receiveThread.setDaemon(true);
        receiveThread.start();

        // Gửi tên user
        String name = userInput.readLine();
        out.println(name);

        // Gửi tin nhắn
        String line;
        while ((line = userInput.readLine()) != null) {
            out.println(line);
        }
        socket.close();
    }
}