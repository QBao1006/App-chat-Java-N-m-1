package com.example.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Modality;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.paint.Color;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import com.example.model.User;
import java.util.function.Consumer;

public class CallWindow {
    private Stage stage;
    private User caller;
    private User receiver;
    private boolean isVideoCall;
    private boolean isIncomingCall;
    private Consumer<CallAction> onCallAction;
    private Label statusLabel;
    private Label timerLabel;
    private long startTime;
    private boolean isConnected = false;
    private HBox controlButtons;
    private HBox actionButtons;

    public enum CallAction {
        ACCEPT, REJECT, END, MUTE, UNMUTE, VIDEO_ON, VIDEO_OFF
    }

    public CallWindow(User caller, User receiver, boolean isVideoCall, boolean isIncomingCall,
            Consumer<CallAction> onCallAction) {
        this.caller = caller;
        this.receiver = receiver;
        this.isVideoCall = isVideoCall;
        this.isIncomingCall = isIncomingCall;
        this.onCallAction = onCallAction;
    }

    public void show(Stage parentStage) {
        stage = new Stage();
        stage.initModality(Modality.WINDOW_MODAL);
        stage.initOwner(parentStage);
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle(isVideoCall ? "Cuộc gọi video" : "Cuộc gọi thoại");

        VBox root = new VBox(20);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));
        root.setStyle("-fx-background-color: #1a1a1a;");
        root.setPrefSize(400, 600);

        // Avatar và thông tin người gọi
        String avatarUrl = (caller != null && caller.getAvatar() != null && !caller.getAvatar().isEmpty())
                ? caller.getAvatar()
                : "https://via.placeholder.com/120x120/cccccc/ffffff?text="
                        + (caller != null ? caller.getName().charAt(0) : "U");
        ImageView avatarView = new ImageView(com.example.ui.MainWindow.getCachedImage(avatarUrl, 120, 120));
        avatarView.setFitWidth(120);
        avatarView.setFitHeight(120);
        Circle clip = new Circle(60, 60, 60);
        avatarView.setClip(clip);

        Label nameLabel = new Label(caller != null ? caller.getName() : "Unknown");
        nameLabel.setFont(Font.font("Arial", FontWeight.BOLD, 24));
        nameLabel.setTextFill(Color.WHITE);

        if (isIncomingCall) {
            statusLabel = new Label("Cuộc gọi đến...");
        } else {
            statusLabel = new Label("Đang gọi...");
        }
        statusLabel.setFont(Font.font("Arial", 16));
        statusLabel.setTextFill(Color.LIGHTGRAY);

        timerLabel = new Label("00:00");
        timerLabel.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        timerLabel.setTextFill(Color.WHITE);
        timerLabel.setVisible(false);

        // Các nút điều khiển (cho người gọi)
        controlButtons = new HBox(20);
        controlButtons.setAlignment(Pos.CENTER);

        Button muteBtn = createControlButton(FontAwesomeSolid.MICROPHONE_SLASH, "Tắt tiếng");
        Button speakerBtn = createControlButton(FontAwesomeSolid.VOLUME_UP, "Loa ngoài");
        Button endCallBtn = createControlButton(FontAwesomeSolid.PHONE_SLASH, "Kết thúc");
        endCallBtn.setStyle(
                "-fx-background-color: #ff4444; -fx-background-radius: 30; -fx-min-width: 60; -fx-min-height: 60;");

        if (isVideoCall) {
            Button videoBtn = createControlButton(FontAwesomeSolid.VIDEO_SLASH, "Tắt camera");
            controlButtons.getChildren().addAll(muteBtn, videoBtn, speakerBtn, endCallBtn);
        } else {
            controlButtons.getChildren().addAll(muteBtn, speakerBtn, endCallBtn);
        }

        // Nút chấp nhận/từ chối (cho người nhận cuộc gọi)
        actionButtons = new HBox(20);
        actionButtons.setAlignment(Pos.CENTER);

        Button acceptBtn = createControlButton(FontAwesomeSolid.PHONE, "Chấp nhận");
        acceptBtn.setStyle(
                "-fx-background-color: #4CAF50; -fx-background-radius: 30; -fx-min-width: 60; -fx-min-height: 60;");

        Button rejectBtn = createControlButton(FontAwesomeSolid.PHONE_SLASH, "Từ chối");
        rejectBtn.setStyle(
                "-fx-background-color: #ff4444; -fx-background-radius: 30; -fx-min-width: 60; -fx-min-height: 60;");

        actionButtons.getChildren().addAll(acceptBtn, rejectBtn);

        // Sự kiện cho các nút
        endCallBtn.setOnAction(e -> {
            if (onCallAction != null) {
                onCallAction.accept(CallAction.END);
            }
            stage.close();
        });

        acceptBtn.setOnAction(e -> {
            if (onCallAction != null) {
                onCallAction.accept(CallAction.ACCEPT);
            }
            startCall();
        });

        rejectBtn.setOnAction(e -> {
            if (onCallAction != null) {
                onCallAction.accept(CallAction.REJECT);
            }
            stage.close();
        });

        muteBtn.setOnAction(e -> {
            if (onCallAction != null) {
                onCallAction.accept(CallAction.MUTE);
            }
        });

        root.getChildren().addAll(avatarView, nameLabel, statusLabel, timerLabel, controlButtons, actionButtons);

        Scene scene = new Scene(root);
        stage.setScene(scene);
        stage.show();

        // Hiển thị nút phù hợp dựa trên loại cuộc gọi
        if (isIncomingCall) {
            // Cuộc gọi đến - hiển thị nút chấp nhận/từ chối
            actionButtons.setVisible(true);
            controlButtons.setVisible(false);
        } else {
            // Cuộc gọi đi - hiển thị nút điều khiển
            actionButtons.setVisible(false);
            controlButtons.setVisible(true);
        }
    }

    private Button createControlButton(FontAwesomeSolid icon, String tooltip) {
        Button btn = new Button();
        FontIcon fontIcon = new FontIcon(icon);
        fontIcon.setIconColor(Color.WHITE);
        fontIcon.setIconSize(20);
        btn.setGraphic(fontIcon);
        btn.setStyle(
                "-fx-background-color: #333333; -fx-background-radius: 25; -fx-min-width: 50; -fx-min-height: 50;");
        btn.setTooltip(new Tooltip(tooltip));
        return btn;
    }

    public void setStatus(String status) {
        if (statusLabel != null) {
            statusLabel.setText(status);
        }
    }

    public void startCall() {
        isConnected = true;
        startTime = System.currentTimeMillis();
        timerLabel.setVisible(true);
        statusLabel.setText("Đang kết nối...");
        // Ẩn nút chấp nhận/từ chối, hiện nút điều khiển
        if (actionButtons != null)
            actionButtons.setVisible(false);
        if (controlButtons != null)
            controlButtons.setVisible(true);
        // Bắt đầu timer
        startTimer();
    }

    public void endCall() {
        isConnected = false;
        stage.close();
    }

    private void startTimer() {
        Thread timerThread = new Thread(() -> {
            while (isConnected) {
                try {
                    Thread.sleep(1000);
                    long elapsed = System.currentTimeMillis() - startTime;
                    final long totalSeconds = elapsed / 1000;
                    final long minutes = totalSeconds / 60;
                    final long seconds = totalSeconds % 60;

                    javafx.application.Platform.runLater(() -> {
                        timerLabel.setText(String.format("%02d:%02d", minutes, seconds));
                    });
                } catch (InterruptedException e) {
                    break;
                }
            }
        });
        timerThread.setDaemon(true);
        timerThread.start();
    }

    public void close() {
        if (stage != null) {
            stage.close();
        }
    }
}