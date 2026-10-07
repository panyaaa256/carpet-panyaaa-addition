# 差し込み手順

パッケージ名は `net.panyaaa.carpetpanyaaaaddition` 決め打ちで書いてある。
実際のものに一括置換してほしい。設定クラス名 `CarpetPanyaaaAdditionSettings` も同様。

## 1. ファイル配置

```
src/main/java/<pkg>/feature/handrestock/HandRestock.java
src/main/java/<pkg>/feature/handrestock/HandRestockState.java
src/main/java/<pkg>/feature/handrestock/HandRestockCommand.java
src/main/java/<pkg>/mixin/ServerGamePacketListenerImplMixin.java
```

## 2. Carpet ルールを 2 つ追加

既存の設定クラスに追記する。

```java
@Rule(categories = {SURVIVAL, FEATURE})
public static boolean serverSideHandRestock = false;

@Rule(
    categories = {SURVIVAL, FEATURE},
    options = {"-1", "4", "8", "16", "32"},
    strict = false,
    validators = HandRestockThresholdValidator.class
)
public static int serverSideHandRestockThreshold = -1;
```

`-1` が ping からの自動算出。正の値を入れるとその固定値になる。`0` で実質無効。

バリデータは既存の書き方に合わせてほしい。中身はこれだけでいい。

```java
public static class HandRestockThresholdValidator extends Validator<Integer> {
    @Override
    public Integer validate(CommandSourceStack source, CarpetRule<Integer> rule,
                            Integer newValue, String stringInput) {
        return (newValue >= -1 && newValue <= 64) ? newValue : null;
    }

    @Override
    public String description() {
        return "-1 for automatic (derived from ping), or 0-64 for a fixed threshold";
    }
}
```

## 3. mixins.json

サーバー側 mixin なので `mixins` 配列（`client` ではない）に入れる。

```json
"mixins": [
    "ServerGamePacketListenerImplMixin"
]
```

## 4. CarpetExtension のフック

既存の extension クラスに 4 行足す。

```java
@Override
public void onServerLoaded(MinecraftServer server) {
    HandRestockState.onServerLoaded(server);
}

@Override
public void onServerClosed(MinecraftServer server) {
    HandRestockState.onServerClosed(server);
}

@Override
public void onTick(MinecraftServer server) {
    HandRestock.onTick(server);
}

@Override
public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher,
                             CommandBuildContext context) {
    HandRestockCommand.register(dispatcher);
}
```

`onServerLoaded` / `onServerClosed` / `onTick` を既に実装しているなら、
中に 1 行足すだけ。

## 5. ルール説明の翻訳

Carpet の拡張は `canHasTranslations(String lang)` で辞書を返す方式。
既存の仕組みに合わせて以下のキーを足す。

```
carpet-panyaaa-addition.rule.serverSideHandRestock.desc
    Refills the held stack server-side before it runs out.
    Per-player opt-in via /handrestock on.

carpet-panyaaa-addition.rule.serverSideHandRestockThreshold.desc
    Remaining count at which the refill fires.
    -1 derives it from the player's ping.
```

## 6. 動作確認

```
/carpet serverSideHandRestock true
/handrestock on
```

その状態で PLAN.md の「6. 検証手順」を上から順に。特に 3（カーソル残留なし）と
4（アイテム総数の保存）は毎回見てほしい。

## 7. コンパイル前に名前を突き合わせる箇所

コード中に `NOTE(26.2)` コメントを入れてある。26.2 のマッピングを手元で
確認していないため、以下は実物と照合が必要。

| 箇所 | 使っている名前 | 代替 |
|---|---|---|
| `HandRestock#handSlot` | `Inventory#getSelectedSlot()` | 旧: `inventory.selected` フィールド |
| `HandRestock#handSlot` | `Inventory.SLOT_OFFHAND` | 値 40 の直書きでも可 |
| `HandRestock#effectiveThreshold` | `player.connection.latency()` | 旧: `ServerPlayer.latency` フィールド |
| Mixin | `handleUseItemOn` / `handleUseItem` | メソッド名の変更に注意 |
| Mixin | `packet.getHand()` | レコード化されていれば `packet.hand()` |
| 設定クラス | `@Rule(categories = ...)` | 既存ルールの書き方に合わせる |

`MAIN_INVENTORY_SIZE = 36` は定数で持たせてある。`Inventory.INVENTORY_SIZE` が
あるならそちらに差し替えてもいい。
