# レーザー避けMOD「Laser Dodge」(`laserdodge`)

YouTubeショート用。自分で遊んで撮る / 1回当たったら終わりのレベル制 / 後ろからの三人称 / コマンド1つで専用ステージ。

- 1 レーザー本体、当たり判定、基本の3種類(低い線・高い線・縦の線)✅ 0.1.0
- 2 残りの種類(回転・網目・極太ビーム)、専用ステージ、レベル進行
- 3 縦型向けの表示、演出、効果音、カメラ、すぐ再挑戦
- 4 テストと配布

## 仕組み
- `Wave` = 一緒に来る `Beam`(平面上の線分)の集まり。位置は経過tickだけで決まる
- 当たり判定はプレイヤー側(`LaserDodgeClient`)。描く位置と同じ計算を同じ瞬間に使う。サーバー(`LaserGame`)は出す順番・数・レベルを持つ
- テスト: `xvfb-run -a ./gradlew :lasers:runClientGameTest -Plasers`(実際のキー操作で最高速まで遊ぶ)
- 配布: `./gradlew :lasers:assemble`、版は `gradle.properties` の `laser_version`
