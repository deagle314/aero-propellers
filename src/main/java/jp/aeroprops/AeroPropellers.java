package jp.aeroprops;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jp.aeroprops.index.APBlockEntityTypes;
import jp.aeroprops.index.APBlocks;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Aero Propellers の Mod メインクラス。
 *
 * <p>Phase 2 初期（クラッシュ防止モード）では、登録の初期化順序だけを保証し、
 * 物理演算・Sable 連携・Mixin は一切行わない。
 *
 * <p>NeoForge の Mod ライフサイクル:
 * <ol>
 *   <li>{@link Mod} アノテーションで {@code aeroprops} がエントリポイントとして認識される</li>
 *   <li>コンストラクタで {@link IEventBus} を受け取り、Registrate に登録</li>
 *   <li>{@link APBlocks} / {@link APBlockEntityTypes} の static フィールド初期化でブロック/BE を登録</li>
 * </ol>
 */
@Mod(AeroPropellers.MOD_ID)
public final class AeroPropellers {

    /** Mod ID。{@code neoforge.mods.toml} と一致必須。 */
    public static final String MOD_ID = "aeroprops";

    /** Mod 名。ログ出力用。 */
    public static final String MOD_NAME = "Aero Propellers";

    /** ロガー。Java 標準 SLF4J。NeoForge が LogUtils で設定済みの実装を使用。 */
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    /**
     * NeoForge が呼ぶエントリポイントコンストラクタ。
     *
     * @param modEventBus mod 専用のイベントバス
     * @param modContainer mod コンテナ
     */
    public AeroPropellers(final IEventBus modEventBus, final ModContainer modContainer) {
        LOGGER.info("[AeroProps] コンストラクタ開始");

        // 重要: Registrate のイベントリスナを先に EventBus に登録する。
        // これをしないとブロック/BE の DeferredRegister が発火せず、登録が完了しない。
        APBlocks.registerEventListeners(modEventBus);

        // static フィールド初期化を強制（ブロック/BE の登録確定）
        APBlocks.init();
        APBlockEntityTypes.init();

        LOGGER.info("[AeroProps] コンストラクタ完了");
    }
}
