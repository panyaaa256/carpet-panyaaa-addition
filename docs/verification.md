# parityOptimizations の検証手順

`docs/optimize_plan.md`の「検証計画」を、実際に手を動かす順番で書いたものです。各最適化は「結果が一致すること」（1と2）と「速くなること」（3）を別々に確かめ、両方を満たしたものだけリリースします。

## 1. 差分テスト（セルフチェック）

サーバーをJVMの起動オプション`-Dpanyaaa.selfcheck=true`付きで起動すると、セルフチェックが有効になります。この状態では、有効な最適化について元の処理も実行し、結果を比べて数えます。ゲームには元の処理の結果を使うので、検証中も挙動は変わりません（そのぶん重くなります）。

- ルールの値ではないので、利用者には見えません。起動オプションが無いときは`/panyaaa selfcheck`コマンドも登録されません。
- リリースするjarのまま検証できます。本番のサーバーでは、起動スクリプトの`java`と`-jar`の間に`-Dpanyaaa.selfcheck=true`を足します。
- 開発環境では`./gradlew :<バージョン>:runServer -PselfCheck`で有効になります（例: `./gradlew :26.3:runServer -PselfCheck`。Lithiumも入れるなら`-PwithLithium`も付ける）。`run/`はバージョン間で共有なので、そのバージョンのワールドを使います。
- 有効なときは、起動時のログに`[selfcheck]`の警告が出ます。検証が終わったら、起動オプションを外して再起動します。

```
（-Dpanyaaa.selfcheck=true 付きで起動）
/carpet parityOptimizations true
/carpet parityOptimizationsExclude none    # 一部だけ確かめるときは、それ以外を外す（例: piston-entity-push,piston-border）
/panyaaa selfcheck reset
（ワールドイーターを1時間動かす）
/panyaaa selfcheck
```

`/panyaaa selfcheck`は比較の組み合わせごとに1行で、比べた回数と、ずれの種類ごとの件数を表示します。ずれは重いものから順に1つだけ数えます。

| 種類 | 意味 |
| --- | --- |
| `match` | 完全に一致 |
| `set` | 壊すブロック（空気を除く）の集合が違う |
| `order` | 集合は同じで、並び順だけ違う |
| `air` | 並び順も同じで、空気の数（シャッフルの乱数消費）だけ違う |
| `count` | `explode()`の件数だけ違う |
| `value` | 位置の一覧ではない1つの値（ピストンのブロックエンティティがtickしてよいかの判定）が違う |

- 不一致は組み合わせごとに最初の20件だけ、座標などの詳細をサーバーログに`[selfcheck]`付きで出します。
- 比較の組み合わせ：`explosion/grid:actual`、`piston-entity-push/skip:actual`、`piston-border/direct:actual`。爆発の比較は、Lithiumがあれば Lithium の結果と、なければバニラの結果と比べたものです。
- `piston-entity-push/skip:actual`は、Lithiumの`entity.fast_retrieval`が有効なときは出ません。そのときはpiston-entity-pushが動かないためです（起動後に最初のピストンが動いたとき、サーバーログにそう出ます）。
- 合格の条件：1時間動かして、すべての組み合わせの不一致が0件。

## 2. ワールド比較

1. 同じバックアップを2つ用意する（A：`parityOptimizations false`、B：`parityOptimizations true`）。
2. それぞれで`/tick freeze`のあと`/tick step 6000`を実行し、終わったら`/save-all flush`して停止する。
3. リージョンファイルのブロック、エンティティの数と位置、インベントリーの中身を比べる。Parityのルールは完全一致が合格。
   - 対Lithiumの比較：A、Bとも Lithiumあり。
   - 対バニラの比較：A、Bとも Lithiumなし。
4. Statisticalのルールは、作物の成長数などを複数回測り、平均が誤差の範囲で一致すれば合格。

## 3. 性能計測（JFR）

- 条件：同じバックアップ、プレイヤーなし、`/jfr start`と`/jfr stop`のみ（sparkやjcmdの記録は動かさない）、各回30分以上。
- 順番：最適化なし→あり→なし（A→B→A）で、計測の順番によるばらつきを切り分ける。1つの最適化だけを測るときは、Bでそれ以外を`parityOptimizationsExclude`で外す。
- 集計：

```
java tools/jfr/JfrTickBreakdown.java debug/server-XXXX.jfr
java tools/jfr/JfrTickBreakdown.java debug/server-XXXX.jfr --frame ServerExplosion.calculateExplodedPositions
```

Server threadのサンプルを処理ごとに分け、割合と「割合×平均tick」の ms/tick を表示します。平均tickは`/jfr`が書く`minecraft.ServerTickTime`から求めます（`--mspt`で上書きできます）。`--frame`で、指定したメソッドがスタックのどこかにあるサンプルの割合を追加で表示します。

- 見る指標：平均・中央値・99%のtick、対象処理の ms/tick、割り当て量。
- 合格：対象処理の ms/tick が見込みの半分以上減り、それ以外の処理が増えていないこと。
- 2026-10-08 17:27の記録（コミット`7fac102`）で、計画の表の数値（サンプル189,624件、平均28.9ms、各処理の割合）を再現できることを確かめてあります。
