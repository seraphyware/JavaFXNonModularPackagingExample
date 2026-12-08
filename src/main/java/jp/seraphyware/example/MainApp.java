package jp.seraphyware.example;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class MainApp extends Application {

	public static void main(String[] args) {
		launch(args);
	}

	@Override
	public void start(Stage stg) {
		stg.setTitle(getClass().getSimpleName());
		stg.setWidth(600);
		stg.setHeight(400);

		VBox box = new VBox(8,
				new Label("java.home=" + System.getProperty("java.home")),
				new Label("java.version=" + System.getProperty("java.version")),
				new Label("javafx.version=" + System.getProperty("javafx.version")),
				// アプリはクラスパス (unnamed module)、JavaFX はランタイムの名前付きモジュールになる
				new Label("app module=" + getClass().getModule()),
				new Label("javafx module=" + Application.class.getModule()));
		box.setPadding(new Insets(12));

		stg.setScene(new Scene(box));
		stg.show();
	}
}
