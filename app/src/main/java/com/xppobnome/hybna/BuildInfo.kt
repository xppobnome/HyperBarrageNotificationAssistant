package com.xppobnome.hybna

/**
 * 构建标识。
 *
 * 用于在日志与 UI 中明确区分「当前运行的是哪一版代码」——
 * 排查时反复出现「装了新版但进程里跑的还是旧代码」这类问题，
 * 靠 hookId + 版本号一眼就能确认。
 */
object BuildInfo {
    const val VERSION = "1.0.0"
    const val BUILD_DATE = "2026-12-03"

    /** 注入日志里打印，方便在 logcat 里确认版本 */
    const val LOG_TAG_LINE = "v$VERSION ($BUILD_DATE)"
}
