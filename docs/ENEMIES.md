# 迷宮に敵・ボスを追加する手順

迷宮の戦闘は「どの役割の敵を何体出すか」だけを決めていて、**どの敵がその役割かはデータ（エンティティのタグ）で決まります**。
新しい敵を作ったら、タグに ID を書き足すだけで迷宮に出ます。Java の変更は不要です。

## 1. 敵を登録する（作る側の作業）
- 普通の Fabric の敵として `EntityType` を登録する。クラスは `Mob` の子であること（`Monster` 推奨）
- 属性（`FabricDefaultAttributeRegistry`）を必ず登録する。`MAX_HEALTH` `ATTACK_DAMAGE` `MOVEMENT_SPEED` `FOLLOW_RANGE` があると下の補正が効く
- `MobCategory.MONSTER` にする（仲間が敵と認識する）
- ID の例: `delversrealm:crystal_golem`（パッケージは `com.delversrealm.enemy` など、`dungeon` 以外の場所に置くと競合しない）

## 2. タグに書き足す
`src/main/resources/data/delversrealm/tags/entity_type/dungeon/<テーマ>/<役割>.json`

```json
{ "values": ["minecraft:zombie", "delversrealm:crystal_golem"] }
```
バニラの敵を消して自作の敵だけにしてもよい。同じタグの中では同じ確率で選ばれる。

| テーマ | 意味 |
|---|---|
| `ruins` | 苔むした遺跡 |
| `crystal` | 晶石の霊廟 |
| `ember` | 熾火の砦（噴炎口が多いので、炎に強い敵が向く） |

| 役割 | 出方 | 迷宮側が自動で付ける効果 |
|---|---|---|
| `front` | 前衛。残り全部 | なし |
| `ranged` | 射手。約3分の1。プレイヤーから9マス以上離れて出る | なし |
| `heavy` | 重装。3部屋目以降に1体 | 体力1.7倍・大きさ1.15倍・ノックバック耐性0.6・速度0.85倍 |
| `support` | 支援。2部屋目以降に0〜1体、離れて出る | 3秒ごとに、見えている12マス以内の一番傷ついた味方を回復 |
| `guardian` | ボス部屋の1つ手前の部屋の、最後の波に1体 | 体力80（人数で増加）・攻撃1.4倍・ノックバック耐性0.7。バニラの敵だけ名前と大きさ1.4倍も付く |

| `boss` | 最奥の部屋に1体だけ。下の「ボス」を参照 | 体力は自分の基準値×人数（1人増えるごとに+50%）×仲間（1人ごとに+10%） |

さらに `boss` 以外の全員に、深さに応じた体力（1部屋ごとに+8%）と攻撃力（+6%）、索敵範囲40が付く。

## 3. 作る時の注意
- 部屋の天井は低い所で6マス、通路は幅3×高さ4。**大きさは幅1.4×高さ3以内**が安全（守護者は高さ5まで、ボスは幅3×高さ6まで）
- **ブロックを壊す・置く・爆発する敵は避ける**（迷宮の壁に穴が開く）
- 倒すと分裂・変身して別の個体になる敵は、分かれた個体が「残り何体」に数えられない。分裂させる場合は、新しい個体に
  エンティティタグ `delversrealm.dungeon` を付ける（`addTag(DungeonFight.TAG)`）
- 自分から消える（デスポーンする）処理は入れない
- ダメージは鉄〜ダイヤ装備の想定で1発4〜8程度。迷宮では回復できる総量が60しかない

## 4. ボス
ボス部屋・戦闘の進行・報酬は迷宮側にあります。**作るのはボス本体（モデル・動き・攻撃）だけ**です。登録したら
`tags/entity_type/dungeon/<テーマ>/boss.json` のバニラの代役を自分のIDに書き換えてください。

**部屋**: 23×23マスの八角形、天井14マス。中央から±6の位置に柱が4本（壊れない）。ボスは中央に出る。戦闘中は出入口が封印される。

**迷宮側がやること**
- 登場時の題字、画面上のボスバー（**ボス側で `ServerBossEvent` を作らない**。二重になる）
- 体力が2/3・1/3を下回ると次の段階へ: 近くのプレイヤーを吹き飛ばし、ボスは2秒間無敵、手下を呼ぶ（第3段階は回復役つき）
- 第2段階から床の攻撃: 光った床から1.5秒後に槍や炎が出る。ボス自身には当たらない。第3段階では部屋を横切る帯も加わる
- 部屋から出てしまったボスを中央へ戻す。全員が倒れるか逃げたら最初からやり直し
- ボスが死ぬと勝利。残った手下（`Enemy` を実装した Mob）はすべて消える

**本体で決めること**
- 基準の体力（目安250〜400。属性の上限は1024）、攻撃力（目安8〜14。補正は掛からない）、`KNOCKBACK_RESISTANCE`（目安0.8以上）
- 名前は `entity.delversrealm.<id>` の翻訳がそのまま題字とボスバーに出る
- **体力0で普通に死ぬこと**。第2形態は別のエンティティに置き換えず、同じエンティティのまま姿や動きを変える（消えると勝利扱いになる）
- 自分で `setInvulnerable` を切り替えない（段階の切り替えとぶつかる）

**段階に合わせて動きを変えたいとき**（任意）: エンティティのクラスに `com.delversrealm.dungeon.DungeonBoss` を実装する
```java
public class CrystalQueen extends Monster implements DungeonBoss {
	@Override public void onDungeonPhase(int phase) { /* 1=登場, 2=残り2/3, 3=残り1/3 */ }
	@Override public boolean usesRoomHazards() { return true; }  // false: 床の攻撃を止める
	@Override public boolean usesRoomHelpers() { return false; } // false: 手下を自分で呼ぶ
}
```

## 5. 忘却の遺跡界の守り手
大遺跡の敵はタグではなく、試練のスポナーの設定ファイルで決まります。
`data/delversrealm/trial_spawner/ruins/<stone|sand|mist>/<patrol|normal|ominous>.json`

- `stone`=苔むした都、`sand`=砂塵の王墓、`mist`=静寂の霧森
- `patrol`=入口の見張り、`normal`=遺跡の印を落とす守り手、`ominous`=不吉な予感が付いている時の守り手
- `spawn_potentials` に1行足すと出るようになる（`weight` は出やすさ）:
```json
{"weight": 3, "data": {"entity": {"id": "delversrealm:ruin_guard"}}}
```
- `loot_tables_to_eject` は変えない（印が出なくなり、宝物庫が開かなくなる）
- 部屋の高さは王墓で5マス。**大きさは幅1.4×高さ3以内**。スポナーから4マス以内に出る
- 生成スクリプトは、すでにあるこれらのファイルを上書きしない
- 普段から野外に湧かせたい場合は `worldgen/biome/<バイオーム>.json` の `spawners.monster` に足す。こちらは `tools/gen_forgotten_ruins.py` の `biome(...)` を直す（ファイルは上書きされる）。`SpawnPlacements` の登録も必要

## 6. 確認
`./gradlew runGameTest` の `everyRoleHasMonsters` が、タグの中身がすべて `Mob` かどうかを調べる。
実際の戦闘は `DR_CLIENT_TEST=dungeon ./gradlew runClientGameTest`、ボス戦は `DR_CLIENT_TEST=boss`（スクリーンショットは `build/run/clientGameTest/screenshots/`）。
遺跡界は `DR_CLIENT_TEST=ruins`。スポナーの設定が読めるかは `runGameTest` の `guardsAndVault` が調べる。
