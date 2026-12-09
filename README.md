# JavaFXNonModularPackagingExample

JavaFX アプリを、JRE を同梱したネイティブアプリとして配布する例です。
このサンプルでは、次のことを示します。

- JavaFX を jlink でランタイムに組み込み、アプリ本体はクラスパスから起動する構成
- jlink に JavaFX の jmods を渡し、ネイティブライブラリをランタイムに同梱する方法
- jpackage による、JRE 同梱の実行ファイルやインストーラの作成
- ヒープサイズやロケールなどの起動オプションを、ユーザーが `jvm.options` で変更できるようにする方法

## 構成

モジュール化（module-info）が進んでいない一般的なアプリを想定し、次の構成にしています。

| 対象 | 置き場所 |
|---|---|
| JavaFX | jlink でランタイムイメージに組み込む（名前付きモジュール）。jlink には JavaFX の jmods を渡す |
| アプリ本体と JavaFX 以外のライブラリ | クラスパス（module-info は不要） |

JavaFX はランタイムのシステムモジュールとして読み込まれるため、アプリをクラスパスから起動しても、JavaFX がサポートする構成で動作します。
main クラスには `Application` のサブクラス（`MainApp`）をそのまま指定しています。

## 必要なもの

- JDK 21 以上（`jlink` / `jpackage` を含むもの）
- Maven 3.9 以上
- `mvn package` の初回に、JavaFX の jmods をダウンロードするためのインターネット接続（後述の「JavaFX の jmods」を参照）

## 使い方

開発中に実行する（JavaFX をモジュールパス、アプリをクラスパスにして起動します）:

```
mvn javafx:run
```

IDE から実行する方法は、後述の「IDE で実行する」を参照してください。

配布物を作る:

```
mvn package
```

| 生成物 | 内容 |
|---|---|
| `target/app/` | クラスパスに載る jar（アプリ本体と JavaFX 以外の依存） |
| `target/javafx-mods/` | JavaFX の jar（開発中の起動のモジュールパスに使う） |
| `target/javafx-jmods/` | JavaFX の jmods（jlink に使う。`package` のときにダウンロードして展開する） |
| `target/dist/JavaFXNonModularPackagingExample/` | jpackage で作ったアプリ。Windows なら `JavaFXNonModularPackagingExample.exe`。Java のインストール不要 |

インストーラを作る場合は、種類を指定します。

```
mvn package -Djpackage.type=MSI   # Windows（WiX Toolset が必要）
mvn package -Djpackage.type=DMG   # macOS
mvn package -Djpackage.type=DEB   # Linux
```

jpackage は実行した OS 向けの配布物しか作れません。
`.github/workflows/build.yml` で Windows / macOS / Linux 向けをそれぞれビルドしています。
macOS は、Apple シリコン版に加えて Intel 版も作ります。
Intel 版は、Apple シリコンのランナーに x64 版の JDK を入れて Rosetta 2 上でビルドします。
jlink と jpackage は使う JDK と同じアーキテクチャのランタイムとランチャーを作り、JavaFX の jmods も Maven を動かす JVM のアーキテクチャで選ばれるため、`arch -x86_64` を付ける必要はありません。
できたアプリのアーキテクチャは、ワークフローの中で `lipo` を使って確かめています。

## IDE で実行する

IDE は Maven の依存をすべてクラスパスに載せます。そのままでは JavaFX もクラスパスから読み込まれ、
`JavaFX runtime components are missing` で起動できません。
そこで、JavaFX をモジュールパスから読み込むための引数を、引数ファイル `src/main/jvm/javafx.args` にまとめています。

```
--module-path target/javafx-mods
--add-modules javafx.controls
```

`java` コマンドは、`@ファイル名` と書かれた引数をそのファイルの中身に置き換えてから解釈します。
`--module-path` などのモジュールの指定も、`-Xmx` などの JVM オプションも、同じように書けます。`#` で始まる行はコメントです。

この引数ファイルは、次の 3 つから同じものを参照しています。JavaFX 関係の引数を変えるときは、このファイルだけを直します。

| 起動方法 | 設定 |
|---|---|
| VS Code | `.vscode/launch.json` の `env` で、環境変数 `JDK_JAVA_OPTIONS` に `@${workspaceFolder}/src/main/jvm/javafx.args` を設定（理由は下の注意点を参照） |
| Eclipse | `MainApp.launch` の VM 引数に `@${project_loc:JavaFXNonModularPackagingExample}/src/main/jvm/javafx.args` |
| `mvn javafx:run` | `pom.xml` の `javafx-maven-plugin` の `options` に `@${project.basedir}/src/main/jvm/javafx.args` |

IntelliJ IDEA でも、実行構成の「VM options」に `@` を付けて引数ファイルのパスを書けば、同じように起動できます。

### 準備

`target/javafx-mods` は、Maven の `process-resources` で作られます。初回と `mvn clean` の後は、一度次を実行してください。

```
mvn compile
```

Eclipse では、Maven > Update Project でも作られるように設定しています（`pom.xml` の `<?m2e execute onConfiguration?>`）。

### 注意点

- 引数ファイル内のパスは、起動時の作業ディレクトリ（プロジェクトのフォルダ）からの相対パスです。
- 引数ファイルの中に、別の `@ファイル` は書けません（書くと main クラス名として扱われ、起動に失敗します）。IDE がコマンドラインを自前の引数ファイルにまとめると、VM 引数に書いた `@ファイル` がその中に入ってしまいます。
  - VS Code は、クラスパスなどを自前の引数ファイル（`%TEMP%\cp_*.argfile`）にまとめて起動します。そのため `vmArgs` ではなく、環境変数 `JDK_JAVA_OPTIONS` で渡しています。`JDK_JAVA_OPTIONS` は `java` コマンドが別に読み込むので、IDE のまとめ方に関係なく展開されます。起動時に `NOTE: Picked up JDK_JAVA_OPTIONS: ...` と表示されるのは、この仕組みによるものです。
  - Eclipse は、起動構成の「引数ファイルを使用」をオンにしたときだけ引数ファイルにまとめます。オフのままにしてください。
- `JDK_JAVA_OPTIONS` は、アプリがさらに別の `java` プロセスを起動すると、そのプロセスにも引き継がれます。
- VS Code では、`main` メソッドの上に表示される「Run」「Debug」から起動すると、`launch.json` の構成ではなく既定の設定で起動することがあります。「実行とデバッグ」ビューで `MainApp (JavaFX module path)` を選んで起動してください。
- `@ファイル` を展開するのは `java` コマンドです。jpackage で作った exe は展開しないので、配布物の JVM オプションには使えません（配布物では JavaFX がランタイムに組み込まれているので、モジュールパスの指定は不要です）。
- JavaFX の内部 API を使うライブラリのために `--add-exports` などを追加する場合、配布物にも同じ指定が必要です。引数ファイルに加えて、`pom.xml` の jpackage の `javaOptions` にも書いてください。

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

## JavaFX の jmods

jlink には、Maven Central の JavaFX の jar ではなく、Gluon が配布している JavaFX の jmods を渡しています。

### jar と jmods の違い

Maven Central の JavaFX の jar には、ネイティブライブラリ（`glass.dll` など）が jar の中に入っています。
jar を jlink に渡すと、ネイティブライブラリは jar の中に入ったままランタイムに組み込まれ、初回起動時に `~/.openjfx/cache` へ展開されてから読み込まれます。

jmods を jlink に渡すと、ネイティブライブラリはランタイムのフォルダ（Windows では `runtime/bin/javafx`）に直接置かれ、そこから読み込まれます。
ユーザーのホームフォルダにファイルを書き出さないので、書き込みが制限された環境でも動き、古いバージョンのファイルが残ることもありません。

ネイティブライブラリの読み込み元は、`jvm.options` に `-Djavafx.verbose=true` を書き、コンソール付きの exe（前述の「動作確認用のコンソール付き exe」）で起動すると確かめられます。

```
Loaded ...\runtime\bin\javafx\glass.dll from relative path
```

`api-ms-win-core-console-l1-2-0.dll` を読み込めないという警告も表示されますが、jar から起動したときも同じで、動作には影響しません。

### jmods の入手

jmods は Maven Central にはなく、OS・CPU ごとの zip で配布されています。
`mvn package` のとき（`prepare-package`）に、`download-maven-plugin` が次の処理をします。

1. ビルドする OS・CPU 向けの zip を `https://download2.gluonhq.com/openjfx/` からダウンロードする
2. SHA-256 を確かめる（`pom.xml` に書いた値と違えばビルドを止める）
3. `target/javafx-jmods/` に展開する

ダウンロードした zip は `~/.m2/repository/.cache/download-maven-plugin` にキャッシュされ、2 回目以降はダウンロードしません。

どの zip を使うかは、`pom.xml` の `profiles` で OS と CPU から自動で決まります。

| プロファイル | 対象 |
|---|---|
| `javafx-jmods-windows-x64` | Windows（x64） |
| `javafx-jmods-osx-x64` | macOS（Intel） |
| `javafx-jmods-osx-aarch64` | macOS（Apple シリコン） |
| `javafx-jmods-linux-x64` | Linux（x64） |
| `javafx-jmods-linux-aarch64` | Linux（ARM64） |

### 開発中の起動は jar のまま

jmods は jlink（とコンパイル）でしか使えず、`java` コマンドのモジュールパスには指定できません。
そのため、`mvn javafx:run` や IDE からの起動は、これまでどおり Maven Central の jar（`target/javafx-mods`）を使います。
どちらも `javafx.version` のバージョンを使うので、開発中と配布物で JavaFX のバージョンは同じです。

### JavaFX のバージョンを上げるとき

`javafx.version` を変えたら、`pom.xml` の `profiles` にある `javafx.jmods.sha256` を、すべての OS 分更新してください。
値は、zip と同じ場所にある `.sha256` ファイルに書かれています（例: `openjfx-21.0.13_windows-x64_bin-jmods.zip.sha256`）。

LTS 版の更新が、jar と jmods のどちらも一般公開されているかも確かめてください。

### サイズ

Windows では、jmods にも Visual C++ ランタイムの DLL（`msvcp140.dll` など）が含まれていて、`runtime/bin/javafx` に置かれます。
JDK 側の DLL と重複するため、jar から作った場合より配布物が数 MB 大きくなります（このサンプルでは約 56 MB → 約 58 MB）。
