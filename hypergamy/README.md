# Hypergamy (Minecraft 26.1.2)

全てのモブ・モンスターを白黒にし、顔にドクロを貼るMOD。同じjarが Fabric でも NeoForge でも動く（Fabric API は不要、入れるのは遊ぶ人のPCだけ）。

- 白黒になる: プレイヤー以外の生き物すべて。着ている防具、光る目、キノコ牛のキノコ、スノーゴーレムのカボチャも。
- 色が残る: プレイヤー、モブが手に持っている物、炎、ダメージの赤、粒、ブロック。
- しくみ: テクスチャは変えない。モブを描く時だけ「白黒の濃さ」(0〜15) をダメージの赤の座標の空いた4ビットに入れ、`core/entity` のシェーダーが読む。`Grey.of` を変えればモブごとに色を戻せる。
- ドクロ (`Face.java`): 平らな1枚絵。顔の場所と大きさはモデルの頭の箱から自動で測り、頭と一緒に動く。目が横にもある動物は、見ている側へ横まで回る（後ろには回らない）。測れないものだけ `find` に手で書いてある。
- ドクロの絵は `tools/skull.py` で描いたもの。形は [Twemoji](https://github.com/twitter/twemoji) のドクロ (CC-BY 4.0)。

作る: `JAVA_HOME=<JDK 25> ./gradlew build` → `build/libs/`。全モブを1体ずつ撮る試験: `xvfb-run -a ./gradlew runClientGameTest` → `build/run/clientGameTest/screenshots/`（`MOBS=baby` 子ども、`MOBS=side` 横、`MOBS=behind` 後ろ）。
