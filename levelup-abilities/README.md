# レベルアップ能力（Level Up Abilities）

経験値レベルが上がるたびに、3つの能力から1つを選べるMOD。

- Minecraft Java版 26.1.2
- NeoForge 26.1.2.132
- JDK 25

## 起動（開発用）

このフォルダで実行する。初回は必要なファイルのダウンロードで時間がかかる。

- Windows: `.\gradlew.bat runClient`
- Mac / Linux: `./gradlew runClient`

## 配布用jarを作る

- Windows: `.\gradlew.bat build`
- Mac / Linux: `./gradlew build`

`build/libs/levelupabilities-0.2.0.jar` を、NeoForgeを入れたMinecraftの `mods` フォルダに入れる。

## 遊び方

- 経験値レベルが過去最高を超えるたびに、1回選べる（試すなら `/experience add @s 1 levels`）
- 一人用では自動で選択画面が開き、時間が止まる。Escで閉じても `K` キーで開き直せる
- マルチでは自動で開かず、案内が出るので `K` キーで開く
- 死亡すると能力はリセットされる

## 自動テスト

`./gradlew runGameTestServer`（Windowsは `.\gradlew.bat runGameTestServer`）

## 進み具合

- [x] 1. 環境準備
- [x] 2. 最小版（レベル検知・保存・通信）
- [ ] 3. 選択画面と日本語化
- [ ] 4. 能力の追加
- [ ] 5. 設定ファイルと調整
