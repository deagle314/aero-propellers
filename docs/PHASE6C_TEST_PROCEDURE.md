# Phase 6C: 検証・安定化試験手順書

本ドキュメントは Phase 6C で実施する全試験の手順を定義する。
憲章 v1.0 を最優先とし、新機能実装は一切行わない。

---

## 試験環境

- Minecraft 1.21.1
- NeoForge 21.1.228
- Create 6.0.10
- Sable 2.0.0
- Create Aeronautics 1.3.0
- AeroPropellers (Phase 6B 完了版)

---

## 1. 推力単体試験

### 実施方法
オフライン数値検証スクリプトを実行:

```bash
python3 /home/z/my-project/scripts/phase6c_thrust_test.py
```

### 対象
6種プロペラ × 4 RPM条件 = 24ケース

| プロペラ | RPM=0 | RPM=50% | RPM=定格 | RPM=150% |
|---|---|---|---|---|
| small_wood | 0.000 N | 3.536 N | 10.000 N | 8.165 N |
| small_metal | 0.000 N | 9.016 N | 25.500 N | 20.821 N |
| medium_wood | 0.000 N | 14.142 N | 40.000 N | 32.660 N |
| medium_metal | 0.000 N | 36.062 N | 102.000 N | 83.283 N |
| large_wood | 0.000 N | 31.820 N | 90.000 N | 73.485 N |
| large_metal | 0.000 N | 81.141 N | 229.500 N | 187.386 N |

### 結果
✅ **全項目成功**（オフライン検証完了）

---

## 2. Assembly 試験

### 2.1 1x1 試験

#### 設置試験
1. スーパーフラット世界を作成
2. `small_wood_propeller` を設置
3. サーバーログで以下を確認:
   - `[AeroProps] onLoad: 位置=... AssemblyId=... 仕様=small_wood gridSize=1`
   - `[AeroProps] アセンブリ生成(単一): ...`

#### 破壊試験
1. 設置済みプロペラを破壊
2. サーバーログで以下を確認:
   - `[AeroProps] アセンブリ破棄: レベル=... ID=... 仕様=... 位置=...`
3. ブロックがドロップすることを確認

#### chunk 再読込試験
1. プロペラを設置
2. 遠距離に移動して chunk unload
3. 戻って chunk 再読込
4. サーバーログで以下を確認:
   - `[AeroProps] read: 位置=... AssemblyId 復元=... 仕様=... gridSize=1`
   - AssemblyId が設置時と同一であること

### 2.2 2x2 試験

#### MASTER 破壊試験
1. `PropellerAssemblyManager.create2x2` で 2x2 構成を構築
   - 注: Phase 6B では `create2x2` は API として存在するが、ゲーム内設置 UI は未実装
   - 代替: デバッグ機能またはコンソールコマンドで 2x2 構成を生成
2. MASTER ブロックを破壊
3. サーバーログで以下を確認:
   - `[AeroProps] アセンブリ破棄: ... gridSize=2`
   - `[AeroProps] DUMMY 除去: 位置=...` × 3
4. 全 DUMMY が air 化されていることを確認

#### DUMMY 破壊試験
1. 2x2 構成を構築
2. DUMMY ブロックを 1 つ破壊
3. MASTER に隣接ブロック変化通知が届くよう何かを設置/破壊
4. サーバーログで以下を確認:
   - `[AeroProps] neighborChanged: アセンブリ検証失敗 位置=... AssemblyId=... gridSize=2`
5. 推力が停止することを確認（`assembly = null`）
6. 自動修復が行われないことを確認

#### 再設置試験
1. DUMMY 破壊後の状態から手動で DUMMY を再設置
2. MASTER の `neighborChanged` が発火
3. 検証成功で推力再開することを確認

#### ワールド再起動試験
1. 2x2 構成を構築
2. ワールドを保存して終了
3. ワールドを再読込
4. AssemblyId が維持されていることを確認
5. DUMMY が全て存在することを確認
6. 推力が復元していることを確認

---

## 3. Sable 試験

### 3.1 force 重複なし試験
1. Create Aeronautics の Propeller Bearing を設置
2. Sub-Level 上に `small_metal_propeller` を設置
3. シャフト経由で回転力供給
4. サーバーログで `[AeroProps] 物理適用:` が 1 物理 tick につき 1 回のみ出力されることを確認
5. Sable の substep 数（既定 4）を変更しても force が重複しないことを確認

### 3.2 substep 依存なし試験
1. Sable 設定で `substepsPerTick` を 1, 2, 4, 8 に変更
2. 各設定で `small_metal_propeller` @ 定格 RPM の force を測定
3. force が substep 数に依存しないことを確認
   - 期待値: `thrust × worldScale × (1/20)` = 一定
   - substep に関わらず 1 ゲーム tick あたりの総 force が同一

### 3.3 ship 分離安全試験
1. Sub-Level 上に 2x2 プロペラを構築
2. Sub-Level を物理的に分離（Propeller Bearing 破壊等）
3. クラッシュしないことを確認
4. サーバーログで例外が出力されないことを確認
5. 分離後の Sub-Level でプロペラが推力を維持または停止することを確認

### 3.4 ship 結合安全試験
1. 2 つの Sub-Level を結合
2. それぞれにプロペラが設置されている状態
3. 結合時にクラッシュしないことを確認
4. 両プロペラの AssemblyId が維持されることを確認

---

## 4. chunk 試験

### 4.1 遠距離移動試験
1. プロペラを設置（位置 A に記録）
2. 1000 ブロック以上離れた位置に移動
3. サーバーログで chunk unload を確認
4. 元の位置 A に戻る
5. サーバーログで以下を確認:
   - `[AeroProps] read: 位置=... AssemblyId 復元=...`
   - AssemblyId が移動前と同一であること
6. 推力が復元していることを確認

### 4.2 ワールド再起動試験
1. プロペラを設置
2. サーバーを終了
3. サーバーを再起動
4. AssemblyId が維持されていることを確認
5. DUMMY が消失していないことを確認
6. 推力が復元していることを確認

### 4.3 /reload 試験
1. プロペラを設置
2. `/reload` コマンドを実行
3. AssemblyId が維持されていることを確認
4. DUMMY が消失していないことを確認
5. 推力が復元していることを確認

---

## 5. TPS 試験

### 5.1 測定環境
- スーパーフラット世界
- Create Aeronautics の Propeller Bearing + Sub-Level 上に設置
- 各プロペラにシャフト経由で回転力供給

### 5.2 測定手順
1. TPS 測定 Mod（Spark 等）を導入
2. ベースライン TPS を測定（プロペラ 0 基）
3. 10 基設置 → 5 分間 TPS 測定
4. 25 基設置 → 5 分間 TPS 測定
5. 50 基設置 → 5 分間 TPS 測定

### 5.3 測定項目
- TPS（Ticks Per Second）
- MSPT（Milliseconds Per Tick）
- Physics 時間（Sable 物理演算時間）

### 5.4 成功基準
- TPS 低下 5% 以内（ベースライン 20.0 TPS → 19.0 TPS 以上）
- MSPT 増加 10ms 以内
- 50 基設置でも安定動作

### 5.5 測定結果テンプレート

| 設置数 | TPS | MSPT | Physics時間 | 備考 |
|---|---|---|---|---|
| 0基 | TBD | TBD | TBD | ベースライン |
| 10基 | TBD | TBD | TBD | |
| 25基 | TBD | TBD | TBD | |
| 50基 | TBD | TBD | TBD | |

---

## 6. 長時間試験

### 6.1 試験条件
- 30〜60 分放置
- 50 基のプロペラを設置
- 全プロペラに回転力供給（定格 RPM）

### 6.2 確認項目
1. AssemblyId が維持されていること
2. force 重複が出力されていないこと
3. メモリリークがないこと（Java ヒープ使用量が安定）
4. 推力異常がないこと（数値が変動しない）

### 6.3 測定手順
1. 50 基設置 + 回転力供給
2. 初期状態のメモリ使用量を記録
3. 30 分後にメモリ使用量を記録
4. 60 分後にメモリ使用量を記録
5. サーバーログで異常がないことを確認

### 6.4 成功基準
- 60 分後も TPS が 19.0 以上
- メモリ使用量が +100MB 以内の増加（GC で回収される範囲）
- サーバーログに例外がないこと
- 全プロペラの AssemblyId が維持されていること

---

## 7. ログ規約

### プレフィックス
すべてのログは `[AeroProps]` プレフィックスを使用。

### 例
```
[AeroProps] thrust=102.0 force=0.051
[AeroProps] assembly validated
[AeroProps] chunk reload success
[AeroProps] onLoad: 位置=BlockPos{x=10,y=64,z=20} AssemblyId=... 仕様=large_metal gridSize=1
[AeroProps] neighborChanged: アセンブリ検証失敗 位置=... AssemblyId=... gridSize=2
```

### 禁止
- `System.out.println` 使用禁止
- `LOGGER.info` 以外での出力禁止（`LOGGER.warn` / `LOGGER.error` は例外時のみ）

---

## 8. テスト失敗時の処理

1. **原因特定**: 失敗した試験項目を特定
2. **憲章違反確認**: `python3 /home/z/my-project/scripts/constitution_check.py` を実行
3. **最小修正**: 憲章に違反しない範囲で最小限の修正
4. **再試験**: 失敗項目を再実施

### 禁止
- 仕様変更
- BalanceModel / ForceModel の変更
- 新機能追加

---

## 9. 成功条件

Phase 6C 完了には以下をすべて満たすこと:

- [ ] chunk 再読込成功
- [ ] MASTER 破壊成功
- [ ] DUMMY 破壊成功
- [ ] ship 移動成功
- [ ] Force 重複なし
- [ ] TPS 低下 5% 以内
- [ ] 長時間試験成功
- [ ] `constitution_check.py` 通過

---

## 10. Phase 7 移行条件

Phase 6C の全項目成功の場合のみ、Phase 7A（3x3 Assembly）への移行を許可する。

Phase 6C では新機能を実装してはならない。
