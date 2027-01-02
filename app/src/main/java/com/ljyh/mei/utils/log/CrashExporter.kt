package com.ljyh.mei.utils.log

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 把崩溃日志导出到公共下载目录（Download/NetMusicCrash/），用户无需进应用即可取走日志。
 *
 * 崩溃文件位于内部私有目录（filesDir/crash_logs），崩溃页自身无法打开时用户拿不到；
 * API 29+ 通过 MediaStore 写入公共目录不需要任何存储权限。
 * 每个文件只导出一次（记录在 SharedPreferences），避免每次启动重复导出。
 */
object CrashExporter {

    private const val PREFS = "crash_export"
    private const val CRASH_DIR = "crash_logs"
    private const val EXPORT_SUBDIR = "NetMusicCrash"

    /** 在 Activity onCreate 尽早调用；无待导出文件时静默。 */
    fun exportPending(context: Context) {
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, CRASH_DIR)
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pending = files.filterNot { prefs.getBoolean(it.name, false) }
        if (pending.isEmpty()) return

        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            var exported = 0
            try {
                for (file in pending) {
                    val uri = writeToDownloads(appContext, file) ?: continue
                    prefs.edit().putBoolean(file.name, true).apply()
                    exported++
                    android.util.Log.d("CrashExporter", "exported ${file.name} -> $uri")
                }
            } catch (e: Exception) {
                android.util.Log.e("CrashExporter", "export failed", e)
            }
            withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (exported > 0) {
                    Toast.makeText(
                        appContext,
                        "检测到崩溃日志，已导出 $exported 份到 下载/NetMusicCrash/",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    /** 设置页手动导出：忽略已导出标记，把全部崩溃日志重新复制一份（重复文件由系统自动重命名）。 */
    fun manualExport(context: Context, onDone: (Int) -> Unit) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            val dir = File(appContext.filesDir, CRASH_DIR)
            var exported = 0
            val files = dir.listFiles()?.filter { it.isFile } ?: emptyList()
            for (file in files) {
                try {
                    if (writeToDownloads(appContext, file) != null) {
                        prefs.edit().putBoolean(file.name, true).apply()
                        exported++
                    }
                } catch (e: Exception) {
                    android.util.Log.e("CrashExporter", "manual export failed for ${file.name}", e)
                }
            }
            withContext(Dispatchers.Main) { onDone(exported) }
        }
    }

    private fun writeToDownloads(context: Context, file: File): android.net.Uri? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/" + EXPORT_SUBDIR)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { it.copyTo(out) }
        } ?: return null
        return uri
    }
}
