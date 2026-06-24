package jp.aeroprops.content.propellers;

import java.util.List;

import net.minecraft.core.BlockPos;

/**
 * プロペラアセンブリ（Phase 6A: AssemblyManager 連携型）。
 *
 * <p>本クラスは「プロペラの物理的まとまり」を表現する不変オブジェクト。
 * {@link PropellerAssemblyManager} が生成・検証・再構築を担当し、
 * 本クラスは構造情報と推力計算の委譲先として機能する。
 *
 * <h2>構成要素</h2>
 * <ul>
 *   <li>{@link #id} - アセンブリ識別子（UUID）。chunk 再読込後の同一性判定に使用。</li>
 *   <li>{@link #info} - 構造情報スナップショット（仕様・位置・直径・gridSize）</li>
 * </ul>
 *
 * <h2>Phase 6A での制約</h2>
 * <ul>
 *   <li>gridSize = 1（単一ブロック）のみ</li>
 *   <li>blades リストは空</li>
 *   <li>MASTER のみ存在（DUMMY なし）</li>
 * </ul>
 *
 * <h2>責務分離（Phase 5 維持）</h2>
 * <table>
 *   <tr><th>レイヤ</th><th>責務</th></tr>
 *   <tr><td>BlockEntity</td><td>RPM 取得・向き取得・レベル取得・force 送信</td></tr>
 *   <tr><td>PropellerAssembly</td><td>構造情報保持・推力計算の委譲先</td></tr>
 *   <tr><td>BalanceModel</td><td>推力・気流・効率の物理計算</td></tr>
 *   <tr><td>ForceModel</td><td>Sable 物理系への force 変換・投入</td></tr>
 *   <tr><td>PropellerAssemblyManager</td><td>生成・検証・再構築</td></tr>
 * </table>
 */
public final class PropellerAssembly {

    /** アセンブリ識別子。 */
    private final AssemblyId id;

    /** 構造情報スナップショット。 */
    private final AssemblyInfo info;

    /**
     * Manager から構築するためのプライベートコンストラクタ。
     */
    private PropellerAssembly(final AssemblyId id, final AssemblyInfo info) {
        if (id == null) {
            throw new IllegalArgumentException("AssemblyId は null にできません");
        }
        if (info == null) {
            throw new IllegalArgumentException("AssemblyInfo は null にできません");
        }
        this.id = id;
        this.info = info;
    }

    /**
     * Manager から {@link AssemblyId} と {@link AssemblyInfo} でアセンブリを構築する。
     *
     * @param id   アセンブリ識別子
     * @param info 構造情報
     * @return プロペラアセンブリ
     */
    static PropellerAssembly fromInfo(final AssemblyId id, final AssemblyInfo info) {
        return new PropellerAssembly(id, info);
    }

    // ======================================================================
    // プロパティ
    // ======================================================================

    /** @return アセンブリ識別子 */
    public AssemblyId id() { return id; }

    /** @return 構造情報スナップショット */
    public AssemblyInfo info() { return info; }

    /** @return プロペラ仕様 */
    public PropellerSpec spec() { return info.spec(); }

    /** @return 中心（MASTER）ブロック位置 */
    public BlockPos center() { return info.center(); }

    /** @return ブレード位置リスト（Phase 6A では空） */
    public List<BlockPos> blades() { return info.blades(); }

    /** @return プロペラ直径 [m] */
    public double diameter() { return info.diameter(); }

    /** @return マルチブロック構成（1=単一、2=2x2、3=3x3） */
    public int gridSize() { return info.gridSize(); }

    /** @return マルチブロックかどうか */
    public boolean isMultiBlock() { return info.isMultiBlock(); }

    /**
     * @return 指定した位置が MASTER かどうか
     */
    public boolean isMaster(final BlockPos pos) {
        return info.center().equals(pos);
    }

    // ======================================================================
    // 推力計算（BalanceModel に委譲）
    // ======================================================================

    /**
     * 指定した RPM に対する推力を計算する。
     *
     * <p>本メソッドは {@link BalanceModel#computeThrust(PropellerAssembly, double)} に委譲。
     * BlockEntity はこのメソッドを呼ぶだけで、数式を知る必要がない。
     *
     * @param rpm 現在の回転速度
     * @return 推力 [N]
     */
    public double computeThrust(final double rpm) {
        return BalanceModel.computeThrust(this, rpm);
    }

    /**
     * 指定した RPM に対する気流を計算する。
     *
     * @param rpm 現在の回転速度
     * @return 気流 [m/s]
     */
    public double computeAirflow(final double rpm) {
        return BalanceModel.computeAirflow(this, rpm);
    }

    /**
     * このアセンブリの Stress Unit impact を計算する。
     *
     * @return SU impact（1 RPM あたり）
     */
    public double computeStressImpact() {
        return BalanceModel.computeStressImpact(this);
    }
}
