# Phase 6A 実装報告: Assembly 基盤（永続化・Level依存・再構築機構）

## 実装概要

Phase 6A では「Assembly 基盤のみ」を実装し、マルチブロック構造（2x2 / 3x3）は実装しない。
単一ブロック構成のまま、AssemblyId 永続化・Level 依存 Manager・再構築機構を整備した。

## 新規追加ファイル（3ファイル）

### 1. `AssemblyId.java`
アセンブリ識別子（UUID ラッパー）。
- `generate()` — 新規 UUID 生成
- `of(UUID)` — 既存 UUID から構築
- `read(CompoundTag, key)` — NBT から復元
- `write(CompoundTag, key)` — NBT に保存
- `equals` / `hashCode` 実装（UUID で等価判定）

### 2. `AssemblyInfo.java`
構造情報スナップショット。NBT 保存・読込機能を自身に持つ。
- **不変情報**: spec, center, blades, diameter, gridSize
- **将来拡張領域**: damage, pitch, health, inertia（現在は固定値、NBT 保存領域確保済み）
- `save(CompoundTag)` / `load(CompoundTag)` メソッド実装
- `withDamage / withPitch / withHealth / withInertia` ビルダーメソッド（Phase 7+ 用）

### 3. `PropellerAssemblyManager.java`
アセンブリの生成・検証・再構築を管理。**Level 依存・ステートレス**。
- `create(Level, spec, pos)` — 新規アセンブリ生成
- `forRegistration(spec)` — 登録時専用（Level 不要、SU 計算用）
- `rebuild(Level, NBT)` — chunk 再読込時に NBT から再構築
- `validate(assembly)` — 整合性検証
- `dispose(Level, assembly)` — 破棄（Phase 6B で DUMMY 解放処理を追加予定）
- **static Map 禁止**: ワールド跨ぎキャッシュを持たない
- **ステートレス**: インスタンスフィールドなし

## 改修ファイル（4ファイル）

### `PropellerAssembly.java`
- `AssemblyId` と `AssemblyInfo` を保持する構造に変更
- `fromInfo(AssemblyId, AssemblyInfo)` — Manager からの構築用（package-private）
- `id()`, `info()`, `isMaster(pos)` などのアクセサ追加

### `APPropellerBlockEntity.java`
- **`onLoad`**: chunk 読込完了時にアセンブリ確保
- **`read(NBT)`**: NBT から AssemblyId と AssemblyInfo を復元し、Manager 経由でアセンブリ再構築
- **`write(NBT)`**: AssemblyId と AssemblyInfo を NBT に保存
- **`onNeighborChanged`**: 隣接ブロック変化時に検証（Phase 6B で再構築処理を追加予定）
- **`remove`**: 破棄時に Manager が通知
- **tick から再構築呼出禁止**: tick は `assembly()` のキャッシュ取得のみ

### `APBlocks.java`
- SU 計算を `PropellerAssemblyManager.forRegistration(spec)` 経由に変更
- Level 不要の登録時専用パスを整備

## 責務分離（最終確定）

| レイヤ | 責務 | Phase 6A での実装 |
|---|---|---|
| BlockEntity | RPM 取得・向き取得・レベル取得・force 送信・AssemblyId 保持 | ✅ |
| PropellerAssembly | 構造情報保持・推力計算の委譲先 | ✅ |
| AssemblyInfo | 不変情報 + 将来拡張領域 + NBT save/load | ✅ |
| AssemblyId | UUID 識別子 + NBT read/write | ✅ |
| PropellerAssemblyManager | 生成・検証・再構築（Level 依存・ステートレス） | ✅ |
| BalanceModel | 推力・気流・効率の物理計算 | ✅（Phase 5 から不変） |
| ForceModel | Sable 物理系への force 変換・投入 | ✅（Phase 5 から不変） |

## 永続性保証

以下のすべての状況で AssemblyId が変化しない:

| 状況 | AssemblyId 保存先 | 復元方法 |
|---|---|---|
| ワールド再起動 | chunk NBT 内 BlockEntity データ | `read()` → `Manager.rebuild()` |
| chunk unload | chunk NBT（自動保存） | `read()` → `Manager.rebuild()` |
| /reload | chunk NBT | `read()` → `Manager.rebuild()` |
| BlockEntity 再生成 | chunk NBT | `read()` → `Manager.rebuild()` |

AssemblyId は単純な UUID として NBT に保存されるため、いかなる状況でも同一性が保証される。

## 再構築トリガ制限

| トリガ | 許可 | 理由 |
|---|---|---|
| `onLoad` | ✅ | chunk 読込完了時の正規タイミング |
| `read(NBT)` | ✅ | NBT 復元時の正規タイミング |
| `neighborChanged` | ✅ | 隣接ブロック変化時の整合性確認 |
| `tick` | ❌ | 毎 tick 再構築はパフォーマンス劣化 + 永続性保証のため禁止 |

## 制約遵守チェック

| 制約 | 状態 |
|---|---|
| BlockEntity は RPM 取得と force 送信のみ | ✅ 推力式は BalanceModel に委譲 |
| Assembly がサイズ・構造を管理 | ✅ PropellerAssembly + AssemblyInfo |
| BalanceModel が推力計算 | ✅ Phase 5 から不変 |
| ForceModel が Sable 変換 | ✅ Phase 5 から不変 |
| AssemblyManager が生成・検証・再構築 | ✅ |
| DUMMY BlockEntity を作らない | ✅ DUMMY BE なし（Phase 6A では DUMMY 自体なし） |
| BlockEntity は MASTER のみ | ✅ |
| MASTER のみ NBT 保存 | ✅ |
| AssemblyManager は static Map 禁止 | ✅ ステートレス |
| AssemblyManager は Level 依存 | ✅ 全メソッドが Level 引数 |
| AssemblyInfo に save/load 実装 | ✅ |
| 再構築は onLoad/read/neighborChanged のみ | ✅ tick から呼ばない |
| ForceModel 以外から Sable API 禁止 | ✅ |
| timeStep を必ず使用 | ✅ `ForceModel.computeForce(thrust, timeStep)` |
| substep 数に依存しない | ✅ Sable 既定の sable$physicsTick が substep ごとに呼ぶ |
| KineticNetwork への介入禁止 | ✅ |
| Stress 計算は初期化時のみ | ✅ `BlockStressValues.IMPACTS.register` は1回のみ |
| Mixin 禁止 | ✅ |
| 複数 MASTER 禁止 | ✅ Phase 6A では単一ブロックのみ |
| 中国語禁止 | ✅ 全ファイル日本語 |

## Phase 6A 成功条件チェック

| 条件 | 達成方法 |
|---|---|
| MASTER のみ BE | ✅ 単一ブロック構成、DUMMY BE なし |
| AssemblyManager が動作 | ✅ create / rebuild / validate / dispose 実装 |
| chunk 再読込で復元 | ✅ `read()` → `Manager.rebuild()` で AssemblyId 不変 |
| 推力計算変更で BE 変更不要 | ✅ BE は `assembly.computeThrust()` のみ呼出 |

## 将来拡張領域（Phase 7+ で使用）

`AssemblyInfo` に以下の保存領域を確保済み:

| フィールド | 現在値 | 将来用途 |
|---|---|---|
| `damage` | 0.0 | プロペラ損傷度（0.0 = 無傷、1.0 = 完全破損） |
| `pitch` | 0.0 | 可変ピッチ角度 [deg] |
| `health` | 1.0 | プロペラ耐久値 [0..1] |
| `inertia` | -1.0 | カスタム慣性モーメント倍率（-1.0 = 自動） |

これらは NBT に保存され、`with*` ビルダーメソッドで更新可能。

## ファイル構成

```
src/main/java/jp/aeroprops/
├ AeroPropellers.java
├ content/propellers/
│  ├ APPropellerBlock.java
│  ├ APPropellerBlockEntity.java          [改修]
│  ├ AssemblyId.java                      [新規]
│  ├ AssemblyInfo.java                    [新規]
│  ├ BalanceModel.java
│  ├ ForceModel.java
│  ├ PropellerAssembly.java               [改修]
│  ├ PropellerAssemblyManager.java        [新規]
│  ├ PropellerMaterial.java
│  ├ PropellerSize.java
│  └ PropellerSpec.java
└ index/
   ├ APBlockEntityTypes.java
   └ APBlocks.java                        [改修]
```

## 次フェーズ（Phase 6B）予告

Phase 6B では以下を実装予定:
1. 2x2 マルチブロック構造（DUMMY ブロック追加、ただし DUMMY は通常ブロックで BE なし）
2. 3x3 マルチブロック構造
3. MASTER 破壊時の DUMMY 自動 air 化
4. `neighborChanged` での本格再構築
5. `dispose` での DUMMY 解放処理

Phase 6A のアーキテクチャにより、Phase 6B でも推力計算・force 変換・AssemblyId 永続化は変更不要。
