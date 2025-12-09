package com.example;

import com.example.ui.LoginWindow;
import com.example.ui.MainWindow;
import javafx.application.Application;
import javafx.stage.Stage;
import java.util.function.Consumer;

public class App extends Application {
    @Override
    public void start(Stage primaryStage) {
        Consumer<String> showMainWindow = (userName) -> {
            MainWindow mainWindow = new MainWindow(userName);
            mainWindow.start(primaryStage);
        };
        LoginWindow loginWindow = new LoginWindow(showMainWindow);
        loginWindow.start(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
