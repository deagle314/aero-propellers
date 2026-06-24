# AeroPropellers 開発固定憲章 v1.0

制定日: Phase 6B 完了時点
適用範囲: AeroPropellers の全ソースコード・全フェーズ・全実装計画

---

## 第1条 目的

本憲章は、AeroPropellers の設計思想を固定し、Create・Sable・Minecraft 本体更新に対する耐性を維持しながら、将来的な機能追加においても既存システムを破壊しないことを目的とする。

本憲章は全フェーズに優先し、実装・設計・レビュー・生成AIプロンプトのすべてに適用される。

---

## 第2条 アーキテクチャ

システム構造は以下を固定する。

```text
Create Kinetic
        ↓
APPropellerBlockEntity
        ↓
PropellerAssembly
        ↓
BalanceModel
        ↓
ForceModel
        ↓
Sable
```

この依存方向を逆転させてはならない。

---

## 第3条 BlockEntity責務

APPropellerBlockEntity が行ってよい処理は以下のみ。

* RPM取得
* FACING取得
* Level取得
* Assembly保持
* Force送信要求
* NBT保存
* NBT読込
* neighborChanged検証

以下は禁止する。

* 推力計算
* 効率計算
* サイズ計算
* 材質計算
* Sable API呼出
* DUMMY探索
* DUMMY生成
* DUMMY修復
* 毎tick検証
* 毎tick再構築

---

## 第4条 BalanceModel

推力計算は BalanceModel に集約する。

以下の処理を許可する。

* 推力計算
* 効率計算
* RPMスケーリング
* 気流計算
* 大気補正
* 将来のピッチ補正

以下を禁止する。

* Levelアクセス
* BlockEntityアクセス
* Sableアクセス
* NBTアクセス

---

## 第5条 ForceModel

Sable API を呼び出せるのは ForceModel のみとする。

許可:

* thrust → force変換
* timestep補正
* worldScale補正
* Sable force投入

禁止:

* 推力計算
* RPM計算
* Level探索
* DUMMY探索

---

## 第6条 Assembly

PropellerAssembly は以下を管理する。

* AssemblyId
* AssemblyInfo
* MASTER位置
* DUMMY位置
* サイズ情報
* 推力計算委譲

Assembly は Sable に依存してはならない。

---

## 第7条 AssemblyManager

AssemblyManager は以下のみを行う。

* create
* rebuild
* validate
* dispose

禁止事項:

* static Map
* Singleton
* ワールドキャッシュ
* UUID検索テーブル
* 永続グローバルデータ

すべての処理は Level を引数として受け取る。

---

## 第8条 MASTER

MASTER は唯一の BlockEntity である。

MASTER のみが以下を行う。

* RPM取得
* Force送信
* NBT保存
* 検証
* Assembly保持

1つのアセンブリに複数MASTERを持ってはならない。

---

## 第9条 DUMMY

DUMMY は完全受動ブロックである。

DUMMY が持ってはならないもの:

* BlockEntity
* NBT
* tick
* Kinetic
* Sable
* neighborChanged
* onRemove
* UUID
* 通信機能

DUMMY の責務は以下のみ。

* 描画
* 当たり判定
* ドロップ

---

## 第10条 MASTER-DUMMY通信

通信は禁止する。

禁止:

* DUMMY→MASTER
* MASTER→DUMMY

DUMMY は MASTER を認識してはならない。

---

## 第11条 tick規則

tick 内で許可される処理。

```text
RPM取得
↓
推力計算
↓
Force送信
```

禁止:

* validate
* rebuild
* chunk探索
* DUMMY探索
* UUID探索

---

## 第12条 永続化

保存対象は MASTER のみ。

保存する情報:

* AssemblyId
* AssemblyInfo

DUMMY はいかなる情報も保存しない。

---

## 第13条 再構築

再構築を許可するタイミング。

* read
* onLoad
* neighborChanged

禁止:

* tick
* physicsTick

---

## 第14条 自動修復禁止

以下を禁止する。

* DUMMY自動生成
* DUMMY自動復元
* DUMMY自動修理
* 自動再構築

破損時の処理。

```java
assembly = null;
```

推力を停止するのみとする。

---

## 第15条 マルチブロック

Phase 6B:

* 1x1
* 2x2

のみ許可。

3x3以上は将来フェーズで追加する。

動的サイズは禁止。

---

## 第16条 推力方程式

推力計算は以下を基準とする。

```text
thrust =
    baseThrust
    × diameter²
    × sqrt(rpm / ratedRPM)
    × materialFactor
    × atmosphereFactor
    × efficiency
```

高次関数による暴走を禁止する。

禁止:

* rpm²
* rpm³
* clamp依存

---

## 第17条 Force変換

```text
force =
    thrust
    × worldScale
    × timeStep
```

timeStep を必ず使用する。

substep数に依存してはならない。

---

## 第18条 Createへの介入禁止

禁止:

* attachKinetics
* detachKinetics
* KineticNetwork操作
* overStressed変更
* RotationPropagator改変

Create API は読み取り専用とする。

---

## 第19条 Sableへの介入禁止

禁止:

* SubLevel改変
* Actor改変
* 物理積分改変
* Mixin

Sable API は ForceModel からのみ利用する。

---

## 第20条 Mixin禁止

本MODに Mixin を導入してはならない。

---

## 第21条 グローバル状態禁止

禁止:

* staticワールドデータ
* staticキャッシュ
* static Level参照
* Singleton

---

## 第22条 将来拡張

追加可能:

* pitch
* damage
* health
* inertia
* animation
* particle

以下は変更禁止。

* AssemblyId
* ForceModel
* BalanceModel の責務
* BlockEntity責務

---

## 第23条 Phase移行条件

次フェーズへ進むためには以下を満たすこと。

* chunk再読込成功
* MASTER破壊成功
* DUMMY破壊成功
* ship移動成功
* Force重複なし
* TPS低下なし
* BalanceModel無変更
* ForceModel無変更

---

## 最終条項

本憲章は AeroPropellers の最上位設計文書とする。

実装・生成AI・レビュー・設計提案が本憲章と矛盾する場合、本憲章を優先する。

違反するコードはバグではなく設計違反として扱い、修正対象とする。
