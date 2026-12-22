# 仲間の見た目

戦士・鉱夫・僧侶は、それぞれ専用のちびモデル・テクスチャ・モーションを持ちます（0.15.0〜）。

## 直し方（モデル・モーション）

1. `models/companions/<職業>.bbmodel` を Blockbench で直す（職業: `warrior` / `miner` / `priest`）
2. `python3 tools/import_bbmodel.py` を実行する（Python + numpy）
3. ビルドする

直した `.bbmodel` を渡してもらえれば、こちらで取り込みます。

### 守ること

- 形式は Modded Entity、箱UV（ミラーなし）、テクスチャは1枚をファイルに埋め込み
- テクスチャの面の大きさは、立方体の寸法を整数に**切り上げ**たもの
- 部品（グループ）の名前: `root` `body` `head` `closed_eyes` `right_arm` `left_arm` `right_leg` `left_leg`、武器は `axe` / `pickaxe` / `staff`

### モーションの名前

| 名前 | 使われるとき |
|---|---|
| `walk` / `run` | 移動（速さで切り替え） |
| `jump` | ジャンプ |
| `attack` | 攻撃（`mine`・`heal` がない職業の代わりにも使う） |
| `mine` | 採掘 |
| `heal` | 僧侶の回復 |
| `petted` | 撫でられたとき |
| `idle` | 立ち止まっているとき（なければ呼吸だけ） |
| `sit` | 待機モードのとき（なければ立ったまま） |

`idle` と `sit` は、入っていれば自動で使われます。

## リソースパックで色だけ変える

```
MyCompanionSkins/
  pack.mcmeta
  assets/delversrealm/textures/entity/companion/warrior.png
```

`pack.mcmeta` の例（84 は 26.1.2 用の番号）:

```json
{ "pack": { "description": "仲間スキン", "min_format": 84, "max_format": 84 } }
```
