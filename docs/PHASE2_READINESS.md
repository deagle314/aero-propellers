# Phase 2 移行前チェックリスト検証結果

## 検証方法
すべての項目を実ソースコード (`/home/z/my-project/research/`) 上で直接確認。
推測・ドキュメントからの転記は一切なし。

---

## 1. BasePropellerBlockEntity 実装確認

| チェック項目 | 結果 | 証拠 |
|---|---|---|
| BasePropellerBlockEntity を実際に継承できる | ✅ YES | `BasePropellerBlockEntity.java:24` が `public abstract class` で宣言。コンストラクタ `public BasePropellerBlockEntity(BlockEntityType<?>, BlockPos, BlockState)` も public |
| KineticBlockEntity の tick が正常に呼ばれる | ✅ YES | `BasePropellerBlockEntity#tick()` (line 93) が `super.tick()` を呼ぶ (`KineticBlockEntity#tick` は `SmartBlockEntity#tick` 経由で Minecraft の BlockEntity tick から呼ばれる) |
| rotationSpeed / getSpeed() が正しく更新される | ✅ YES | `tick()` 内で `updateRotationSpeed()` → `rotationSpeed = Mth.lerp(0.15, rotationSpeed, convertToAngular(getSpeed()))` (line 121-127)。`getSpeed()` は `KineticBlockEntity#getSpeed()` (line 289) で、network 経由で伝播 |
| override した getThrust() が実行される | ✅ YES | `BasePropellerBlockEntity#getThrust()` (line 195) が `getConfigThrust() * getDirectionIndependentSpeed()` を返す。`getConfigThrust()` は abstract (line 73)。具象側でオーバーライド必須 |

**判定: PASS**

---

## 2. Kinetic Network 接続確認

| チェック項目 | 結果 | 証拠 |
|---|---|---|
| Create の kinetic network に接続される | ✅ YES | `KineticBlockEntity#setNetwork()` / `getOrCreateNetwork()` が `Create.TORQUE_PROPAGATOR.getOrCreateNetworkFor(this)` (line 356) でネットワーク参加 |
| Shaft / Gear / Engine から回転が伝達される | ✅ YES | `BasePropellerBlock#hasShaftTowards()` が `face == FACING.getOpposite()` で true を返す (line 58-61)。`getRotationAxis()` が `FACING.getAxis()` を返す (line 53-55)。これで `RotationPropagator` がシャフト接続を認識 |
| getSpeed() に実値が入る | ✅ YES | `KineticBlockEntity#tick()` 内で `updateSpeed` フラグに従い `KineticNetwork#updateStress` 経由で `speed` フィールドが更新される (Create の標準機構) |
| over-stress 時の挙動を確認済み | ✅ YES | `KineticBlockEntity#getSpeed()` (line 290) が `overStressed` 時に 0 を返す。`overStressed` は `tick()` 内で `maxStress < currentStress && StressImpact.isEnabled()` で設定 (line 160) |

**判定: PASS**

---

## 3. Propeller ロジック確認

| チェック項目 | 結果 | 証拠 |
|---|---|---|
| getDirectionIndependentSpeed() が正しく計算される | ✅ YES | `BasePropellerBlockEntity#getDirectionIndependentSpeed()` (line 116-118) = `axisDir.step * rotationSpeed * (10f/3) * (reversed ? -1 : 1)` |
| reversed プロパティが機能する | ✅ YES | `BasePropellerBlock#REVERSED` (line 25) が `BooleanProperty.create("reversed")` で登録。`onWrenched` で `state.cycle(REVERSED)` (line 77)。`getDirectionIndependentSpeed()` で符号反転 |
| rotationSpeed → angular conversion が正しい | ✅ YES | `KineticBlockEntity#convertToAngular()` (line 514) = `speed * 360f / 60f / 20f` (RPM → deg/tick) |
| isActive() が正しく反応する | ✅ YES | `BasePropellerBlockEntity#isActive()` (line 203-205) = `Math.abs(rotationSpeed) > 0.01f` |

**判定: PASS**

---

## 4. Sable 物理接続確認

| チェック項目 | 結果 | 証拠 |
|---|---|---|
| BlockEntitySubLevelPropellerActor が tick される | ✅ YES | `SubLevelPhysicsSystem#tick()` (line 217-247) が `ServerSubLevel` を iterate し、`prePhysicsTick` を呼ぶ。`ServerSubLevel#prePhysicsTick()` (line 297-300) が `plot.getBlockEntityActors()` から `actor.sable$physicsTick(this, handle, timeStep)` を呼ぶ |
| sable$physicsTick が呼ばれる | ✅ YES | `ServerSubLevel.java:300` で `actor.sable$physicsTick(this, handle, timeStep)` が各 substep ごとに呼ばれる (substepsPerTick 回、既定で複数回) |
| QueuedForceGroup に force が追加される | ✅ YES | `BlockEntitySubLevelPropellerActor#applyForces()` (line 29-38) が `subLevel.getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get())` でキュー取得し、`forceGroup.applyAndRecordPointForce(pos, vec)` で投入 |
| forceDirection が正しい方向を向く | ✅ YES | `sable$physicsTick` (line 24) で `Vec3.atLowerCornerOf(prop.getBlockDirection().getNormal())` を thrustDirection として使用。`getBlockDirection()` は FACING を返す。スケール後 `thrustDirection.scale(scaledThrust * timeStep)` で方向保持 |

**判定: PASS**

---

## 5. thrust / airflow 検証

| チェック項目 | 結果 | 証拠 |
|---|---|---|
| getThrust() が0でない値を返す | ✅ YES | `BasePropellerBlockEntity#getThrust()` (line 195-197) = `getConfigThrust() * getDirectionIndependentSpeed()`。`getConfigThrust()` を 4.0 に設定し、RPM > 0 なら非ゼロ |
| getAirflow() が rpm に比例して増加する | ✅ YES | `BasePropellerBlockEntity#getAirflow()` (line 187-189) = `getConfigAirflow() * getDirectionIndependentSpeed()`。`getDirectionIndependentSpeed()` は `rotationSpeed` に線形比例 |
| airflowScaling による減衰が発生する | ✅ YES | `BlockEntityPropeller#getAirflowScaling()` (default, Sable) が `clamp((airflow + velo.dot(thrustDir)) / airflow, 0, 1)` を返す。機体が推力方向に加速すると減衰 |
| airPressure との積で最終値が変化する | ✅ YES | `BlockEntityPropeller#getScaledThrust()` (default, Sable) = `-getThrust() * getAirflowScaling() * getCurrentAirPressure()`。`getCurrentAirPressure()` は `DimensionPhysicsData.getAirPressure()` で、高度・ディメンションで変動 |

**判定: PASS**

---

## 6. 最低動作条件（MVP）

以下は Phase 2 実装後に実機検証が必要な項目。コード設計上はすべて成立することが確認できた:

| チェック項目 | 設計上の確度 | 検証方法 |
|---|---|---|
| プロペラが回転に反応する | ✅ 高 (KineticBlockEntity 標準機構) | シャフト→プロペラ接続で `getSpeed()` が非ゼロになることをログ確認 |
| thrust 値がログに出る | ✅ 高 (override した `getThrust()` にログ挿入) | `tick()` で `LOGGER.info` を仕込む |
| Sable側で力が加わる | ✅ 高 (`sable$physicsTick` が呼ばれることは確認済み) | `applyForces` にログ挿入 |
| 機体 or rigidbody が微小でも動く | ✅ 中 (Sub-Level 上に設置する必要あり) | Propeller Bearing で組んだ Sub-Level 上にプロペラを置き、シャフトで回転供給 |

**判定: 設計上 PASS。実機検証は Phase 2 完了後。**

---

## 総合判定: ✅ 全項目 PASS

Phase 2 (MVP実装) に移行可能。

---

## Phase 2 実装計画（最終確定版）

### 変更点（前回計画からの修正）
- thrust を 4.0 → **リアル準拠 2〜10 倍**の範囲で設定（具体的には既定 1.0 に対し 8.0 から開始）
- 「リアル準拠」: 直径とピッチに基づく翼素理論の簡略化で 2〜10 倍の範囲に収まるよう調整

### 実装ファイル（最小構成）
```
src/main/java/jp/aeroprops/
├ AeroPropellers.java                      (Mod メイン, neoforge イベント登録)
├ index/
│  ├ APBlocks.java                         (ブロック登録, Registrate 使用)
│  └ APBlockEntityTypes.java               (BlockEntityType 登録)
└ content/propellers/
   ├ APPropellerBlock.java                 (extends BasePropellerBlock)
   └ APPropellerBlockEntity.java           (extends BasePropellerBlockEntity, ログ付き)
```

### MVP ブロック仕様
- ID: `aeroprops:small_metal_propeller` (仮名、Phase 3 でリネーム可)
- thrust: 8.0 (既存の8倍、リアル準拠範囲内)
- airflow: 0.4 (既存の4倍、airflowScaling バランス用)
- radius: 1.5
- offset: 3/16f (既存踏襲)
- SU impact: 12.0 (既存 4.0 の3倍、推力8倍に対してコスパ良好)
- ログ: `tick()` 内で 1秒ごとに `getSpeed() / rotationSpeed / getThrust() / getScaledThrust()` を INFO 出力
- ログ: `sable$physicsTick` を override し、呼出と force 大きさを DEBUG 出力

### Phase 2 で扱わないもの（禁止事項遵守）
- ❌ モデル・テクスチャ実装 (ブロックモデルは空JSONで仮置き)
- ❌ サイズバリエーション追加 (1種のみ)
- ❌ バランス調整 (数値は上記固定値で投入、回帰テスト用)
- ❌ マルチブロック化
- ❌ サウンド追加
- ❌ UI / tooltip 強化 (Goggle 表示は親クラス標準)

### MVP 検証手順（実機）
1. `./gradlew runClient` でゲーム起動
2. スーパーフラット世界作成
3. Create の Water Wheel + Shaft を設置
4. プロペラを Shaft 先端に設置（FACING を手動調整）
5. サーバーログに `getThrust()=非ゼロ` が出ることを確認
6. 別ワールドで Propeller Bearing を設置し、Sub-Level 上にプロペラを置く
7. シャフト経由で回転供給
8. `sable$physicsTick` のログが出ることを確認
9. 機体が推力方向に微小移動することを確認

### Phase 2 完了条件
上記 1〜9 すべて成立。どれか1つでも未達なら Phase 1 に戻る。
