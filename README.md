# Aero Propellers

Create Aeronautics 向け 20世紀風プロペラ拡張アドオン（Phase 6B: 2x2 Assembly 実装）。

> **最重要**: 本プロジェクトは [憲章 v1.0](docs/CONSTITUTION.md) に基づき開発されています。
> 実装・レビュー・設計提案はすべて憲章に従います。憲章と矛盾する場合、憲章を優先します。

## 対応環境

| コンポーネント | バージョン |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.228 |
| Create | 6.0.10 |
| Sable | 2.0.0 |
| Flywheel | 1.0.6 |
| Java | 21 |

## 現在の実装状況（Phase 5）

### 達成項目
- ✅ Create kinetic system 接続（`KineticBlockEntity` 継承）
- ✅ 6種プロペラ（3サイズ × 2材質）データ駆動登録
- ✅ 最終推力方程式（`diameter² × sqrt(rpm/ratedRPM) × materialFactor × efficiency`）
- ✅ RPM 理論（定格回転数 + 過回転ペナルティ）
- ✅ diameter 理論（1m / 2m / 3m、diameter² スケーリング）
- ✅ airflow 推力分離
- ✅ force 変換モデル化（`worldScale = 0.01`）
- ✅ マルチブロック移行型構造（`PropellerAssembly`）
- ✅ 責務分離（BlockEntity / Assembly / BalanceModel / ForceModel）
- ✅ Sable 物理系への force injection
- ✅ SU impact を `BlockStressValues.IMPACTS` で公式登録
- ✅ 日本語ログ出力

### アーキテクチャ（最終構造）

```
Create Kinetic
        ↓
APPropellerBlockEntity (RPM 取得・向き・force 送信のみ)
        ↓
PropellerAssembly (推力計算の委譲先・直径管理・マルチブロック対応)
        ↓
BalanceModel (推力・気流・効率の物理計算)
        ↓
ForceModel (Sable 物理系への force 変換・投入)
        ↓
Sable
```

### 責務分離

| レイヤ | 責務 |
|---|---|
| BlockEntity | RPM 取得・向き取得・レベル取得・force 送信 |
| PropellerAssembly | 推力計算の委譲先・直径管理・ブレード位置管理 |
| BalanceModel | 推力・気流・効率の物理計算 |
| ForceModel | Sable 物理系への force 変換・投入 |

### 6種のプロペラ

| ブロックID | 直径 | 定格RPM | 材質 | SU |
|---|---|---|---|---|
| small_wood_propeller | 1.0m | 180 | WOOD | 2.8 |
| small_metal_propeller | 1.0m | 180 | METAL | 7.2 |
| medium_wood_propeller | 2.0m | 120 | WOOD | 5.6 |
| medium_metal_propeller | 2.0m | 120 | METAL | 14.4 |
| large_wood_propeller | 3.0m | 70 | WOOD | 8.4 |
| large_metal_propeller | 3.0m | 70 | METAL | 21.6 |

### 未実装（Phase 6 以降）
- ❌ 2x2 / 3x3 マルチブロック構造
- ❌ 可変ピッチ機構
- ❌ 慣性モデル
- ❌ プロペラ損傷
- ❌ 気流パーティクル
- ❌ 回転アニメーション
- ❌ サウンド統合
- ❌ TFMG 風アート統合

## ビルド

```bash
./gradlew build
```

## 開発環境起動

```bash
./gradlew runClient
```

## Phase 5 検証手順

1. ゲーム起動 → クラッシュしないことを確認
2. Create Aeronautics の Propeller Bearing を設置
3. Sub-Level 上に 6種のプロペラを設置
4. シャフト経由で回転力を供給
5. サーバーログで以下を確認:
   - 起動時: `[AeroProps] ブロック登録: small_wood_propeller 直径=1.0m 定格RPM=180.0 SU impact=2.8` (6種)
   - tick: `[AeroProps] tick 仕様=large_metal 位置=... 回転速度=... rpm 推力=... N`
   - 物理適用: `[AeroProps] 物理適用: 仕様=large_metal 回転速度=... rpm 推力=... N force=...`
6. 各プロペラで挙動が明確に異なることを確認:
   - 小型: 高回転で高速反応（定格 180 RPM）
   - 大型: 低回転から高推力（定格 70 RPM）
   - 木製: 低推力・低 SU 消費
   - 金属: 高推力・高 SU 消費
   - 過回転: 効率低下ペナルティで暴走しない

## ライセンス

All Rights Reserved. ソースコード・アセットの再配布を禁じます。
