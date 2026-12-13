# Celeritas/Nothirium Extra

Celeritas/Nothirium Extraは、**Celeritas・Nothirium向け**の非公式クライアントサイドアドオンで、OptifineやAngelicaのような幅広いQoLと最適化のビデオオプションをCeleritas/Nothiriumで使用できるようにすることを目指しています。

Actiniumの場合は  代わりに[こちら](https://github.com/Actinium-Dev/Actinium-Extra)をお使いください。(ActiniumとCleanroom0.6.xを代わりにサポートしてくださったことに感謝します。)

## Description

このModで追加されるゲーム内オプションの簡単な概要です。ビデオ設定に下の7つのページが追加されます。

- **アニメーション** — 水、溶岩、炎、ネザーポータル、その他のブロックのテクスチャアニメーションを、まとめて、または種類ごとにオン／オフ
- **パーティクル** — 全パーティクル、雨しぶき、ブロック破壊・採掘のパーティクルを切り替え。他MODのものも含め、パーティクルの種類ごとに出現率（0〜100%）を調整
- **空と雲** — 空、星（数も）、太陽、月、空の色を切り替え。雲は高さ・描画距離・大きさ・半透明モードを調整でき、1.21.6以降の新しい雲テクスチャ（Modern Clouds）も使用可能
- **天候と霧** — 雨・雪の表示と視界外の雨雪のカリングを切り替え。霧の開始位置や距離、奈落の霧を調整でき、ディメンションごとに個別設定も可能（盲目・水中・溶岩中の霧は常に維持）
- **描画と最適化** — 額縁、防具立て、絵画、ネームタグ、ピストン、ビーコン、エンチャントテーブルの本などの描画を制御。エンティティ／タイルエンティティの描画距離制限、額縁や看板のカリング、光源更新の停止、静的アイテムの頂点キャッシュ（実験的）など
- **HUDと情報** — FPS（平均／1% low／0.1% low）、座標、メモリ、時刻、ワールド経過日数、プレイ時間、エンティティ数、バイオームを画面に表示。位置、文字の見やすさ、行ごとの色を変更可能。F3画面の更新間隔の調整も
- **画面と操作** — メニュー・非フォーカス時・最小化時のFPS制限、トースト通知の切り替え、アイテムのツールチップへのMOD名表示、画面シェーダーの抑止、設定GUIの見た目や検索方式の切り替え

このほか、Celeritasの標準ビデオ設定にある「フルスクリーン」と「VSync」が、**画面モード（ウィンドウ／ボーダーレス／フルスクリーン）** と **VSync（オフ／オン／アダプティブ）** の3択に置き換わります。

各機能の詳細は下の「Features」をご覧ください。

## Requirements

### Required

- [Cleanroom Loader](https://download.cleanroommc.com/) 0.7.14-alpha or newer
- [Celeritas](https://github.com/kappa-maintainer/Celeritas-auto-build) 2.5.0-dev.2 or [Nothirium](https://www.curseforge.com/minecraft/mc-mods/nothirium) 0.4.9-beta


### Optional

- [AssetMover](https://www.curseforge.com/minecraft/mc-mods/assetmover) 2.5 or newer Modern Clouds 機能のテクスチャ取得に使用します

## Features

### Animations

- すべてのテクスチャアニメーションの切り替え

### Particles

- すべてのパーティクルの切り替え
- パーティクルクラスごとの出現率を調整
- バニラおよびMODのパーティクルクラスを自動検出

### Sky, Weather, and Colors

- 空の描画の切り替え
- 星の描画の切り替え
- 星の数の調整
- 太陽の描画の切り替え
- 月の描画の切り替え
- 雨と雪の描画の切り替え
- 雨・雪のカリング
- バイオーム固有の色の切り替え
- バイオーム固有の空の色の切り替え
- 奈落の霧（Void Fog）の切り替え

### Clouds

- 雲の描画の切り替え
- 雲の高さと描画距離の調整
- 雲のスケールの調整
- 雲の半透明モードの選択
- Modern Clouds: Minecraft 1.21.6 以降の新しい雲のテクスチャに置き換える

### Fog

- 霧の切り替え
- 霧の開始位置の調整
- 霧の距離の調整
- ディメンションごとの上書きの有効／無効
- ディメンションごとの霧の切り替え
- ディメンションごとの霧の開始位置の調整
- ディメンションごとの霧の距離の調整


### Entities and Item Frames

- 額縁の描画の切り替え
- 防具立ての描画の切り替え
- 絵画の描画の切り替え
- プレイヤーのネームタグの切り替え
- 額縁のネームタグの切り替え
- エンティティの描画距離の制限
- タイルエンティティの描画距離の制限
- 額縁のLOD
- 額縁の3面カリング
- 額縁に入った地図の背面カリング
- 実験的な静的アイテム頂点キャッシュ

### Block Rendering, Lighting, and Screen Effects

- ピストンの伸縮アニメーション描画の切り替え
- ビーコンビームの描画の切り替え
- ビーコンビームの高さをワールドの高さまでに制限
- エンチャントテーブルの本の描画の切り替え
- 看板の文字の背面カリングの切り替え
- 光源更新の切り替え
- バニラの画面シェーダー（スペクテイターモードの特殊視点など）の読み込みを抑止

### HUD and Overlays

- FPS の表示
- FPS の詳細表示（平均／1% low／0.1% low）
- 座標の表示
- デバッグ情報が制限されている場合でも座標を表示するオプション
- メモリ使用率の表示
- メモリ使用量の詳細表
- 現在時刻（ローカル時刻）の表示、12時間表記の切り替え
- ワールド経過日数の表示
- セッション時間（プレイ時間）の表示
- 読み込み済みエンティティ数の表示
- 描画中のエンティティ数の表示
- 現在のバイオームの表示
- HUD の各行ごとの文字色（RGB）を設定
- オーバーレイの表示位置の選択（左上／右上／左下／右下）
- オーバーレイ文字のコントラストの選択（なし／背景／影）


### Debugging, Tooltips, and Notifications

- F3 デバッグ画面の更新間隔を調整
- F3 プロファイラーの円グラフにレンダラー名を表示
- アイテムのツールチップに追加元MOD名を表示
- トースト通知の一括、または種類ごと（進捗／レシピ／チュートリアル／システム）の切り替え

### Window and FPS Controls

- 画面モードの選択（ウィンドウ／ボーダーレス／フルスクリーン）
- VSync の選択（オフ／オン／アダプティブ）
- ウィンドウ非フォーカス時のFPS制限
- ウィンドウ最小化時のFPS制限
- メニュー画面でのFPS制限

### Settings Screen and Controls

- 追加カテゴリ: アニメーション、パーティクル、空と雲、天候と霧、描画と最適化、HUD と情報、画面と操作
- 新しいGUI（デフォルト）と従来の Celeritas GUI を、検索エンジンとは独立して切り替え可能
- 新しいGUIでは HUD の色設定・ディメンション別の霧・MODごとのパーティクル設定を折りたたみ可能。折りたたまれた設定も検索対象
- Celeritas 向けに調整した Reese's Sodium Options GUI（ワイドレイアウト、MODアイコン／バージョン表示、スクロール可能なタブ、ツールチップ）
- 設定の検索
- 検索結果を元のMODページに表示したまま、`Enter` / `Shift+Enter` または `Tab` / `Shift+Tab` で順位付きの結果を巡回
- デフォルトでは RSO の検索を使用。利用可能な場合は Celeritas 内蔵の検索に切り替え可能
- オプションごとの「元に戻す」「デフォルトに戻す」ボタン（それぞれ表示／非表示を設定可能）
- 検索結果の件数を表示
- `Ctrl+F` で検索欄にフォーカス
- `Esc` またはクリアボタンで検索をクリア
- `Shift` を押しながらスライダー行の上でスクロールすると、設定された刻み幅で値を調整


## Credits

- FlashyReese — Creator of Sodium Extra and Reese's Sodium Options
- dima_dencep — Creator of Rubidium/Embeddium Extra
- Txni — Creator of Sodium Extras
- anviaan — Creator of Sodium Extra Information
- FxMorin — Creator of MoreCulling
- GTNHteam — Creator of Angelica
- Embeddedt — Creator of Celeritas and Embeddium
- Everyone who provided translation keys
- Claude — 開発の支援