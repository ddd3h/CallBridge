<div align="center">
  <img src="docs/icon.svg" width="96" alt="Call Bridge app icon">
  <h1>Call Bridge</h1>
  <p>LINEの着信を、Androidの電話に近い使い心地に。</p>
</div>

**Call Bridge** は、Androidの標準着信音と専用の着信画面をLINEの音声・ビデオ通話でも利用できるようにする補助アプリです。Galaxy S24向けに開発しています。

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/settings.png" width="220" alt="Call Bridgeの設定画面"><br>設定画面</td>
    <td align="center"><img src="docs/screenshots/settings-dark.png" width="220" alt="ダークテーマの設定画面"><br>ダークテーマ</td>
    <td align="center"><img src="docs/screenshots/incoming-bar.png" width="220" alt="画面上部に表示した着信バー"><br>着信バー</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/call.png" width="220" alt="全画面の着信画面"><br>着信画面</td>
    <td align="center"><img src="docs/screenshots/call-locked.png" width="220" alt="ロック中の着信画面"><br>ロック中の着信</td>
    <td></td>
  </tr>
</table>

画面はAndroid 16のエミュレーターで撮影しました。色は端末の壁紙に合わせて変わります。

## Features

- 端末の電話用着信音と着信音量を利用
- 車などのBluetooth機器でも着信音を再生（Android 12以上）
- ロック中・画面消灯中の全画面着信表示
- 操作中のコンパクトな着信バー
- 発信者名とプロフィール画像の表示（ロック中の表示は個別に設定可能）
- LINEへの応答・拒否操作（LINEの通知に対応する操作が含まれる場合）
- ロックを解除せずに、ロック画面から応答・拒否
- 端末の「通知をミュート」の例外設定に対応
- 壁紙の色に合わせたMaterial 3のデザインと、ライト・ダークテーマ
- GitHub Releasesからの自動更新

## How it works

Androidの `NotificationListenerService` を利用してLINEの着信通知を検知します。通知のカテゴリや内容、操作から着信を判定し、発信者名とプロフィール画像を取得します。着信通知に画像が含まれない場合は、代わりに発信者名の頭文字を表示します。

端末の状態に応じて、ロック中は全画面通知（Full-screen Intent）、操作中はオーバーレイによる着信バーを表示します。着信音には端末の標準着信音を利用し、通知をミュートしている場合はAndroidの通知チャネルと例外設定に従います。

車やヘッドセットが通話用のBluetooth（HFP）で接続されている場合は、着信中だけその接続を使い、端末と両方で着信音を鳴らします。通常の電話と同じ経路なので、車の音源がラジオやナビでも着信音に切り替わります。着信中は車の音楽が止まり、車の画面に通話中と表示されることがあります。端末がマナーモードのときや、着信音量がゼロのときは鳴りません。通知をミュートしている間は、この接続を使いません。

ロック画面では、LINEに応答や拒否を直接伝えるため、パスワードなどの入力は不要です。LINEが約2.5秒たっても反応しない場合や、LINEがロックの解除を必要としている場合は、解除画面を表示します。

LINE本体やAndroidの電話アプリの改変は行いません。着信の処理は端末内で完結し、通知内容を外部へ送信したりファイルに保存したりしません。インターネットには、アプリの更新を確認するときだけ接続します（接続先はGitHubのみ）。

## Automatic updates

Call Bridgeは1日1回、GitHub Releasesに新しいバージョンがあるかを確認します。新しいバージョンがあれば、APKをダウンロードして自動でインストールします。

- インストールの前に、ファイルのSHA-256、パッケージ名、バージョンを確認します。Androidも、署名が一致するAPKだけを更新として受け付けます。
- 着信中はインストールを延期し、着信が終わってからやり直します。
- Android 12以上では、操作しなくても更新が終わり、完了を通知でお知らせします。一方で、Android 10・11では更新のたびに確認が必要です。「準備ができました」という通知が表示されるので、その通知をタップして更新してください。Android 12以上でも、Androidが確認を求めた場合は同じ通知が表示されます。
- 自動でインストールするには、Call Bridgeに「不明なアプリのインストール」を許可する必要があります。まだ許可していない場合は、新しいバージョンが見つかったときに通知でお知らせします。
- 設定画面の「アプリの更新」で、自動更新のオン・オフの切り替えと、手動での確認ができます。

## Getting started

Android 10（API 29）以上が必要です。[Releases](https://github.com/ddd3h/CallBridge/releases/latest) から `CallBridge-S24-vX.Y.Z.apk` をダウンロードしてインストールし、Call Bridgeを起動して以下を設定してください。

1. 通知へのアクセスとアプリの通知を許可する。
2. 「LINE着信の連携」と「標準着信音を鳴らす」をオンにする。
3. 全画面表示と着信バーを使う場合は、「全画面通知」（Android 14以上）と「他のアプリの上に表示」を許可する。
4. 発信者名の表示や端末のミュート例外を必要に応じて設定する。
5. 自動更新を使う場合は、「アプリのインストールを許可」を設定する。

### v0.2.3から移行する場合

v0.3.0から署名鍵が変わったため、v0.2.3にv0.3.0を上書きインストールできません。お手数ですが、v0.2.3をアンインストールしてから、v0.3.0をインストールしてください。その際に設定は初期状態へ戻るため、もう一度上の手順で設定してください。v0.3.0以降は自動で更新されるため、この作業は一度で済みます。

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

スクリプトはコンパイル、自動テスト、APKの署名・検証を実行します。バージョンは `app/build.gradle` の `versionCode` と `versionName` から読みます。初回実行時に開発用の署名鍵を生成します。配布版とは署名が異なるため、自分でビルドしたAPKは配布版に上書きインストールできず、自動更新も受け取れません。

### Release

配布用のAPKは手元でビルドし、`release.sh` でGitHub Releasesに公開します。

1. `app/build.gradle` の `versionCode` を1つ上げ、`versionName` を新しいバージョンにする。`main` にcommitしてpushする。
2. 環境変数を設定して、`release.sh` を実行する。署名鍵のパスワードを聞かれたら入力する。

```bash
export ANDROID_HOME=~/Android/Sdk
export CALLBRIDGE_KEYSTORE=~/keys/callbridge-release.jks
export CALLBRIDGE_KEY_ALIAS=callbridge
./release.sh
```

`release.sh` の実行には、GitHub CLI（`gh`）へのログインが必要です。`release.sh` は、ビルド、テスト、署名を行います。署名証明書が `release-cert.sha256` と一致することを確かめてから、タグ `vX.Y.Z` とGitHub Releaseを作成します。インストール済みのアプリは、次の確認で新しいバージョンを見つけて更新します。

#### 配布用の署名鍵

初めて公開する前に、署名鍵を作成します。

```bash
mkdir -p ~/keys
keytool -genkeypair -keystore ~/keys/callbridge-release.jks -alias callbridge \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Call Bridge"
```

初回の `release.sh` は、公開する前に証明書のSHA-256を表示して止まります。その値を、表示された手順で `release-cert.sha256` に保存してcommitし、もう一度 `release.sh` を実行してください。次回からは、別の鍵で誤って署名したAPKを公開せずに済みます。

> [!IMPORTANT]
> 署名鍵とパスワードは、別の場所にもバックアップしてください。鍵をなくすと、同じアプリとして更新できなくなり、利用者は一度アンインストールが必要になります。鍵はリポジトリにcommitしないでください。

### Project structure

```text
app/src/main/java/jp/callbridge/s24/
├── BridgeService.java   # LINE着信の検知と制御
├── CallClassifier.java  # 着信判定
├── CallerName.java      # 発信者名の抽出
├── CallerPhoto.java     # プロフィール画像の読み取り
├── PhotoPolicy.java     # プロフィール画像の選択と表示の判定
├── CallActivity.java    # 全画面の着信UI
├── IncomingBar.java     # 着信バー
├── RingEngine.java      # 着信音の再生
├── BluetoothRing.java   # 車などのBluetooth機器での再生
├── PrioritySound.java   # 通知とミュート例外
├── MainActivity.java    # 設定画面
├── Palette.java         # 壁紙に合わせた配色（Material 3）
├── SettingsList.java    # 設定のグループ化リスト
├── M3Switch.java        # Material 3のスイッチ
├── UpdatePolicy.java    # 更新の判定
├── Updater.java         # 更新の確認・ダウンロード・インストール
├── UpdateJob.java       # 1日1回の更新確認
└── UpdateReceiver.java  # インストール結果と更新の通知
tests/                   # 着信判定・音声・発信者名・画像・表示・配色・更新のテスト
build-local.sh           # ローカルAPKビルド
release.sh               # GitHub Releasesへの公開
```

## Notes

- LINEの通知形式やAndroid・One UIの仕様によって、発信者名やプロフィール画像の取得、全画面表示、応答・拒否が制限される場合があります。
- 通知アクセスは他のアプリの通知も読み取れる権限です。Call BridgeはLINEと自身の通知を処理対象にしています。ロック中に発信者名を表示すると、周囲の人にも名前とプロフィール画像が見えます。
- 現在は試作版（v0.3.1）です。Androidエミュレーターでテスト済みですが、Galaxy S24実機と実際のLINE着信での検証は完了していません。
- LINEおよびSamsungの非公式アプリであり、各社との提携はありません。
