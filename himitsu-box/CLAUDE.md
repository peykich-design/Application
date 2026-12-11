# himitsu-box/CLAUDE.md

Galaxy の「セキュリティフォルダ」に近い使い勝手を、Galaxy 以外の Android（主な対象：REDMAGIC 11 Pro / Android 16）で実現するアプリ（アプリ名「ひみつ箱」）。
仕様は「セキュアフォルダ風アプリ『ひみつ箱（仮）』仕様書」（2026-12）。Android 標準の**仕事用プロファイル**を作り、このアプリ自身がその**プロファイルオーナー**になる。
このフォルダでの作業に関する決まりです。

## 進み具合
- **M1 診断版（実装済み・実機未確認）**：箱の作成、プロファイル間通信、診断画面。
  **実機での診断結果をユーザーから受け取ってから M2（クローン・ロック・解錠・認証・アプリ一覧）に進む**。
- M2 以降の画面（ロック画面、ホームのグリッド、設定）はまだ無い。ホームは「箱の状態」と「診断を開く」だけ。

## 構成（`app/src/main/java/com/peykich/himitsu/`）
同じ APK が個人側（user 0）と箱側（仕事用プロファイル）の両方で動く。**どちら側で動く処理かをパッケージで分ける**。
- `shared/`：両側で使う。`BoxProtocol`（命令の取り決めと、A案を選んだ理由）、`CallerCheck`（送り元の検証）、`RingLog`/`AppLog`（直近500件のログ）、`Profiles`（どちら側かの判定＝`isProfileOwnerApp`）
- `box/`：箱側でだけ動く。
  - `BoxController`：**管理 API（DevicePolicyManager）の呼び出しはすべてここ**。例外は日本語の `BoxResult` にする。メーカーごとの回避策もここに書く
  - `BoxSetup`：箱側の初期化（名前、命令の受け口の有効化、`addCrossProfileIntentFilter`、`setProfileEnabled`）。冪等
  - `BoxCommandActivity`：個人側からの命令の受け口（画面なし）。毎回 `CallerCheck` で送り元を検証する
  - `ProvisioningDoneActivity`：作成完了時に OS が起動（`PROVISIONING_SUCCESSFUL` / `ADMIN_POLICY_COMPLIANCE`）。`HimitsuAdminReceiver.onProfileProvisioningComplete` も同じ初期化を呼ぶ
  - `BootReceiver`：再起動時に管理中のアプリをすべて非表示にする。`BoxStore`：管理中のアプリと再起動時ロックの記録
- `personal/`：個人側でだけ動く。`BoxClient`（命令の送信・箱の作成）、`PersonalProfiles`（CrossProfileApps / LauncherApps）、`Diagnostics`/`DiagModel`（診断）
- `ui/`：`MainActivity` がどちら側かを判定して、個人側は `PersonalApp`（ホーム・診断）、箱側は `BoxSideScreen` を出す
- `app/signing.keystore`：上書きインストール用の固定署名鍵（パスワード `android`。Google Play 用ではない）
- `docs/TESTING.md`：実機テストの手順と adb のコマンド

## プロファイル間通信のしくみ（A案）
- 箱側が `addCrossProfileIntentFilter(admin, BOX_COMMAND, FLAG_PARENT_CAN_ACCESS_MANAGED)` を登録する。
- `BoxCommandActivity` はマニフェストで `enabled="false"`。**箱側の初期化でだけ有効にする**ので、個人側から投げた命令は OS の転送役（IntentForwarderActivity）経由で箱側にだけ届く（選択画面が出ない）。
- 個人側は `ActivityResultRegistry` で `startActivityForResult` し、結果を suspend で待つ（15秒でタイムアウト）。
- 守り：独自の signature 権限 `BOX_COMMAND` ＋ 送り元パッケージ名の一致＋（Android 14 以降）`launchedFromUid` のアプリ ID の一致。
  Android 14 以降は送信側で `ActivityOptions.setShareIdentityEnabled(true)` を付けている。
- 実機で未確認：転送を経由しても `callingPackage` と結果が返ってくるか（診断 4 で確かめる）。返らない場合は B案（Bound Service）などを検討する。

## ルール
- INTERNET 権限を付けない。広告・解析 SDK を入れない。
- Shelter / Island / Insular（GPL-3.0）のコードはコピーしない。設計の参考に読むのはよい。
- 表示・非表示の状態をアプリ側で覚えない。必ず `isApplicationHidden()` で実際の状態を読む。
- ひみつ箱自身を非表示・停止・クローンしない（`BoxController` で弾いている）。
- 「要検証」の API は公式リファレンスでシグネチャと API レベルを確かめてから使う（`BoxController` の KDoc に一覧）。

## ビルドと確認
- プッシュすると `.github/workflows/himitsu-box.yml` がビルドと単体テスト → リリース `himitsu-box-latest` に APK を置く。
- 最新 APK：https://github.com/peykich-design/Application/releases/download/himitsu-box-latest/himitsu-box.apk
- `shared/` の `RingLog`・`CallerCheck`・`BoxProtocol` と `personal/DiagModel.kt` は Android に依存しないので、サンドボックスでも Kotlin コンパイラだけでテストできる（`../build.md`）。
- 仕事用プロファイルの動作はエミュレーターでも一部確かめられるが、**REDMAGIC OS 固有の挙動は実機でしか分からない**。
