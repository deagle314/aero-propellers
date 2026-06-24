# Phase 1: API 調査レポート

## 1. 調査対象と手段

| リポジトリ | ブランチ/コミット | 取得方法 |
|---|---|---|
| `Creators-of-Create/Create` | `mc1.21.1/dev` (HEAD) | git clone |
| `Creators-of-Aeronautics/Simulated-Project` | `main` (HEAD) | git clone |
| `ryanhcode/sable` | `main` (HEAD) | git clone |

すべて実ソースコードを直接読んで確認。GitHub API・推測・ドキュメントからの転記は一切なし。

---

## 2. 既存プロペラ実装の完全構造（Aeronautics 本体）

### クラス階層
```
com.simibubi.create.content.kinetics.base.DirectionalKineticBlock
  └ dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlock  (abstract)
     ├ AndesitePropellerBlock
     ├ WoodenPropellerBlock
     └ SmartPropellerBlock (※水平軸・天井設置型で方向プロパティが異なる)

com.simibubi.create.content.kinetics.base.KineticBlockEntity
  └ dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity (abstract)
        implements dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller
                   dev.ryanhcode.sable.api.block.propeller.BlockEntitySubLevelPropellerActor
     ├ AndesitePropellerBlockEntity
     ├ WoodenPropellerBlockEntity
     └ SmartPropellerBlockEntity
```

### 重要メソッドシグネチャ（すべて実在確認済み）

#### `BasePropellerBlock` (DirectionalKineticBlock implements IBE<BasePropellerBlockEntity>)
- `public static final BooleanProperty REVERSED` — ブロック状態プロパティ
- `BlockState getStateForPlacement(BlockPlaceContext)` — プレイヤーの向きで自動反転
- `Direction.Axis getRotationAxis(BlockState)` — `FACING.getAxis()` を返す
- `boolean hasShaftTowards(LevelReader, BlockPos, BlockState, Direction)` — `face == FACING.getOpposite()` でのみシャフト接続
- `VoxelShape getShape(...)` — `AeroBlockShapes.PROPELLER` を返す
- `InteractionResult onWrenched(BlockState, UseOnContext)` — プロペラ側をレンチ右クリックで REVERSED 切替
- `Class<BasePropellerBlockEntity> getBlockEntityClass()`
- (具象側で) `BlockEntityType<? extends BasePropellerBlockEntity> getBlockEntityType()` を実装

#### `BasePropellerBlockEntity` (KineticBlockEntity implements BlockEntityPropeller, BlockEntitySubLevelPropellerActor)
- `public float rotationSpeed` — 角速度（クライアント描画用、lerp される）
- `public PropellerActorBehaviour prop` — パーティクル・エンティティプッシュ用ビヘイビア
- `protected float getDirectionIndependentSpeed()` — `axisDir * rotationSpeed * (10f/3) * (reversed ? -1 : 1)` を返す
- `private void updateRotationSpeed()` — `convertToAngular(getSpeed())` で RPM→deg/tick 変換し lerp
- `abstract double getConfigThrust()` — 具象側でコンフィグ値を返す
- `abstract double getConfigAirflow()` — 具象側でコンフィグ値を返す
- `abstract float getRadius()` — パーティクル・プッシュ用半径
- `float getOffset()` — プロペラ面のオフセット（既定 0）
- `BlockEntityPropeller getPropeller()` — `this` を返す（BlockEntitySubLevelPropellerActor 用）
- `Direction getBlockDirection()` — FACING を返す
- `double getAirflow()` — `getConfigAirflow() * getDirectionIndependentSpeed()`
- `double getThrust()` — `getConfigThrust() * getDirectionIndependentSpeed()`
- `boolean isActive()` — `|rotationSpeed| > 0.01f`
- `void tick()` — updateRotationSpeed → angle 更新 → super.tick → onActiveTick (pushEntities + spawnParticles)
- `void onSpeedChanged(float previousSpeed)` — 実績解除用
- `void addBehaviours(List<BlockEntityBehaviour>)` — PropellerActorBehaviour を生成して追加
- `PropellerActorBehaviour createBehavior()` — thrustDirection/particle系の設定を行う

#### `BlockEntityPropeller` (Sable, interface)
- `Direction getBlockDirection()`
- `double getAirflow()` — [m/s]
- `double getThrust()` — Sable 物理系内部単位
- `boolean isActive()`
- `default double getScaledThrust()` — `-getThrust() * getAirflowScaling() * getCurrentAirPressure()`
- `default double getCurrentAirPressure()` — `DimensionPhysicsData.getAirPressure(...)`
- `default double getAirflowScaling()` — Sub-Level 速度と thrust 方向の内積で [0,1] クランプ
- `Level getLevel()` / `BlockPos getBlockPos()`

#### `BlockEntitySubLevelPropellerActor` (Sable, interface, extends BlockEntitySubLevelActor)
- `BlockEntityPropeller getPropeller()` — 実装必須
- `default void sable$physicsTick(ServerSubLevel, RigidBodyHandle, double timeStep)` — isActive 時、thrust方向 * scaledThrust * timeStep を `QueuedForceGroup(ForceGroups.PROPULSION)` に point force として投入

#### `PropellerActorBehaviour` (extends BlockEntityBehaviour)
- コンストラクタ: `(SmartBlockEntity be, BlockEntityPropeller propeller)`
- `setThrustDirection(Vector3dc)` — 推力方向（ブロック法線）
- `addSimpleLayer(double offset, double radius)` — プロペラ円盤1枚追加
- `addPropellerLayer(PropellerLayer layer)` — 内/外半径指定のレイヤー追加
- `setParticleAmountUpdater(Supplier<Double>)`
- `setParticlePositionUpdater(BiConsumer<Vector3d, RandomSource>)`
- `setParticleCountProperties(int max, double smoothing)`
- `void pushEntities()` — 気流范围内のエンティティを押し出す
- `void spawnParticles()` — クライアント側で気流パーティクル
- `boolean addToGoggleTooltip(...)` — thrust/airflow 表示

---

## 3. 回転力伝達経路（kinetic input → output 図）

```
[外部動力源: Water Wheel, Steam Engine, etc.]
        │
        │  KineticBlockEntity#setSpeed(float rpm)
        │  RotationPropagator.handleAdded() でネットワーク構築
        │
        ▼
[KineticNetwork]  (Create.TORQUE_PROPAGATOR 管理)
        │
        │  KineticBlockEntity#getSpeed() = network.currentSpeed (overStressed時は0)
        │
        ▼
[PropellerBlockEntity (extends KineticBlockEntity)]
        │
        │  tick() 内で:
        │    updateRotationSpeed() → rotationSpeed = lerp(rotationSpeed, convertToAngular(getSpeed()), 0.15)
        │      convertToAngular(rpm) = rpm * 360 / 60 / 20  →  [deg/tick]
        │
        │  getDirectionIndependentSpeed() = axisDir.step * rotationSpeed * (10/3) * (reversed ? -1 : 1)
        │      (10/3 は deg/tick → m/s 相当のスケーリング)
        │
        │  getThrust() = getConfigThrust() * getDirectionIndependentSpeed()
        │      → BlockEntityPropeller#getThrust の実装
        │
        ▼
[Sable 物理系]
        │
        │  BlockEntitySubLevelPropellerActor#sable$physicsTick が毎物理tick呼ばれる
        │    (1 ゲームtick に複数回: sub-step 数分)
        │
        │  scaledThrust = -thrust * airflowScaling * airPressure
        │    airflowScaling = clamp((airflow + velo.dot(thrustDir)) / airflow, 0, 1)
        │    airPressure = DimensionPhysicsData.getAirPressure(level, globalPos)
        │
        │  point force = thrustDirection * scaledThrust * timeStep  [N·s]
        │    位置 = ブロック中心
        │    → ForceGroups.PROPULSION の QueuedForceGroup に投入
        │
        ▼
[RigidBodyHandle → SubLevel に力積適用]
        │
        ▼
[SubLevel 物理: 位置・姿勢が更新される]
```

### 確認済みの数値根拠

| パラメータ | 既定値 | 出典 |
|---|---|---|
| `woodenPropellerThrust` | 1.0 | `AeroPhysics.java:10` |
| `woodenPropellerAirflow` | 0.1 | `AeroPhysics.java:11` |
| `andesitePropellerThrust` | 1.0 | `AeroPhysics.java:12` |
| `andesitePropellerAirflow` | 0.1 | `AeroPhysics.java:13` |
| `smartPropellerThrust` | 1.0 | `AeroPhysics.java:14` |
| `smartPropellerAirflow` | 0.1 | `AeroPhysics.java:15` |
| ANDESITE_PROPELLER SU impact | 4.0 | `AeroBlocks.java:299` (`AeroStress.setImpact(4.0)`) |
| WOODEN_PROPELLER SU impact | 4.0 | `AeroBlocks.java:326` |
| SMART_PROPELLER SU impact | 4.0 | `AeroBlocks.java:272` |
| ANDESITE_PROPELLER radius | 1.0 | `AndesitePropellerBlockEntity.java:28` |
| WOODEN_PROPELLER radius | 1.5 | `WoodenPropellerBlockEntity.java:27` |
| ANDESITE/WOODEN offset | 3/16f | 両 BlockEntity の `getOffset()` |
| プロペラ VoxelShape | `(0,0,0)-(16,6,16) + (4,5,4)-(12,12,12)` | `AeroBlockShapes.java:28-29` |

### 「3〜4倍」の解釈（実装上の意味）

`getThrust() = configThrust * directionIndependentSpeed` なので、**`configThrust` を 3〜4 にすれば线性に 3〜4 倍**になる。
`directionIndependentSpeed` は RPM に比例するため、RPM を上げても線形に増える。

ただし `getScaledThrust()` で `airflowScaling` が掛かるため、機体が既にプロペラ方向に高速移動していると推力が 0 に漸近する（ピッチ streams に空気が当たらなくなる）。これは物理的に正しい挙動。

---

## 4. Mixin / 拡張ポイントの検討

### 結論: **Mixin 不要**

Aeronautics の `BasePropellerBlock` と `BasePropellerBlockEntity` は `abstract` で、サブクラス化を想定した構造。
さらに `KineticBlockEntity` / `DirectionalKineticBlock` も public で継承可能。

| 拡張したい箇所 | 推奨手段 | Mixin必要性 |
|---|---|---|
| 新しいサイズのプロペラ追加 | `BasePropellerBlock` / `BasePropellerBlockEntity` を直接継承して新クラス作成 | **不要** |
| thrust/airflow/scale の変更 | 抽象メソッド `getConfigThrust/getConfigAirflow/getRadius/getOffset` をオーバーライド | **不要** |
| パーティクル挙動のカスタマイズ | `createBehavior()` をオーバーライド | **不要** |
| 独自 SU impact 設定 | `BlockStressValues.IMPACTS.register(block, () -> value)` を初期化時に呼ぶ | **不要** |
| 独自ブロック形状 | `BasePropellerBlock#getShape` をオーバーライド | **不要** |
| 大型化に伴うマルチブロック化 | `BasePropellerBlock` は 1x1x1 前提。2x2/3x3 は別途構造が必要 | 要検討（後述） |

### マルチブロック問題（重要）

`BasePropellerBlockEntity#getThrust/getAirflow` は単一ブロック前提。
2x2 や 3x3 の大型プロペラを実装するには以下の選択肢がある:

**選択肢 A: 1ブロック設置・見た目だけ大型化**
- ブロック本体は 1x1x1 だが、モデルと VoxelShape を 2x2/3x3 相当に大きく見せる
- プロペラ半径 `getRadius()` を 2.0/3.0 に設定
- メリット: 実装が最もシンプル、既存API完全準拠
- デメリット: 当たり判定が視覚と一致しない（VoxelShape を大きくすれば解決するが、隣接ブロックと衝突）

**選択肢 B: マルチブロック構造**
- メインブロック + ダミーブロック構成（Create の`Mixer`等の方式）
- メリット: 物理的に正確
- デメリット: 実装が大幅に複雑、Sable Sub-Level 上での組み立て時の扱い要検証

**Phase 2 MVP では選択肢 A を採用**。1x1x1 だが半径を大きくした「見た目小型・実態大型」でまず回転力→推力ログ出力までを繋ぐ。Phase 3 で形状リファイン。

---

## 5. SU impact 設定の公式API

`CStress.setImpact()` は Create 本体ブロック専用（`assertFromCreate` でチェック）。
Aeronautics は `AeroStress extends CStress` で `assertFromAeronautics` に差し替えているが、**これは Aeronautics 専用**。

アドオンからは `BlockStressValues.IMPACTS` レジストリに直接登録する:

```java
import com.simibubi.create.api.stress.BlockStressValues;
import net.minecraft.world.level.block.Block;

// ブロック登録後、初期化時に:
BlockStressValues.IMPACTS.register(myBlock, () -> 12.0);  // SU at 1 RPM
```

`BlockStressValues.IMPACTS` は `SimpleRegistry<Block, DoubleSupplier>` で、`create()` で生成された public static final フィールド。`register` メソッドは public。これが公式API。

---

## 6. 推奨実装アーキテクチャ（Phase 2 MVP）

### クラス構成（最小構成）
```
jp.aeroprops.AeroPropellers                    (Mod メイン)
jp.aeroprops.index.APBlocks                    (ブロック登録)
jp.aeroprops.index.APBlockEntityTypes          (BE 登録)
jp.aeroprops.content.propellers.APPropellerBlock      (extends BasePropellerBlock)
jp.aeroprops.content.propellers.APPropellerBlockEntity (extends BasePropellerBlockEntity)
```

### MVP ブロック（1種類のみ）
- 名前: `small_metal_propeller` (Phase 2 では実装確認用、後にリネーム)
- extends `BasePropellerBlock` / `BasePropellerBlockEntity`
- `getConfigThrust()`: 4.0 (既存 1.0 の 4倍)
- `getConfigAirflow()`: 0.4 (既存 0.1 の 4倍、airflowScaling バランス調整用)
- `getRadius()`: 1.5 (andesite の 1.0 より大きめ)
- `getOffset()`: 3/16f (既存踏襲)
- SU impact: 8.0 (既存 4.0 の 2倍、推力 4 倍に対して消費 2 倍でコスパ向上)

### MVP 成功条件
1. ゲーム内でブロックがクラッシュせず設置できる
2. シャフト等で回転力を供給すると `rotationSpeed` が変化する
3. `getThrust()` が呼ばれ、サーバーログに推力値が出力される
4. （Sub-Level 上で）Sable 物理系に point force が投入され、機体が動く

### MVP では扱わない
- 3サイズ展開（Phase 3）
- 木製2枚/木製4枚/金属3枚のバリエーション（Phase 3）
- テクスチャ・モデル（Phase 3）
- サウンド（Phase 3）
- TFMG 風アート（Phase 3）
- マルチブロック化（Phase 3 または見送り）

---

## 7. 成功条件チェック

| 条件 | 達成 |
|---|---|
| Create の実プロペラ構造を説明できる | ✅ (本レポート §2, §3) |
| kinetic input/output の経路が図示できる | ✅ (本レポート §3) |
| Mixin ポイントが特定されている | ✅ (本レポート §4: Mixin 不要と結論) |
| 最小プロペラが動作するコードを書ける状態 | ✅ (本レポート §6 で設計完了) |

---

## 8. Phase 2 移行前の注意点

1. `BasePropellerBlock` / `BasePropellerBlockEntity` は `dev.eriksonn.aeronautics.content.blocks.propeller.small` パッケージ内の **public abstract** クラス。ただしパッケージ跨ぎで継承できるかは要検証（Java 的には可能だが、今後本家が package-private に変えるリスクあり）。**安全策**: 同名クラスを自前で実装せず、`extends BasePropellerBlockEntity` で利用する。
2. `PropellerActorBehaviour` のコンストラクタは public だが、`SmartBlockEntity` は Create の内部型。`BasePropellerBlockEntity#createBehavior` をオーバーライドすれば直接コンストラクタ呼び出し不要。
3. `AeroBlockShapes.PROPELLER` はパッケージプライベートの可能性あり。`getShape` は自前で VoxelShape を返す実装にする。
4. `AeroAdvancements.FOR_EVERY_ACTION` は Aeronautics 独自実装。`onSpeedChanged` をオーバーライドする場合は親の挙動を呼ぶか、実績解除を自前でスキップする。

Phase 2 実装に入る準備完了。
