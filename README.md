# JavaFXNonModularPackagingExample

JavaFX アプリを、JRE を同梱したネイティブアプリとして配布する例です。
このサンプルでは、次のことを示します。

- JavaFX を jlink でランタイムに組み込み、アプリ本体はクラスパスから起動する構成
- jpackage による、JRE 同梱の実行ファイルやインストーラの作成
- ヒープサイズやロケールなどの起動オプションを、ユーザーが `jvm.options` で変更できるようにする方法

## 構成

モジュール化（module-info）が進んでいない一般的なアプリを想定し、次の構成にしています。

| 対象 | 置き場所 |
|---|---|
| JavaFX | jlink でランタイムイメージに組み込む（名前付きモジュール） |
| アプリ本体と JavaFX 以外のライブラリ | クラスパス（module-info は不要） |

JavaFX はランタイムのシステムモジュールとして読み込まれるため、アプリをクラスパスから起動しても、JavaFX がサポートする構成で動作します。
main クラスには `Application` のサブクラス（`MainApp`）をそのまま指定しています。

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
| `target/dist/JavaFXNonModularPackagingExample/` | jpackage で作ったアプリ。Windows なら `JavaFXNonModularPackagingExample.exe`。Java のインストール不要 |

インストーラを作る場合は、種類を指定します。

```
mvn package -Djpackage.type=MSI   # Windows（WiX Toolset が必要）
mvn package -Djpackage.type=DMG   # macOS
mvn package -Djpackage.type=DEB   # Linux
```

jpackage は実行した OS 向けの配布物しか作れません。
`.github/workflows/build.yml` で Windows / macOS / Linux 向けをそれぞれビルドしています。

## 起動オプション（ヒープサイズ、ロケールなど）

exe（ランチャー）は、起動時に `app/JavaFXNonModularPackagingExample.cfg` を読んで JVM オプションを決めます。
このサンプルでは、設定を 2 か所に分けています。

| 種類 | 置き場所 | 内容 |
|---|---|---|
| 固定の設定 | `pom.xml` の jpackage の `javaOptions`（ビルド時に cfg へ書き込まれる） | `-Xms512m`（ヒープの初期サイズ） |
| ユーザーが編集する設定 | インストール先の `app/jvm.options` | 初期状態は空（OS の設定に従う） |

cfg の最後で `-XX:VMOptionsFile=$APPDIR/jvm.options` を指定しています。
`jvm.options` は固定の設定より後に読み込まれるので、同じオプション（`-Xms` など）は `jvm.options` の指定が優先されます。

書き方の見本は、同じフォルダの `jvm.options.example` にあります。例えば、言語と地域を英語（米国）にするには、`jvm.options` に次の 2 行を書きます。

```
-Duser.language=en
-Duser.country=US
```

表示言語（メッセージ）と書式（日付・数値）を別々に指定することもできます。

```
-Duser.language.display=en
-Duser.country.display=US
-Duser.language.format=ja
-Duser.country.format=JP
```

アプリの画面には、選ばれたロケール、そのロケールで書式化した日時、ヒープの初期値と最大値が表示されます。設定が効いているかを確かめられます。

### jvm.options の注意点

次のことをすると、**アプリが起動しなくなります**。

- `#` で始まるコメント行を書く（JVM のオプションファイルはコメントに対応していません）
- `jvm.options` を削除する（設定を戻したいときは、中身を空にしてください）
- BOM 付き UTF-8 で保存する（BOM なしで保存してください。CRLF の改行は問題ありません）
- 存在しないオプションを書く

インストーラで `Program Files` にインストールした場合、`jvm.options` の編集には管理者権限が必要です。

### 動作確認用のコンソール付き exe

GUI アプリの exe は標準出力を表示しません。次のようにビルドすると、画面と同じ内容を標準出力にも出すコンソール付きの exe になります（Windows のみ）。

```
mvn package -Djpackage.winConsole=true
```

### メッセージのリソースバンドル

`ResourceBundle` は、指定したロケールのファイルが見つからないと、JVM の既定ロケールのファイルを探しに行きます。
そのため、`messages_en.properties` がないと、OS が日本語のときに表示言語を英語にしても `messages_ja.properties` が選ばれてしまいます。
対応する言語ごとに、ファイルを明示的に用意しています。

## 依存ライブラリを追加するとき

ランタイムに入れるモジュールは、`pom.xml` の `app.modules` で明示しています。
クラスパス上のライブラリが必要とする JDK モジュールは jlink には分からないので、ライブラリを追加したら `jdeps` で見直してください。

```
jdeps -q -recursive --ignore-missing-deps --print-module-deps --module-path target/javafx-mods -cp "target/app/*" target/app/JavaFXNonModularPackagingExample-1.0.0.jar
```

`jdeps` では検出できず、入れ忘れやすいものもあります。

- `jdk.crypto.ec`（HTTPS 通信）
- `jdk.localedata`（日本語などのロケール）
- `jdk.charsets`（Shift_JIS などの文字コード）
- `jdk.zipfs`

入れ忘れても起動時にはエラーにならず、その機能を使った時点で失敗します。

このサンプルでは、`java.management`（ヒープ情報の表示）と `jdk.localedata` を入れています。
`jdk.localedata` がないと、日本語の日付が `2026年12月8日火曜日` ではなく `2026 Dec 8, Tue` のような書式になります。
ロケールデータは、jlink の `--include-locales`（`pom.xml` の `app.locales`、現在は `en,ja`）で必要な言語に絞り、サイズの増加を抑えています。

## 制約

JavaFX の jar は Maven Central のものを使っています。
そのため、JavaFX のネイティブライブラリ（`glass.dll` など）は初回起動時に `~/.openjfx/cache` へ展開されます。
これを避けるには、jlink に JavaFX の jmods を渡す必要があります。
