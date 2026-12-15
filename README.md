<div align="center">
  <img src="docs/icon.svg" width="96" alt="Call Bridge app icon">
  <h1>Call Bridge</h1>
  <p>LINEの着信を、Androidの電話に近い使い心地に。</p>
</div>

**Call Bridge** は、Androidの標準着信音と専用の着信画面をLINEの音声・ビデオ通話でも利用できるようにする補助アプリです。Galaxy S24向けに開発しています。

## Features

- 端末の電話用着信音と着信音量を利用
- ロック中・画面消灯中の全画面着信表示
- 操作中のコンパクトな着信バー
- 発信者名の表示（ロック中の表示は個別に設定可能）
- LINEへの応答・拒否操作（LINEの通知に対応する操作が含まれる場合）
- 端末の「通知をミュート」の例外設定に対応

## How it works

Androidの `NotificationListenerService` を利用してLINEの着信通知を検知します。通知のカテゴリや内容、操作から着信を判定し、発信者名を取得します。

端末の状態に応じて、ロック中は全画面通知（Full-screen Intent）、操作中はオーバーレイによる着信バーを表示します。着信音には端末の標準着信音を利用し、通知をミュートしている場合はAndroidの通知チャネルと例外設定に従います。

LINE本体やAndroidの電話アプリの改変は行いません。処理は端末内で完結し、通知内容を外部へ送信したりファイルに保存したりしません。

## Getting started

Android 10（API 29）以上が必要です。APKをインストールしてCall Bridgeを起動し、以下を設定してください。

1. 通知へのアクセスとアプリの通知を許可する。
2. 「LINE着信の連携」と「標準着信音を鳴らす」をオンにする。
3. 全画面表示と着信バーを使う場合は、「全画面通知」（Android 14以上）と「他のアプリの上に表示」を許可する。
4. 発信者名の表示や端末のミュート例外を必要に応じて設定する。

## Development

### Requirements

| Tool | Version |
| --- | --- |
| Language | Java 17 |
| JDK | 17以上 |
| Android SDK | API 35 |
| Android SDK Build Tools | 35.0.0 |
| Android Gradle Plugin | 8.7.3 |
| Gradle | 8.9 |

### Build with Android Studio / Gradle

```bash
git clone https://github.com/ddd3h/CallBridge.git
cd CallBridge
gradle :app:assembleDebug
```

Gradle Wrapperは同梱していません。Gradle 8.9をインストールして実行するか、Android Studioでプロジェクトを開いてビルドしてください。

生成先: `app/build/outputs/apk/debug/app-debug.apk`

### Build without Gradle

Android SDKとJDKに加え、Bash、Python 3が必要です。環境変数 `ANDROID_HOME` をSDKのインストール先に設定してください。

```bash
./build-local.sh
```

生成先: `local-build/CallBridge-S24.apk`

スクリプトはコンパイル、自動テスト、APKの署名・検証を実行します。初回実行時に開発用の署名鍵を生成します。配布版とは署名が異なるため、自分でビルドしたAPKは既存の配布版に上書きインストールできません。

### Project structure

```text
app/src/main/java/jp/callbridge/s24/
├── BridgeService.java   # LINE着信の検知と制御
├── CallClassifier.java  # 着信判定
├── CallerName.java      # 発信者名の抽出
├── CallActivity.java    # 全画面の着信UI
├── IncomingBar.java     # 着信バー
├── RingEngine.java      # 着信音の再生
└── PrioritySound.java   # 通知とミュート例外
tests/                   # 着信判定・音声・発信者名・表示のテスト
build-local.sh           # ローカルAPKビルド
```

## Notes

- LINEの通知形式やAndroid・One UIの仕様によって、発信者名の取得や全画面表示、応答・拒否が制限される場合があります。
- 通知アクセスは他のアプリの通知も読み取れる権限です。Call BridgeはLINEと自身の通知を処理対象にしています。ロック中に発信者名を表示すると、周囲の人にも名前が見えます。
- 現在は試作版（v0.2.3）です。Androidエミュレーターでテスト済みですが、Galaxy S24実機と実際のLINE着信での検証は完了していません。
- LINEおよびSamsungの非公式アプリであり、各社との提携はありません。
