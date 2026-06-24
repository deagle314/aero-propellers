package jp.aeroprops.content.propellers;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 2x2 マルチブロックの相対レイアウトを計算する（Phase 6B）。
 *
 * <p>本クラスは {@link Direction}（FACING）に基づいて、2x2 配置における
 * DUMMY ブロックの相対位置リストを返す。
 *
 * <h2>設計原則</h2>
 * <ul>
 *   <li><b>回転計算禁止</b>: Minecraft 標準 Direction 座標をそのまま使用する</li>
 *   <li><b>MASTER 位置は含まない</b>: 戻り値は DUMMY の相対位置のみ</li>
 *   <li><b>RotationTransform 禁止</b>: Direction.rotate / Rotation / Mirror は使用しない</li>
 *   <li><b>Direction 列挙で直接判定</b>: 6 方向それぞれの座標を直接定義</li>
 * </ul>
 *
 * <h2>2x2 座標定義</h2>
 *
 * <p>MASTER を原点 (0,0,0) とする。FACING に応じて以下の平面に広がる:
 * <ul>
 *   <li>UP / DOWN: XZ 平面</li>
 *   <li>NORTH / SOUTH: XY 平面</li>
 *   <li>EAST / WEST: YZ 平面</li>
 * </ul>
 *
 * <p>正負方向まで定義する。将来の 3x3 化、アニメーション、可変ピッチ、回転モデルでも
 * 座標系を変更しない。
 */
public final class AssemblyLayout {

    private AssemblyLayout() {
        // インスタンス化禁止（ユーティリティ）
    }

    /**
     * 2x2 配置における DUMMY ブロックの相対位置リストを返す。
     *
     * <p>戻り値は MASTER 位置 (0,0,0) からの相対オフセット。
     * MASTER 位置自体は含まない。
     *
     * @param facing MASTER ブロックの FACING
     * @return DUMMY の相対位置リスト（3個、不変）
     */
    public static List<BlockPos> grid2x2(final Direction facing) {
        if (facing == null) {
            return List.of();
        }

        // FACING に応じて DUMMY 相対位置を返す
        // 回転計算は行わず、Direction 列挙で直接判定
        return switch (facing) {
            case UP -> List.of(
                    new BlockPos(1, 0, 0),
                    new BlockPos(0, 0, 1),
                    new BlockPos(1, 0, 1)
            );
            case DOWN -> List.of(
                    new BlockPos(-1, 0, 0),
                    new BlockPos(0, 0, -1),
                    new BlockPos(-1, 0, -1)
            );
            case NORTH -> List.of(
                    new BlockPos(1, 1, 0),
                    new BlockPos(1, 0, 0),
                    new BlockPos(0, 1, 0)
            );
            case SOUTH -> List.of(
                    new BlockPos(-1, 1, 0),
                    new BlockPos(-1, 0, 0),
                    new BlockPos(0, 1, 0)
            );
            case EAST -> List.of(
                    new BlockPos(0, 1, 1),
                    new BlockPos(0, 0, 1),
                    new BlockPos(0, 1, 0)
            );
            case WEST -> List.of(
                    new BlockPos(0, 1, -1),
                    new BlockPos(0, 0, -1),
                    new BlockPos(0, 1, 0)
            );
        };
    }

    /**
     * 指定した位置が 2x2 配置における有効な DUMMY 位置か判定する。
     *
     * @param masterPos MASTER ブロック位置
     * @param facing    MASTER の FACING
     * @param checkPos  判定対象位置（絶対座標）
     * @return 有効な DUMMY 位置の場合 true
     */
    public static boolean isDummyPosition(final BlockPos masterPos, final Direction facing, final BlockPos checkPos) {
        if (masterPos == null || facing == null || checkPos == null) {
            return false;
        }

        final BlockPos relative = checkPos.subtract(masterPos);
        return grid2x2(facing).contains(relative);
    }

    /**
     * 2x2 配置のグリッドサイズを返す。
     *
     * @return 2（2x2）
     */
    public static int gridSize() {
        return 2;
    }

    /**
     * 2x2 配置のブロック総数（MASTER + DUMMY）を返す。
     *
     * @return 4
     */
    public static int totalBlockCount() {
        return 4;  // MASTER 1 + DUMMY 3
    }
}
