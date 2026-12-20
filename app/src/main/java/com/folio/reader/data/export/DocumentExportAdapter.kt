package com.folio.reader.data.export

import android.content.Context
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.folio.reader.ui.components.FOLIO_STRICT_CSP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Storage Access Framework single-document exporter (.tex, standalone HTML)
 * and system PrintManager printable adapter. Strictly offline.
 */
class DocumentExportAdapter(private val context: Context) {

    suspend fun writeTextToUri(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open destination for writing.")
            stream.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }
    }

    fun printHtmlDocument(jobName: String, html: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val printWebView = WebView(context).apply {
            settings.javaScriptEnabled = false
            settings.blockNetworkLoads = true
            settings.blockNetworkImage = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    val adapter = createPrintDocumentAdapter(jobName)
                    printManager.print(
                        jobName,
                        adapter,
                        PrintAttributes.Builder().build(),
                    )
                }
            }
        }
        val cspSafe = if (html.contains("Content-Security-Policy", ignoreCase = true)) {
            html
        } else {
            html.replaceFirst("<head>", """<head><meta http-equiv="Content-Security-Policy" content="$FOLIO_STRICT_CSP">""")
        }
        printWebView.loadDataWithBaseURL("about:blank", cspSafe, "text/html", "UTF-8", null)
    }
}
