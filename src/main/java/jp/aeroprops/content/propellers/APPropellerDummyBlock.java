package jp.aeroprops.content.propellers;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * プロペラ DUMMY ブロック（Phase 6B）。
 *
 * <p>完全受動ブロック。以下を厳格に禁止する:
 * <ul>
 *   <li>BlockEntity 生成（{@code EntityBlock} 実装禁止）</li>
 *   <li>NBT 保存</li>
 *   <li>tick 処理</li>
 *   <li>neighborChanged 処理</li>
 *   <li>onRemove 処理</li>
 *   <li>Kinetic 機能（{@code IRotate} 実装禁止）</li>
 *   <li>Sable 連携（{@code BlockEntitySubLevelActor} 実装禁止）</li>
 *   <li>MASTER 位置の保持</li>
 *   <li>MASTER への通知</li>
 * </ul>
 *
 * <p>本クラスは描画のみを行う通常 Block。
 * すべての制御は MASTER 側（{@link APPropellerBlockEntity}）が行う。
 */
public class APPropellerDummyBlock extends Block {

    public APPropellerDummyBlock(final Properties properties) {
        super(properties);
    }

    // ======================================================================
    // 以下、すべて意図的にオーバーライドしない
    // ======================================================================
    //
    // - EntityBlock 実装なし → BlockEntity 生成なし
    // - tick なし → BlockEntity がないためそもそも tick なし
    // - neighborChanged オーバーライドなし → デフォルト動作（何もしない）
    // - onRemove オーバーライドなし → デフォルト動作（ドロップのみ）
    // - NBT なし → BlockEntity がないため保存対象なし
    // - IRotate 実装なし → シャフト接続なし、KineticNetwork 参加なし
    //
    // DUMMY は完全受動。MASTER が破壊された場合、Manager.dispose が
    // DUMMY 位置を air 化する。
}
