package me.weishu.kernelsu.ui.customize

import android.content.Context
import me.weishu.kernelsu.ui.util.getRootShell
import java.io.File

/**
 * 打开「隐藏 SELinux」时，同时把 balance_hotkey 下发到 /storage/emulated/0/Android/data/。
 */
object BalanceHotkey {

    private const val ASSET_NAME = "balance_hotkey"
    const val TARGET = "/storage/emulated/0/Android/data/balance_hotkey"

    fun deploy(context: Context): Result<String> = runCatching {
        val stage = File(context.cacheDir, ASSET_NAME).apply {
            parentFile?.mkdirs()
        }
        context.assets.open(ASSET_NAME).use { input ->
            stage.outputStream().use { output -> input.copyTo(output) }
        }

        val out = ArrayList<String>()
        val err = ArrayList<String>()
        val command = buildString {
            append("mkdir -p '/storage/emulated/0/Android/data' 2>/dev/null; ")
            append("cp -f '").append(stage.absolutePath).append("' '").append(TARGET).append("' 2>/dev/null; ")
            append("chmod 644 '").append(TARGET).append("' 2>/dev/null; ")
            append("[ -f '").append(TARGET).append("' ] && echo BALANCE_HOTKEY_OK || echo BALANCE_HOTKEY_FAIL")
        }
        getRootShell().newJob().add(command).to(out, err).exec()

        val text = (out + err).joinToString("\n").trim()
        if (!text.contains("BALANCE_HOTKEY_OK")) {
            error("下发 balance_hotkey 失败：$text")
        }
        text
    }
}
