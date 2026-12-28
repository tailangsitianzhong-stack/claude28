# レーザー避けMOD「Laser Dodge」(`laserdodge`)

YouTubeショート用。自分で遊んで撮る / 1回当たったら終わりのレベル制 / 後ろからの三人称 / コマンド1つで専用ステージ。

- 1 レーザー本体、当たり判定、基本の3種類(低い線・高い線・縦の線)✅ 0.1.0
- 2 残りの種類(回転・網目・極太ビーム)、専用ステージ、レベル進行 ✅ 0.2.0
  - レベル1: 足元・頭上 / 2: 縦 / 3: 網 / 4: 回転 / 5: 極太と、網の穴が低くなる(しゃがむ)
  - 回転と極太は単独で来る。ステージは上空の空気だけの所に建ち、`/laser remove` で自分のブロックだけ消す
- 3 縦型向けの表示、演出、効果音、カメラ、すぐ再挑戦、スティーブのコント ✅ 0.3.0
  - `/laser start` はレベル10の「ラスト1本」(ほぼ無理な壁)をよけるとクリア。`/laser endless` は終わりなし。R キーで同じものをもう一回
  - `/laser steve`: 台本は `Skit`(波の番号=スティーブの技)、姿は `Steve`+`Pose`、カメラと二度見は `Director`。`/laser steve self` は二度見を自分でやる
  - 0.4.0: `/laser steve` は一人称になった(スティーブは4.2ブロック前)。後ろからの視点は `/laser steve back`、`/laser steve back self`
  - 当たるとゲーム全体が1.2秒スロー(1人で遊んでいるときだけ、`/tick rate` と同じ仕組み)
  - 文字は 9:16 に切り抜いても残る幅に収める(`LaserHud`)。音は `tools/gen_laser_sounds.py`
- 4 テストと配布

## 仕組み
- `Wave` = 一緒に来る `Beam`(平面上の線分)の集まり。位置は経過tickだけで決まる
- 当たり判定はプレイヤー側(`LaserDodgeClient`)。描く位置と同じ計算を同じ瞬間に使う。サーバー(`LaserGame`)は出す順番・数・レベルを持つ
- テスト: `xvfb-run -a ./gradlew :lasers:runClientGameTest -Plasers`(実際のキー操作で最高速まで遊ぶ。`LASER_TEST=kinds|game|steve|back` で一部だけ)
- 配布: `./gradlew :lasers:assemble`、版は `gradle.properties` の `laser_version`
