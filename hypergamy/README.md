# Hypergamy (Minecraft 26.1.2)

全てのモブ・モンスターを白黒にするMOD。同じjarが Fabric でも NeoForge でも動く（Fabric API は不要、入れるのは遊ぶ人のPCだけ）。

- 白黒になる: プレイヤー以外の生き物すべて。着ている防具、光る目、キノコ牛のキノコ、スノーゴーレムのカボチャも。
- 色が残る: プレイヤー、モブが手に持っている物、炎、ダメージの赤、粒、ブロック。
- しくみ: テクスチャは変えない。モブを描く時だけ「白黒の濃さ」(0〜15) をダメージの赤の座標の空いた4ビットに入れ、`core/entity` のシェーダーが読む。`Grey.of` を変えればモブごとに色を戻せる。

作る: `JAVA_HOME=<JDK 25> ./gradlew build` → `build/libs/`。全モブを1体ずつ撮る試験: `xvfb-run -a ./gradlew runClientGameTest` → `build/run/clientGameTest/screenshots/`。
