# Phase 3 実装報告: Sable Force 安全統合

## 実装内容

### 変更ファイル
| ファイル | 変更内容 |
|---|---|
| `build.gradle` | Sable + Sable Companion 依存を追加 |
| `gradle.properties` | `phase2_safety_only = false` に切替 |
| `src/main/resources/META-INF/neoforge.mods.toml` | Sable を required 依存に昇格 |
| `APPropellerBlockEntity.java` | `BlockEntityPropeller` + `BlockEntitySubLevelPropellerActor` 実装 |
| `README.md` | Phase 3 状況に更新 |

### API 接続構造

```
[Create Kinetic System]
   │ KineticBlockEntity#getSpeed() (rpm)
   │
   ▼
[APPropellerBlockEntity]
   │ getThrust() = CONFIG_THRUST × |rpm| × (10/3)  → clamp(500.0)
   │ getAirflow() = CONFIG_AIRFLOW × |rpm| × (10/3)
   │ isActive() = |rpm| > 0.01
   │
   ▼ (Sable 物理 tick ごとに呼ばれる)
[BlockEntitySubLevelPropellerActor#sable$physicsTick]  (default)
   │ isActive チェック → applyForces 呼出
   │
   ▼
[APPropellerBlockEntity#applyForces]  (override)
   │ force = thrust × 0.1  → clamp(50.0)
   │ forceVec = thrustDirection.scale(force × timeStep)
   │
   ▼
[QueuedForceGroup#applyAndRecordPointForce]
   │ point = ブロック中心
   │ force = forceVec
   │
   ▼
[ForceGroups.PROPULSION] に投入
   │
   ▼
[Sable SubLevel 物理系が force を適用]
```

## 安全設計ルール遵守

| ルール | 実装 |
|---|---|
| `force = thrust × 0.1` | ✅ `FORCE_SCALE = 0.1` |
| thrust 上限 = 500.0 | ✅ `THRUST_LIMIT = 500.0` で clamp |
| force 上限 = 50.0 | ✅ `FORCE_LIMIT = 50.0` で clamp |
| null-safe チェック | ✅ `subLevel == null`, `level == null`, `level.isClientSide` |
| `isActive()` チェック | ✅ `applyForces` 冒頭 |
| 日本語ログ | ✅ 全ログ日本語 |
| DEBUG モード | ✅ `DEBUG = true` で facing / forceDir / 位置 / forceVec 出力 |

## 禁止事項遵守

| 禁止項目 | 状態 |
|---|---|
| マルチブロック構造 | ❌ 未実装（Phase 3 では単一ブロック） |
| モデル・アニメーション制御 | ❌ 未実装（既存の cube_all 流用） |
| パーティクル強化 | ❌ 未実装 |
| air pressure 改造 | ❌ Sable 既定のまま |
| airflowScaling 改造 | ❌ Sable 既定（default メソッド）のまま |
| Mixin 追加 | ❌ なし |
| Create 内部 API 改変 | ❌ なし |
| 非同期 physics 操作 | ❌ すべて Sable 物理スレッド上で実行 |

## 成功条件チェック

| 条件 | 設計上の達成 | 実機検証 |
|---|---|---|
| tick が正常動作 | ✅ `super.tick()` + null-safe | ⏳ ユーザー環境にて |
| rpm が取得できる | ✅ `getSpeed()` を使用 | ⏳ ユーザー環境にて |
| thrust が非ゼロ | ✅ `getThrust() = 8.0 × |rpm| × (10/3)` | ⏳ ユーザー環境にて |
| force が Sable に送信 | ✅ `applyAndRecordPointForce` 呼出 | ⏳ ユーザー環境にて |
| 機体または SubLevel が微小移動 | ⏳ 設計上は成立 | ⏳ ユーザー環境にて |
| クラッシュなし | ⏳ 設計上は安全 | ⏳ ユーザー環境にて |

## 期待されるログ出力例

```
[AeroProps] コンストラクタ開始
[AeroProps] APBlocks.init() - ブロック登録確認
[AeroProps] APBlockEntityTypes.init() - BlockEntity 登録確認
[AeroProps] コンストラクタ完了
...
[AeroProps] tick 位置=BlockPos{x=10, y=64, z=20} 回転速度=120.0 rpm 推力=3200.0
[AeroProps] kinetic 接続確認: 回転力供給あり (rpm=120.0)
[AeroProps] 物理適用: rpm=120.0 thrust=3200.0 force=50.0
[DEBUG] facing=UP
[DEBUG] forceDir=(0.0, 1.0, 0.0) (thrustDirection)
[DEBUG] 位置=(10.5, 64.5, 20.5) forceVec=(0.0, 2.5, 0.0)
```

※ thrust=3200.0 だが force は 50.0 で clamp される（暴走防止）

## 注意点

1. **Sub-Level 上でのみ force が適用される**: 通常ワールドに置いたプロペラは回転するが、`sable$physicsTick` は呼ばれない（Sable 物理系が動かないため）
2. **DEBUG=true でログが大量に出る**: 問題切り分け後は `DEBUG = false` にすること
3. **thrust がTHRUST_LIMIT (500.0) に達する RPM**: `500.0 = 8.0 × |rpm| × (10/3)` → `rpm ≈ 18.75`。それ以上の RPM では thrust が 500.0 で頭打ち
4. **force が FORCE_LIMIT (50.0) に達する thrust**: `50.0 = thrust × 0.1` → `thrust = 500.0`。つまり thrust 上限到達と同時に force も上限到達

## 次フェーズ（Phase 4）予告

- プロペラサイズティア導入（小型/中型/大型）
- 木製2枚/木製4枚/金属3枚の材質バリエーション
- モデル・テクスチャ実装
- TFMG 風アート統合
- airflowScaling 調整
- サウンド追加
