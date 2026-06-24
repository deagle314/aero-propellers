# Phase 6B 実装報告: 2x2 Assembly 実装

## 実装概要

Phase 6B では 2x2 マルチブロック構造を実装した。3x3 は禁止。MASTER 1 個 + DUMMY 3 個の構成。

## 新規ファイル（2ファイル）

### 1. `AssemblyLayout.java`
2x2 配置の DUMMY 相対位置を計算する。
- `grid2x2(Direction facing)` — FACING 別の DUMMY 相対位置リスト（3個）
- `isDummyPosition(masterPos, facing, checkPos)` — 有効 DUMMY 位置か判定
- 回転計算禁止: Minecraft 標準 Direction 座標を直接使用
- RotationTransform / Rotation / Mirror 禁止

#### 2x2 座標定義（MASTER 原点）

| FACING | DUMMY 1 | DUMMY 2 | DUMMY 3 |
|---|---|---|---|
| UP | (+1,0,0) | (0,0,+1) | (+1,0,+1) |
| DOWN | (-1,0,0) | (0,0,-1) | (-1,0,-1) |
| NORTH | (+1,+1,0) | (+1,0,0) | (0,+1,0) |
| SOUTH | (-1,+1,0) | (-1,0,0) | (0,+1,0) |
| EAST | (0,+1,+1) | (0,0,+1) | (0,+1,0) |
| WEST | (0,+1,-1) | (0,0,-1) | (0,+1,0) |

### 2. `APPropellerDummyBlock.java`
完全受動ブロック。
- `Block` 継承のみ
- BlockEntity 生成禁止（EntityBlock 実装なし）
- tick 禁止
- NBT 禁止
- neighborChanged 禁止
- onRemove 禁止
- IRotate 禁止（Kinetic 機能なし）
- Sable 連携禁止
- 描画専用

## 改修ファイル（5ファイル）

### `PropellerAssemblyManager.java`
- `create2x2(Level, spec, pos, facing)` 追加 — DUMMY 設置 + アセンブリ生成
- `validate(Level, assembly)` 追加 — ワールド整合性検証（DUMMY 存在確認）
- `dispose(Level, assembly)` 拡張 — 全 DUMMY を air 化
- ステートレス維持（static Map 禁止）
- Level 必須メソッド

### `AssemblyInfo.java`
- gridSize=2 を許可（gridSize=1 または 2 のみ有効）

### `APPropellerBlockEntity.java`
- `onLoad` — アセンブリ復元
- `read` — NBT から AssemblyId + AssemblyInfo 復元
- `write` — NBT に AssemblyId + AssemblyInfo 保存（MASTER のみ）
- `onNeighborChanged` — 検証実行、失敗時 `assembly = null`
- `remove` — Manager.dispose 呼出
- tick から validate/rebuild 禁止
- 自動修復・自動再構築禁止

### `APPropellerBlock.java`
- `neighborChanged` オーバーライド — BlockEntity の検証をトリガ

### `APBlocks.java`
- `PROPELLER_DUMMY` ブロック登録追加
- `getDummyBlockState()` メソッド追加

## 変更禁止ファイル（確認済み）

| ファイル | 状態 |
|---|---|
| `BalanceModel.java` | 変更なし |
| `ForceModel.java` | 変更なし |
| `AssemblyId.java` | 変更なし |

## MASTER / DUMMY 連携フロー

### 設置時
1. MASTER ブロック設置
2. MASTER BlockEntity.onLoad で ensureAssembly 呼出
3. Manager.create で単一ブロックアセンブリ生成
4. AssemblyId + AssemblyInfo を NBT 保存

### 2x2 構成時
1. Manager.create2x2 呼出
2. AssemblyLayout.grid2x2 で DUMMY 位置計算
3. DUMMY 位置に APPropellerDummyBlock 設置
4. AssemblyInfo に DUMMY 位置リスト保存
5. MASTER の NBT に保存

### 回転力供給時
1. シャフト → MASTER のみ接続
2. MASTER.getSpeed() で RPM 取得
3. assembly.computeThrust(rpm) で推力計算
4. ForceModel で Sable に force 送信（MASTER のみ）

### MASTER 破壊時
1. MASTER BlockEntity.remove() 呼出
2. Manager.dispose(level, assembly) 呼出
3. 全 DUMMY 位置を air 化
4. MASTER も air 化

### DUMMY 破壊時
1. DUMMY ブロック破壊（DUMMY は何もしない）
2. 次回 neighborChanged で MASTER が検知
3. Manager.validate(level, assembly) が false 返却
4. MASTER が assembly = null 設定
5. 推力停止
6. 自動修復・自動再構築禁止

### chunk 再読込時
1. MASTER BlockEntity.read() で NBT 復元
2. Manager.rebuild(level, compound) で assembly 再構築
3. AssemblyId 不変
4. onLoad で assemblyRebuilt フラグ設定

## 制約遵守チェック

| 制約 | 状態 |
|---|---|
| MASTER のみ BlockEntity | ✅ |
| MASTER のみ RPM 取得 | ✅ |
| MASTER のみ Force 送信 | ✅ |
| MASTER のみ NBT 保存 | ✅ |
| DUMMY は通常 Block | ✅ |
| DUMMY BlockEntity 禁止 | ✅ |
| DUMMY NBT 禁止 | ✅ |
| DUMMY tick 禁止 | ✅ |
| DUMMY Kinetic 禁止 | ✅ |
| DUMMY Sable 禁止 | ✅ |
| DUMMY→MASTER 通信禁止 | ✅ |
| MASTER→DUMMY 通知禁止 | ✅ |
| static Map 禁止 | ✅ |
| Level 跨ぎキャッシュ禁止 | ✅ |
| Mixin 禁止 | ✅ |
| Create 内部改変禁止 | ✅ |
| Sable 内部改変禁止 | ✅ |
| RotationTransform 禁止 | ✅ |
| ValidationResult 禁止 | ✅ |
| tick 再構築禁止 | ✅ |
| tick 検証禁止 | ✅ |
| DUMMY 探索禁止 | ✅ |
| 自動修復禁止 | ✅ |
| 自動再構築禁止 | ✅ |
| ForceModel 以外から Sable API 禁止 | ✅ |
| BalanceModel 以外で推力計算禁止 | ✅ |
| BalanceModel 変更なし | ✅ |
| ForceModel 変更なし | ✅ |
| AssemblyId 変更なし | ✅ |
| 中国語禁止 | ✅ |

## Phase 6B 終了条件チェック

| 条件 | 状態 |
|---|---|
| MASTER のみ BE | ✅ |
| MASTER のみ Force | ✅ |
| DUMMY は通常 Block | ✅ |
| chunk 再読込で AssemblyId 維持 | ✅ |
| MASTER 破壊で DUMMY 除去 | ✅ |
| DUMMY 破壊で推力停止 | ✅ |
| tick 負荷増加なし | ✅ |
| BalanceModel 変更なし | ✅ |
| ForceModel 変更なし | ✅ |
| Create 更新耐性維持 | ✅ |
| Sable 更新耐性維持 | ✅ |

## ファイル構成

```
src/main/java/jp/aeroprops/
├ AeroPropellers.java
├ content/propellers/
│  ├ APPropellerBlock.java               [改修: neighborChanged]
│  ├ APPropellerBlockEntity.java         [改修: neighborChanged 検証]
│  ├ APPropellerDummyBlock.java          [新規]
│  ├ AssemblyId.java
│  ├ AssemblyInfo.java                   [改修: gridSize=2 許可]
│  ├ AssemblyLayout.java                 [新規]
│  ├ BalanceModel.java
│  ├ ForceModel.java
│  ├ PropellerAssembly.java
│  ├ PropellerAssemblyManager.java       [改修: create2x2/dispose/validate]
│  ├ PropellerMaterial.java
│  ├ PropellerSize.java
│  └ PropellerSpec.java
└ index/
   ├ APBlockEntityTypes.java
   └ APBlocks.java                        [改修: DUMMY 登録]
```

## リソース追加

- `blockstates/propeller_dummy.json`
- `models/block/propeller_dummy.json`
- `models/item/propeller_dummy.json`
- `loot_table/blocks/propeller_dummy.json`
- `lang/en_us.json` / `lang/ja_jp.json` に DUMMY 追加

## Phase 7 以降の拡張可能性

Phase 7 で以下を追加可能（座標系は変更しない）:
- 3x3 大型プロペラ（AssemblyLayout に grid3x3 追加）
- 可変ピッチ（AssemblyInfo の pitch フィールド使用）
- 損傷モデル（AssemblyInfo の damage フィールド使用）
- 慣性モデル（AssemblyInfo の inertia フィールド使用）
- アニメーション
- パーティクル

BalanceModel / ForceModel / MASTER/DUMMY 構造は変更不要。
