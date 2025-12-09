package com.example.ui;

import com.example.model.User;
import com.example.util.HibernateUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.paint.Color;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.query.Query;
import javafx.scene.control.Alert.AlertType;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.ZoneId;
import java.util.Date;

public class RegisterWindow {
    public void show(Stage parentStage) {
        Stage stage = new Stage();
        stage.initModality(Modality.WINDOW_MODAL);
        stage.initOwner(parentStage);
        stage.setTitle("Đăng ký tài khoản Zalo");

        VBox root = new VBox(15);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(30, 20, 30, 20));
        root.setStyle("-fx-background-color: #e6f0fa;");

        Label title = new Label("Đăng ký tài khoản Zalo");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 26));
        title.setTextFill(Color.web("#1976d2"));

        VBox form = new VBox(10);
        form.setAlignment(Pos.CENTER);
        form.setPadding(new Insets(20));
        form.setStyle(
                "-fx-background-color: #fff; -fx-background-radius: 10; -fx-effect: dropshadow(gaussian, #b3c6e0, 8, 0, 0, 2);");

        Label nameLabel = new Label("Tên hiển thị");
        TextField nameField = new TextField();
        nameField.setPromptText("Tên của bạn");
        nameField.setMaxWidth(220);

        Label dobLabel = new Label("Ngày sinh");
        DatePicker dobPicker = new DatePicker();
        dobPicker.setPromptText("Chọn ngày sinh");
        dobPicker.setMaxWidth(220);

        Label genderLabel = new Label("Giới tính");
        ComboBox<String> genderCombo = new ComboBox<>();
        genderCombo.getItems().addAll("Nam", "Nữ", "Khác");
        genderCombo.setPromptText("Chọn giới tính");
        genderCombo.setMaxWidth(220);

        Label phoneLabel = new Label("Số điện thoại");
        TextField phoneField = new TextField();
        phoneField.setPromptText("Số điện thoại");
        phoneField.setMaxWidth(220);

        Label passLabel = new Label("Mật khẩu");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Mật khẩu");
        passField.setMaxWidth(220);

        Label confirmLabel = new Label("Xác nhận mật khẩu");
        PasswordField confirmField = new PasswordField();
        confirmField.setPromptText("Xác nhận mật khẩu");
        confirmField.setMaxWidth(220);

        Button registerBtn = new Button("Đăng ký");
        registerBtn.setStyle(
                "-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5;");
        registerBtn.setMaxWidth(220);

        Button backBtn = new Button("Quay lại đăng nhập");
        backBtn.setStyle("-fx-background-color: #b3c6e0; -fx-text-fill: #1976d2; -fx-background-radius: 5;");
        backBtn.setMaxWidth(220);

        form.getChildren().addAll(nameLabel, nameField, dobLabel, dobPicker, genderLabel, genderCombo, phoneLabel,
                phoneField, passLabel,
                passField, confirmLabel, confirmField, registerBtn,
                backBtn);
        root.getChildren().addAll(title, form);

        Scene scene = new Scene(root, 350, 420);
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();

        registerBtn.setOnAction(e -> {
            String name = nameField.getText().trim();
            java.time.LocalDate dobLocal = dobPicker.getValue();
            String gender = genderCombo.getValue();
            String phone = phoneField.getText().trim();
            String password = passField.getText();
            String confirm = confirmField.getText();
            if (name.isEmpty() || dobLocal == null || gender == null || phone.isEmpty() || password.isEmpty()
                    || confirm.isEmpty()) {
                showAlert(AlertType.ERROR, "Vui lòng nhập đầy đủ thông tin!");
                return;
            }
            if (dobLocal.isAfter(java.time.LocalDate.now())) {
                showAlert(AlertType.ERROR, "Ngày sinh không hợp lệ!");
                return;
            }
            if (!phone.matches("\\d{10}")) {
                showAlert(AlertType.ERROR, "Số điện thoại phải đủ 10 chữ số!");
                return;
            }
            if (!password.equals(confirm)) {
                showAlert(AlertType.ERROR, "Mật khẩu xác nhận không khớp!");
                return;
            }
            String hashedPassword = hashPassword(password);
            Date dob = Date.from(dobLocal.atStartOfDay(ZoneId.systemDefault()).toInstant());
            try (Session sessionH = HibernateUtil.getSessionFactory().openSession()) {
                Query<User> query = sessionH.createQuery("FROM User WHERE username = :username", User.class);
                query.setParameter("username", phone);
                if (query.uniqueResult() != null) {
                    showAlert(AlertType.ERROR, "Số điện thoại đã được đăng ký!");
                    phoneField.clear();
                    phoneField.requestFocus();
                    return;
                }
                Transaction tx = sessionH.beginTransaction();
                User newUser = new User(phone, hashedPassword, name, dob, null, gender); // avatar null khi đăng ký
                sessionH.save(newUser);
                tx.commit();
                showAlert(AlertType.INFORMATION, "Đăng ký thành công! Bạn có thể đăng nhập.");
                stage.close();
                parentStage.show();
            } catch (Exception ex) {
                ex.printStackTrace();
                showAlert(AlertType.ERROR, "Lỗi kết nối CSDL: " + ex.getMessage());
            }
        });

        backBtn.setOnAction(e -> {
            stage.close();
            parentStage.show();
        });
    }

    private void showAlert(AlertType type, String msg) {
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