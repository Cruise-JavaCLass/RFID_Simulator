package com.example.myapplication

import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.MyApplicationTheme
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    private var nfcAdapter: NfcAdapter? = null
    private var lastUid by mutableStateOf("Chưa quét thẻ")
    private var statusText by mutableStateOf("Chạm thẻ RFID vào mặt sau điện thoại...")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        if (nfcAdapter == null) {
            statusText = "Thiết bị không hỗ trợ NFC"
        }
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "RFID Reader Bridge",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "UID: $lastUid",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.enableReaderMode(
            this,
            { tag ->
                val uid = tag.id.joinToString("") { "%02X".format(it) }
                runOnUiThread {
                    lastUid = uid
                    statusText = "Đang gửi UID lên PC..."
                }
                sendUidToPc(uid)
            },
            NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V,
            null
        )
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableReaderMode(this)
    }

    private fun sendUidToPc(uid: String) {
        Thread {
            try {
                val url = URL("http://localhost:8765/rfid")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 3000
                    readTimeout = 3000
                    doOutput = true
                }
                conn.outputStream.use { it.write("""{"uid":"$uid"}""".toByteArray()) }
                val code = conn.responseCode
                conn.disconnect()
                runOnUiThread {
                    statusText = if (code in 200..299) {
                        "Đã gửi thành công lên PC (HTTP $code)"
                    } else {
                        "PC trả về lỗi HTTP $code"
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusText = "Lỗi kết nối PC: ${e.message}"
                }
            }
        }.start()
    }
}
