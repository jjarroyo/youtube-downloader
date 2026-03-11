package com.youtubedownloader;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class App extends Application {
    
    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/DownloaderView.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);

        primaryStage.setTitle("NeonTube Downloader - Powered by yt-dlp");
        primaryStage.setScene(scene);
        
        primaryStage.setOnCloseRequest(e -> {
            Platform.exit();
            System.exit(0);
        });
        
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
