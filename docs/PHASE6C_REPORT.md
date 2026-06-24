# Phase 6C 実装報告: 検証・安定化フェーズ

## 実装概要

Phase 6C は新機能実装フェーズではなく、既存機能（Phase 1〜6B）の検証・安定化を目的とした。

憲章 v1.0 を最優先とし、以下を厳格に遵守:
- BalanceModel / ForceModel の変更禁止
- 新機能追加禁止
- 自動修復・自動再構築禁止
- Mixin / Create内部改変 / Sable内部改変 禁止

---

## 成果物

### 1. 推力単体試験スクリプト
- `scripts/phase6c_thrust_test.py` — 6種プロペラ × 4RPM条件のオフライン数値検証
- `docs/test_logs/thrust_test_results.txt` — 試験結果ログ

### 2. 検証・安定化試験手順書
- `docs/PHASE6C_TEST_PROCEDURE.md` — 全試験手順（10章構成）

### 3. 憲章準拠確認スクリプト
- `scripts/constitution_check.py` — 憲章 v1.0 自動チェック

---

## 試験結果

### 1. 推力単体試験: ✅ 全項目成功

オフライン数値検証完了。6種プロペラ × 4RPM条件 = 24ケース。

#### 主要結果

| プロペラ | RPM=定格 推力[N] | RPM=150% 推力[N] | 過回転ペナルティ |
|---|---|---|---|
| small_wood | 10.000 | 8.165 | 0.500 → 0.333 |
| small_metal | 25.500 | 20.821 | 0.850 → 0.567 |
| medium_wood | 40.000 | 32.660 | 0.500 → 0.333 |
| medium_metal | 102.000 | 83.283 | 0.850 → 0.567 |
| large_wood | 90.000 | 73.485 | 0.500 → 0.333 |
| large_metal | 229.500 | 187.386 | 0.850 → 0.567 |

#### 憲章準拠確認
- ✅ RPM=0 で thrust=0
- ✅ force が負にならない
- ✅ 効率が 0..1 範囲内
- ✅ force = thrust × worldScale × timeStep（第17条準拠）
- ✅ 過回転ペナルティが正常動作

### 2. SU Impact 確認: ✅ 全項目成功

| プロペラ | 直径[m] | 定格RPM | SU Impact |
|---|---|---|---|
| small_wood | 1.0 | 180 | 2.80 |
| small_metal | 1.0 | 180 | 7.20 |
| medium_wood | 2.0 | 120 | 5.60 |
| medium_metal | 2.0 | 120 | 14.40 |
| large_wood | 3.0 | 70 | 8.40 |
| large_metal | 3.0 | 70 | 21.60 |

### 3. 憲章 v1.0 準拠確認: ✅ 全条項 OK

- ✅ 第3条: BlockEntity 責務（Sable physics 直接 import なし）
- ✅ 第5条/第19条: ForceModel 以外からの Sable API 呼出なし
- ✅ 第7条: AssemblyManager の static Map / Singleton なし
- ✅ 第9条: DUMMY の EntityBlock / neighborChanged / onRemove なし
- ✅ 第11条: tick 内 validate / rebuild 呼出なし
- ✅ 第20条: Mixin ファイルなし
- ✅ 第21条: static Level / static Map なし
- ✅ 第18条: attachKinetics / detachKinetics / setNetwork なし
- ✅ 中国語禁止: 全ファイル日本語

---

## ゲーム内試験項目（ユーザー環境で実施）

以下の試験は実機環境での実施が必要。手順書は `docs/PHASE6C_TEST_PROCEDURE.md` に詳細記載。

### Assembly試験
- 1x1: 設置 / 破壊 / chunk再読込
- 2x2: MASTER破壊 / DUMMY破壊 / 再設置 / ワールド再起動

### Sable試験
- force重複なし確認
- substep依存なし確認（substepsPerTick = 1/2/4/8）
- ship分離安全確認
- ship結合安全確認

### chunk試験
- 遠距離移動（1000ブロック以上）
- ワールド再起動
- /reload コマンド

### TPS試験
- 10基 / 25基 / 50基設置での TPS / MSPT / Physics時間測定
- 成功基準: TPS低下 5% 以内

### 長時間試験
- 30〜60分放置
- AssemblyId維持 / force重複なし / メモリリークなし / 推力異常なし

---

## Phase 6C 成功条件チェック

| 条件 | 状態 |
|---|---|
| chunk再読込成功 | ⏳ 実機試験待ち |
| MASTER破壊成功 | ⏳ 実機試験待ち |
| DUMMY破壊成功 | ⏳ 実機試験待ち |
| ship移動成功 | ⏳ 実機試験待ち |
| Force重複なし | ⏳ 実機試験待ち |
| TPS低下5%以内 | ⏳ 実機試験待ち |
| 長時間試験成功 | ⏳ 実機試験待ち |
| constitution_check.py通過 | ✅ 通過済み |

### オフライン達成項目
- ✅ 推力単体試験（24ケース全成功）
- ✅ SU Impact 確認（6種全成功）
- ✅ 憲章 v1.0 準拠確認（全条項 OK）

---

## 成果物一覧

```
docs/
├ CONSTITUTION.md                    # 憲章 v1.0
├ PHASE6C_TEST_PROCEDURE.md          # 試験手順書（新規）
├ PHASE6C_REPORT.md                  # 本報告書（新規）
└ test_logs/
   └ thrust_test_results.txt         # 推力試験結果ログ（新規）

scripts/
├ phase6c_thrust_test.py             # 推力単体試験スクリプト（新規）
└ constitution_check.py              # 憲章準拠確認スクリプト
```

---

## Phase 7 移行条件

Phase 6C の全項目（オフライン + 実機）成功の場合のみ、Phase 7A（3x3 Assembly）への移行を許可する。

### オフライン試験: ✅ 完了
### 実機試験: ⏳ ユーザー環境での実施待ち

実機試験結果をご報告いただいた後、Phase 7A 移行可否を判断します。

---

## 注意事項

1. **Phase 6C では新機能を実装していない** — 憲章遵守
2. **BalanceModel / ForceModel は一切変更していない** — 憲章第4条・第5条遵守
3. **推力単体試験は Python で BalanceModel / ForceModel の計算ロジックを再現** — Java 実装とは独立だが、同一定数・同一ロジックを使用
4. **実機試験は手順書に従いユーザー環境で実施** — 開発環境では Minecraft 起動不可
