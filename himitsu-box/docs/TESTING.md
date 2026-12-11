# ひみつ箱 実機テスト手順

M1（診断版）を実機（主な対象：REDMAGIC 11 Pro / REDMAGIC OS 11 / Android 16）で確かめる手順です。

## 1. インストール
1. スマホの Chrome で次を開いて APK をダウンロードし、「ファイル」アプリから開いてインストールする
   https://github.com/peykich-design/Application/releases/download/himitsu-box-latest/himitsu-box.apk
2. 新しい APK は同じ鍵で署名されているので、上書きインストールできる
   （箱の中のひみつ箱も同じ APK なので、個人側を更新すると箱側も更新される）

## 2. 診断画面で確かめる（adb なしでできる）
ひみつ箱を開いて「診断を開く」→ 上から順に実行する。

| 番号 | 成功の目安 |
|---|---|
| 1 | 「作れます」。既に仕事用プロファイル（会社の管理アプリ・Shelter など）があると作れない |
| 2 | OS の作成画面が出て、完了後にランチャーに「仕事」タブができ、中に「ひみつ箱」がある |
| 3 | 「箱が見えます」。見えないときは「箱側を開く」で箱側の初期化をやり直す |
| 4 | 「箱側に届きました」。詳細に送り元パッケージ・箱のユーザーが出る |
| 5 | 「箱にクローンしました」。仕事タブにテスト対象（電卓など）が増える |
| 6 | 箱の中の電卓が起動する（タスク一覧でかばんのマーク付き） |
| 7 | 仕事タブから電卓が消える。詳細の「個人側の LauncherApps から：見えない」 |
| 8 | 仕事タブに電卓が戻る |
| 9 | （任意）非表示中に通知が来ない |
| 10 | 再起動後に「確認」→「再起動時のロック」に時刻があり、アプリが「非表示」 |
| 11 | 停止で仕事タブのアイコンが灰色になり、解除で戻る |
| 12 | 仕事タブに Play ストアが出る |

終わったら右上の「ログを共有」で、結果と個人側・箱側のログをまとめて送る（Gmail やメモアプリへ）。

## 3. adb で状態を確かめる（PC かスマホの Termux から）
Termux から使うときは、端末の「開発者向けオプション」→「ワイヤレスデバッグ」でペア設定してから `adb pair` / `adb connect` する。

```sh
# ユーザー（プロファイル）の一覧。「Work profile」や「ひみつ箱」の行の数字が箱のユーザー番号（例：10）
adb shell pm list users

# 端末管理の状態。箱のプロファイルオーナーが com.peykich.himitsu になっているか
adb shell dumpsys device_policy | grep -A5 -i "profile owner"

# 箱に入っているアプリ（10 は箱のユーザー番号に置き換える）
adb shell pm list packages --user 10

# 1つのアプリの、箱の中での状態（installed / hidden / suspended / enabled）
adb shell dumpsys package com.google.android.calculator | grep -A3 "User 10:"

# プロファイル間のフィルタ（命令の経路）が登録されているか
adb shell dumpsys package | grep -B2 -A6 "com.peykich.himitsu.action.BOX_COMMAND"

# ひみつ箱のログだけを見る（個人側・箱側どちらも出る）
adb logcat -s HimitsuBox

# 箱の中のひみつ箱の画面を直接開く（初期化のやり直し）
adb shell am start --user 10 -n com.peykich.himitsu/.ui.MainActivity

# 箱を消す（中のアプリとデータもすべて消える）
adb shell pm remove-user 10
```

## 4. うまくいかないとき
- 1 が「作れません」：設定 →「アカウント」や「ユーザー」に仕事用プロファイルが既にないか確認する。Shelter などは先に削除する
- 2 で作成画面が出ない・途中で止まる：REDMAGIC OS が仕事用プロファイルを制限している可能性。ログを共有して報告する
- 4 で「返事がありません」：一度 3 の「箱側を開く」で初期化をやり直してから再実行する。
  それでもだめなら、OS がプロファイル間で結果を返さない可能性がある（B案など別の通信方法を検討する）
- 箱を作り直したいとき：設定 → アカウント → 仕事用プロファイルを削除（または上の `pm remove-user`）
