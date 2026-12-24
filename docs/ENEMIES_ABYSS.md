# 深淵の王国に敵・ボスを追加する手順

[ENEMIES.md](ENEMIES.md) の続きです。敵の登録方法・役割・大きさの制限・ボスの約束事はそちらと同じで、ここには深淵の王国だけの違いを書きます。
今は専用の9体が入っています（一覧は PLAN.md の Phase 10）。1〜3 のファイルは生成スクリプト `tools/gen_abyss_realm.py` が書くので、変える時はスクリプトの方を直します。

## 1. 王城の迷宮（タグ）
`data/delversrealm/tags/entity_type/dungeon/abyss/<役割>.json`（`front` `ranged` `heavy` `support` `guardian` `boss`）

- 本道は10部屋（ほかに休憩と宝の脇道）。普通の迷宮より深いので、深さの補正（体力+8%・攻撃+6%／部屋）が大きく掛かる
- `guardian` は3体出る（3・6・9番目の部屋）。今は深淵の近衛騎士
- 迷宮の敵どうしは攻撃が当たらない（矢の流れ弾で王が削れない）。これは全テーマ共通

## 2. 地上の守り手（試練のスポナー）
`data/delversrealm/trial_spawner/abyss/<patrol|normal|ominous>.json`

| ファイル | 場所 | 数 |
|---|---|---|
| `patrol` | 王城の中庭に2基。補給品を落とす | 6体、同時3体 |
| `normal` | 封印の塔の中央に1基。「深淵の証」を落とす | 10体、同時4体 |
| `ominous` | 不吉な予感が付いている時の塔と中庭 | 15体、同時5体 |

- `spawn_potentials` に1行足すと出るようになる。`loot_tables_to_eject` は変えない（証が出なくなり、王城が開かなくなる）
- 塔の中は半径7マスの円形、天井8マス。スポナーから4マス以内に出る

## 3. 野外の敵
`tools/gen_abyss_realm.py` の各バイオームの `spawners`（JSON は上書きされる）。空はずっと夜で、敵は日光で燃えない。
`SpawnPlacements` の登録も必要。

- `ashen_waste`=灰の荒野、`pale_thicket`=白枯れの森、`sculk_fen`=蠢く沼原

## 4. 深淵の王（ボス本体）
`dungeon/abyss/boss.json`。今は `delversrealm:abyss_king`（`AbyssKing`）。

**部屋（玉座の間）**: 27×27マスの八角形、天井17マス。奥に玉座と壇があり、王は中央に出る。大きさは幅3×高さ6まで。

**他のボスと違う所**
- 床の攻撃は第1段階から始まる（他は第2段階から）。狙い撃ちの床に加え、中央から広がる輪が出る。当たると衰弱が付く
- 勝つと玉座が消え、帰りの門と宝箱が出る。初回は「深淵の王冠」、サーバー全員に討伐の知らせ
- 体力は本体で決める。テーマの補正（1.25倍）が掛かって450
- 床の攻撃は、王が床の術を使った時だけ起きる（`DungeonBoss#commandsFloor` と `raisesFloor`）
- 自前の床攻撃を使うなら `DungeonBoss#usesRoomHazards` で `false` を返す

## 5. 確認
- `./gradlew runGameTest` の `everyRoleHasMonsters`（タグの中身）と `guardsAndVault`（スポナー）
- `DR_CLIENT_TEST=castle ./gradlew runClientGameTest`: 王城の祭壇から討伐・帰還まで
- `DR_CLIENT_TEST=abyss`: 深淵の門・野外の敵・封印の塔、`DR_CLIENT_TEST=abyss_view`: 王城と塔に歩いて入れるか、風景の撮影
