package com.example.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.paint.Color;
import com.example.model.User;
import com.example.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.query.Query;
import javafx.scene.control.Alert;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.Consumer;

public class LoginWindow {
    private Consumer<String> onLoginSuccess;

    public LoginWindow(Consumer<String> onLoginSuccess) {
        this.onLoginSuccess = onLoginSuccess;
    }

    public void start(Stage primaryStage) {
        VBox root = new VBox(15);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(30, 20, 30, 20));
        root.setStyle("-fx-background-color: #e6f0fa;");

        Label title = new Label("Zalo");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 36));
        title.setTextFill(Color.web("#1976d2"));

        // Form đăng nhập
        VBox form = new VBox(10);
        form.setAlignment(Pos.CENTER);
        form.setPadding(new Insets(20));
        form.setStyle(
                "-fx-background-color: #fff; -fx-background-radius: 10; -fx-effect: dropshadow(gaussian, #b3c6e0, 8, 0, 0, 2);");

        Label phoneLabel = new Label("Số điện thoại");
        TextField phoneField = new TextField();
        phoneField.setPromptText("Số điện thoại");
        phoneField.setMaxWidth(220);

        Label passLabel = new Label("Mật khẩu");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Mật khẩu");
        passField.setMaxWidth(220);

        Button loginBtn = new Button("Đăng nhập với mật khẩu");
        loginBtn.setDefaultButton(true);
        loginBtn.setStyle(
                "-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5;");
        loginBtn.setMaxWidth(220);

        Hyperlink forgotLink = new Hyperlink("Quên mật khẩu?");
        forgotLink.setBorder(Border.EMPTY);
        forgotLink.setTextFill(Color.web("#1976d2"));
        forgotLink.setOnAction(
                e -> showAlert(Alert.AlertType.INFORMATION, "Vui lòng liên hệ admin để lấy lại mật khẩu!"));

        Label noAccount = new Label("Bạn chưa có tài khoản?");
        Hyperlink registerLink = new Hyperlink("Đăng ký ngay!");
        registerLink.setBorder(Border.EMPTY);
        registerLink.setTextFill(Color.web("#1976d2"));

        HBox registerBox = new HBox(5, noAccount, registerLink);
        registerBox.setAlignment(Pos.CENTER);

        form.getChildren().addAll(phoneLabel, phoneField, passLabel, passField, loginBtn, forgotLink);

        root.getChildren().addAll(title, form, registerBox);

        Scene scene = new Scene(root, 350, 420);
        primaryStage.setTitle("Đăng nhập - Zalo Clone");
        primaryStage.setScene(scene);
        primaryStage.setResizable(false);
        primaryStage.show();

        // Đăng nhập
        loginBtn.setOnAction(e -> {
            String phone = phoneField.getText().trim();
            String password = passField.getText();
            if (phone.isEmpty() || password.isEmpty()) {
                showAlert(Alert.AlertType.ERROR, "Vui lòng nhập đầy đủ số điện thoại và mật khẩu!");
                return;
            }
            if (!phone.matches("\\d{10}")) {
                showAlert(Alert.AlertType.ERROR, "Số điện thoại phải đủ 10 chữ số!");
                return;
            }
            String hashedPassword = hashPassword(password);
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                Query<User> query = session.createQuery("FROM User WHERE username = :username AND password = :password",
                        User.class);
                query.setParameter("username", phone);
                query.setParameter("password", hashedPassword);
                User user = query.uniqueResult();
                if (user != null) {
                    // Kiểm tra xem user đã online chưa
                    if (user.getIsOnline() != null && user.getIsOnline()) {
                        showAlert(Alert.AlertType.WARNING,
                                "Tài khoản này đã đăng nhập ở máy khác.\n" +
                                        "Vui lòng đăng xuất trước khi đăng nhập lại hoặc thử lại sau.");
                        return;
                    }

                    // Đóng cửa sổ đăng nhập hiện tại
                    primaryStage.close();
                    // Gọi callback để mở MainWindow
                    if (onLoginSuccess != null) {
                        onLoginSuccess.accept(user.getUsername());
                    }
                } else {
                    showAlert(Alert.AlertType.ERROR, "Sai số điện thoại hoặc mật khẩu!");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "Lỗi kết nối CSDL: " + ex.getMessage());
            }
        });

        // Đăng ký
        registerLink.setOnAction(e -> {
            primaryStage.hide();
            RegisterWindow registerWindow = new RegisterWindow();
            registerWindow.show(primaryStage);
        });
    }

    private void showAlert(Alert.AlertType type, String msg) {
        Alert alert = new Alert(type);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1)
                    hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}