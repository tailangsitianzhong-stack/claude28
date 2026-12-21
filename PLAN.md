# Delvers' Realm — 開発計画

- 対象: Minecraft Java Edition 26.1.2 / Fabric (Loader 0.20.1, Fabric API 0.155.5+26.1.2)
- 言語/ビルド: Java 25, Gradle 9.9.4, Fabric Loom 1.20
- MOD ID: `delversrealm`（仮称。変更可）

## コンセプト
採掘・資源集めは超簡単に。仲間を集め、ダンジョンと新ディメンションを硬派に攻略する。
「採掘で楽に準備できる分、ダンジョンで試される」バランス。

## フェーズ
- **Phase 0**: 環境構築・空MODのビルド確認 ✅
- **Phase 1 (採掘)**: ベインマイナー ✅ / ドリルピック ✅ / オートピック / 鉱石レーダー / ポータブル倉庫
  - ドリル強化素材（ドリルコア）はダンジョン戦利品に限定（Phase 3 で入手経路を実装。現状はクリエイティブのみ）
  - ドリル: Mk.I 3x3（クラフト可）/ Mk.II 5x5 / Mk.III 7x7。ツルハシ・斧・シャベル・クワ兼用
- **Phase 2 (仲間)**: コンパニオン基盤 / 指示ホイール / 職業(戦士・鉱夫・僧侶→弓使い・斥候・建築士)
  - 死亡時は気絶→蘇生アイテムで復活、放置すると失う
- **Phase 3 (ダンジョン)**: 水晶の洞窟界 → ダンジョン生成(部屋プール) → ボス/罠/硬派調整 → 忘却の遺跡界 → 深淵の王国

## ビルド方法
Java 25 が必要。
```
export JAVA_HOME=/path/to/jdk-25
./gradlew build
```
成果物: `build/libs/delversrealm-<version>.jar`

## テスト
自動ゲームテスト（Fabric GameTest）でベインマイナー・ドリルの挙動を検証:
```
./gradlew runGameTest
```
