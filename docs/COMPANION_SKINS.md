# 仲間のスキン

仲間はすべて女の子で、職業ごとに8種類の見た目があります（髪型・髪色・目の色・肌の色が違う）。

![一覧](companion_skins_preview.png)

## 形式

- **標準のマイクラ用スキン（64×64、細腕＝Alex型）** と同じ形式です。一般的なスキンエディタ（Blockbench、NovaSkin など）で「細腕(Slim/Alex)」を選べばそのまま開いて描き直せます。
- ファイル: `src/main/resources/assets/delversrealm/textures/entity/companion/<職業>_<番号>.png`
  - 職業: `warrior`(戦士) / `miner`(鉱夫) / `priest`(僧侶)、番号: `0`〜`7`
- ゲーム内では 1.5 ブロックの大きさに縮小して表示されます（当たり判定 0.5×1.5）。防具もそのまま着られます。

## UVテンプレート

![テンプレート](companion_skin_template.png)

| 記号 | 面 |
|---|---|
| T | 上 |
| B | 下 |
| R | 右 |
| F | 前（色が明るいところ） |
| L | 左 |
| K | 後ろ |

- `head / body / rarm / larm / rleg / lleg` が素体（透明にしないこと）
- `hat / jacket / rsleeve / lsleeve / rpants / lpants` は一回り大きい外側の層（透明OK）。髪のボリューム、スカート、ベール、ヘルメットなどはここに描いています

## 自分で描いたスキンに差し替える方法

**リソースパック** を使えば MOD を作り直さずに差し替えられます。

```
MyCompanionSkins/
  pack.mcmeta
  assets/delversrealm/textures/entity/companion/warrior_0.png   ← 差し替えたいファイルだけ置く
```

`pack.mcmeta` の例:

```json
{ "pack": { "description": "仲間スキン", "min_format": 84, "max_format": 84 } }
```

フォルダを `resourcepacks` に入れて、ゲームの「リソースパック」から有効にします（84 は 26.1.2 用の番号です）。
または、描いた PNG を渡してもらえれば MOD に組み込みます。

## 自動生成スクリプト

今のスキンは `tools/gen_companion_skins.py`（Python + Pillow）で生成しています。色や組み合わせは `LOOKS` / `HAIRS` / `EYES` を変えて再実行すれば作り直せます。

```
python3 tools/gen_companion_skins.py --template
```

既存の MOD のテクスチャは一切使っていない、このMOD用のオリジナルです。
