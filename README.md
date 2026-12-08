# UberJarExample

JavaFX アプリを、JRE を同梱したネイティブアプリとして配布する例です。

以前は Java 8 + Spring Boot の fat jar で「実行可能 jar 1 本」を作っていました。この方式には次の問題がありました。

- 配布先の OS ごとに JavaFX のネイティブライブラリが必要で、ビルドした OS でしか動かない
- JavaFX をクラスパスから読み込むため、JavaFX 16 以降は非サポート構成として警告が出る

## 構成

モジュール化（module-info）が進んでいない一般的なアプリを想定し、次の構成にしています。

| 対象 | 置き場所 |
|---|---|
| JavaFX | jlink でランタイムイメージに組み込む（名前付きモジュール） |
| アプリ本体と JavaFX 以外のライブラリ | クラスパス（module-info は不要） |

ランタイムに組み込んだ JavaFX はシステムモジュールとして扱われます。そのため、クラスパスで起動しても警告は出ません。
また、`Application` のサブクラスを直接 main クラスにできます（起動用のラッパークラスは不要）。

## 必要なもの

- JDK 21 以上（`jlink` / `jpackage` を含むもの）
- Maven 3.9 以上

## 使い方

開発中に実行する（JavaFX をモジュールパス、アプリをクラスパスにして起動します）:

```
mvn javafx:run
```

IDE から `MainApp` を直接実行する場合は、VM 引数に JavaFX のモジュールパスを指定してください。

```
--module-path <javafx-*-win.jar などのあるディレクトリ> --add-modules javafx.controls
```

配布物を作る:

```
mvn package
```

| 生成物 | 内容 |
|---|---|
| `target/app/` | クラスパスに載る jar（アプリ本体と JavaFX 以外の依存） |
| `target/javafx-mods/` | jlink に渡す JavaFX の jar |
| `target/dist/UberJarExample/` | jpackage で作ったアプリ。Windows なら `UberJarExample.exe`。Java のインストール不要 |

インストーラを作る場合は、種類を指定します。

```
mvn package -Djpackage.type=MSI   # Windows（WiX Toolset が必要）
mvn package -Djpackage.type=DMG   # macOS
mvn package -Djpackage.type=DEB   # Linux
```

jpackage は実行した OS 向けの配布物しか作れません。
`.github/workflows/build.yml` で Windows / macOS / Linux 向けをそれぞれビルドしています。

## 依存ライブラリを追加するとき

ランタイムに入れるモジュールは、`pom.xml` の `app.modules` で明示しています。
クラスパス上のライブラリが必要とする JDK モジュールは jlink には分からないので、ライブラリを追加したら `jdeps` で見直してください。

```
jdeps -q -recursive --ignore-missing-deps --print-module-deps --module-path target/javafx-mods -cp "target/app/*" target/app/UberJarExample-1.0.0.jar
```

`jdeps` では検出できず、入れ忘れやすいものもあります。

- `jdk.crypto.ec`（HTTPS 通信）
- `jdk.localedata`（日本語などのロケール）
- `jdk.charsets`（Shift_JIS などの文字コード）
- `jdk.zipfs`

入れ忘れても起動時にはエラーにならず、その機能を使った時点で失敗します。

## 制約

JavaFX の jar は Maven Central のものを使っています。
そのため、JavaFX のネイティブライブラリ（`glass.dll` など）は初回起動時に `~/.openjfx/cache` へ展開されます。
これを避けるには、jlink に JavaFX の jmods を渡す必要があります。
