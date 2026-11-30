# carpet-panyaaa-addition 最適化ルール追加計画

Oct 8, 2026 · @panyaaa

## 目的と前提

carpet-panyaaa-additionに、JFR計測で判明したボトルネックを狙う`optimized*`ルールを追加し、ネザーのワールドイーター稼働時の平均ティック（現状35.7ms）を30ms前後まで下げることを目標にします。

**根拠にした計測**（同一ワールド・プレイヤーなし・約58分、19:49と20:50の記録）では、Server threadの時間の内訳は次のとおりでした。

| 処理 | 1ティックあたり | 割合 |
| --- | --- | --- |
| TNTの爆発（Lithiumの光線計算） | 6.4 ms | 18% |
| チャンクのティック（ランダムティック等＋管理） | 8.9 ms | 25% |
| ブロックエンティティ（動くピストン） | 4.7 ms | 13% |
| ブロックイベント（ピストンの伸縮） | 4.7 ms | 13% |
| TNTの移動など | 3.1 ms | 9% |
| アイテム | 2.8 ms | 8% |
| 予約ティック（溶岩など） | 1.7 ms | 5% |
| リプレイの記録（除外あり） | 0.36 ms | 1% |

**ルールの基本方針**

- すべて既定値はオフ、カテゴリは`OPTIMIZATION`（＋必要に応じて`EXPERIMENTAL`）。
- 挙動差を「対バニラ」と「対Lithium」の2つの基準それぞれで3段階に分類し、ルールの説明文に両方を明記する。
  - **Parity**：基準と結果が完全に一致する（乱数の消費・処理順まで）。
  - **Statistical**：確率や期待値は同じだが、乱数列や同ティック内の順序が変わる。
  - **Cosmetic**：ゲームの挙動には影響せず、記録や表示だけが変わる。
- 比較の基準は「バニラ」と「Lithium 0.21.4を入れた状態」の2つを持ち、どのルールもその両方と一致するかを判定できるようにする。Lithium自体が爆発の処理順と乱数消費でバニラとずれているため、片方だけでは判断できない。
- 1つのルールは1つの最適化だけを切り替え、効果をJFRで個別に測れるようにする。
- 差分テストは、ずれを「集合が違う」「集合は同じで順番だけ違う」「乱数の消費回数だけ違う」に分けて記録し、どの程度の違いかを判断できるようにする（検証計画を参照）。

## 追加するルール一覧

最初に入れるべきは`optimizedExplosionGrid`で、爆発処理（6.4ms）の3〜4割をParityを保ったまま削れる見込みです。効果はすべて推定で、実装後にJFRで確かめます。

| 優先 | ルール名（仮） | 対象 | 見込み（ms/tick） | 対バニラ | 対Lithium |
| --- | --- | --- | --- | --- | --- |
| 1 | `optimizedExplosionGrid` | Lithiumの爆発光線計算のハッシュ構造を配列に | 2〜2.5 | `vanilla`モードでParity | `lithium`モードでParity |
| 2 | `optimizedBlockEntityTickCheck` | BEごとの「ティックしてよいか」確認をチャンク単位でキャッシュ | 約0.5 | Parity | Parity |
| 3 | `optimizedPistonBorderCheck` | 動くピストンBEでLithiumのワールドボーダーキャッシュを作らない | 約0.35 | Parity | Parity |
| 4 | `optimizedPistonEntityPush` | 押し出しのエンティティ検索を、空のセクションなら省略 | 最大0.3 | Parity | Parity |
| 5 | `optimizedLightTaskSubmit` | 光源計算の依頼をまとめて渡す | 0.2〜0.4 | 要検証 | 要検証 |
| 6 | `optimizedRandomTickSampling` | ランダムティックを二項分布で引く | 最大3 | Statistical | Statistical |
| — | （optimize-server-replay側） | リプレイのバッチ投入、区切りのストリーミング | 全記録時に0.5〜3.6 | Cosmetic | Cosmetic |

参考：Lithiumの爆発処理自体は、対バニラでStatisticalです（壊す候補の並び順と、空気を外すことによるシャッフルの乱数消費が違う）。

1〜5をすべて入れてParityの範囲で約3.5〜4ms、6を加えると最大で約7msの改善を見込んでいます。

## optimizedExplosionGrid（爆発の配列化）

Lithiumの`block_raycast`と同じ結果を、ハッシュ構造4つを配列に置き換えた自前実装で計算し、`calculateExplodedPositions`の先頭で結果を返します。爆発処理の約半分を占めていたハッシュの検索・登録・再ハッシュが、配列の読み書きになります。

**置き換えるもの**

| Lithiumの構造 | 役割 | 置き換え先 |
| --- | --- | --- |
| `Long2FloatOpenHashMap cachedResistances` | 耐性のキャッシュ | `float[] resistance`＋`int[] seenGen` |
| `Long2ReferenceOpenHashMap cachedBlockStates` | ブロック状態のキャッシュ | `BlockState[] states` |
| `LongOpenHashSet explodedPositions` | 空気を含む件数（`explode()`の戻り値） | `int[] explodedGen`＋カウンタ |
| `LongOpenHashSet touched` | 壊す候補 | `int[] touchedGen`＋`LongArrayList touchedOrder` |

**範囲と番号の計算**

- 届く距離の上限 reach = radius × 1.3 ÷ 0.225 × 0.3 （TNTで約6.9ブロック）。
- 立方体の1辺 S = ceil(2 × reach) + 2。`MAX_SIZE = 32`（radius≦約8）を超えたら何もせずLithiumに任せる。
- 番号 = ((x − x0) × S + (y − y0)) × S + (z − z0)。世界の高さの範囲外は、Lithiumと同じく光線をそこで終える。
- 配列は爆発ごとに消去せず、世代番号`gen`を増やすだけ。一周したときだけ`Arrays.fill`。
- セクションは1軸最大3個に収まるので、`LevelChunkSection[27]`にキャッシュしてチャンク検索も省く。

**Lithiumと完全に一致させるために写し取る仕様**

- 光線の順番（x→y→z、表面だけを`zIncrement`で回る）と、方向ベクトルの`float`演算。
- 1本の光線の中で「直前と同じブロックなら前回の耐性を使う」処理と、`strength`の引き算の順番。
- 空気の扱い（火を出さない爆発では候補から外す）と、エンドの出口ポータル付近の例外。
- `shouldBlockExplode`は、キャッシュが当たった場合も含めてLithiumと同じ回数だけ呼ぶ。
- **結果の並び順**：Lithiumは`LongOpenHashSet`の反復順でリストを作る。最後に`new LongOpenHashSet(0)`へ`touchedOrder`の順で入れ直してから取り出せば、内部の配置が同じになり並び順も一致する（対象は壊すブロックだけなので少数）。

**2つのモード**

ルールは真偽値ではなく`false` / `lithium` / `vanilla`の3択にし、どちらの基準に合わせるかを選べるようにします。配列による高速化はどちらのモードでも共通で、違うのは最後の結果の作り方だけです。

| 項目 | `lithium`モード | `vanilla`モード |
| --- | --- | --- |
| 空気のブロック | 火を出さない爆発では候補から外す | 候補に含める（`shouldBlockExplode`も呼ぶ） |
| 結果の並び順 | `LongOpenHashSet`に初出順で入れ直した順 | `HashSet<BlockPos>`に初出順で入れ直した順 |
| `explode()`の件数 | 空気を含む件数（Lithiumと同じ） | リストの件数（バニラと同じ） |
| シャッフルの乱数消費 | Lithiumと同じ | バニラと同じ |
| 使える条件 | Lithiumの`block_raycast`が有効なときだけ（無効なら`vanilla`に切り替えてログに出す） | 常に使える |

- `vanilla`モードの前提：爆発の耐性計算（`ExplosionDamageCalculator`）に副作用がないこと。バニラは1歩ごとに呼ぶが、配列版は同じブロックの2回目以降をキャッシュする。バニラの計算クラス以外が使われている爆発は、TISと同じく元の処理に任せる。
- 光線の順番、方向ベクトルの計算、世界の範囲外での打ち切りは、バニラとLithiumで同じなので共通にできる。

**Mixinの差し込み方**

```java
@Mixin(value = ServerExplosion.class, priority = 950)
public abstract class ServerExplosion_optimizedGridMixin {
    @Inject(method = "calculateExplodedPositions", at = @At("HEAD"), cancellable = true)
    private void panyaaa$grid(CallbackInfoReturnable<List<BlockPos>> cir) {
        GridMode mode = PanyaaaSettings.optimizedExplosionGrid;  // OFF / LITHIUM / VANILLA
        if (mode == GridMode.OFF) return;
        if (CarpetSettings.optimizedTNT) return;            // Carpetの処理に譲る
        ExplosionGrid g = ExplosionGrid.acquire();          // 使用中ならnull（再入保護）
        if (g == null || !g.begin(this.center, this.radius, this.level)) return;
        try {
            cir.setReturnValue(g.collect((ServerExplosion)(Object)this, mode));
            this.panyaaa$explodedCount = g.explodedCount();
        } finally { g.release(); }
    }

    // Lithiumは explode() 内の List.size() を自分の件数に差し替えている。
    // 先頭で打ち切るとその件数が0になるので、戻り値を上書きする。
    @ModifyReturnValue(method = "explode", at = @At("RETURN"))
    private int panyaaa$fixCount(int original) {
        return this.panyaaa$explodedCount >= 0 ? this.panyaaa$explodedCount : original;
    }
}
```

- 優先度950は、TISの`optimizedTNTHighPriority`（900）より後、LithiumとCarpet（どちらも1000）より前。
- Lithiumが入っていない、または`world.explosions.block_raycast`が無効な環境では、`lithium`モードの基準が存在しないので、起動時に検出して`vanilla`モードで動かし、そのことをログに出す。
- `explode()`の戻り値はパケットのブロック件数（パーティクル）に使われると推定されるので、件数も合わせる。用途は実装時にソースで確認する。

## ブロックエンティティとピストンのルール

ピストン関連（約9.4ms）のうち、置き換えと更新通知の本体は触らず、その周りの確認とキャッシュのコスト（合計約1.2〜1.5ms）だけを削ります。どれもParityです。

**optimizedBlockEntityTickCheck（約0.5ms）**

- 対象：Lithiumの`optimizedShouldTick`経由で、BEごとに`ChunkTicketManager`の`Long2ByteOpenHashMap`を引いている処理（Server threadの1.6%）。
- 方法：`tickBlockEntities`の開始時に小さな`Long2ByteOpenHashMap`（チャンク座標→判定結果）を用意し、チャンクごとに1回だけ判定して使い回す。終了時に`clear()`。
- 根拠：チケットのレベルはチャンク管理の更新でまとめて反映されるので、BEの処理中は変わらない。実装前に、BEの処理中にチケットを即時反映する経路がないかソースで確認する。
- 差し込み先：Lithiumの差し替えと競合しないよう、下層の`ServerLevel.``shouldTickBlocksAt(long)（class_3218.method_39425、名前はマッピングで要確認`）に`@WrapMethod`で差し込む。

**optimizedPistonBorderCheck（約0.35ms）**

- 対象：Lithiumの`cachedCanTickBlockEntity`が、BEごとにワールドボーダーへリスナーを登録する処理（`startWorldBorderCaching`、Server threadの0.8〜1.0%）。
- 方法：`PistonMovingBlockEntity`のときだけ、キャッシュを作らず`WorldBorder.isWithinBounds`を直接呼ぶ。動くピストンのBEは2〜3ティックで消えるので、準備が毎回無駄になっている。
- 実装前に確認：Lithiumが登録したリスナーをBEの削除時に外しているか。外していなければメモリーリークで、このルールがその対策にもなる。

**optimizedPistonEntityPush（最大0.3ms）**

- 対象：動くブロックが毎ティック行うエンティティ検索（`PistonMovingBlockEntity.moveCollidedEntities`内の`getEntities`、Server threadの0.9%）。
- 方法：検索範囲がかかるエンティティのセクション（`EntitySectionStorage`）がすべて空なら、検索せず空のリストを返す。結果は必ず同じ。
- TNTやアイテムが近くにいる場合は効果が小さいので、優先度は低め。

**optimizedLightTaskSubmit（0.2〜0.4ms、要検証）**

- 対象：`setBlockState`のたびに`ThreadedLevelLightEngine.checkBlock`がタスクを投入し、そのたびに`ForkJoinPool.signalWork`でスレッドを起こしている処理。
- 方法：同じティック内の依頼を順番どおりにため、ティックの区切りでまとめて渡す。
- リスク：光源の結果を同じティック内で読む処理があると結果が変わる。光源エンジンの実行タイミング（`runUpdates`）との関係を調べてから着手する。

## 乱数列が変わるルール（Statistical）

乱数の並びが変わる最適化は、説明文の先頭に「乱数列がバニラと異なる」と書き、`EXPERIMENTAL`カテゴリにも入れてParityのルールとはコマンド上でも区別します。初期は次の1つだけを扱います。

**optimizedRandomTickSampling（最大約3ms）**

- 対象：`ServerLevel.tickChunk`のランダムティック（ランダムティックとその周辺で約4.4ms）。全体で最も重いメソッド（パレットからのブロック取得）の多くがここから呼ばれている。
- 方法：セクションのランダムティック対象ブロック数をkとすると、`randomTickSpeed`回の試行で当たる回数は二項分布 B(n, k/4096) に従う。当たりの回数だけを乱数で決め、対象ブロックの位置一覧から直接選ぶ。
- 必要なもの：セクションごとの「対象ブロックの位置一覧」。`setBlockState`で差分更新し、セクションの読み込み時に作る。ワールドイーターは書き換えが多いので、更新コストも計測対象にする。
- 変わらないもの：各ブロックがランダムティックされる確率、つまり作物の成長速度や氷の融解などの期待値。
- 変わるもの：ワールドの乱数の消費回数。同じティック内で同じブロックが2回選ばれる確率は、重複ありで引けばバニラと同じにできる。
- 注意：液体のランダムティック（溶岩の延焼など）も同じ抽選で行われるので、ブロックと液体で別々に一覧を持つか、両方をまとめた一覧にする。

除外した候補：アイテムのまとめ範囲の拡大、エンティティの活性化範囲、光線の本数の削減は、装置の効率や動作が変わるので入れません。

## リプレイ関連（optimize-server-replay側）

ServerReplayへの手入れはcarpet-panyaaa-additionのルールではなく、optimize-server-replayの設定として実装します。全記録（entity・block\_actionあり）と除外ありの差は平均3.6msで、うち0.72msがServer thread上の直接コスト、残りは大きなバッファによるGCとキャッシュの競合と見ています。

| 優先 | 改善 | 対象（計測値） | 見込み |
| --- | --- | --- | --- |
| 1 | 記録をティック単位でまとめて渡す | `writeActionAsync`と`writeMovement`の`LinkedBlockingQueue.signalNotEmpty`（0.52ms） | 約0.5ms |
| 2 | 1件ごとの`CompletableFuture`をやめる | `supplyAsync`・`thenApply`（約0.1ms） | 約0.1ms |
| 3 | 区切りをメモリーに溜めず一時ファイルへ書き出す | 生きている`byte[]`約900MB、100ms超のGC停止12回 | 最大2.8ms＋スパイク解消 |
| 4 | スナップショットを分割・非同期化 | 5分ごとに0.4〜0.6秒の処理が集中 | 一時的な遅延の解消 |
| 5 | 除外判定の高速化 | `shouldIgnorePacket`の`HashMap$TreeNode`検索（0.06〜0.09ms） | 数十µs |
| 6 | `Instant.now()`をティックに1回 | `getRecordingLength`（0.04ms） | 0.04ms |

- 1の実装：Server threadだけが触る`ArrayList`に記録をため、`END_SERVER_TICK`で1回だけ`executor.execute`する。順番は保たれる。書き出しスレッドを起こす回数が「パケット数」から「1ティック1回」になる。
- 3の確認事項：Flashback形式で区切りの先頭に書くもの（スナップショットの大きさなど）を、本体を書いた後から埋められるか（`FileChannel`で先頭に戻って書く、または一時ファイルを連結）。
- 4の確認事項：`ClientboundLevelChunkWithLightPacket`はコンストラクタ内でセクションをバイト列にすることをプロファイルで確認済み。Server threadでは`PalettedContainer.copy()`だけ行い、バイト列化は別スレッドで行えるかを検討する。
- BlockUpdateBufferは今回の計測ではサンプルが0件だった。導入する場合は、パケットの生成はServer thread、エンコードは書き出しスレッドという分け方にする。

## 互換性とMixinの方針

他ModのMixinで追加されたメソッドやフィールド（Lithiumの`traverseBlock`など）は直接の差し込み先にせず、バニラのメソッドに差し込んで自前実装に切り替えます。Lithiumの更新で壊れにくくするためです。

| 相手 | 影響するルール | 対応 |
| --- | --- | --- |
| Lithium 0.21.4 | 爆発、BEの確認 | 起動時に対象のLithiumオプション（`mixin.world.explosions.block_raycast`など）が有効かを確認し、前提が崩れていればそのルールを無効化してログに出す |
| Carpet `optimizedTNT` | 爆発 | 有効なら何もしない（Carpetに譲る） |
| TIS `optimizedTNTHighPriority` | 爆発 | 優先度900で先に切り上げるので、上と同じく譲る |
| TIS `tntRandomRange` | 爆発 | 優先度800でワールドの乱数を差し替える。爆発は`level.random`をその場で読むので、そのまま共存できる |
| Carpet `explosionNoBlockDamage` | 爆発 | 有効なら空のリストではなく何もしない（Carpet側が`interactWithBlocks`で空にする） |
| Carpet・TISの爆発ロガー | 爆発 | Carpetの`eLogger`は`interactWithBlocks`で動くので影響なし。実機で確認する |
| Carpet `movableBlockEntities` | ピストン | `setBlockState`の差し替えには触れない |

- 優先度：爆発は950。他は既定の1000でよい。
- 対象がない場合に備え、LithiumやCarpetのクラスを参照するMixinは`require = 0`にし、`IMixinConfigPlugin`でModの有無を見て適用を切り替える。
- ルールの切り替えはティックの途中でも安全にする。爆発は1回の計算の中で完結し、BEのキャッシュは毎ティック`clear()`するので、状態が残らない。
- ルール名は既存のルール（TISの`optimizedFastEntityMovement`など）と重ならないものを選ぶ。

## 検証計画

各ルールは「結果が一致すること」と「速くなること」を別々に確かめ、両方を満たしたものだけリリースします。

**1. 差分テスト（Parityのルール）**

- デバッグ用のルール`optimizedRulesSelfCheck`を用意し、有効なときは新旧両方の処理を実行して結果を比べる。
- 爆発：1回の爆発について、次の4つを計算して比べる。光線の計算はワールドを変えないので、乱数のシードを保存し、計算ごとに元に戻せば何回でも計算できる。
  1. 配列版（`lithium`モード）
  2. 配列版（`vanilla`モード）
  3. バニラの参照実装：バニラの`calculateExplodedPositions`をそのまま移植した検証専用のコード。Lithiumが入っていると本物のバニラの処理は動かないため。
  4. 実際の処理：最後に乱数を戻してから元の処理（Lithium入りならLithium）をそのまま動かし、`RETURN`で結果を受け取る。ゲームにはこの結果を使うので、検証中も挙動は変わらない。
- 比較の組み合わせ：1と実際の処理（Lithium）、2と参照実装、それに参照実装とLithium。最後の組み合わせで、Lithium自体がバニラとどうずれているかも実測できる。
- ずれの分類：「壊すブロックの集合が違う」「集合は同じで並び順だけ違う」「並び順も同じで、空気の数（シャッフルの乱数消費）だけ違う」「`explode()`の件数だけ違う」の4種類で数え、`/panyaaa selfcheck`で組み合わせごとの件数を表示する。
- 実装時の確認事項：同じ`RETURN`でLithiumの処理より後に動く優先度になっているか。ワールドの乱数のシードを取り出して戻す方法（リフレクションが必要になる可能性がある）。
- BEの確認：キャッシュの結果と、毎回引いた結果を比べる。
- 不一致が出たら、座標・光線の番号・両方の値をログに出す。ワールドイーターを1時間動かして不一致0件を合格とする。

**2. ワールド比較（全体の挙動）**

- 同じバックアップから、`/tick freeze`と`/tick step 6000`で同じティック数だけ動かす。
- ルールあり／なしで、リージョンファイルのブロック、エンティティの数と位置、インベントリーの中身を比べる。Parityのルールは完全一致が合格。対Lithiumは「Lithiumあり、ルールなし」と、対バニラは「Lithiumなし、ルールなし」のサーバーと比べる（対バニラの比較では、Lithiumを外した環境で\`vanilla\`モードを動かす）。
- Statisticalのルールは、作物の成長数などを複数回計測し、平均が誤差の範囲で一致すれば合格。

**3. 性能計測（JFR）**

- 条件：同じバックアップ、プレイヤーなし、`/jfr`のみ（sparkやjcmdの記録は動かさない）、各回30分以上。
- 順番：ルールなし→あり→なし（A→B→A）で、計測の順番によるばらつきを切り分ける。
- 見る指標：平均・中央値・99%のティック、対象処理の1ティックあたりのms、割り当て量。
- 合格：対象処理のmsが見込みの半分以上減り、それ以外の処理が増えていないこと。
- 集計には今回使った分類スクリプト（Server threadの処理ごとの割合×平均ティック）を使う。

## 実装順序とマイルストーン

&#91;embedded content: 実装の段階 · 5段階と次に進む条件\]

M1の検証の枠組みを先に作り、効果が最も大きいM2を次に入れます。M4は別ModなのでM2、M3と並行して進められます。
