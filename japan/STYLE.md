# 日本語版ショートの型

参考にした動画:「回復するmob 皆は何個知ってる？」(24.3秒、縦 9:16)。1コマずつ見て測った内容です。
画像・映像・チャンネルの文言は借りず、**形だけ**を使います。

## 画面 (1080×1920 に直した位置)

| 場所 | 縦の位置 | 内容 |
|---|---|---|
| 上の黒帯 | 0–420 | 固定タイトル2行。1行目は緑「回復するmob」、2行目は赤「皆は何個知ってる？」 |
| ゲーム画面 | 420–1494 | ほぼ正方形。一人称で、ホットバーが見える |
| 字幕 | 中心 約1281 | ゲーム画面の下寄り、ホットバーのすぐ上 |
| 下の黒帯 | 1494–1920 | 固定テロップ2行 (白「登録者○目標」、赤「現在○人」)。自分のチャンネルの本当の数字を書く |

タイトルと下の帯は最初から最後まで出たままです。文字は太字に黒ふち。

## 字幕

- 約1.2秒で1枚。24秒で15枚。短い言葉だけ (4〜10文字)。
- 出るときに「ポンッ」と拡大する (約68%→100%、0.23秒)。消えるときは一瞬。
- 色の使い分け: **白=事実** (「ネコは魚」)、**色=感想・あおり** (緑「これは常識」、黄「これも簡単」、赤「蘇生完了」)。
- 1項目は「事実→ひとこと」の2枚が基本。次の相手に移る間は字幕なしのこともある。

## 流れ

| 秒 | 内容 |
|---|---|
| 0–2.3 | つかみ。全員が並んだ引きの画で「回復できるモブ」「何体知ってる？」。**ここだけ声で読み上げ** |
| 2.3–20 | 1項目 約3.5秒 × 6。オオカミ→ネコ→ロバ→ラクダ→アイアンゴーレム→銅ゴーレム。有名なものから意外なものへ |
| 20–22.6 | 最後の項目のオチ「蘇生完了」 |
| 22.6–24.3 | 最初と同じ引きの画に戻り「皆は何個知ってる？」。冒頭につながってループする |

## 見せ方

- カット編集はほぼなく、カメラが次の相手へ歩いて (向いて) いく。
- 効果が目で分かる: 体力バーの数字が増える (30/40→40/40)。
- 手に持つアイテムを切り替えるので、何を使ったかがホットバーで分かる。
- BGM はテンポのある曲が最初から最後まで。全体の音量はとても大きい (-5 LUFS)。
  ツールは YouTube 向けの -14 LUFS に揃えます (大きすぎる音は下げて再生されるため)。

## 切り抜き風に足すもの (参考動画には無い)

この参考動画の冒頭はハイライトではなく「問いかけ」です。最初にハイライトを流すのは、日本語版で足す工夫にします。

1. 一番すごい瞬間を 2秒前後、大きい字幕付きで先に流す
2. 白く光って本編の最初へ
3. 本編は上の型どおり。最後は問いかけで終える

## 作り方

    python3 japan/jp_edit.py 元の動画.mp4 japan/scripts/台本.json 出力.mp4

ジャンプ動画は次の順で作ります (出力は `out/`)。

    python3 japan/jump_label.py 元の動画.mp4 out/jump_labeled.mp4 --teaser 21.6 24.6 out/jump_teaser.mp4
    python3 japan/voice.py japan/scripts/jump.json out/voice.wav --model Kokoroのフォルダ
    python3 japan/jp_edit.py out/jump_labeled.mp4 japan/scripts/jump.json out/jump_jp.mp4 --voice out/voice.wav

**読み上げは最初と最後の1文だけで、持ち主が自分で録音します。** 2つの録音は完成動画の時刻に合わせて1本にまとめます。 仕上げは `--voice` なしで作り、録音をもらったら `--voice 録音ファイル` で重ねます
(完成動画の 0 秒から始まる1本の音声)。`voice.py` は合成音声を頼まれたときだけ使います。

TNT動画は次の順です (`scripts/tnt.json`)。

    python3 japan/tnt_label.py 元の動画.mp4 out/tnt_labeled.mp4 --teaser 17.7 20.5 out/tnt_teaser.mp4
    python3 japan/jp_edit.py out/tnt_labeled.mp4 japan/scripts/tnt.json out/tnt_jp_novoice.mp4

速さ比べ動画 (別のチャットの `race`) は次の順です (`scripts/race.json`)。`race_label.py` の時刻と速さは `race` のコードの写しなので、
あちらを変えたら合わせます。

    python3 japan/race_label.py 元の動画.mp4 out/race_labeled.mp4
    python3 japan/jp_edit.py out/race_labeled.mp4 japan/scripts/race.json out/race_jp_novoice.mp4

ドリームハウス動画は画面に英語がないので、そのまま仕上げます (`scripts/dreamhouse.json`)。縦長の動画は `crop` で正方形に切ります。

    python3 japan/jp_edit.py 元の動画.mp4 japan/scripts/dreamhouse.json out/dreamhouse_jp_novoice.mp4

アイコンタクト動画は編集せず、画面の英語だけを日本語にします (帯もハイライトも付けません。要 opencv-python-headless, fonts-inter)。

    python3 japan/eye_label.py 元の動画.mp4 out/eyecontact_jp.mp4

ロボット対決の動画も画面に英語がないので、そのまま仕上げます (`scripts/overbuilt.json`)。切り抜きで投稿者名が消えるときは `mark` に書くと右下に書き直します。

    python3 japan/jp_edit.py 元の動画.mp4 japan/scripts/overbuilt.json out/overbuilt_jp_novoice.mp4

台本の時刻は元の動画の秒数です。`scripts/jump.json` が例です。

| 項目 | 意味 |
|---|---|
| `title` / `footer` | 上2行 / 下2行 (`footer` は省略可) |
| `highlight` | `from`, `to`, `text`, `color`, `say` (読み上げ)、`volume` (この区間のゲーム音の大きさ、声が埋もれるとき 0.3)。`video`+`video_starts` で絵だけ別の動画にできる。省略すると本編だけ |
| `captions` | `[開始, 終了, 文字, 色, 文字の大きさ(省略可)]`。色は white / red / green / yellow |
| `crop` | 元の動画の使う範囲 `[x, y, 幅, 高さ]` (省略可) |
| `fit` | `cover`=画面いっぱい (初期値)、`contain`=全体を入れて余白はぼかし |
| `narration` | 読み上げる文 `[開始, 終了, 文]` (`voice.py` が使う) |
| `tail` | 最後の絵を止めて延ばす秒数 (読み上げが収まらないとき) |
| `caption_y` | 字幕の高さ (省略時 1281) |
| `bgm` / `voice` | 重ねる曲と読み上げ音声のファイル (台本からの相対パス、省略可)。`bgm_volume` で曲の大きさ |

## 素材を作るチャットへのお願い

- 日本語版には、**英語の文字を焼き込んでいない映像**を書き出してください。ジャンプ動画の `edit.py` は隅に英語の名前と高さを描くので、描かない指定が必要です。
- ゲーム画面は正方形に近い形 (1080×1074) で撮ると、切れもぼかしもなく入ります。
- 一覧系の動画なら、体力や高さの数字が画面で変わるようにすると伝わりやすいです。
