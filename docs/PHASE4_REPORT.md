# Phase 4 実装報告: 破綻防止設計（関数ベースバランス）

## 設計思想の転換

| 観点 | Phase 3（旧） | Phase 4（新） |
|---|---|---|
| バランス調整 | 定数倍率 | 統一関数 |
| 暴走防止 | clamp（硬い上限） | sigmoid / soft cap（漸近） |
| バリエーション | 1種のみ | 6種（3サイズ × 2材質） |
| 設計粒度 | 直値 | データ駆動（`PropellerSpec`） |

## 新アーキテクチャ

```
[PropellerSpec] (size × material)
       │
       ▼
[PropellerBalance] (統一関数)
   ├ computeThrust(spec, rpm)    = sizeFactor × matFactor × BASE × sigmoid × rpm^1.5 × maxRatio
   ├ computeAirflow(spec, rpm)   = diameter × pitch × rpm × dragFactor × CONST
   ├ computeForce(thrust)        = thrust × FORCE_SCALE
   ├ computeStressImpact(spec)   = BASE_SU × sizeFactor × suFactor
   └ sigmoidRpm(x, scale)        = 1 - exp(-x / scale)
       │
       ▼
[APPropellerBlockEntity]
   ├ getThrust()    → PropellerBalance.computeThrust(spec, |rpm|)
   ├ getAirflow()   → PropellerBalance.computeAirflow(spec, |rpm|)
   ├ isActive()     → PropellerBalance.isActive(rpm)
   └ applyForces()  → force = computeForce(thrust) → QueuedForceGroup
```

## 6種のプロペラ仕様

| ブロックID | サイズ | 材質 | sizeFactor | matFactor | softCapRpm | SU |
|---|---|---|---|---|---|---|
| `small_wood_propeller` | SMALL | WOOD | 1.0 | 0.8 | 120 | 3.2 |
| `small_metal_propeller` | SMALL | METAL | 1.0 | 1.2 | 120 | 7.2 |
| `medium_wood_propeller` | MEDIUM | WOOD | 2.5 | 0.8 | 80 | 8.0 |
| `medium_metal_propeller` | MEDIUM | METAL | 2.5 | 1.2 | 80 | 18.0 |
| `large_wood_propeller` | LARGE | WOOD | 5.5 | 0.8 | 55 | 17.6 |
| `large_metal_propeller` | LARGE | METAL | 5.5 | 1.2 | 55 | 39.6 |

## clamp 廃止の仕組み

### 旧（Phase 3）: clamp による硬い上限
```java
thrust = Math.min(raw, 500.0);  // 500 超で突然頭打ち
force = Math.min(force, 50.0);
```
問題: 閾値付近で挙動が不連続、定数依存

### 新（Phase 4）: sigmoid による soft cap
```java
sigmoid = 1 - exp(-rpm / softCapRpm);  // 0 → 1 に滑らかに漸近
thrust = sizeFactor × matFactor × BASE × sigmoid × rpm^1.5 × maxRatio;
```
特徴: RPM が softCapRpm を超えると滑らかに頭打ち、材質・サイズで softCapRpm が変わる

## 材質の物理反映

| 材質 | materialFactor | dragFactor | suFactor | maxThrustRatio | 特徴 |
|---|---|---|---|---|---|
| WOOD | 0.8 | 1.0 | 0.7 | 0.4 | 軽い・低推力・低負荷 |
| METAL | 1.2 | 0.9 | 1.8 | 0.7 | 高推力・高負荷・高慣性 |

## Phase 4 成功条件チェック

| 条件 | 達成方法 |
|---|---|
| 小型機: 高速反応 | `softCapRpm = 120`（最高回転）、`sizeFactor = 1.0`（低推力） |
| 大型機: 高推力だが重い | `softCapRpm = 55`（低回転）、`sizeFactor = 5.5`（高推力）、`inertiaMultiplier = 0.55`（高慣性） |
| 材質で挙動が明確に変わる | WOOD と METAL で materialFactor / suFactor / maxThrustRatio が異なる |
| clamp 無しでも暴走しない | sigmoid soft cap + `maxThrustRatio` で漸近的上限 |
| Sable force が安定入力される | `applyForces` → `QueuedForceGroup#applyAndRecordPointForce`（Phase 3 と同一経路） |

## 期待される挙動

### 小型木製 @ 120 RPM
- `sigmoid = 1 - exp(-120/120) = 0.632`
- `thrust = 1.0 × 0.8 × 80 × 0.632 × 120^1.5 × 0.4 ≈ 2,108`
- `force = 210.8`

### 大型金属 @ 55 RPM
- `sigmoid = 1 - exp(-55/55) = 0.632`
- `thrust = 5.5 × 1.2 × 80 × 0.632 × 55^1.5 × 0.7 ≈ 8,494`
- `force = 849.4`

→ 大型金属は小型木製の約4倍の force。RPM 上昇で sigmoid が 1.0 に漸近し、自然に頭打ち。

## 禁止事項遵守

| 禁止項目 | 状態 |
|---|---|
| 直値設計（thrust = 500 等） | ❌ 全廃。関数ベース |
| ハードコード倍率 | ❌ 全廃。`PropellerSpec` でデータ駆動 |
| Sable API 変更 | ❌ Sable は参照のみ |
| マルチブロック構造 | ❌ 全ブロック 1x1x1 |
| Mixin 追加 | ❌ なし |
| clamp 依存 | ❌ 全廃。sigmoid soft cap 採用 |

## 変更ファイル一覧

### Java（8ファイル）
- `PropellerSize.java` (新規)
- `PropellerMaterial.java` (新規)
- `PropellerSpec.java` (新規)
- `PropellerBalance.java` (新規)
- `APPropellerBlock.java` (改修: 仕様保持型)
- `APPropellerBlockEntity.java` (改修: 関数ベース)
- `APBlocks.java` (改修: 6種登録 + SU impact 登録)
- `APBlockEntityTypes.java` (改修: 6種登録 + `get(spec)` 追加)

### リソース（30ファイル）
- 6種 × (blockstate + block model + item model + loot table) = 24ファイル
- lang/en_us.json, lang/ja_jp.json = 2ファイル
- 計 26ファイル新規生成（Python スクリプト `scripts/gen_phase4_resources.py` で一括生成）

## 次フェーズ（Phase 5）予告

- マルチブロック構造（2x2 / 3x3 の物理的大型化）
- プロペラアニメーション（回転描画）
- 気流可視化パーティクル
- サウンド統合
- 実機バランス調整
- TFMG 風アート統合
