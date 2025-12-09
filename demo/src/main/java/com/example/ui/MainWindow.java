package com.example.ui;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.paint.Color;
import javafx.scene.Node;
import java.util.HashMap;
import java.util.Map;
import com.example.model.User;
import com.example.model.Friend;
import com.example.model.Message;
import com.example.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.query.Query;
import javafx.stage.Modality;
import javafx.stage.StageStyle;
import javafx.scene.control.Alert.AlertType;
import javafx.stage.Popup;
import javafx.scene.layout.GridPane;
import java.text.SimpleDateFormat;
import javafx.stage.FileChooser;
import java.io.File;
import javafx.scene.shape.Circle;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.DatePicker;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import java.util.ArrayList;
import java.util.List;
import com.example.model.CallHistory;

public class MainWindow {

    // Cache cho hình ảnh
    private static final Map<String, Image> imageCache = new HashMap<>();
    private static final String DEFAULT_AVATAR = "https://via.placeholder.com/64x64/cccccc/ffffff?text=U";

    private ChatConnection chatConnection;
    private VBox messageAreaRef; // Để tham chiếu messageArea toàn cục
    private String username;
    private ImageView avatarMenu;
    private User currentChatFriend = null;

    private ImageView chatHeaderAvatar;
    private Label chatHeaderName;
    private Label chatHeaderStatus;

    private VBox chatListBox;

    private BorderPane root;
    private VBox chatCenter;
    private VBox welcomeScreen;

    private Popup settingPopup;
    private TextField searchFieldRef;
    // biến toàn cục search message panel
    private VBox searchMessagePanel;
    private TextField searchMessageField;
    private VBox searchMessageResultBox;

    private ScrollPane messageAreaScrollRef;

    private Map<String, Boolean> friendOnlineStatus = new HashMap<>();

    private boolean isRightSidebarVisible = true;
    private ScrollPane rightSidebarRef;
    // biến toàn cục media
    private ObservableList<ImageView> mediaImageViews = FXCollections.observableArrayList();
    private GridPane mediaGridRef;
    // biến stage
    private Stage primaryStageRef;
    // biến file
    private ObservableList<Message> fileMessages = FXCollections.observableArrayList();

    // biến cuộc gọi
    private CallWindow currentCallWindow = null;
    private boolean isInCall = false;
    // biến lưu tạm thời lịch sử cuộc gọi hiện tại
    private CallHistory currentCallHistory = null;

    public MainWindow(String userName) {
        this.username = userName;
    }

    public void start(Stage primaryStage) {
        this.primaryStageRef = primaryStage;
        // Kết nối tới server
        try {
            chatConnection = new ChatConnection("localhost", 12345, username, msg -> {
                Platform.runLater(() -> handleReceivedMessage(msg));
            });
        } catch (Exception e) {
            Platform.runLater(() -> {
                String errorMessage = e.getMessage();
                if (errorMessage != null && errorMessage.contains("Đăng nhập bị từ chối")) {
                    Alert alert = new Alert(Alert.AlertType.ERROR, errorMessage);
                    alert.setTitle("Đăng nhập thất bại");
                    alert.setHeaderText("Tài khoản đã được sử dụng");
                    alert.showAndWait();

                    // Quay lại màn hình đăng nhập
                    Platform.runLater(() -> {
                        Stage loginStage = new Stage();
                        LoginWindow loginWindow = new LoginWindow(name -> {
                            new MainWindow(name).start(new Stage());
                            loginStage.close();
                        });
                        loginWindow.start(loginStage);
                    });
                } else {
                    Alert alert = new Alert(Alert.AlertType.ERROR, "Không thể kết nối tới server: " + e.getMessage());
                    alert.showAndWait();
                }
                Platform.exit();
            });
            return;
        }
        showLoadingScreen(primaryStage);

        Task<Scene> createUITask = new Task<Scene>() {
            @Override
            protected Scene call() throws Exception {
                return createMainUI();
            }
        };

        createUITask.setOnSucceeded(e -> {
            Platform.runLater(() -> {
                Scene scene = createUITask.getValue();
                primaryStage.setScene(scene);
                primaryStage.setTitle("Zalo Clone - JavaFX");
                primaryStage.centerOnScreen();
            });
        });

        Thread uiThread = new Thread(createUITask);
        uiThread.setDaemon(true);
        uiThread.start();
    }

    private void showLoadingScreen(Stage primaryStage) {
        VBox loading = new VBox(20);
        loading.setAlignment(Pos.CENTER);
        loading.setStyle("-fx-background-color: #1976d2;");

        Label loadingLabel = new Label("Đang tải...");
        loadingLabel.setTextFill(Color.WHITE);
        loadingLabel.setFont(Font.font("Arial", FontWeight.BOLD, 18));

        ProgressIndicator progress = new ProgressIndicator();
        progress.setStyle("-fx-accent: white;");

        loading.getChildren().addAll(progress, loadingLabel);

        Scene loadingScene = new Scene(loading, 1100, 700);
        primaryStage.setScene(loadingScene);
        primaryStage.show();
    }

    // Tạo,lấy hình ảnh từ cache
    public static Image getCachedImage(String url, double width, double height) {
        String key = url + "_" + width + "_" + height;
        return imageCache.computeIfAbsent(key, k -> new Image(url, width, height, true, true, true) // background
                                                                                                    // loading = true
        );
    }

    private Scene createMainUI() {
        root = new BorderPane();
        root.setPrefSize(1100, 700);

        HBox leftArea = createLeftArea();
        chatCenter = createChatCenter();
        welcomeScreen = createWelcomeScreen();

        root.setLeft(leftArea);
        root.setCenter(welcomeScreen);

        return new Scene(root);
    }

    private HBox createLeftArea() {
        HBox leftArea = new HBox();
        leftArea.setPrefWidth(340);

        // Menu bar
        VBox menuBar = createMenuBar();

        // Chat panel
        ScrollPane chatScroll = createChatPanel();

        VBox leftContent = new VBox(chatScroll);
        VBox.setVgrow(chatScroll, Priority.ALWAYS); // chatScroll fill chiều cao
        HBox.setHgrow(leftContent, Priority.ALWAYS); // leftContent fill chiều ngang
        leftArea.getChildren().addAll(menuBar, leftContent);
        return leftArea;
    }

    private VBox createMenuBar() {
        VBox menuBar = new VBox(18);
        menuBar.setStyle("-fx-background-color: #1976d2;");
        menuBar.setPrefWidth(60);
        menuBar.setAlignment(Pos.TOP_CENTER);
        menuBar.setPadding(new Insets(16, 0, 16, 0));

        // avatar user
        User me = null;
        try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
            org.hibernate.query.Query<User> q = session.createQuery("FROM User WHERE username = :username", User.class);
            q.setParameter("username", username);
            me = q.uniqueResult();
        }
        String avatarUrl = (me != null && me.getAvatar() != null && !me.getAvatar().isEmpty()) ? me.getAvatar()
                : DEFAULT_AVATAR;

        avatarMenu = new ImageView(getCachedImage(avatarUrl, 40, 40));
        avatarMenu.setFitWidth(40);
        avatarMenu.setFitHeight(40);

        javafx.scene.shape.Circle clip = new javafx.scene.shape.Circle(20, 20, 20);
        avatarMenu.setClip(clip);
        avatarMenu.setStyle("-fx-background-radius: 20;");

        // icon menu
        Button msgBtn = new Button("\uD83D\uDCAC");
        Button settingBtn = new Button("\u2699");

        // icon chuông addfriend
        Button notificationBtn = new Button("\uD83D\uDD14");
        notificationBtn.setStyle(
                "-fx-background-color: transparent; -fx-font-size: 18; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 0;");
        notificationBtn.setPrefSize(48, 48);
        notificationBtn.setMinSize(48, 48);
        notificationBtn.setMaxSize(48, 48);

        StackPane badgeContainer = new StackPane();
        badgeContainer.setPrefSize(48, 48);

        Label badgeLabel = new Label("0");
        badgeLabel.setStyle(
                "-fx-background-color: #ff4444; -fx-text-fill: white; -fx-font-size: 10; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 2 6;");
        badgeLabel.setVisible(false);

        badgeContainer.getChildren().addAll(notificationBtn, badgeLabel);

        // Cập nhật số lời mời kết bạn
        updateNotificationBadge(badgeLabel);

        Button[] buttons = { msgBtn, settingBtn };
        for (Button btn : buttons) {
            btn.setStyle(
                    "-fx-background-color: transparent; -fx-font-size: 18; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 0;");
            btn.setPrefSize(48, 48);
            btn.setMinSize(48, 48);
            btn.setMaxSize(48, 48);
        }

        VBox.setMargin(avatarMenu, new Insets(0, 0, 18, 0));
        menuBar.getChildren().addAll(avatarMenu, msgBtn, settingBtn, badgeContainer);
        menuBar.setSpacing(12);

        notificationBtn.setOnAction(e -> showFriendRequestDialog());

        settingBtn.setOnAction(e -> {
            if (settingPopup != null && settingPopup.isShowing()) {
                settingPopup.hide();
            } else {
                showSettingPopup(settingBtn);
            }
        });

        Button callHistoryBtn = new Button();
        FontIcon callIcon = new FontIcon(FontAwesomeSolid.PHONE);
        callIcon.setIconColor(javafx.scene.paint.Color.WHITE);
        callHistoryBtn.setGraphic(callIcon);
        callHistoryBtn.setStyle(
                "-fx-background-color: transparent; -fx-font-size: 18; -fx-cursor: hand; -fx-padding: 0; -fx-border-color: transparent;");
        callHistoryBtn.setPrefSize(40, 40);
        callHistoryBtn.setOnAction(e -> showCallHistoryPopup());
        menuBar.getChildren().add(callHistoryBtn);

        return menuBar;
    }

    // popup cài đặt
    private void showSettingPopup(Button anchorBtn) {
        if (settingPopup != null && settingPopup.isShowing()) {
            settingPopup.hide();
            return;
        }
        settingPopup = new Popup();
        VBox box = new VBox();
        box.setStyle(
                "-fx-background-color: white; -fx-background-radius: 12; -fx-border-radius: 12; -fx-border-color: #e0e0e0; -fx-border-width: 1; -fx-effect: dropshadow(gaussian,rgba(0,0,0,0.12),8,0,0,2);");
        box.setPrefWidth(220);
        box.setSpacing(0);

        HBox infoRow = new HBox(10);
        infoRow.setAlignment(Pos.CENTER_LEFT);
        infoRow.setPadding(new Insets(14, 18, 14, 18));
        Label infoIcon = new Label("\uD83D\uDC64");
        infoIcon.setFont(Font.font(16));
        infoIcon.setMinWidth(28);
        Label infoText = new Label("Thông tin tài khoản");
        infoText.setFont(Font.font("Arial", 14));
        infoRow.getChildren().addAll(infoIcon, infoText);
        infoRow.setStyle("-fx-cursor: hand;");
        infoRow.setOnMouseClicked(ev -> {
            settingPopup.hide();
            // Lấy user từ DB
            try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
                org.hibernate.query.Query<User> q = session.createQuery("FROM User WHERE username = :username",
                        User.class);
                q.setParameter("username", username);
                User me = q.uniqueResult();
                if (me != null) {
                    showAccountInfoPopup(me);
                }
            }
        });

        Region divider1 = new Region();
        divider1.setPrefHeight(1);
        divider1.setStyle("-fx-background-color: #e0e0e0;");
        VBox.setMargin(divider1, new Insets(0, 0, 0, 0));

        // Đăng xuất
        HBox logoutRow = new HBox(10);
        logoutRow.setAlignment(Pos.CENTER_LEFT);
        logoutRow.setPadding(new Insets(14, 18, 14, 18));
        Label logoutIcon = new Label("\uD83D\uDEAA");
        logoutIcon.setFont(Font.font(16));
        logoutIcon.setMinWidth(36);
        logoutIcon.setPadding(new Insets(0, 0, 0, 4));
        Label logoutText = new Label("Đăng xuất");
        logoutText.setFont(Font.font("Arial", 14));
        logoutText.setTextFill(Color.web("#e53935"));
        logoutRow.getChildren().addAll(logoutIcon, logoutText);
        logoutRow.setStyle("-fx-cursor: hand;");
        logoutRow.setOnMouseClicked(ev -> {
            settingPopup.hide();
            // Gửi logout tới server
            if (chatConnection != null) {
                chatConnection.sendLogout();
            }
            // Lấy stage hiện tại và đóng nó
            Stage currentStage = (Stage) anchorBtn.getScene().getWindow();
            currentStage.close();

            // Mở lại cửa sổ đăng nhập
            Platform.runLater(() -> {
                Stage loginStage = new Stage();
                LoginWindow loginWindow = new LoginWindow(name -> {
                    // Khi đăng nhập thành công từ cửa sổ mới, mở MainWindow
                    new MainWindow(name).start(new Stage());
                    // Đóng cửa sổ đăng nhập
                    loginStage.close();
                });
                loginWindow.start(loginStage);
            });
        });

        // Divider
        Region divider2 = new Region();
        divider2.setPrefHeight(1);
        divider2.setStyle("-fx-background-color: #e0e0e0;");
        VBox.setMargin(divider2, new Insets(0, 0, 0, 0));

        // Thoát
        HBox exitRow = new HBox(10);
        exitRow.setAlignment(Pos.CENTER_LEFT);
        exitRow.setPadding(new Insets(14, 18, 14, 18));
        Label exitIcon = new Label("\u274C");
        exitIcon.setFont(Font.font(16));
        exitIcon.setMinWidth(28);
        Label exitText = new Label("Thoát");
        exitText.setFont(Font.font("Arial", 14));
        exitRow.getChildren().addAll(exitIcon, exitText);
        exitRow.setStyle("-fx-cursor: hand;");
        exitRow.setOnMouseClicked(ev -> {
            settingPopup.hide();
            javafx.application.Platform.exit();
        });

        box.getChildren().addAll(infoRow, divider1, logoutRow, divider2, exitRow);
        settingPopup.getContent().add(box);

        // hiển thị popup cạnh nút cài đặt
        javafx.geometry.Bounds bounds = anchorBtn.localToScreen(anchorBtn.getBoundsInLocal());
        settingPopup.show(anchorBtn, bounds.getMaxX() + 8, bounds.getMinY());
    }

    // Hiển thị popup thông tin tài khoản
    private void showAccountInfoPopup(User user) {
        javafx.stage.Stage popup = new javafx.stage.Stage();
        popup.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        popup.initStyle(javafx.stage.StageStyle.UNDECORATED);

        VBox root = new VBox(0);
        root.setStyle(
                "-fx-background-color: white; -fx-background-radius: 14; -fx-border-radius: 14; -fx-border-color: #e0e0e0; -fx-border-width: 1;");
        root.setPrefWidth(420);

        // Header
        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(18, 18, 12, 18));
        Label title = new Label("Thông tin tài khoản");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Button closeBtn = new Button("✕");
        closeBtn.setStyle(
                "-fx-background-color: transparent; -fx-font-size: 18; -fx-text-fill: #888; -fx-cursor: hand; -fx-padding: 2 6;");
        closeBtn.setOnAction(e -> popup.close());
        header.getChildren().addAll(title, headerSpacer, closeBtn);

        // Avatar + tên
        VBox avatarBox = new VBox(8);
        avatarBox.setAlignment(Pos.CENTER);
        avatarBox.setPadding(new Insets(18, 0, 0, 0));
        StackPane avatarPane = new StackPane();
        String avatarUrl = (user.getAvatar() != null && !user.getAvatar().isEmpty()) ? user.getAvatar()
                : DEFAULT_AVATAR;
        javafx.scene.image.ImageView avatar = new javafx.scene.image.ImageView(getCachedImage(avatarUrl, 88, 88));
        avatar.setFitWidth(88);
        avatar.setFitHeight(88);

        javafx.scene.shape.Circle clip = new javafx.scene.shape.Circle(44, 44, 44);
        avatar.setClip(clip);
        avatar.setStyle("-fx-background-radius: 44; -fx-effect: dropshadow(gaussian,rgba(0,0,0,0.10),8,0,0,2);");
        // Nút camera nhỏ
        Button cameraBtn = new Button("\uD83D\uDCF7");
        cameraBtn.setStyle(
                "-fx-background-color: #fff; -fx-background-radius: 16; -fx-border-radius: 16; -fx-border-color: #e0e0e0; -fx-border-width: 1; -fx-font-size: 14; -fx-cursor: hand; -fx-padding: 2 2 2 2;");
        cameraBtn.setPrefSize(32, 32);
        StackPane.setAlignment(cameraBtn, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(cameraBtn, new Insets(0, 0, 0, 48));
        // sự kiện chọn ảnh:
        cameraBtn.setOnAction(e -> {
            javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
            fileChooser.setTitle("Chọn ảnh đại diện");
            fileChooser.getExtensionFilters().addAll(
                    new javafx.stage.FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            java.io.File selectedFile = fileChooser.showOpenDialog(popup);
            if (selectedFile != null) {
                String filePath = selectedFile.toURI().toString();
                javafx.scene.image.Image img = new javafx.scene.image.Image(filePath, 88, 88, true, true);
                // Lưu đường dẫn vào DB
                User updatedUser = null;
                try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
                    org.hibernate.Transaction tx = session.beginTransaction();
                    User dbUser = session.get(User.class, user.getId());
                    dbUser.setAvatar(filePath);
                    session.merge(dbUser);
                    tx.commit();
                    updatedUser = session.get(User.class, user.getId());
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
                if (updatedUser != null) {
                    popup.close();
                    showAccountInfoPopup(updatedUser);
                    refreshMenuBarAvatar();
                }
            }
        });
        avatarPane.getChildren().addAll(avatar, cameraBtn);
        // Tên
        Label nameLabel = new Label(user.getName());
        nameLabel.setFont(Font.font("Arial", FontWeight.NORMAL, 20));
        nameLabel.setPadding(new Insets(8, 0, 0, 0));
        avatarBox.getChildren().addAll(avatarPane, nameLabel);

        // Thông tin cá nhân
        VBox infoBox = new VBox(10);
        infoBox.setPadding(new Insets(18, 24, 18, 24));
        infoBox.setStyle("-fx-background-color: #f8fafc; -fx-background-radius: 10;");
        Label infoTitle = new Label("Thông tin cá nhân");
        infoTitle.setFont(Font.font("Arial", FontWeight.BOLD, 15));
        infoTitle.setPadding(new Insets(0, 0, 8, 0));
        GridPane infoGrid = new GridPane();
        infoGrid.setHgap(18);
        infoGrid.setVgap(10);
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy");
        String dobStr = user.getDob() != null ? sdf.format(user.getDob()) : "-";
        infoGrid.add(new Label("Ngày sinh"), 0, 0);
        infoGrid.add(new Label(dobStr), 1, 0);
        infoGrid.add(new Label("Điện thoại"), 0, 1);
        infoGrid.add(new Label(user.getUsername()), 1, 1);
        String genderStr = user.getGender() != null ? user.getGender() : "-";
        infoGrid.add(new Label("Giới tính"), 0, 2);
        infoGrid.add(new Label(genderStr), 1, 2);
        infoBox.getChildren().addAll(infoTitle, infoGrid);

        Label note = new Label("Chỉ bạn bè có lưu số của bạn trong danh bạ máy xem được số này");
        note.setFont(Font.font("Arial", 12));
        note.setTextFill(Color.web("#888888"));
        note.setPadding(new Insets(8, 24, 0, 24));

        Button updateBtn = new Button("Cập nhật");
        updateBtn.setFont(Font.font("Arial", 14));
        updateBtn.setStyle(
                "-fx-background-color: transparent; -fx-border-color: transparent; -fx-cursor: hand; -fx-padding: 8 18;");
        updateBtn.setMaxWidth(Double.MAX_VALUE);
        updateBtn.setPrefWidth(180);
        updateBtn.setAlignment(Pos.CENTER);

        updateBtn.setOnAction(ev -> {
            // show form sửa tên và ngày sinh
            Dialog<String> dialog = new Dialog<>();
            dialog.setTitle("Cập nhật thông tin cá nhân");
            dialog.initOwner(popup);
            dialog.getDialogPane().setStyle("-fx-background-radius: 12; -fx-border-radius: 12;");
            VBox vbox = new VBox(16);
            vbox.setPadding(new Insets(18, 24, 18, 24));
            vbox.setAlignment(Pos.CENTER_LEFT);
            Label nameLb = new Label("Tên hiển thị mới:");
            TextField nameField = new TextField(user.getName());
            nameField.setPrefWidth(220);
            Label dobLb = new Label("Ngày sinh mới:");
            DatePicker dobPicker = new DatePicker();
            if (user.getDob() != null) {
                dobPicker.setValue(user.getDob().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate());
            }
            dobPicker.setPrefWidth(220);
            Label genderLb = new Label("Giới tính mới:");
            ComboBox<String> genderCombo = new ComboBox<>();
            genderCombo.getItems().addAll("Nam", "Nữ", "Khác");
            genderCombo.setPrefWidth(220);
            genderCombo.setValue(user.getGender() != null ? user.getGender() : "Nam");
            vbox.getChildren().addAll(nameLb, nameField, dobLb, dobPicker, genderLb, genderCombo);
            dialog.getDialogPane().setContent(vbox);
            ButtonType saveBtnType = new ButtonType("Lưu", ButtonBar.ButtonData.OK_DONE);
            ButtonType cancelBtnType = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
            dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, cancelBtnType);
            dialog.setResultConverter(bt -> {
                if (bt == saveBtnType) {
                    return "SAVE";
                }
                return "CANCEL";
            });
            dialog.showAndWait().ifPresent(result -> {
                if ("SAVE".equals(result)) {
                    String newName = nameField.getText().trim();
                    java.time.LocalDate newDob = dobPicker.getValue();
                    String newGender = genderCombo.getValue();
                    if (newName.isEmpty() || newDob == null || newGender == null) {
                        Alert alert = new Alert(AlertType.ERROR, "Vui lòng nhập đầy đủ tên, ngày sinh và giới tính!");
                        alert.showAndWait();
                        return;
                    }
                    User updatedUser = null;
                    try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory()
                            .openSession()) {
                        org.hibernate.Transaction tx = session.beginTransaction();
                        User dbUser = session.get(User.class, user.getId());
                        dbUser.setName(newName);
                        dbUser.setDob(
                                java.util.Date.from(newDob.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()));
                        dbUser.setGender(newGender);
                        session.merge(dbUser);
                        tx.commit();
                        updatedUser = session.get(User.class, user.getId());
                    } catch (Exception ex) {
                        ex.printStackTrace();
                        Alert alert = new Alert(AlertType.ERROR, "Lỗi khi cập nhật thông tin: " + ex.getMessage());
                        alert.showAndWait();
                        return;
                    }
                    if (updatedUser != null) {
                        Alert successAlert = new Alert(AlertType.INFORMATION, "Cập nhật thông tin thành công!");
                        successAlert.showAndWait();
                        popup.close();
                        showAccountInfoPopup(updatedUser);
                        // Cập nhật username nếu tên thay đổi
                        if (!username.equals(updatedUser.getName())) {
                            username = updatedUser.getName();
                        }
                    } else {
                        Alert alert = new Alert(AlertType.ERROR, "Không thể lấy thông tin cập nhật!");
                        alert.showAndWait();
                    }
                }
            });
        });

        root.getChildren().addAll(header, avatarBox, infoBox, note, updateBtn);

        Scene scene = new Scene(root);
        popup.setScene(scene);
        popup.show();
    }

    private void refreshMenuBarAvatar() {
        try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
            org.hibernate.query.Query<User> q = session.createQuery("FROM User WHERE username = :username", User.class);
            q.setParameter("username", username);
            User me = q.uniqueResult();
            String avatarUrl = (me != null && me.getAvatar() != null && !me.getAvatar().isEmpty()) ? me.getAvatar()
                    : DEFAULT_AVATAR;
            avatarMenu.setImage(getCachedImage(avatarUrl, 40, 40));
        }
    }

    private void updateNotificationBadge(Label badgeLabel) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<Friend> qF = session.createQuery(
                        "FROM Friend WHERE friendId = :myid AND status = 'pending'", Friend.class);
                qF.setParameter("myid", me.getId());
                java.util.List<Friend> requests = qF.list();

                Platform.runLater(() -> {
                    if (requests.size() > 0) {
                        badgeLabel.setText(String.valueOf(requests.size()));
                        badgeLabel.setVisible(true);
                    } else {
                        badgeLabel.setVisible(false);
                    }
                });
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    // show lời mời kết bạn + tìm bạn
    private void showFriendRequestDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.NONE);
        dialog.initStyle(StageStyle.UTILITY);
        dialog.setTitle("");
        dialog.setResizable(false);

        VBox root = new VBox(0);
        root.setStyle(
                "-fx-background-color: white; -fx-border-color: #e0e0e0; -fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;");
        root.setPrefSize(520, 540);

        Label popupHeader = new Label("Thêm bạn");
        popupHeader.setFont(Font.font("Arial", FontWeight.NORMAL, 14));
        popupHeader.setTextFill(Color.web("#888888"));
        popupHeader.setAlignment(Pos.CENTER_LEFT);
        popupHeader.setMaxWidth(Double.MAX_VALUE);
        popupHeader.setPadding(new Insets(18, 0, 10, 18));

        VBox findPanel = new VBox(10);
        findPanel.setPadding(new Insets(18, 18, 10, 18));
        findPanel.setStyle("-fx-background-color: white;");

        TextField searchField = new TextField();
        searchField.setPromptText("Nhập tên hoặc số điện thoại");
        searchField.setPrefWidth(260);
        Button searchBtn = new Button("Tìm");
        searchBtn.setStyle(
                "-fx-background-color: #1976d2; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13; -fx-padding: 4 16;");
        HBox searchBox = new HBox(8, searchField, searchBtn);
        searchBox.setAlignment(Pos.CENTER_LEFT);

        VBox resultBox = new VBox(6);

        searchBtn.setOnAction(e -> {
            String keyword = searchField.getText().trim();
            resultBox.getChildren().clear();
            if (keyword.isEmpty())
                return;
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
                qMe.setParameter("username", username);
                User me = qMe.uniqueResult();
                if (me == null)
                    return;
                Query<Friend> qF = session.createQuery(
                        "FROM Friend WHERE (userId = :uid OR friendId = :uid) AND status = 'accepted'", Friend.class);
                qF.setParameter("uid", me.getId());
                java.util.List<Friend> friends = qF.list();
                java.util.Set<Long> friendIds = new java.util.HashSet<>();
                for (Friend f : friends) {
                    if (f.getUserId() == me.getId())
                        friendIds.add(Long.valueOf(f.getFriendId()));
                    else
                        friendIds.add(Long.valueOf(f.getUserId()));
                }
                friendIds.add(Long.valueOf(me.getId()));
                java.util.List<User> users;
                if (keyword.matches("\\d{10}")) {
                    Query<User> q = session.createQuery(
                            "FROM User WHERE username = :phone AND id NOT IN (:ids)", User.class);
                    q.setParameter("phone", keyword);
                    q.setParameterList("ids", friendIds);
                    users = q.list();
                } else {
                    Query<User> q = session.createQuery(
                            "FROM User WHERE LOWER(name) LIKE :kw AND id NOT IN (:ids)", User.class);
                    q.setParameter("kw", "%" + keyword.toLowerCase() + "%");
                    q.setParameterList("ids", friendIds);
                    users = q.list();
                }
                for (User u : users) {
                    HBox row = new HBox(8);
                    Label nameLb = new Label(u.getName());
                    Button addBtn = new Button("Kết bạn");
                    addBtn.setStyle(
                            "-fx-background-color: #1976d2; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13; -fx-padding: 4 10 4 10;");
                    addBtn.setMinWidth(70);
                    addBtn.setPrefWidth(90);
                    addBtn.setOnAction(ev -> {
                        try (Session s2 = HibernateUtil.getSessionFactory().openSession()) {
                            org.hibernate.Transaction tx = s2.beginTransaction();
                            // Kiểm tra nếu đã có lời mời ngược lại thì chuyển accepted
                            Query<Friend> qReverse = s2.createQuery(
                                    "FROM Friend WHERE userId = :uid AND friendId = :fid AND status = 'pending'",
                                    Friend.class);
                            qReverse.setParameter("uid", u.getId());
                            qReverse.setParameter("fid", me.getId());
                            Friend reverse = qReverse.uniqueResult();
                            if (reverse != null) {
                                reverse.setStatus("accepted");
                                s2.update(reverse);
                            } else {
                                Friend f = new Friend(Long.valueOf(me.getId()), Long.valueOf(u.getId()), "pending");
                                s2.save(f);
                            }
                            tx.commit();
                        }
                        addBtn.setDisable(true);
                        addBtn.setText("Đã gửi");
                    });
                    row.getChildren().addAll(nameLb, addBtn);
                    resultBox.getChildren().add(row);
                }
                if (users.isEmpty()) {
                    resultBox.getChildren().add(new Label("Không tìm thấy người phù hợp."));
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                resultBox.getChildren().add(new Label("Lỗi khi tìm kiếm."));
            }
        });

        findPanel.getChildren().addAll(searchBox, resultBox);

        // danh sách lời mời kết bạn
        Label divider = new Label();
        divider.setMinHeight(1);
        divider.setMaxHeight(1);
        divider.setPrefHeight(1);
        divider.setStyle("-fx-background-color: #e0e0e0; -fx-padding: 0 0 0 0;");
        divider.setPrefWidth(520);

        Label requestTitle = new Label("Lời mời kết bạn");
        requestTitle.setFont(Font.font("Arial", 12));
        requestTitle.setTextFill(Color.web("#888888"));
        requestTitle.setPadding(new Insets(10, 0, 6, 18));
        requestTitle.setAlignment(Pos.CENTER_LEFT);

        ScrollPane contentScroll = new ScrollPane();
        contentScroll.setFitToWidth(true);
        contentScroll.setFitToHeight(true);
        contentScroll.setStyle("-fx-background: transparent; -fx-border-color: transparent;");
        contentScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        contentScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(contentScroll, Priority.ALWAYS);

        VBox contentBox = new VBox(0);
        contentBox.setPadding(new Insets(0));
        contentBox.setStyle("-fx-background-color: white;");

        // Truy vấn xem có lời mời kết bạn không
        boolean hasRequest = false;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<Friend> qF = session.createQuery(
                        "FROM Friend WHERE friendId = :myid AND status = 'pending'", Friend.class);
                qF.setParameter("myid", me.getId());
                java.util.List<Friend> requests = qF.list();
                hasRequest = !requests.isEmpty();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        if (hasRequest) {
            loadFriendRequests(contentBox, dialog);
            contentScroll.setContent(contentBox);
            root.getChildren().addAll(popupHeader, findPanel, divider, requestTitle, contentScroll);
        } else {
            root.getChildren().addAll(popupHeader, findPanel);
        }

        Scene scene = new Scene(root);
        dialog.setScene(scene);
        dialog.show();
    }

    // Load danh sách lời mời kết bạn
    private void loadFriendRequests(VBox contentBox, Stage dialog) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<Friend> qF = session.createQuery(
                        "FROM Friend WHERE friendId = :myid AND status = 'pending'", Friend.class);
                qF.setParameter("myid", me.getId());
                java.util.List<Friend> requests = qF.list();

                if (requests.isEmpty()) {
                    VBox emptyBox = new VBox(20);
                    emptyBox.setAlignment(Pos.CENTER);
                    emptyBox.setPadding(new Insets(60, 20, 60, 20));

                    Label emptyLabel = new Label("Không có lời mời kết bạn nào");
                    emptyLabel.setFont(Font.font("Arial", 14));
                    emptyLabel.setTextFill(Color.web("#999999"));

                    emptyBox.getChildren().add(emptyLabel);
                    contentBox.getChildren().add(emptyBox);
                } else {
                    for (Friend f : requests) {
                        User sender = session.get(User.class, f.getUserId());
                        if (sender != null) {
                            VBox requestItem = createFriendRequestItem(sender, f, dialog, contentBox);
                            VBox.setVgrow(requestItem, Priority.ALWAYS);
                            contentBox.getChildren().add(requestItem);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            VBox errorBox = new VBox(20);
            errorBox.setAlignment(Pos.CENTER);
            errorBox.setPadding(new Insets(60, 20, 60, 20));

            Label errorLabel = new Label("Lỗi khi tải lời mời kết bạn");
            errorLabel.setFont(Font.font("Arial", 14));
            errorLabel.setTextFill(Color.web("#ff4444"));

            errorBox.getChildren().add(errorLabel);
            contentBox.getChildren().add(errorBox);
        }
    }

    // Tạo item lời mời kết bạn
    private VBox createFriendRequestItem(User sender, Friend friendRequest, Stage dialog, VBox contentBox) {
        VBox item = new VBox(0);
        item.setPadding(new Insets(16, 20, 16, 20));
        item.setStyle("-fx-background-color: white; -fx-border-color: #f0f0f0; -fx-border-width: 0 0 1 0;");

        HBox mainRow = new HBox(16);
        mainRow.setAlignment(Pos.CENTER_LEFT);

        ImageView avatar = new ImageView(getCachedImage(DEFAULT_AVATAR, 48, 48));
        avatar.setFitWidth(48);
        avatar.setFitHeight(48);
        avatar.setStyle("-fx-background-radius: 24;");

        VBox userInfo = new VBox(4);
        userInfo.setAlignment(Pos.CENTER_LEFT);
        userInfo.setPrefWidth(220);
        userInfo.setMinWidth(120);
        userInfo.setMaxWidth(350);

        Label nameLabel = new Label(sender.getName());
        nameLabel.setFont(Font.font("Arial", FontWeight.NORMAL, 16));
        nameLabel.setStyle("-fx-text-fill: #333333;");
        nameLabel.setWrapText(true);
        nameLabel.setPrefWidth(220);
        nameLabel.setMinWidth(120);
        nameLabel.setMaxWidth(350);

        userInfo.getChildren().addAll(nameLabel);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        Button acceptBtn = new Button("Chấp nhận");
        acceptBtn.setStyle(
                "-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 8 0; -fx-font-size: 13; -fx-cursor: hand;");
        acceptBtn.setPrefWidth(100);
        acceptBtn.setMinWidth(90);

        Button rejectBtn = new Button("Từ chối");
        rejectBtn.setStyle(
                "-fx-background-color: #f5f5f5; -fx-text-fill: #666666; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 8 0; -fx-font-size: 13; -fx-cursor: hand; -fx-border-color: #e0e0e0; -fx-border-width: 1;");
        rejectBtn.setPrefWidth(100);
        rejectBtn.setMinWidth(90);

        buttonBox.getChildren().addAll(acceptBtn, rejectBtn);

        mainRow.getChildren().addAll(avatar, userInfo, spacer, buttonBox);
        item.getChildren().add(mainRow);

        acceptBtn.setOnAction(e -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                org.hibernate.Transaction tx = session.beginTransaction();
                friendRequest.setStatus("accepted");
                session.update(friendRequest);
                tx.commit();
            }
            // Gửi tín hiệu về server
            if (chatConnection != null) {
                // Gửi custom XML hoặc message để server biết đã accept
                String xml = "<friend><action>accept</action><userId>" + friendRequest.getUserId()
                        + "</userId><friendId>" + friendRequest.getFriendId() + "</friendId></friend>";
                chatConnection.sendCustomMessage(xml);
            }
            // Cập nhật UI
            contentBox.getChildren().remove(item);
            if (contentBox.getChildren().isEmpty()) {
                dialog.close();
            }
            refreshFriendsList();
        });

        rejectBtn.setOnAction(e -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                org.hibernate.Transaction tx = session.beginTransaction();
                friendRequest.setStatus("rejected");
                session.update(friendRequest);
                tx.commit();
            }
            // Cập nhật UI
            contentBox.getChildren().remove(item);
            if (contentBox.getChildren().isEmpty()) {
                dialog.close();
            }
        });

        return item;
    }

    private ScrollPane createChatPanel() {
        VBox chatPanel = new VBox(12);
        chatPanel.setPrefWidth(280);
        chatPanel.setStyle("-fx-background-color: #f4f6fa;");
        chatPanel.setPadding(new Insets(16, 0, 16, 0));
        VBox.setVgrow(chatPanel, Priority.ALWAYS);

        // Thanh tìm kiếm
        TextField searchField = new TextField();
        searchField.setPromptText("Tìm kiếm");
        searchField.setMaxWidth(240);
        searchField.setPrefWidth(240);
        searchField.setStyle("-fx-background-radius: 20; -fx-background-color: #e6f0fa;");
        VBox.setMargin(searchField, new Insets(0, 0, 8, 16));
        this.searchFieldRef = searchField; // Lưu lại tham chiếu

        // Danh sách chat
        VBox chatListBox = createChatList();
        this.chatListBox = chatListBox;

        // Sự kiện realtime search
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            filterFriendsList(newVal.trim());
        });

        chatPanel.getChildren().addAll(searchField, chatListBox);

        ScrollPane chatScroll = new ScrollPane(chatPanel);
        chatScroll.setFitToWidth(true);
        chatScroll.setFitToHeight(true);
        chatScroll.setStyle("-fx-background: #f4f6fa;");
        chatScroll.setPrefWidth(280);
        chatScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        chatScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        return chatScroll;
    }

    private VBox createChatList() {
        chatListBox = new VBox(10);
        chatListBox.setPadding(new Insets(0, 0, 0, 8));
        chatListBox.setStyle("-fx-background-color: transparent;");
        loadFriendsList(chatListBox);
        return chatListBox;
    }

    private void loadFriendsList(VBox chatListBox) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            // Lấy user hiện tại
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();

            if (me != null) {
                // Lấy danh sách bạn bè đã chấp nhận
                Query<Friend> qFriends = session.createQuery(
                        "FROM Friend WHERE (userId = :uid OR friendId = :uid) AND status = 'accepted'",
                        Friend.class);
                qFriends.setParameter("uid", me.getId());
                java.util.List<Friend> friends = qFriends.list();

                if (friends.isEmpty()) {
                    // Hiển thị thông báo không có bạn bè
                    VBox emptyBox = new VBox(20);
                    emptyBox.setAlignment(Pos.CENTER);
                    emptyBox.setPadding(new Insets(60, 20, 60, 20));

                    Label emptyLabel = new Label("Chưa có bạn bè nào");
                    emptyLabel.setFont(Font.font("Arial", 14));
                    emptyLabel.setTextFill(Color.web("#999999"));

                    Label hintLabel = new Label("Hãy thêm bạn bè để bắt đầu chat!");
                    hintLabel.setFont(Font.font("Arial", 12));
                    hintLabel.setTextFill(Color.web("#cccccc"));

                    emptyBox.getChildren().addAll(emptyLabel, hintLabel);
                    chatListBox.getChildren().add(emptyBox);
                } else {
                    // Hiển thị danh sách bạn bè
                    for (Friend friend : friends) {
                        Long friendId;
                        if (friend.getUserId().equals(me.getId())) {
                            friendId = friend.getFriendId();
                        } else {
                            friendId = friend.getUserId();
                        }

                        User friendUser = session.get(User.class, friendId);
                        if (friendUser != null) {
                            HBox friendItem = createFriendItem(friendUser);
                            chatListBox.getChildren().add(friendItem);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            Label errorLabel = new Label("Lỗi khi tải danh sách bạn bè");
            errorLabel.setFont(Font.font("Arial", 12));
            errorLabel.setTextFill(Color.web("#ff4444"));
            chatListBox.getChildren().add(errorLabel);
        }
    }

    private HBox createFriendItem(User friend) {
        HBox friendItem = new HBox(10);
        friendItem.setAlignment(Pos.CENTER_LEFT);
        friendItem.setUserData(friend.getId());

        // Avatar bạn bè
        String avatarUrl = (friend.getAvatar() != null && !friend.getAvatar().isEmpty()) ? friend.getAvatar()
                : DEFAULT_AVATAR;
        ImageView friendAvatar = new ImageView(getCachedImage(avatarUrl, 36, 36));
        friendAvatar.setFitWidth(36);
        friendAvatar.setFitHeight(36);
        // Bo tròn avatar
        Circle clip = new Circle(18, 18, 18);
        friendAvatar.setClip(clip);

        VBox info = new VBox(2);
        Label name = new Label(friend.getName());
        name.setFont(Font.font("Arial", FontWeight.BOLD, 13));
        name.setMaxWidth(120);

        // Lấy tin nhắn cuối cùng
        String lastMessage = getLastMessage(friend.getId());
        Label lastMsg = new Label(lastMessage);
        lastMsg.setFont(Font.font("Arial", 11));
        lastMsg.setTextFill(Color.GRAY);
        lastMsg.setMaxWidth(120);

        info.getChildren().addAll(name, lastMsg);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox rightSection = new VBox(2);
        rightSection.setAlignment(Pos.TOP_RIGHT);

        // Thời gian tin nhắn cuối
        String lastTime = getLastMessageTime(friend.getId());
        Label time = new Label(lastTime);
        time.setFont(Font.font("Arial", 10));
        time.setTextFill(Color.LIGHTGRAY);

        // Badge tin nhắn chưa đọc
        int unreadCount = getUnreadMessageCount(friend.getId());
        Label unreadBadge = new Label(String.valueOf(unreadCount));
        unreadBadge.setStyle(
                "-fx-background-color: #ff4444; -fx-text-fill: white; -fx-font-size: 10; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 2 6;");
        unreadBadge.setVisible(unreadCount > 0);
        unreadBadge.setUserData("badge");

        rightSection.getChildren().addAll(time, unreadBadge);

        StackPane avatarPane = new StackPane(friendAvatar);
        Circle statusDot = new Circle(6);
        boolean isOnline = friendOnlineStatus.getOrDefault(friend.getUsername(), false);
        statusDot.setFill(isOnline ? Color.web("#43d854") : Color.LIGHTGRAY);
        StackPane.setAlignment(statusDot, Pos.BOTTOM_RIGHT);
        avatarPane.getChildren().add(statusDot);
        friendItem.getChildren().addAll(avatarPane, info, spacer, rightSection);
        friendItem.setStyle("-fx-background-radius: 8; -fx-padding: 6 8 6 8; -fx-cursor: hand;");

        // Click để mở chat
        friendItem.setOnMouseClicked(e -> {
            currentChatFriend = friend;
            // Khi click vào bạn bè, thay thế màn hình chào mừng bằng chatCenter
            if (root != null && chatCenter != null) {
                root.setCenter(chatCenter);
            }
            openChatWithFriend(friend);
        });

        // Hover effects
        friendItem.setOnMouseEntered(e -> {
            friendItem.setStyle(
                    "-fx-background-radius: 8; -fx-padding: 6 8 6 8; -fx-cursor: hand; -fx-background-color: #e8f4f8;");
        });

        friendItem.setOnMouseExited(e -> {
            friendItem.setStyle("-fx-background-radius: 8; -fx-padding: 6 8 6 8; -fx-cursor: hand;");
        });

        return friendItem;
    }

    private String getLastMessage(Long friendId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();

            if (me != null) {
                Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE (senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1) ORDER BY timestamp DESC",
                        Message.class);
                qMsg.setParameter("uid1", me.getId());
                qMsg.setParameter("uid2", friendId);
                qMsg.setMaxResults(1);
                Message lastMsg = qMsg.uniqueResult();

                if (lastMsg != null) {
                    String fileName = lastMsg.getFileName();
                    if (fileName != null && !fileName.isEmpty()) {
                        String lower = fileName.toLowerCase();
                        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                                || lower.endsWith(".gif")) {
                            return "Đã gửi một Ảnh";
                        } else {
                            return "Đã gửi một File";
                        }
                    } else {
                        return lastMsg.getContent().length() > 20 ? lastMsg.getContent().substring(0, 20) + "..."
                                : lastMsg.getContent();
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return "Chưa có tin nhắn";
    }

    private String getLastMessageTime(Long friendId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();

            if (me != null) {
                Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE (senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1) ORDER BY timestamp DESC",
                        Message.class);
                qMsg.setParameter("uid1", me.getId());
                qMsg.setParameter("uid2", friendId);
                qMsg.setMaxResults(1);
                Message lastMsg = qMsg.uniqueResult();

                if (lastMsg != null) {
                    java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm");
                    return sdf.format(lastMsg.getTimestamp());
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return "";
    }

    private int getUnreadMessageCount(Long friendId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();

            if (me != null) {
                Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE senderId = :senderId AND receiverId = :receiverId AND isRead = false",
                        Message.class);
                qMsg.setParameter("senderId", friendId);
                qMsg.setParameter("receiverId", me.getId());
                return qMsg.list().size();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return 0;
    }

    private void openChatWithFriend(User friend) {
        updateChatHeader(friend);

        loadChatHistory(friend);

        markMessagesAsRead(friend.getId());

        // Sau khi đánh dấu đã đọc, cập nhật badge cho đúng bạn bè vừa xem
        if (chatListBox != null) {
            for (Node node : chatListBox.getChildren()) {
                if (node instanceof HBox) {
                    HBox friendItem = (HBox) node;
                    Object data = friendItem.getUserData();
                    if (data != null && data instanceof Long && ((Long) data).equals(friend.getId())) {
                        // Tìm badge trong friendItem và ẩn nó
                        for (Node child : friendItem.getChildren()) {
                            if (child instanceof VBox) {
                                VBox rightSection = (VBox) child;
                                for (Node badgeNode : rightSection.getChildren()) {
                                    if (badgeNode instanceof Label && "badge".equals(badgeNode.getUserData())) {
                                        badgeNode.setVisible(false);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        root.setRight(createRightSidebar());
    }

    private void updateChatHeader(User friend) {
        // Cập nhật avatar, tên, trạng thái
        String avatarUrl = (friend.getAvatar() != null && !friend.getAvatar().isEmpty()) ? friend.getAvatar()
                : DEFAULT_AVATAR;
        chatHeaderAvatar.setImage(getCachedImage(avatarUrl, 40, 40));
        chatHeaderName.setText(friend.getName());
        boolean isOnline = friendOnlineStatus.getOrDefault(friend.getUsername(), false);
        chatHeaderStatus.setText(isOnline ? "Đang hoạt động" : "Ngoại tuyến");
        chatHeaderStatus.setTextFill(isOnline ? Color.web("#43d854") : Color.GRAY);
    }

    private void loadChatHistory(User friend) {
        messageAreaRef.getChildren().clear();
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE (senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1) ORDER BY timestamp ASC",
                        Message.class);
                qMsg.setParameter("uid1", me.getId());
                qMsg.setParameter("uid2", friend.getId());
                java.util.List<Message> messages = qMsg.list();
                for (Message msg : messages) {
                    boolean isMe = msg.getSenderId().equals(me.getId());
                    String fileName = msg.getFileName();
                    if (fileName != null && !fileName.isEmpty()) {
                        String lower = fileName.toLowerCase();
                        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                                || lower.endsWith(".gif")) {
                            displayImageMessage(msg.getContent(), fileName, isMe);
                        } else {
                            displayFileMessage(msg.getContent(), fileName, isMe);
                        }
                    } else {
                        messageAreaRef.getChildren().add(createMessageBubble(msg, isMe, isMe ? me : friend));
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        if (messageAreaScrollRef != null) {
            Platform.runLater(() -> messageAreaScrollRef.setVvalue(1.0));
        }
    }

    private HBox createMessageBubble(String content, boolean isMe, User user) {
        HBox bubble = new HBox();
        bubble.setAlignment(isMe ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        bubble.setPadding(new Insets(2, 0, 2, 0));
        bubble.setSpacing(10);
        // Parse content để thay thế :icon_name: bằng FontIcon
        HBox contentBox = new HBox(4);
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(":(\\w+):");
        java.util.regex.Matcher matcher = pattern.matcher(content);
        int lastEnd = 0;
        while (matcher.find()) {
            // Thêm text trước icon
            if (matcher.start() > lastEnd) {
                String text = content.substring(lastEnd, matcher.start());
                if (!text.isEmpty()) {
                    Label lbl = new Label(text);
                    lbl.setTextFill(isMe ? javafx.scene.paint.Color.WHITE : javafx.scene.paint.Color.web("#222"));
                    contentBox.getChildren().add(lbl);
                }
            }
            String iconName = matcher.group(1).toUpperCase();
            try {
                org.kordamp.ikonli.javafx.FontIcon icon = new org.kordamp.ikonli.javafx.FontIcon(
                        org.kordamp.ikonli.fontawesome5.FontAwesomeSolid.valueOf(iconName));
                icon.setIconSize(18);
                icon.setIconColor(
                        isMe ? javafx.scene.paint.Color.web("#888888") : javafx.scene.paint.Color.web("#1976d2"));
                contentBox.getChildren().add(icon);
            } catch (Exception ex) {
                // Nếu không phải icon hợp lệ, hiển thị lại text gốc
                Label lbl = new Label(matcher.group(0));
                lbl.setTextFill(isMe ? javafx.scene.paint.Color.WHITE : javafx.scene.paint.Color.web("#222"));
                contentBox.getChildren().add(lbl);
            }
            lastEnd = matcher.end();
        }
        // Thêm phần text còn lại
        if (lastEnd < content.length()) {
            Label lbl = new Label(content.substring(lastEnd));
            lbl.setTextFill(isMe ? javafx.scene.paint.Color.WHITE : javafx.scene.paint.Color.web("#222"));
            contentBox.getChildren().add(lbl);
        }
        contentBox.setAlignment(Pos.CENTER_LEFT);
        contentBox.setStyle(
                "-fx-background-color: " + (isMe ? "#e3f2fd" : "#f0f0f0") + ";" +
                        "-fx-text-fill: #222;" +
                        " -fx-background-radius: 12; -fx-padding: 8 14 8 14; -fx-font-size: 14;");
        contentBox.setMaxWidth(320);
        if (isMe) {
            bubble.getChildren().addAll(contentBox);
        } else {
            ImageView ava = new ImageView(getCachedImage(
                    (user.getAvatar() != null && !user.getAvatar().isEmpty()) ? user.getAvatar() : DEFAULT_AVATAR, 28,
                    28));
            ava.setFitWidth(28);
            ava.setFitHeight(28);
            Circle clip = new Circle(14, 14, 14);
            ava.setClip(clip);
            bubble.getChildren().addAll(ava, contentBox);
        }
        return bubble;
    }

    // Thêm overload cho Message object:
    private HBox createMessageBubble(Message msg, boolean isMe, User user) {
        return createMessageBubble(msg.getContent(), isMe, user);
    }

    private void markMessagesAsRead(Long friendId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();

            if (me != null) {
                org.hibernate.Transaction tx = session.beginTransaction();
                Query<Message> qMsg = session.createQuery(
                        "UPDATE Message SET isRead = true WHERE senderId = :senderId AND receiverId = :receiverId AND isRead = false");
                qMsg.setParameter("senderId", friendId);
                qMsg.setParameter("receiverId", me.getId());
                qMsg.executeUpdate();
                tx.commit();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private ScrollPane createRightSidebar() {

        VBox rightSidebar = new VBox(18);
        rightSidebar.setPadding(new Insets(18, 18, 18, 18));
        rightSidebar.setStyle("-fx-background-color: #f8fafc; -fx-border-color: #e6e6e6; -fx-border-width: 0 0 0 1;");
        rightSidebar.setPrefWidth(320);

        // Header
        VBox headerBox = new VBox(8);
        headerBox.setAlignment(Pos.CENTER);
        // Avatar
        ImageView infoAvatar = new ImageView();
        infoAvatar.setFitWidth(64);
        infoAvatar.setFitHeight(64);
        // Làm tròn avatar
        javafx.scene.shape.Circle avaClip = new javafx.scene.shape.Circle(32, 32, 32);
        infoAvatar.setClip(avaClip);
        // Tên
        Label infoName = new Label();
        infoName.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        headerBox.getChildren().addAll(infoAvatar, infoName);
        // Cập nhật avatar và tên
        if (currentChatFriend != null) {
            String avatarUrl = (currentChatFriend.getAvatar() != null && !currentChatFriend.getAvatar().isEmpty())
                    ? currentChatFriend.getAvatar()
                    : DEFAULT_AVATAR;
            infoAvatar.setImage(getCachedImage(avatarUrl, 64, 64));
            infoName.setText(currentChatFriend.getName());
        } else {
            infoAvatar.setImage(getCachedImage(DEFAULT_AVATAR, 64, 64));
            infoName.setText("");
        }

        Button createGroupBtn = new Button("Tạo nhóm trò chuyện", new FontIcon(FontAwesomeSolid.USER_FRIENDS));
        createGroupBtn.setStyle(
                "-fx-background-color: #e6f0fa; -fx-background-radius: 8; -fx-font-size: 13; -fx-cursor: hand; -fx-padding: 8 12; -fx-text-fill: #1976d2; -fx-font-weight: bold;");
        createGroupBtn.setMaxWidth(Double.MAX_VALUE);
        VBox.setMargin(createGroupBtn, new Insets(8, 0, 0, 0));

        VBox mediaBox = new VBox(8);
        Label mediaTitle = new Label("Ảnh/Video");
        mediaTitle.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        mediaGridRef = new GridPane();
        mediaGridRef.setHgap(6);
        mediaGridRef.setVgap(6);
        mediaGridRef.setAlignment(Pos.CENTER_LEFT);
        mediaGridRef.setStyle("-fx-background-color: #f0f0f0; -fx-border-color: #ddd; -fx-border-width: 1;"); // Thêm
                                                                                                              // style
                                                                                                              // để dễ
                                                                                                              // nhìn
        mediaGridRef.setPrefHeight(120);
        Button viewAllMediaBtn = new Button("Xem tất cả");
        viewAllMediaBtn.setStyle(
                "-fx-background-color: #f0f0f0; -fx-background-radius: 6; -fx-font-size: 12; -fx-cursor: hand; -fx-padding: 4 10; -fx-text-fill: #1976d2;");
        viewAllMediaBtn.setOnAction(e -> showAllImagesPopup());
        mediaBox.getChildren().setAll(mediaTitle, mediaGridRef, viewAllMediaBtn);

        // File

        VBox fileBox = new VBox(8);
        Label fileTitle = new Label("File");
        fileTitle.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        VBox fileList = new VBox(4);

        // Cập nhật ảnh và file sau khi đã tạo xong UI
        updateMediaImages();
        updateFileList();

        // Tạo file list động sau khi đã cập nhật fileMessages
        int maxShow = 3;
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        for (int i = 0; i < Math.min(fileMessages.size(), maxShow); i++) {
            Message msg = fileMessages.get(i);
            HBox fileRow = new HBox(8);
            fileRow.setAlignment(Pos.CENTER_LEFT);
            String fileName = msg.getFileName();
            FontIcon fileIcon = new FontIcon(FontAwesomeSolid.FILE_ALT);
            fileIcon.setIconColor(Color.web("#1976d2"));
            fileIcon.setIconSize(18);
            Label fileNameLb = new Label(fileName);
            fileNameLb.setFont(Font.font("Arial", 12));
            Label fileDate = new Label(sdf.format(msg.getTimestamp()));
            fileDate.setFont(Font.font("Arial", 11));
            fileDate.setTextFill(Color.GRAY);
            Button downloadBtn = new Button("Tải về");
            downloadBtn.setStyle("-fx-background-radius: 8; -fx-background-color: #e6f0fa; -fx-cursor: hand;");
            downloadBtn.setOnAction(e -> {
                javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
                fileChooser.setTitle("Lưu file");
                fileChooser.setInitialFileName(fileName);
                java.io.File saveFile = fileChooser.showSaveDialog(primaryStageRef);
                if (saveFile != null) {
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(saveFile)) {
                        byte[] fileBytes = java.util.Base64.getDecoder().decode(msg.getContent());
                        fos.write(fileBytes);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            });
            fileRow.getChildren().addAll(fileIcon, fileNameLb, fileDate, downloadBtn);
            fileList.getChildren().add(fileRow);
        }
        Button viewAllFileBtn = new Button("Xem tất cả");
        viewAllFileBtn.setStyle(
                "-fx-background-color: #f0f0f0; -fx-background-radius: 6; -fx-font-size: 12; -fx-cursor: hand; -fx-padding: 4 10; -fx-text-fill: #1976d2;");
        viewAllFileBtn.setOnAction(e -> showAllFilesPopup());
        fileBox.getChildren().setAll(fileTitle, fileList, viewAllFileBtn);

        // Nút xóa lịch sử trò chuyện
        Button deleteHistoryBtn = new Button("Xóa lịch sử trò chuyện", new FontIcon(FontAwesomeSolid.TRASH));
        deleteHistoryBtn.setStyle(
                "-fx-background-color: #fff0f0; -fx-text-fill: #e53935; -fx-font-size: 13; -fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 12; -fx-font-weight: bold; -fx-border-color: #e53935; -fx-border-width: 1;");
        VBox.setMargin(deleteHistoryBtn, new Insets(18, 0, 0, 0));
        deleteHistoryBtn.setOnAction(e -> onDeleteHistoryClicked());

        rightSidebar.getChildren().setAll(
                headerBox,
                createGroupBtn,
                mediaBox,
                fileBox,
                deleteHistoryBtn);

        ScrollPane rightScroll = new ScrollPane(rightSidebar);
        rightScroll.setFitToWidth(true);
        rightScroll.setStyle("-fx-background: #f8fafc; -fx-border-color: #e6e6e6; -fx-border-width: 0 0 0 1;");
        rightScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rightScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rightSidebarRef = rightScroll;
        return rightScroll;
    }

    private VBox createWelcomeScreen() {
        VBox welcomeBox = new VBox(18);
        welcomeBox.setAlignment(Pos.CENTER);
        welcomeBox.setStyle("-fx-background-color: #fff;");
        Label welcomeLabel = new Label("Chào mừng đến với Zalo PC!");
        welcomeLabel.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        welcomeLabel.setTextFill(Color.web("#222"));
        Label zaloLabel = new Label("zalo");
        zaloLabel.setFont(Font.font("Arial", FontWeight.BOLD, 64));
        zaloLabel.setTextFill(Color.web("#1976d2")); // Màu xanh Zalo
        welcomeBox.getChildren().addAll(welcomeLabel, zaloLabel);
        return welcomeBox;
    }

    private void refreshFriendsList() {
        if (chatListBox != null) {
            chatListBox.getChildren().clear();
            loadFriendsList(chatListBox);
        }
    }

    private void filterFriendsList(String keyword) {
        chatListBox.getChildren().clear();
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<Friend> qFriends = session.createQuery(
                        "FROM Friend WHERE (userId = :uid OR friendId = :uid) AND status = 'accepted'", Friend.class);
                qFriends.setParameter("uid", me.getId());
                java.util.List<Friend> friends = qFriends.list();
                java.util.List<User> matchedFriends = new java.util.ArrayList<>();
                for (Friend friend : friends) {
                    Long friendId = friend.getUserId().equals(me.getId()) ? friend.getFriendId() : friend.getUserId();
                    User friendUser = session.get(User.class, friendId);
                    if (friendUser != null) {
                        if (keyword.isEmpty() || friendUser.getName().toLowerCase().contains(keyword.toLowerCase())) {
                            matchedFriends.add(friendUser);
                        }
                    }
                }
                if (matchedFriends.isEmpty()) {
                    VBox emptyBox = new VBox(20);
                    emptyBox.setAlignment(Pos.CENTER);
                    emptyBox.setPadding(new Insets(60, 20, 60, 20));
                    Label emptyLabel = new Label("Không tìm thấy bạn bè phù hợp");
                    emptyLabel.setFont(Font.font("Arial", 14));
                    emptyLabel.setTextFill(Color.web("#999999"));
                    emptyBox.getChildren().add(emptyLabel);
                    chatListBox.getChildren().add(emptyBox);
                } else {
                    for (User friendUser : matchedFriends) {
                        HBox friendItem = createFriendItem(friendUser);
                        chatListBox.getChildren().add(friendItem);
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            Label errorLabel = new Label("Lỗi khi tìm kiếm bạn bè");
            errorLabel.setFont(Font.font("Arial", 12));
            errorLabel.setTextFill(Color.web("#ff4444"));
            chatListBox.getChildren().add(errorLabel);
        }
    }

    private void showSearchMessagePanel() {
        if (searchMessagePanel == null) {
            searchMessagePanel = new VBox(16);
            searchMessagePanel
                    .setStyle("-fx-background-color: #fff; -fx-border-color: #e6e6e6; -fx-border-width: 0 0 0 1;");
            searchMessagePanel.setPrefWidth(320);
            // Tiêu đề
            HBox header = new HBox();
            Label title = new Label("Tìm kiếm trong trò chuyện");
            title.setFont(Font.font("Arial", FontWeight.BOLD, 18));
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button closeBtn = new Button("✕");
            closeBtn.setStyle(
                    "-fx-background-color: transparent; -fx-font-size: 18; -fx-text-fill: #888; -fx-cursor: hand; -fx-padding: 2 6;");
            closeBtn.setOnAction(e -> {
                root.setRight(createRightSidebar());
            });
            header.getChildren().addAll(title, spacer, closeBtn);
            // Ô nhập từ khóa
            searchMessageField = new TextField();
            searchMessageField.setPromptText("Nhập từ khóa để tìm kiếm");
            searchMessageField.setFont(Font.font(14));
            searchMessageField.setPrefWidth(260);
            searchMessageField.setMaxWidth(260);
            // Kết quả
            searchMessageResultBox = new VBox(8);
            searchMessageResultBox.setAlignment(Pos.TOP_LEFT);
            VBox.setVgrow(searchMessageResultBox, Priority.ALWAYS);
            // Hướng dẫn ban đầu
            VBox guideBox = new VBox(12);
            guideBox.setAlignment(Pos.CENTER);
            guideBox.setPadding(new Insets(40, 0, 0, 0));
            Label iconLabel = new Label("\uD83D\uDD0D");
            iconLabel.setFont(Font.font("Arial", FontWeight.BOLD, 64));
            Label guideLabel = new Label("Hãy nhập từ khóa để bắt đầu tìm kiếm\ntin nhắn và file trong trò chuyện");
            guideLabel.setFont(Font.font("Arial", 14));
            guideLabel.setTextFill(Color.web("#888"));
            guideLabel.setAlignment(Pos.CENTER);
            guideLabel.setWrapText(true);
            guideBox.getChildren().addAll(iconLabel, guideLabel);
            searchMessageResultBox.getChildren().setAll(guideBox);
            // Sự kiện realtime search
            searchMessageField.textProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal.trim().isEmpty()) {
                    searchMessageResultBox.getChildren().setAll(guideBox);
                } else {
                    searchAndShowMessages(newVal.trim());
                }
            });
            searchMessagePanel.getChildren().setAll(header, searchMessageField, searchMessageResultBox);
        }
        root.setRight(searchMessagePanel);
    }

    private void searchAndShowMessages(String keyword) {
        searchMessageResultBox.getChildren().clear();
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE (senderId = :uid OR receiverId = :uid) AND content LIKE :kw ORDER BY timestamp DESC",
                        Message.class);
                qMsg.setParameter("uid", me.getId());
                qMsg.setParameter("kw", "%" + keyword + "%");
                java.util.List<Message> messages = qMsg.list();
                if (messages.isEmpty()) {
                    Label emptyLabel = new Label("Không tìm thấy tin nhắn phù hợp");
                    emptyLabel.setFont(Font.font("Arial", 14));
                    emptyLabel.setTextFill(Color.web("#999999"));
                    searchMessageResultBox.getChildren().add(emptyLabel);
                } else {
                    for (Message msg : messages) {
                        Long friendId = msg.getSenderId().equals(me.getId()) ? msg.getReceiverId() : msg.getSenderId();
                        User friendUser = session.get(User.class, friendId);
                        String displayName;
                        if (msg.getSenderId().equals(me.getId())) {
                            displayName = "Bạn";
                        } else {
                            displayName = friendUser != null ? friendUser.getName() : "[Không xác định]";
                        }
                        HBox row = new HBox(8);
                        row.setAlignment(Pos.CENTER_LEFT);
                        // Tạo avatar
                        ImageView avaView;
                        String avaUrl;
                        if (msg.getSenderId().equals(me.getId())) {
                            avaUrl = (me.getAvatar() != null && !me.getAvatar().isEmpty()) ? me.getAvatar()
                                    : DEFAULT_AVATAR;
                        } else {
                            avaUrl = (friendUser != null && friendUser.getAvatar() != null
                                    && !friendUser.getAvatar().isEmpty()) ? friendUser.getAvatar() : DEFAULT_AVATAR;
                        }
                        avaView = new ImageView(getCachedImage(avaUrl, 32, 32));
                        avaView.setFitWidth(32);
                        avaView.setFitHeight(32);
                        Circle avaClip = new Circle(16, 16, 16);
                        avaView.setClip(avaClip);
                        VBox infoBox = new VBox(2);
                        Label nameLb = new Label(displayName);
                        nameLb.setFont(Font.font("Arial", FontWeight.BOLD, 13));
                        // Highlight từ khóa trong nội dung
                        String content = msg.getContent();
                        String lowerContent = content.toLowerCase();
                        String lowerKeyword = keyword.toLowerCase();
                        int idx = lowerContent.indexOf(lowerKeyword);
                        Label contentLb;
                        if (idx >= 0) {
                            String before = content.substring(0, idx);
                            String match = content.substring(idx, idx + keyword.length());
                            String after = content.substring(idx + keyword.length());
                            contentLb = new Label("");
                            contentLb.setFont(Font.font("Arial", 12));
                            contentLb.setGraphicTextGap(0);
                            contentLb.setText("");
                            contentLb.setGraphic(new HBox(
                                    new Label(before),
                                    highlightLabel(match),
                                    new Label(after)));
                        } else {
                            contentLb = new Label(content);
                            contentLb.setFont(Font.font("Arial", 12));
                        }
                        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");
                        Label timeLb = new Label(sdf.format(msg.getTimestamp()));
                        timeLb.setFont(Font.font("Arial", 10));
                        timeLb.setTextFill(Color.GRAY);
                        infoBox.getChildren().addAll(nameLb, contentLb, timeLb);
                        row.getChildren().addAll(avaView, infoBox);
                        row.setStyle(
                                "-fx-background-radius: 8; -fx-padding: 8 8 8 8; -fx-cursor: hand; -fx-background-color: #f4f6fa;");
                        row.setOnMouseClicked(e -> {
                            // Mở chat và cuộn đến tin nhắn tương ứng
                            openChatWithFriend(friendUser);
                            root.setRight(createRightSidebar());
                            // Sau khi load xong lịch sử, cuộn đến tin nhắn tương ứng
                            Platform.runLater(() -> {
                                for (Node n : messageAreaRef.getChildren()) {
                                    if (n instanceof HBox) {
                                        for (Node child : ((HBox) n).getChildren()) {
                                            if (child instanceof Label) {
                                                String labelText = ((Label) child).getText();
                                                if (labelText != null && labelText.contains(msg.getContent())) {
                                                    n.requestFocus();
                                                    n.setStyle(n.getStyle() + ";-fx-background-color: #ffe082;");
                                                    // Scroll đến node này
                                                    double y = n.getBoundsInParent().getMinY();
                                                    double height = messageAreaRef.getHeight();
                                                    double scrollValue = y / height;
                                                    if (messageAreaScrollRef != null) {
                                                        messageAreaScrollRef.setVvalue(scrollValue);
                                                    }
                                                    // Sau 1.5s bỏ highlight
                                                    new Thread(() -> {
                                                        try {
                                                            Thread.sleep(1500);
                                                        } catch (Exception ex) {
                                                        }
                                                        Platform.runLater(() -> n.setStyle(n.getStyle()
                                                                .replace("-fx-background-color: #ffe082;", "")));
                                                    }).start();
                                                    return;
                                                }
                                            }
                                        }
                                    }
                                }
                            });
                        });
                        searchMessageResultBox.getChildren().add(row);
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            Label errorLabel = new Label("Lỗi khi tìm kiếm tin nhắn");
            errorLabel.setFont(Font.font("Arial", 12));
            errorLabel.setTextFill(Color.web("#ff4444"));
            searchMessageResultBox.getChildren().add(errorLabel);
        }
    }

    private Label highlightLabel(String text) {
        Label label = new Label(text);
        label.setFont(Font.font("Arial", FontWeight.BOLD, 12));
        label.setTextFill(Color.web("#1976d2"));
        return label;
    }

    private ScrollPane createMessageArea() {
        VBox messageArea = new VBox(8);
        messageArea.setPadding(new Insets(18, 18, 18, 18));
        messageArea.setStyle("-fx-background-color: #f8fafc;");
        messageArea.setPrefHeight(520);
        this.messageAreaRef = messageArea;
        ScrollPane scrollPane = new ScrollPane(messageArea);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);
        scrollPane.setStyle("-fx-background: #f8fafc;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        this.messageAreaScrollRef = scrollPane;
        return scrollPane;
    }

    private VBox createChatCenter() {
        VBox chatCenter = new VBox();
        chatCenter.setStyle("-fx-background-color: #f8fafc;");
        chatCenter.setPrefWidth(600);

        // Header chat
        HBox chatHeader = createChatHeader();

        // Message area
        ScrollPane messageAreaScroll = createMessageArea();
        VBox.setVgrow(messageAreaScroll, Priority.ALWAYS);

        // Input box
        HBox inputBox = createInputBox();

        chatCenter.getChildren().addAll(chatHeader, messageAreaScroll, inputBox);

        return chatCenter;
    }

    private void handleReceivedMessage(String message) {
        if ("[FRIEND_UPDATE]".equals(message)) {
            refreshFriendsList();
            // Cập nhật badge
            if (avatarMenu != null && avatarMenu.getParent() instanceof VBox) {
                VBox menuBar = (VBox) avatarMenu.getParent();
                for (Node node : menuBar.getChildren()) {
                    if (node instanceof StackPane) {
                        StackPane badgeContainer = (StackPane) node;
                        for (Node child : badgeContainer.getChildren()) {
                            if (child instanceof Label) {
                                updateNotificationBadge((Label) child);
                            }
                        }
                    }
                }
            }
            return;
        }

        // Xử lý cuộc gọi
        if (message.startsWith("CALL|")) {
            String[] parts = message.split("\\|");
            if (parts.length >= 5) {
                String action = parts[1];
                String from = parts[2];
                String to = parts[3];
                boolean isVideoCall = Boolean.parseBoolean(parts[4]);

                switch (action) {
                    case "call_request":
                        handleIncomingCall(from, isVideoCall);
                        break;
                    case "call_accepted":
                        if (currentCallWindow != null) {
                            currentCallWindow.setStatus("Đã kết nối");
                            currentCallWindow.startCall();
                        }
                        break;
                    case "call_rejected":
                        if (currentCallWindow != null) {
                            currentCallWindow.setStatus("Cuộc gọi bị từ chối");
                            currentCallWindow.close();
                            currentCallWindow = null;
                            isInCall = false;
                        }
                        showAlert(Alert.AlertType.INFORMATION, "Cuộc gọi bị từ chối");
                        break;
                    case "call_busy":
                        if (currentCallWindow != null) {
                            currentCallWindow.setStatus("Người dùng đang bận");
                            currentCallWindow.close();
                            currentCallWindow = null;
                            isInCall = false;
                        }
                        showAlert(Alert.AlertType.INFORMATION, "Người dùng đang bận");
                        break;
                    case "call_end":
                        if (currentCallWindow != null) {
                            currentCallWindow.endCall();
                            currentCallWindow = null;
                            isInCall = false;
                        }
                        break;
                }
            }
            return;
        }

        if (message.startsWith("[SYSTEM]") || message.startsWith("[ERROR]")) {
            return;
        }
        // Parse tin nhắn theo format: TYPE|FROM|CONTENT|FILENAME
        String[] parts = message.split("\\|", 4);
        if (parts.length >= 3) {
            String type = parts[0];
            String from = parts[1];
            String content = parts[2];
            String fileName = parts.length > 3 ? parts[3] : "";
            if (currentChatFriend != null && from.equals(currentChatFriend.getUsername())) {
                displayRealTimeMessage(type, from, content, fileName);
            }
            updateLastMessage(from, content);
            // Không refresh toàn bộ danh sách bạn bè, chỉ cập nhật badge cho bạn bè cụ thể
            if (currentChatFriend != null && from.equals(currentChatFriend.getUsername())) {
                updateBadgeForFriend(currentChatFriend.getId());
            }
        }
        if (message.startsWith("<system>")) {
            if (message.contains("<type>online_friends</type>")) {
                // Reset trạng thái
                friendOnlineStatus.clear();
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("<user>(.*?)</user>").matcher(message);
                while (m.find()) {
                    friendOnlineStatus.put(m.group(1), true);
                }
                refreshFriendsList();
                if (currentChatFriend != null)
                    updateChatHeader(currentChatFriend);
                return;
            } else if (message.contains("<type>status_update</type>")) {
                String user = message.replaceAll(".*<user>(.*?)</user>.*", "$1");
                String status = message.replaceAll(".*<status>(.*?)</status>.*", "$1");
                friendOnlineStatus.put(user, "online".equals(status));
                refreshFriendsList();
                if (currentChatFriend != null && currentChatFriend.getUsername().equals(user))
                    updateChatHeader(currentChatFriend);
                return;
            }
        }
        // Bổ sung xử lý tín hiệu friend_update dạng XML
        if (message.startsWith("<system>") && message.contains("<type>friend_update</type>")) {
            // Cập nhật số lời mời kết bạn
            if (avatarMenu != null && avatarMenu.getParent() instanceof VBox) {
                VBox menuBar = (VBox) avatarMenu.getParent();
                for (Node node : menuBar.getChildren()) {
                    if (node instanceof StackPane) {
                        StackPane badgeContainer = (StackPane) node;
                        for (Node child : badgeContainer.getChildren()) {
                            if (child instanceof Label) {
                                updateNotificationBadge((Label) child);
                            }
                        }
                    }
                }
            }
            return;
        }
        if (message.startsWith("<system>") && message.contains("<type>friend_update</type>")) {
            refreshFriendsList();
            // Gửi yêu cầu lấy lại danh sách bạn bè online
            if (chatConnection != null) {
                chatConnection.sendCustomMessage("<system><type>get_online_friends</type></system>");
            }
            return;
        }
    }

    private HBox createChatHeader() {
        HBox chatHeader = new HBox(12);
        chatHeader.setPadding(new Insets(16, 18, 16, 18));
        chatHeader.setAlignment(Pos.CENTER_LEFT);
        chatHeader.setStyle("-fx-background-color: #fff; -fx-border-color: #e6e6e6; -fx-border-width: 0 0 1 0;");
        chatHeaderAvatar = new ImageView(getCachedImage(DEFAULT_AVATAR, 40, 40));
        chatHeaderAvatar.setFitWidth(40);
        chatHeaderAvatar.setFitHeight(40);
        Circle clip = new Circle(20, 20, 20);
        chatHeaderAvatar.setClip(clip);
        VBox chatInfo = new VBox(2);
        chatHeaderName = new Label(username);
        chatHeaderName.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        chatHeaderStatus = new Label("Đang hoạt động");
        chatHeaderStatus.setFont(Font.font("Arial", 12));
        chatHeaderStatus.setTextFill(Color.GRAY);
        chatInfo.getChildren().addAll(chatHeaderName, chatHeaderStatus);
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Button callBtn = new Button("\uD83D\uDCDE");
        Button videoBtn = new Button("\uD83D\uDCF9");

        callBtn.setOnAction(e -> {
            if (currentChatFriend == null) {
                showAlert(AlertType.WARNING, "Vui lòng chọn một người bạn để gọi!");
                return;
            }
            if (isInCall) {
                showAlert(AlertType.WARNING, "Bạn đang trong một cuộc gọi khác!");
                return;
            }
            initiateCall(false);
        });

        videoBtn.setOnAction(e -> {
            if (currentChatFriend == null) {
                showAlert(AlertType.WARNING, "Vui lòng chọn một người bạn để gọi video!");
                return;
            }
            if (isInCall) {
                showAlert(AlertType.WARNING, "Bạn đang trong một cuộc gọi khác!");
                return;
            }
            initiateCall(true);
        });

        Button searchBtn = new Button();
        searchBtn.setGraphic(new FontIcon(FontAwesomeSolid.SEARCH));
        searchBtn.setStyle(
                "-fx-background-color: transparent; -fx-font-size: 18; -fx-cursor: hand; -fx-padding: 0; -fx-border-color: transparent;");
        searchBtn.setPrefSize(40, 40);
        searchBtn.setMinSize(40, 40);
        searchBtn.setMaxSize(40, 40);
        searchBtn.setOnAction(e -> showSearchMessagePanel());

        Button toggleSidebarBtn = new Button();
        toggleSidebarBtn.setStyle(
                "-fx-background-color: transparent; -fx-cursor: hand; -fx-padding: 0; -fx-border-color: transparent;");
        toggleSidebarBtn.setPrefSize(40, 40);
        toggleSidebarBtn.setMinSize(40, 40);
        toggleSidebarBtn.setMaxSize(40, 40);
        updateSidebarToggleIcon(toggleSidebarBtn);
        toggleSidebarBtn.setOnAction(e -> {
            toggleRightSidebar();
            updateSidebarToggleIcon(toggleSidebarBtn);
        });

        Button[] buttons = { callBtn, videoBtn, searchBtn, toggleSidebarBtn };
        for (Button btn : buttons) {
            btn.setStyle(
                    "-fx-background-color: transparent; -fx-font-size: 18; -fx-cursor: hand; -fx-padding: 0; -fx-border-color: transparent;");
            btn.setPrefSize(40, 40);
            btn.setMinSize(40, 40);
            btn.setMaxSize(40, 40);
        }
        chatHeader.getChildren().addAll(chatHeaderAvatar, chatInfo, headerSpacer, callBtn, videoBtn, searchBtn,
                toggleSidebarBtn);
        return chatHeader;
    }

    private HBox createInputBox() {
        HBox inputBox = new HBox(8);
        inputBox.setPadding(new Insets(6, 18, 6, 18));
        inputBox.setAlignment(Pos.CENTER);
        inputBox.setStyle("-fx-background-color: #fff; -fx-border-color: #e6e6e6; -fx-border-width: 1 0 0 0;");
        inputBox.setPrefHeight(56);
        TextField inputField = new TextField();
        inputField.setPromptText("Nhập tin nhắn...");
        HBox.setHgrow(inputField, Priority.ALWAYS);
        inputField.setPrefHeight(44);
        inputField.setFont(Font.font(15));
        Button emojiBtn = new Button();
        emojiBtn.setGraphic(new FontIcon(FontAwesomeSolid.SMILE));
        emojiBtn.setPrefSize(44, 44);
        emojiBtn.setStyle("-fx-font-size: 20; -fx-background-radius: 22; -fx-background-color: transparent;");

        emojiBtn.setOnAction(e -> {
            Popup emojiPopup = new Popup();

            VBox popupContainer = new VBox();
            popupContainer.setStyle(
                    "-fx-background-color: white; " +
                            "-fx-border-color: #cccccc; " +
                            "-fx-border-width: 1; " +
                            "-fx-background-radius: 12; " +
                            "-fx-border-radius: 12; " +
                            "-fx-padding: 16;");

            FlowPane emojiPane = new FlowPane();
            emojiPane.setHgap(12);
            emojiPane.setVgap(12);
            emojiPane.setPrefWrapLength(300);
            emojiPane.setStyle("-fx-background-color: transparent;");

            String[] faIcons = {
                    "SMILE", "GRIN", "LAUGH", "SAD_TEAR", "ANGRY", "KISS_WINK_HEART", "SURPRISE", "TIRED",
                    "MEH", "FROWN", "FLUSHED", "DIZZY", "GRIMACE", "GRIN_HEARTS", "GRIN_STARS", "GRIN_TONGUE"
            };
            for (String iconName : faIcons) {
                org.kordamp.ikonli.javafx.FontIcon icon = new org.kordamp.ikonli.javafx.FontIcon(
                        org.kordamp.ikonli.fontawesome5.FontAwesomeSolid.valueOf(iconName));
                icon.setIconSize(28);
                icon.setIconColor(javafx.scene.paint.Color.web("#1976d2"));
                Button btn = new Button();
                btn.setGraphic(icon);
                btn.setStyle("-fx-background-color: white; -fx-cursor: hand; border-radius: 8px;");
                btn.setMinSize(44, 44);
                btn.setMaxSize(44, 44);
                btn.setPrefSize(44, 44);
                btn.setAlignment(Pos.CENTER);
                btn.setOnAction(ev -> {
                    int pos = inputField.getCaretPosition();
                    String old = inputField.getText();
                    inputField.setText(old.substring(0, pos) + ":" + iconName.toLowerCase() + ":" + old.substring(pos));
                    inputField.positionCaret(pos + iconName.length() + 2);
                    emojiPopup.hide();
                });
                emojiPane.getChildren().add(btn);
            }

            popupContainer.getChildren().add(emojiPane);
            emojiPopup.getContent().add(popupContainer);

            javafx.geometry.Bounds bounds = emojiBtn.localToScreen(emojiBtn.getBoundsInLocal());
            emojiPopup.show(emojiBtn, bounds.getMinX(), bounds.getMinY() - 300);
        });

        Button imageBtn = new Button();
        imageBtn.setGraphic(new FontIcon(FontAwesomeSolid.IMAGE));
        imageBtn.setPrefSize(44, 44);
        imageBtn.setStyle("-fx-font-size: 20; -fx-background-radius: 22; -fx-background-color: transparent;");
        Button fileBtn = new Button();
        fileBtn.setGraphic(new FontIcon(FontAwesomeSolid.PAPERCLIP));
        fileBtn.setPrefSize(44, 44);
        fileBtn.setStyle("-fx-font-size: 20; -fx-background-radius: 22; -fx-background-color: transparent;");
        Button sendBtn = new Button();
        FontIcon sendIcon = new FontIcon(FontAwesomeSolid.PAPER_PLANE);
        sendIcon.setIconColor(Color.WHITE);
        sendBtn.setGraphic(sendIcon);
        sendBtn.setPrefSize(44, 44);
        sendBtn.setStyle("-fx-font-size: 20; -fx-background-radius: 22; -fx-background-color: #1976d2;");
        Runnable sendAction = () -> {
            String text = inputField.getText().trim();
            if (text.isEmpty() || currentChatFriend == null)
                return;
            if (chatConnection != null) {
                chatConnection.sendTextMessage(currentChatFriend.getUsername(), text);
            }
            // Chỉ hiển thị lên giao diện, KHÔNG lưu vào database ở phía gửi
            try {
                Query<User> qMe = null;
                User me = null;
                try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                    qMe = session.createQuery("FROM User WHERE username = :username", User.class);
                    qMe.setParameter("username", username);
                    me = qMe.uniqueResult();
                }
                if (me != null) {
                    HBox messageBubble = createMessageBubble(text, true, me);
                    messageAreaRef.getChildren().add(messageBubble);
                    if (messageAreaScrollRef != null) {
                        Platform.runLater(() -> messageAreaScrollRef.setVvalue(1.0));
                    }
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            inputField.clear();
            // Không refresh toàn bộ danh sách bạn bè, chỉ cập nhật badge nếu cần
        };
        fileBtn.setOnAction(e -> {
            if (currentChatFriend == null)
                return;
            javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
            fileChooser.setTitle("Chọn file để gửi");
            java.io.File selectedFile = fileChooser.showOpenDialog(null);
            if (selectedFile != null && chatConnection != null) {
                try {
                    byte[] fileBytes = java.nio.file.Files.readAllBytes(selectedFile.toPath());
                    String base64 = java.util.Base64.getEncoder().encodeToString(fileBytes);
                    chatConnection.sendFileMessage(currentChatFriend.getUsername(), selectedFile.getAbsolutePath(),
                            selectedFile.getName());
                    displayFileMessage(base64, selectedFile.getName(), true);
                    // KHÔNG lưu vào DB local ở phía gửi
                    // Luôn cập nhật sidebar phải sau khi gửi file
                    updateFileList();
                    root.setRight(createRightSidebar());
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });
        imageBtn.setOnAction(e -> {
            if (currentChatFriend == null)
                return;
            javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
            fileChooser.setTitle("Chọn ảnh để gửi");
            fileChooser.getExtensionFilters().addAll(
                    new javafx.stage.FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            java.io.File selectedFile = fileChooser.showOpenDialog(null);
            if (selectedFile != null && chatConnection != null) {
                try {
                    byte[] fileBytes = java.nio.file.Files.readAllBytes(selectedFile.toPath());
                    String base64 = java.util.Base64.getEncoder().encodeToString(fileBytes);
                    chatConnection.sendImageMessage(currentChatFriend.getUsername(), selectedFile.getAbsolutePath(),
                            selectedFile.getName());
                    displayImageMessage(base64, selectedFile.getName(), true);
                    // KHÔNG lưu vào DB local ở phía gửi
                    // Cập nhật sidebar right tạm thời
                    updateMediaImages();
                    if (isRightSidebarVisible && rightSidebarRef != null) {
                        root.setRight(createRightSidebar());
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });
        sendBtn.setOnAction(e -> sendAction.run());
        inputField.setOnAction(e -> sendAction.run());

        // Thêm nút xóa lịch sử trò chuyện vào giữa TextField và nút gửi
        Button deleteHistoryBtn = new Button();
        FontIcon trashIcon = new FontIcon(FontAwesomeSolid.TRASH);
        trashIcon.setIconColor(javafx.scene.paint.Color.web("#e53935"));
        deleteHistoryBtn.setGraphic(trashIcon);
        deleteHistoryBtn.setPrefSize(44, 44);
        deleteHistoryBtn.setStyle(
                "-fx-font-size: 20; -fx-background-radius: 22; -fx-background-color: transparent; -fx-cursor: hand;");
        deleteHistoryBtn.setOnAction(e -> onDeleteHistoryClicked());

        inputBox.getChildren().addAll(emojiBtn, imageBtn, fileBtn, inputField, deleteHistoryBtn, sendBtn);
        return inputBox;
    }

    private void displayRealTimeMessage(String type, String from, String content, String fileName) {
        if (from.equals(username)) {
            return;
        }
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                // Kiểm tra nếu tin nhắn này đã hiển thị cuối cùng thì không thêm nữa

                boolean isDuplicateUI = false;
                if (messageAreaRef != null && messageAreaRef.getChildren().size() > 0) {
                    javafx.scene.Node lastNode = messageAreaRef.getChildren()
                            .get(messageAreaRef.getChildren().size() - 1);
                    if (lastNode instanceof HBox) {
                        HBox lastBubble = (HBox) lastNode;
                        for (javafx.scene.Node child : lastBubble.getChildren()) {
                            if (child instanceof Label) {
                                String lastText = ((Label) child).getText();
                                if (lastText != null && lastText.equals(content)) {
                                    isDuplicateUI = true;
                                    break;
                                }
                            }
                        }
                    }
                }
                if (isDuplicateUI) {
                    return;
                }
                boolean isDuplicateDB = false;
                Long senderId = null;
                Long receiverId = null;
                if (currentChatFriend != null) {
                    // from là username của người gửi
                    if (from.equals(me.getUsername())) {
                        senderId = me.getId();
                        receiverId = currentChatFriend.getId();
                    } else {
                        senderId = currentChatFriend.getId();
                        receiverId = me.getId();
                    }
                    Query<Message> qMsg = session.createQuery(
                            "FROM Message WHERE senderId = :senderId AND receiverId = :receiverId AND content = :content AND (:fileName IS NULL OR fileName = :fileName)",
                            Message.class);
                    qMsg.setParameter("senderId", senderId);
                    qMsg.setParameter("receiverId", receiverId);
                    qMsg.setParameter("content", content);
                    qMsg.setParameter("fileName", fileName == null ? "" : fileName);
                    java.util.List<Message> existMsgs = qMsg.list();
                    if (existMsgs != null && !existMsgs.isEmpty()) {
                        isDuplicateDB = true;
                    }
                }
                if ("text".equals(type)) {
                    HBox messageBubble = createMessageBubble(content, false, currentChatFriend);
                    messageAreaRef.getChildren().add(messageBubble);
                    if (messageAreaScrollRef != null) {
                        Platform.runLater(() -> messageAreaScrollRef.setVvalue(1.0));
                    }
                    // Chỉ lưu vào DB nếu chưa có
                    if (!isDuplicateDB) {
                        org.hibernate.Transaction tx = session.beginTransaction();
                        Message msg = new Message(senderId, receiverId, content, fileName);
                        // Đánh dấu đã đọc ngay lập tức nếu đang chat với người gửi
                        if (currentChatFriend != null && from.equals(currentChatFriend.getUsername())) {
                            msg.setRead(true);
                        }
                        session.save(msg);
                        tx.commit();
                    }

                    // Đánh dấu tin nhắn đã đọc nếu đang chat với người gửi
                    if (currentChatFriend != null && from.equals(currentChatFriend.getUsername())) {
                        markMessagesAsRead(currentChatFriend.getId());
                        // Cập nhật badge ngay lập tức
                        updateBadgeForFriend(currentChatFriend.getId());
                    }
                } else if ("image".equals(type)) {
                    displayImageMessage(content, fileName, false);
                    // Cập nhật sidebar right khi nhận ảnh
                    updateMediaImages();
                    if (isRightSidebarVisible && rightSidebarRef != null) {
                        root.setRight(createRightSidebar());
                    }

                    // Đánh dấu tin nhắn đã đọc nếu đang chat với người gửi
                    if (currentChatFriend != null && from.equals(currentChatFriend.getUsername())) {
                        markMessagesAsRead(currentChatFriend.getId());
                        // Cập nhật badge ngay lập tức
                        updateBadgeForFriend(currentChatFriend.getId());
                    }
                } else if ("file".equals(type)) {
                    displayFileMessage(content, fileName, false);
                    // Cập nhật sidebar right khi nhận file
                    updateFileList();
                    if (isRightSidebarVisible && rightSidebarRef != null) {
                        root.setRight(createRightSidebar());
                    }

                    // Đánh dấu tin nhắn đã đọc nếu đang chat với người gửi
                    if (currentChatFriend != null && from.equals(currentChatFriend.getUsername())) {
                        markMessagesAsRead(currentChatFriend.getId());
                        // Cập nhật badge ngay lập tức
                        updateBadgeForFriend(currentChatFriend.getId());
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void updateLastMessage(String from, String content) {
        if (chatListBox == null || from == null || from.isEmpty())
            return;
        Long friendId = null;
        // Lấy friendId từ username (from)
        try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
            org.hibernate.query.Query<User> qUser = session.createQuery("FROM User WHERE username = :username",
                    User.class);
            qUser.setParameter("username", from);
            User friendUser = qUser.uniqueResult();
            if (friendUser != null) {
                friendId = friendUser.getId();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        if (friendId == null)
            return;
        // Tìm đúng HBox trong chatListBox
        for (javafx.scene.Node node : chatListBox.getChildren()) {
            if (node instanceof HBox) {
                HBox friendItem = (HBox) node;
                Object data = friendItem.getUserData();
                if (data != null && data instanceof Long && ((Long) data).equals(friendId)) {
                    // Tìm VBox info (chứa lastMsg label)
                    for (javafx.scene.Node child : friendItem.getChildren()) {
                        if (child instanceof VBox) {
                            VBox info = (VBox) child;
                            // info có 2 label: name, lastMsg
                            if (info.getChildren().size() >= 2 && info.getChildren().get(1) instanceof Label) {
                                Label lastMsg = (Label) info.getChildren().get(1);
                                lastMsg.setText(getLastMessage(friendId));
                            }
                        }
                        // Tìm VBox rightSection (chứa time label)
                        if (child instanceof VBox) {
                            VBox rightSection = (VBox) child;
                            for (javafx.scene.Node rightChild : rightSection.getChildren()) {
                                if (rightChild instanceof Label) {
                                    Label timeLabel = (Label) rightChild;
                                    // timeLabel là label đầu tiên trong rightSection
                                    if (rightSection.getChildren().indexOf(timeLabel) == 0) {
                                        timeLabel.setText(getLastMessageTime(friendId));
                                    }
                                }
                            }
                        }
                    }
                    break;
                }
            }
        }
    }

    private void displayImageMessage(String content, String fileName, boolean isMe) {
        try {
            // content là base64, fileName là tên file ảnh
            byte[] imageBytes = java.util.Base64.getDecoder().decode(content);
            javafx.scene.image.Image img = new javafx.scene.image.Image(new java.io.ByteArrayInputStream(imageBytes));
            if (img.isError() || img.getWidth() <= 0) {
                throw new Exception("Ảnh lỗi hoặc base64 không hợp lệ");
            }
            ImageView imageView = new ImageView(img);
            imageView.setFitWidth(180);
            imageView.setPreserveRatio(true);
            imageView.setSmooth(true);
            imageView.setCache(true);
            imageView.setStyle("-fx-cursor: hand;");
            // Preview lớn khi click
            imageView.setOnMouseClicked(ev -> {
                Stage imgStage = new Stage();
                ImageView bigImg = new ImageView(img);
                bigImg.setPreserveRatio(true);
                bigImg.setFitWidth(600);
                bigImg.setFitHeight(600);
                StackPane pane = new StackPane(bigImg);
                pane.setStyle("-fx-background-color: black;");
                Scene scene = new Scene(pane, 600, 600);
                imgStage.setScene(scene);
                imgStage.setTitle(fileName);
                imgStage.show();
            });
            HBox bubble = new HBox(10);
            bubble.setAlignment(isMe ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            bubble.setPadding(new Insets(2, 0, 2, 0));
            // Nút tải về ảnh
            Button downloadBtn = new Button("Tải về");
            downloadBtn.setStyle("-fx-background-radius: 8; -fx-background-color: #e6f0fa; -fx-cursor: hand;");
            downloadBtn.setOnAction(e -> {
                FileChooser fileChooser = new FileChooser();
                fileChooser.setTitle("Lưu ảnh");
                fileChooser.setInitialFileName(fileName);
                File saveFile = fileChooser.showSaveDialog(null);
                if (saveFile != null) {
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(saveFile)) {
                        fos.write(imageBytes);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            });
            bubble.getChildren().addAll(imageView, downloadBtn);
            messageAreaRef.getChildren().add(bubble);
            if (messageAreaScrollRef != null) {
                Platform.runLater(() -> messageAreaScrollRef.setVvalue(1.0));
            }

        } catch (Exception ex) {
            // Nếu lỗi, hiển thị placeholder
            HBox bubble = new HBox();
            bubble.setAlignment(isMe ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            bubble.setPadding(new Insets(2, 0, 2, 0));
            Label errorLabel = new Label("Không thể xem trước ảnh");
            errorLabel.setStyle(
                    "-fx-background-color: #ffe0e0; -fx-text-fill: #d32f2f; -fx-padding: 8 14 8 14; -fx-background-radius: 12;");
            bubble.getChildren().add(errorLabel);
            messageAreaRef.getChildren().add(bubble);
        }
    }

    private void displayFileMessage(String content, String fileName, boolean isMe) {
        try {
            // content là base64, fileName là tên file
            HBox bubble = new HBox(10);
            bubble.setAlignment(isMe ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            bubble.setPadding(new Insets(2, 0, 2, 0));
            // Icon file
            FontIcon fileIcon = new FontIcon(org.kordamp.ikonli.fontawesome5.FontAwesomeSolid.FILE_ALT);
            fileIcon.setIconSize(24);
            fileIcon.setIconColor(javafx.scene.paint.Color.web("#1976d2"));
            // Tên file
            Label fileNameLb = new Label(fileName);
            fileNameLb.setFont(Font.font("Arial", FontWeight.BOLD, 13));
            // Nút tải về
            Button downloadBtn = new Button("Tải về");
            downloadBtn.setStyle("-fx-background-radius: 8; -fx-background-color: #e6f0fa; -fx-cursor: hand;");
            downloadBtn.setOnAction(e -> {
                FileChooser fileChooser = new FileChooser();
                fileChooser.setTitle("Lưu file");
                fileChooser.setInitialFileName(fileName);
                File saveFile = fileChooser.showSaveDialog(null);
                if (saveFile != null) {
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(saveFile)) {
                        byte[] fileBytes = java.util.Base64.getDecoder().decode(content);
                        fos.write(fileBytes);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            });
            bubble.getChildren().addAll(fileIcon, fileNameLb, downloadBtn);
            messageAreaRef.getChildren().add(bubble);
            if (messageAreaScrollRef != null) {
                Platform.runLater(() -> messageAreaScrollRef.setVvalue(1.0));
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void toggleRightSidebar() {
        if (isRightSidebarVisible) {
            root.setRight(null);
            isRightSidebarVisible = false;
        } else {
            root.setRight(rightSidebarRef);
            isRightSidebarVisible = true;
        }
    }

    private void updateSidebarToggleIcon(Button btn) {
        if (isRightSidebarVisible) {
            btn.setGraphic(new FontIcon(FontAwesomeSolid.COLUMNS));
        } else {
            btn.setGraphic(new FontIcon(FontAwesomeSolid.WINDOW_MAXIMIZE));
        }
    }

    private void updateMediaImages() {
        if (mediaGridRef == null) {
            System.out.println("DEBUG: mediaGridRef is null");
            return;
        }
        if (currentChatFriend == null) {
            System.out.println("DEBUG: currentChatFriend is null");
            return;
        }
        System.out.println("DEBUG: Updating media images for friend: " + currentChatFriend.getName());
        List<ImageView> tempList = new ArrayList<>();
        try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
            org.hibernate.query.Query<User> qMe = session.createQuery("FROM User WHERE username = :username",
                    User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                org.hibernate.query.Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE ((senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1)) AND fileName IS NOT NULL ORDER BY timestamp DESC",
                        Message.class);
                qMsg.setParameter("uid1", me.getId());
                qMsg.setParameter("uid2", currentChatFriend.getId());
                java.util.List<Message> messages = qMsg.list();
                System.out.println("DEBUG: Found " + messages.size() + " messages with files");
                int count = 0;
                for (Message msg : messages) {
                    String fileName = msg.getFileName();
                    if (fileName != null && !fileName.isEmpty()) {
                        String lower = fileName.toLowerCase();
                        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                                || lower.endsWith(".gif")) {
                            System.out.println("DEBUG: Processing image file: " + fileName);
                            try {
                                byte[] imageBytes = java.util.Base64.getDecoder().decode(msg.getContent());
                                javafx.scene.image.Image img = new javafx.scene.image.Image(
                                        new java.io.ByteArrayInputStream(imageBytes), 48, 48, true, true);
                                ImageView imgView = new ImageView(img);
                                imgView.setFitWidth(48);
                                imgView.setFitHeight(48);
                                imgView.setStyle("-fx-background-radius: 8; -fx-cursor: hand;");
                                imgView.setOnMouseClicked(ev -> {
                                    // Preview lớn
                                    Stage imgStage = new Stage();
                                    ImageView bigImg = new ImageView(img);
                                    bigImg.setPreserveRatio(true);
                                    bigImg.setFitWidth(600);
                                    bigImg.setFitHeight(600);
                                    StackPane pane = new StackPane(bigImg);
                                    pane.setStyle("-fx-background-color: black;");
                                    Scene scene = new Scene(pane, 600, 600);
                                    imgStage.setScene(scene);
                                    imgStage.setTitle(fileName);
                                    imgStage.show();
                                });
                                tempList.add(imgView);
                                count++;
                                System.out.println("DEBUG: Added image " + count + ": " + fileName);
                                if (count >= 10)
                                    break;
                            } catch (Exception ex) {
                                System.out
                                        .println("DEBUG: Error processing image " + fileName + ": " + ex.getMessage());
                                // ignore lỗi ảnh
                            }
                        }
                    }
                }
                System.out.println("DEBUG: Total images added: " + tempList.size());
            }
        } catch (Exception ex) {
            System.out.println("DEBUG: Error in updateMediaImages: " + ex.getMessage());
            ex.printStackTrace();
        }
        mediaGridRef.getChildren().clear();
        if (tempList.isEmpty()) {
            // Thêm placeholder khi không có ảnh
            Label noImageLabel = new Label("Chưa có ảnh/video nào");
            noImageLabel.setFont(Font.font("Arial", 12));
            noImageLabel.setTextFill(Color.GRAY);
            noImageLabel.setAlignment(Pos.CENTER);
            mediaGridRef.add(noImageLabel, 0, 0);
            System.out.println("DEBUG: Added placeholder label - no images found");
        } else {
            for (int i = 0; i < tempList.size(); i++) {
                int row = i / 5; // 5 ảnh mỗi hàng
                int col = i % 5;
                mediaGridRef.add(tempList.get(i), col, row);
            }
        }
        System.out.println("DEBUG: Updated mediaGridRef with " + mediaGridRef.getChildren().size() + " children");
    }

    private void updateFileList() {
        fileMessages.clear();
        if (currentChatFriend == null)
            return;
        try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
            org.hibernate.query.Query<User> qMe = session.createQuery("FROM User WHERE username = :username",
                    User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                org.hibernate.query.Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE ((senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1)) AND fileName IS NOT NULL ORDER BY timestamp DESC",
                        Message.class);
                qMsg.setParameter("uid1", me.getId());
                qMsg.setParameter("uid2", currentChatFriend.getId());
                java.util.List<Message> messages = qMsg.list();
                for (Message msg : messages) {
                    String fileName = msg.getFileName();
                    if (fileName != null && !fileName.isEmpty()) {
                        String lower = fileName.toLowerCase();
                        if (!(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                                || lower.endsWith(".gif"))) {
                            fileMessages.add(msg);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void showAllFilesPopup() {
        javafx.stage.Stage popup = new javafx.stage.Stage();
        popup.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        popup.initStyle(javafx.stage.StageStyle.UTILITY);
        popup.setTitle("Tất cả file đã gửi/nhận");
        VBox root = new VBox(10);
        root.setPadding(new Insets(18));
        root.setStyle("-fx-background-color: #fff;");
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        for (Message msg : fileMessages) {
            HBox fileRow = new HBox(8);
            fileRow.setAlignment(Pos.CENTER_LEFT);
            String fileName = msg.getFileName();
            FontIcon fileIcon = new FontIcon(FontAwesomeSolid.FILE_ALT);
            fileIcon.setIconColor(Color.web("#1976d2"));
            fileIcon.setIconSize(18);
            Label fileNameLb = new Label(fileName);
            fileNameLb.setFont(Font.font("Arial", 12));
            Label fileDate = new Label(sdf.format(msg.getTimestamp()));
            fileDate.setFont(Font.font("Arial", 11));
            fileDate.setTextFill(Color.GRAY);
            Button downloadBtn = new Button("Tải về");
            downloadBtn.setStyle("-fx-background-radius: 8; -fx-background-color: #e6f0fa; -fx-cursor: hand;");
            downloadBtn.setOnAction(e -> {
                javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
                fileChooser.setTitle("Lưu file");
                fileChooser.setInitialFileName(fileName);
                java.io.File saveFile = fileChooser.showSaveDialog(primaryStageRef);
                if (saveFile != null) {
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(saveFile)) {
                        byte[] fileBytes = java.util.Base64.getDecoder().decode(msg.getContent());
                        fos.write(fileBytes);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            });
            fileRow.getChildren().addAll(fileIcon, fileNameLb, fileDate, downloadBtn);
            root.getChildren().add(fileRow);
        }
        javafx.scene.Scene scene = new javafx.scene.Scene(root, 480, 480);
        popup.setScene(scene);
        popup.show();
    }

    private void onDeleteHistoryClicked() {
        if (currentChatFriend == null)
            return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Bạn có chắc muốn xóa toàn bộ lịch sử trò chuyện với " + currentChatFriend.getName() + "?",
                ButtonType.YES, ButtonType.NO);
        confirm.setTitle("Xác nhận xóa lịch sử");
        confirm.showAndWait().ifPresent(result -> {
            if (result == ButtonType.YES) {
                try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
                    org.hibernate.Transaction tx = session.beginTransaction();
                    org.hibernate.query.Query<User> qMe = session.createQuery("FROM User WHERE username = :username",
                            User.class);
                    qMe.setParameter("username", username);
                    User me = qMe.uniqueResult();
                    if (me != null) {
                        org.hibernate.query.Query deleteMsg = session.createQuery(
                                "DELETE FROM Message WHERE (senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1)");
                        deleteMsg.setParameter("uid1", me.getId());
                        deleteMsg.setParameter("uid2", currentChatFriend.getId());
                        deleteMsg.executeUpdate();
                    }
                    tx.commit();
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
                // Làm mới giao diện chat và sidebar
                if (messageAreaRef != null)
                    messageAreaRef.getChildren().clear();
                updateMediaImages();
                updateFileList();
                root.setRight(createRightSidebar());
                refreshFriendsList();
            }
        });
    }

    private void updateBadgeForFriend(Long friendId) {
        if (chatListBox != null) {
            for (Node node : chatListBox.getChildren()) {
                if (node instanceof HBox) {
                    HBox friendItem = (HBox) node;
                    Object data = friendItem.getUserData();
                    if (data != null && data instanceof Long && ((Long) data).equals(friendId)) {
                        // Tìm badge trong friendItem và cập nhật
                        for (Node child : friendItem.getChildren()) {
                            if (child instanceof VBox) {
                                VBox rightSection = (VBox) child;
                                for (Node badgeNode : rightSection.getChildren()) {
                                    if (badgeNode instanceof Label && "badge".equals(badgeNode.getUserData())) {
                                        Label badge = (Label) badgeNode;
                                        int unreadCount = getUnreadMessageCount(friendId);
                                        badge.setText(String.valueOf(unreadCount));
                                        badge.setVisible(unreadCount > 0);
                                        return;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void showAllImagesPopup() {
        Stage popup = new Stage();
        popup.initModality(Modality.APPLICATION_MODAL);
        popup.setTitle("Tất cả ảnh/video đã gửi/nhận");
        ScrollPane scroll = new ScrollPane();
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int col = 0, row = 0;
        try (org.hibernate.Session session = com.example.util.HibernateUtil.getSessionFactory().openSession()) {
            org.hibernate.query.Query<User> qMe = session.createQuery("FROM User WHERE username = :username",
                    User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                org.hibernate.query.Query<Message> qMsg = session.createQuery(
                        "FROM Message WHERE ((senderId = :uid1 AND receiverId = :uid2) OR (senderId = :uid2 AND receiverId = :uid1)) AND fileName IS NOT NULL ORDER BY timestamp DESC",
                        Message.class);
                qMsg.setParameter("uid1", me.getId());
                qMsg.setParameter("uid2", currentChatFriend.getId());
                java.util.List<Message> messages = qMsg.list();
                for (Message msg : messages) {
                    String fileName = msg.getFileName();
                    if (fileName != null && !fileName.isEmpty()) {
                        String lower = fileName.toLowerCase();
                        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                                || lower.endsWith(".gif")) {
                            try {
                                byte[] imageBytes = java.util.Base64.getDecoder().decode(msg.getContent());
                                javafx.scene.image.Image img = new javafx.scene.image.Image(
                                        new java.io.ByteArrayInputStream(imageBytes), 120, 120, true, true);
                                ImageView imgView = new ImageView(img);
                                imgView.setFitWidth(120);
                                imgView.setFitHeight(120);
                                imgView.setStyle("-fx-background-radius: 8; -fx-cursor: hand;");
                                grid.add(imgView, col, row);
                                col++;
                                if (col >= 4) {
                                    col = 0;
                                    row++;
                                }
                            } catch (Exception ex) {
                            }
                        }
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        scroll.setContent(grid);
        Scene scene = new Scene(scroll, 600, 400);
        popup.setScene(scene);
        popup.show();
    }

    // Thêm phương thức showAlert
    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // Thêm phương thức initiateCall
    private void initiateCall(boolean isVideoCall) {
        if (currentChatFriend == null || chatConnection == null) {
            return;
        }

        isInCall = true;
        currentCallHistory = null; // Không lưu lịch sử khi bắt đầu gọi

        // Gửi yêu cầu cuộc gọi
        chatConnection.sendCallRequest(currentChatFriend.getUsername(), isVideoCall);

        // Hiển thị cửa sổ cuộc gọi (cuộc gọi đi)
        currentCallWindow = new CallWindow(currentChatFriend, null, isVideoCall, false, action -> {
            switch (action) {
                case END:
                    if (chatConnection != null) {
                        chatConnection.sendCallEnd(currentChatFriend.getUsername());
                    }
                    isInCall = false;
                    // Lưu lịch sử cuộc gọi khi kết thúc
                    if (currentCallHistory == null) {
                        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
                            qMe.setParameter("username", username);
                            User me = qMe.uniqueResult();
                            if (me != null && currentChatFriend != null) {
                                currentCallHistory = new CallHistory(me.getId(), currentChatFriend.getId(),
                                        new java.util.Date(),
                                        isVideoCall ? "video" : "voice", "ended");
                                currentCallHistory.setEndTime(new java.util.Date());
                                session.beginTransaction();
                                session.save(currentCallHistory);
                                session.getTransaction().commit();
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                    } else {
                        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                            session.beginTransaction();
                            currentCallHistory.setEndTime(new java.util.Date());
                            currentCallHistory.setStatus("ended");
                            session.update(currentCallHistory);
                            session.getTransaction().commit();
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                        currentCallHistory = null;
                    }
                    currentCallWindow = null;
                    break;
                case MUTE:
                    // Xử lý tắt tiếng
                    break;
                case UNMUTE:
                    // Xử lý bật tiếng
                    break;
                case VIDEO_ON:
                    // Xử lý bật camera
                    break;
                case VIDEO_OFF:
                    // Xử lý tắt camera
                    break;
            }
        });

        currentCallWindow.show(primaryStageRef);
    }

    // xử lý cuộc gọi đến
    private void handleIncomingCall(String from, boolean isVideoCall) {
        if (isInCall) {
            // Đang trong cuộc gọi khác, từ chối
            if (chatConnection != null) {
                chatConnection.sendCallResponse(from, "call_busy", isVideoCall);
            }
            return;
        }

        // Tìm thông tin người gọi
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> query = session.createQuery("FROM User WHERE username = :username", User.class);
            query.setParameter("username", from);
            User caller = query.uniqueResult();

            if (caller != null) {
                isInCall = true;

                // Lưu lịch sử cuộc gọi (bắt đầu)
                currentCallHistory = new CallHistory(caller.getId(), currentChatFriend.getId(), new java.util.Date(),
                        isVideoCall ? "video" : "voice", "incoming");
                session.beginTransaction();
                session.save(currentCallHistory);
                session.getTransaction().commit();

                // Hiển thị cửa sổ cuộc gọi (cuộc gọi đến)
                currentCallWindow = new CallWindow(caller, null, isVideoCall, true, action -> {
                    switch (action) {
                        case ACCEPT:
                            if (chatConnection != null) {
                                chatConnection.sendCallResponse(from, "call_accepted", isVideoCall);
                            }
                            currentCallWindow.startCall();
                            // Cập nhật lịch sử cuộc gọi (accepted)
                            if (currentCallHistory != null) {
                                try (Session session2 = HibernateUtil.getSessionFactory().openSession()) {
                                    session2.beginTransaction();
                                    currentCallHistory.setStatus("accepted");
                                    session2.update(currentCallHistory);
                                    session2.getTransaction().commit();
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                }
                            }
                            // Tạo bản ghi CallHistory cho phía người nhận nếu chưa có
                            try (Session session2 = HibernateUtil.getSessionFactory().openSession()) {
                                Query<User> qMe = session2.createQuery("FROM User WHERE username = :username",
                                        User.class);
                                qMe.setParameter("username", username);
                                User me = qMe.uniqueResult();
                                Query<User> qCaller = session2.createQuery("FROM User WHERE username = :username",
                                        User.class);
                                qCaller.setParameter("username", from);
                                User callerUser = qCaller.uniqueResult();
                                if (me != null && callerUser != null) {
                                    Query<CallHistory> q = session2.createQuery(
                                            "FROM CallHistory WHERE callerId = :callerId AND receiverId = :receiverId AND startTime = :startTime",
                                            CallHistory.class);
                                    q.setParameter("callerId", callerUser.getId());
                                    q.setParameter("receiverId", me.getId());
                                    q.setParameter("startTime", currentCallHistory.getStartTime());
                                    if (q.list().isEmpty()) {
                                        CallHistory receiverHistory = new CallHistory(callerUser.getId(), me.getId(),
                                                currentCallHistory.getStartTime(), isVideoCall ? "video" : "voice",
                                                "accepted");
                                        receiverHistory.setEndTime(currentCallHistory.getEndTime());
                                        session2.beginTransaction();
                                        session2.save(receiverHistory);
                                        session2.getTransaction().commit();
                                    }
                                }
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                            break;
                        case REJECT:
                            if (chatConnection != null) {
                                chatConnection.sendCallResponse(from, "call_rejected", isVideoCall);
                            }
                            isInCall = false;
                            // Cập nhật lịch sử cuộc gọi (rejected)
                            if (currentCallHistory != null) {
                                try (Session session2 = HibernateUtil.getSessionFactory().openSession()) {
                                    session2.beginTransaction();
                                    currentCallHistory.setEndTime(new java.util.Date());
                                    currentCallHistory.setStatus("rejected");
                                    session2.update(currentCallHistory);
                                    session2.getTransaction().commit();
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                }
                                currentCallHistory = null;
                            }
                            // Tạo bản ghi CallHistory cho phía người nhận nếu chưa có
                            try (Session session2 = HibernateUtil.getSessionFactory().openSession()) {
                                Query<User> qMe = session2.createQuery("FROM User WHERE username = :username",
                                        User.class);
                                qMe.setParameter("username", username);
                                User me = qMe.uniqueResult();
                                Query<User> qCaller = session2.createQuery("FROM User WHERE username = :username",
                                        User.class);
                                qCaller.setParameter("username", from);
                                User callerUser = qCaller.uniqueResult();
                                if (me != null && callerUser != null) {
                                    Query<CallHistory> q = session2.createQuery(
                                            "FROM CallHistory WHERE callerId = :callerId AND receiverId = :receiverId AND startTime = :startTime",
                                            CallHistory.class);
                                    q.setParameter("callerId", callerUser.getId());
                                    q.setParameter("receiverId", me.getId());
                                    q.setParameter("startTime",
                                            currentCallHistory != null ? currentCallHistory.getStartTime()
                                                    : new java.util.Date());
                                    if (q.list().isEmpty()) {
                                        CallHistory receiverHistory = new CallHistory(callerUser.getId(), me.getId(),
                                                currentCallHistory != null ? currentCallHistory.getStartTime()
                                                        : new java.util.Date(),
                                                isVideoCall ? "video" : "voice", "rejected");
                                        receiverHistory.setEndTime(new java.util.Date());
                                        session2.beginTransaction();
                                        session2.save(receiverHistory);
                                        session2.getTransaction().commit();
                                    }
                                }
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                            currentCallWindow = null;
                            break;
                        case END:
                            if (chatConnection != null) {
                                chatConnection.sendCallEnd(from);
                            }
                            isInCall = false;
                            // Cập nhật lịch sử cuộc gọi (ended)
                            if (currentCallHistory != null) {
                                try (Session session2 = HibernateUtil.getSessionFactory().openSession()) {
                                    session2.beginTransaction();
                                    currentCallHistory.setEndTime(new java.util.Date());
                                    currentCallHistory.setStatus("ended");
                                    session2.update(currentCallHistory);
                                    session2.getTransaction().commit();
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                }
                                currentCallHistory = null;
                            }
                            currentCallWindow = null;
                            break;
                    }
                });

                currentCallWindow.show(primaryStageRef);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showCallHistoryPopup() {
        Stage popup = new Stage();
        popup.initModality(Modality.APPLICATION_MODAL);
        popup.setTitle("Lịch sử cuộc gọi");
        VBox root = new VBox(10);
        root.setPadding(new Insets(20));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color: #f8f8f8;");
        Label title = new Label("Lịch sử cuộc gọi");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        root.getChildren().add(title);
        ListView<String> listView = new ListView<>();
        listView.setPrefHeight(400);
        // Lấy lịch sử cuộc gọi từ DB
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> qMe = session.createQuery("FROM User WHERE username = :username", User.class);
            qMe.setParameter("username", username);
            User me = qMe.uniqueResult();
            if (me != null) {
                Query<CallHistory> q = session.createQuery(
                        "FROM CallHistory WHERE (callerId = :id OR receiverId = :id) AND status <> 'calling' ORDER BY startTime DESC",
                        CallHistory.class);
                q.setParameter("id", me.getId());
                List<CallHistory> historyList = q.list();
                for (CallHistory ch : historyList) {
                    boolean isCaller = ch.getCallerId().equals(me.getId());
                    Long otherId = isCaller ? ch.getReceiverId() : ch.getCallerId();
                    User otherUser = session.get(User.class, otherId);
                    String otherName = (otherUser != null) ? otherUser.getName() : ("ID:" + otherId);
                    String other = isCaller ? "Gọi tới" : "Gọi từ";
                    String type = ch.getCallType().equals("video") ? "Video" : "Thoại";
                    String status = ch.getStatus();
                    String time = new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(ch.getStartTime());
                    String duration = "";
                    if (ch.getEndTime() != null && ch.getStartTime() != null
                            && (status.equals("ended") || status.equals("accepted"))) {
                        long sec = (ch.getEndTime().getTime() - ch.getStartTime().getTime()) / 1000;
                        duration = String.format(" (%d:%02d)", sec / 60, sec % 60);
                    }
                    String line = String.format("%s %s - %s với %s [%s]%s", other, type, time, otherName, status,
                            duration);
                    listView.getItems().add(line);
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        root.getChildren().add(listView);
        Button closeBtn = new Button("Đóng");
        closeBtn.setOnAction(e -> popup.close());
        root.getChildren().add(closeBtn);
        Scene scene = new Scene(root, 400, 500);
        popup.setScene(scene);
        popup.showAndWait();
    }
}