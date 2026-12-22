# 迷宮に敵を追加する手順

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
| `guardian` | 最奥の最後の波に1体 | 体力80（人数で増加）・攻撃1.4倍・ノックバック耐性0.7。バニラの敵だけ名前と大きさ1.4倍も付く |

さらに全員に、深さに応じた体力（1部屋ごとに+8%）と攻撃力（+6%）、索敵範囲40が付く。

## 3. 作る時の注意
- 部屋の天井は低い所で6マス、通路は幅3×高さ4。**大きさは幅1.4×高さ3以内**が安全（守護者は高さ5まで）
- **ブロックを壊す・置く・爆発する敵は避ける**（迷宮の壁に穴が開く）
- 倒すと分裂・変身して別の個体になる敵は、分かれた個体が「残り何体」に数えられない。分裂させる場合は、新しい個体に
  エンティティタグ `delversrealm.dungeon` を付ける（`addTag(DungeonFight.TAG)`）
- 自分から消える（デスポーンする）処理は入れない
- ダメージは鉄〜ダイヤ装備の想定で1発4〜8程度。迷宮では回復できる総量が60しかない

## 4. 確認
`./gradlew runGameTest` の `everyRoleHasMonsters` が、タグの中身がすべて `Mob` かどうかを調べる。
実際の戦闘は `DR_CLIENT_TEST=dungeon ./gradlew runClientGameTest`。
