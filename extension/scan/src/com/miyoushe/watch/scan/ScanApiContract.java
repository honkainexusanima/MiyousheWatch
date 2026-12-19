package com.miyoushe.watch.scan;

/** 外部程序接入扫码助手的公开契约。 */
public final class ScanApiContract {
    /** 调用方用 startActivityForResult 打开这个 action。 */
    public static final String ACTION_SCAN = "com.miyoushe.watch.scan.action.SCAN";

    /** 可选：auto / game / web / raw。raw 时只解码，把原文回给调用方自己判断。 */
    public static final String EXTRA_MODE = "mode";

    /** raw 模式返回：二维码原文。 */
    public static final String EXTRA_TEXT = "text";

    /** 返回：game 或 web。 */
    public static final String EXTRA_RESULT_TYPE = "result_type";
    /** 返回：确认登录的游戏名或“米游社网页”。 */
    public static final String EXTRA_APP_NAME = "app_name";
    /** 返回：给调用方的结果说明。 */
    public static final String EXTRA_MESSAGE = "message";
    /** 取消/失败：caller_required、denied、main_not_logged_in、cancelled、invalid_qr 等。 */
    public static final String EXTRA_ERROR = "error";

    private ScanApiContract() {}
}
