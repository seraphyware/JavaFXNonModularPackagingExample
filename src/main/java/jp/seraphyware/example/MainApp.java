package jp.seraphyware.example;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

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
		// メッセージは表示用ロケール (user.language.display など) で選ばれる
		ResourceBundle messages = ResourceBundle.getBundle(
				"jp.seraphyware.example.messages", Locale.getDefault(Locale.Category.DISPLAY));

		List<String> lines = new ArrayList<>();
		lines.add(messages.getString("greeting"));
		lines.add("");
		lines.addAll(localeInfo());
		lines.add("");
		lines.addAll(heapInfo());
		lines.add("");
		lines.addAll(runtimeInfo());

		// 動作確認用に標準出力にも出す (コンソール付きの exe で見える)
		lines.forEach(System.out::println);

		VBox box = new VBox(4);
		box.setPadding(new Insets(12));
		lines.forEach(line -> box.getChildren().add(new Label(line)));

		stg.setTitle(messages.getString("title"));
		stg.setScene(new Scene(box, 640, 420));
		stg.show();
	}

	private static List<String> localeInfo() {
		Locale format = Locale.getDefault(Locale.Category.FORMAT);
		String now = ZonedDateTime.now().format(
				DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.MEDIUM).withLocale(format));
		return List.of(
				"locale (default)=" + Locale.getDefault(),
				"locale (display)=" + Locale.getDefault(Locale.Category.DISPLAY),
				"locale (format)=" + format,
				"now (format)=" + now);
	}

	private static List<String> heapInfo() {
		MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
		return List.of(
				"heap init=" + toMB(heap.getInit()) + "MB",
				"heap max=" + toMB(heap.getMax()) + "MB");
	}

	private static List<String> runtimeInfo() {
		return List.of(
				"java.home=" + System.getProperty("java.home"),
				"java.version=" + System.getProperty("java.version"),
				"javafx.version=" + System.getProperty("javafx.version"),
				// アプリはクラスパス (unnamed module)、JavaFX はランタイムの名前付きモジュールになる
				"app module=" + MainApp.class.getModule(),
				"javafx module=" + Application.class.getModule());
	}

	private static long toMB(long bytes) {
		return bytes / (1024 * 1024);
	}
}
