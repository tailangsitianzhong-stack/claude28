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

`build/libs/levelupabilities-0.1.0.jar` を、NeoForgeを入れたMinecraftの `mods` フォルダに入れる。

## 進み具合

- [x] 1. 環境準備
- [ ] 2. 最小版（レベル検知・保存・通信）
- [ ] 3. 選択画面と日本語化
- [ ] 4. 能力の追加
- [ ] 5. 設定ファイルと調整
