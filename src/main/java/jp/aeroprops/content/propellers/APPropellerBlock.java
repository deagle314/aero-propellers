package jp.aeroprops.content.propellers;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import jp.aeroprops.index.APBlockEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 仕様保持型プロペラブロック（MASTER ブロック）。
 *
 * <p>Phase 6B では MASTER ブロックとして機能し、DUMMY ブロック（{@link APPropellerDummyBlock}）を
 * 統率する。すべての物理計算・force 送信・NBT 保存は MASTER の BlockEntity が行う。
 *
 * <p>仕様:
 * <ul>
 *   <li>{@link DirectionalKineticBlock} を直接継承し、FACING プロパティで方向制御</li>
 *   <li>{@link IBE} を実装して BlockEntity を紐付け</li>
 *   <li>シャフト接続は背面 ({@code FACING.getOpposite()}) のみ許可</li>
 *   <li>回転軸 = FACING の軸</li>
 *   <li>neighborChanged で BlockEntity の検証をトリガ（Phase 6B）</li>
 * </ul>
 */
public class APPropellerBlock extends DirectionalKineticBlock implements IBE<APPropellerBlockEntity> {

    /** このブロックのプロペラ仕様。 */
    private final PropellerSpec spec;

    public APPropellerBlock(final Properties properties, final PropellerSpec spec) {
        super(properties);
        this.spec = spec;
    }

    /**
     * @return このブロックのプロペラ仕様
     */
    public PropellerSpec getSpec() {
        return spec;
    }

    @Override
    public Direction.Axis getRotationAxis(final BlockState state) {
        // DirectionalKineticBlock の FACING を軸として返す
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(final LevelReader world, final BlockPos pos, final BlockState state, final Direction face) {
        // プロペラ背面のみシャフト接続を許可
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public Class<APPropellerBlockEntity> getBlockEntityClass() {
        return APPropellerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends APPropellerBlockEntity> getBlockEntityType() {
        // 登録時に BlockEntityEntry をサイズ×材質で切り替えるため、APBlockEntityTypes で解決
        return APBlockEntityTypes.get(spec);
    }

    /**
     * 隣接ブロック変化時に呼ばれる。
     *
     * <p>Phase 6B: BlockEntity の {@link APPropellerBlockEntity#onNeighborChanged} を呼び出し、
     * アセンブリ検証をトリガする。
     *
     * <p>DUMMY は本メソッドを実装しない（完全受動ブロックのため）。
     */
    @Override
    public void neighborChanged(final BlockState state, final Level level, final BlockPos pos,
                                final Block neighborBlock, final BlockPos neighborPos, final boolean isMoving) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, isMoving);

        // クライアント側では処理しない
        if (level.isClientSide) {
            return;
        }

        // BlockEntity の検証メソッドを呼び出し
        final BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof final APPropellerBlockEntity propellerBE) {
            propellerBE.onNeighborChanged(level, pos, neighborBlock, neighborPos);
        }
    }
}
