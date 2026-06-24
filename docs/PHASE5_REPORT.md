# Phase 5 実装報告: 最終バランス理論・RPM理論・マルチブロック対応設計

## 設計思想の最終形

Phase 5 では「数式より構造を優先」し、以下の階層構造を確立:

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

## 責務分離（最終確定）

| レイヤ | 責務 | 禁止 |
|---|---|---|
| BlockEntity | RPM 取得・向き取得・レベル取得・force 送信 | 推力式・材質計算・サイズ計算・マルチブロック判定 |
| PropellerAssembly | 推力計算の委譲先・直径管理・ブレード位置管理 | RPM 取得・Sable API 直叩き |
| BalanceModel | 推力・気流・効率の物理計算 | BlockEntity・Sable 依存 |
| ForceModel | Sable 物理系への force 変換・投入 | 推力式・BlockEntity 依存 |

## 推力方程式（最終設計）

```
thrust = baseThrust
       × diameter²
       × sqrt(rpm / ratedRPM)
       × materialFactor
       × atmosphereFactor
       × efficiencyPenalty(rpm, ratedRPM)
```

### 各項の物理的意味

| 項 | 意味 | 理由 |
|---|---|---|
| `baseThrust = 25.0` | 基準推力 [N] | diameter=1m, rpm=ratedRPM, METAL での基準値 |
| `diameter²` | 直径の二乗 | 推力は翼面積（= 直径²）に比例する物理法則 |
| `sqrt(rpm / ratedRPM)` | RPM 効率 | Create は RPM 範囲が狭い、Sable は積分回数が多い、高次関数は暴走しやすい |
| `materialFactor` | 材質係数 | WOOD=0.8 / METAL=1.2 |
| `atmosphereFactor` | 大気係数 | Phase 5 では固定 1.0（Phase 6 で高度対応） |
| `efficiencyPenalty` | 過回転ペナルティ | 定格超過で滑らかに効率低下 |

## RPM 理論

### 定格回転数

| サイズ | 定格 RPM | 理由 |
|---|---|---|
| SMALL | 180 RPM | 高回転型（I-16 等の軽戦闘機） |
| MEDIUM | 120 RPM | 中回転（1920-30年代輸送機） |
| LARGE | 70 RPM | 低回転・高推力（B-29 等の重爆） |

### 効率計算

```
rpm ≤ ratedRPM (低回転〜定格):
  efficiency = (rpm / ratedRPM) × maxEfficiencyRatio

rpm > ratedRPM (過回転):
  overSpeed = (rpm - ratedRPM) / ratedRPM
  efficiency = maxEfficiencyRatio / (1.0 + overSpeed)
```

これにより:
- 定格回転で最大効率に到達
- 過回転では効率が滑らかに低下（不連続なし）
- 大型が高速回転しても暴走しない

## diameter 理論

| サイズ | diameter | diameter² |
|---|---|---|
| SMALL | 1.0 m | 1 |
| MEDIUM | 2.0 m | 4 |
| LARGE | 3.0 m | 9 |

Phase 4 までの「サイズ倍率」（1.0 / 2.5 / 5.5）は廃止。現実の物理寸法を採用し、推力は直径の二乗に比例する物理法則に従う。

## airflow 理論（推力と分離）

```
airflow = diameter × rpm × pitchCoefficient
```

推力とは完全に独立。これにより気流・パーティクル・エンティティ押し出しを独立調整可能。

## force 理論

```
force = thrust × worldScale × timestep
worldScale = 0.01
```

Phase 3 の `force = thrust × 0.1` 直値倍率は廃止。`worldScale` で Minecraft 世界と Sable 物理単位のスケール調整。

## マルチブロック移行設計

### PropellerAssembly 構造

```java
public final class PropellerAssembly {
    private final PropellerSpec spec;
    private final BlockPos center;       // MASTER ブロック位置
    private final List<BlockPos> blades; // DUMMY ブレード位置（Phase 5 では空）
    private final double diameter;
    
    public static PropellerAssembly singleBlock(spec, center);
    public static PropellerAssembly multiBlock(spec, center, blades, diameter);
    
    public double computeThrust(rpm);     // BalanceModel に委譲
    public double computeAirflow(rpm);    // BalanceModel に委譲
    public double computeStressImpact();  // BalanceModel に委譲
}
```

### Phase 6 での 2x2 / 3x3 構造

```
[MASTER] ← Sable に force を送る唯一のブロック
[DUMMY] [DUMMY]
[DUMMY] [DUMMY]
```

- MASTER: force 送信を担当
- DUMMY: 描画・当たり判定のみ
- force 重複なし / lag 低減 / tick 削減

### Phase 5 → Phase 6 移行時の変更箇所

Phase 6 でマルチブロック化しても、変更は以下のみ:
1. `PropellerAssembly.multiBlock(...)` を使用してアセンブリ構築
2. MASTER ブロックの BlockEntity が assembly を保持
3. DUMMY ブロックは描画のみ

**推力計算・force 変換・Sable API は一切変更不要。**

## 6種のプロペラ最終仕様

| ブロックID | 直径 | 定格RPM | materialFactor | maxEfficiency | SU |
|---|---|---|---|---|---|
| small_wood | 1.0m | 180 | 0.8 | 0.5 | 2.8 |
| small_metal | 1.0m | 180 | 1.2 | 0.85 | 7.2 |
| medium_wood | 2.0m | 120 | 0.8 | 0.5 | 5.6 |
| medium_metal | 2.0m | 120 | 1.2 | 0.85 | 14.4 |
| large_wood | 3.0m | 70 | 0.8 | 0.5 | 8.4 |
| large_metal | 3.0m | 70 | 1.2 | 0.85 | 21.6 |

### 推力例（定格回転時）

| ブロック | diameter² | sqrt(rpm/rated) | materialFactor | efficiency | thrust |
|---|---|---|---|---|---|
| small_wood @ 180 | 1.0 | 1.0 | 0.8 | 0.5 | 10.0 N |
| small_metal @ 180 | 1.0 | 1.0 | 1.2 | 0.85 | 25.5 N |
| medium_wood @ 120 | 4.0 | 1.0 | 0.8 | 0.5 | 40.0 N |
| medium_metal @ 120 | 4.0 | 1.0 | 1.2 | 0.85 | 102.0 N |
| large_wood @ 70 | 9.0 | 1.0 | 0.8 | 0.5 | 90.0 N |
| large_metal @ 70 | 9.0 | 1.0 | 1.2 | 0.85 | 229.5 N |

→ 大型金属は小型木製の約 23 倍の推力（直径² × 材質 × 効率で現実的なスケール）。

## 成功条件チェック

| 条件 | 達成方法 |
|---|---|
| 数式を変更しても BlockEntity を書き換えない | ✅ BlockEntity は `assembly.computeThrust()` のみ呼出、式は BalanceModel に集中 |
| サイズ追加で Sable コードを書き換えない | ✅ Sable API は ForceModel のみ、サイズ追加は PropellerSize enum に追記するだけ |
| マルチブロック化で推力計算を書き換えない | ✅ PropellerAssembly.multiBlock(...) を使用するだけ、computeThrust は不変 |
| Create 更新で BalanceModel が壊れない | ✅ BalanceModel は Create 依存なし（純粋な数式）、ForceModel のみ Sable 依存 |

## 変更ファイル一覧

### 新規（3ファイル）
- `BalanceModel.java` - 推力・気流・効率の物理計算
- `ForceModel.java` - Sable 物理系への force 変換・投入
- `PropellerAssembly.java` - マルチブロック移行型アセンブリ

### 改修（4ファイル）
- `PropellerSize.java` - diameter(m) + ratedRPM に再設計、sizeFactor 廃止
- `PropellerMaterial.java` - loadFactor + maxEfficiencyRatio に整理
- `APPropellerBlockEntity.java` - assembly 委譲型に改造、直接推力式を完全排除
- `APBlocks.java` - assembly 経由で SU impact 計算

### 廃止（1ファイル）
- `PropellerBalance.java` - BalanceModel に統合されて廃止

## 期待されるログ出力例

```
[AeroProps] ブロック登録: small_wood_propeller 直径=1.0m 定格RPM=180.0 SU impact=2.8
[AeroProps] ブロック登録: small_metal_propeller 直径=1.0m 定格RPM=180.0 SU impact=7.2
[AeroProps] ブロック登録: medium_wood_propeller 直径=2.0m 定格RPM=120.0 SU impact=5.6
[AeroProps] ブロック登録: medium_metal_propeller 直径=2.0m 定格RPM=120.0 SU impact=14.4
[AeroProps] ブロック登録: large_wood_propeller 直径=3.0m 定格RPM=70.0 SU impact=8.4
[AeroProps] ブロック登録: large_metal_propeller 直径=3.0m 定格RPM=70.0 SU impact=21.6

[AeroProps] tick 仕様=large_metal 位置=BlockPos{x=10,y=64,z=20} 回転速度=70.0 rpm 推力=229.5 N
[AeroProps] kinetic 接続確認: 回転力供給あり (仕様=large_metal, rpm=70.0)
[AeroProps] 物理適用: 仕様=large_metal 回転速度=70.0 rpm 推力=229.5 N force=0.11475
[DEBUG] 仕様=large_metal facing=UP 推力方向=(0.0,1.0,0.0) 定格RPM=70.0 効率=0.85 worldScale=0.01
```

## Phase 6 予告

Phase 6 では以下を実装予定:
1. 2x2 大型プロペラ（マルチブロック構造）
2. 3x3 重爆撃機プロペラ（マルチブロック構造）
3. 可変ピッチ機構
4. 慣性モデル
5. プロペラ損傷
6. 気流パーティクル
7. 回転アニメーション

Phase 5 のアーキテクチャにより、Phase 6 のマルチブロック化でも推力計算・force 変換は変更不要。
