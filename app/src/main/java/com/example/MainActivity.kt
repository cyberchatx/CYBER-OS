package com.example

import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.ai.configureAppCheck
import com.example.ui.navigation.CyberOsApp
import com.example.ui.theme.CyberOsTheme
import com.example.viewmodel.CyberOsViewModel

class MainActivity : ComponentActivity() {

    private val cyberViewModel: CyberOsViewModel by viewModels()
    private var nfcAdapter: NfcAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before any Firebase or UI initialization.
        configureAppCheck(this, intent)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)

        // Handle cold-start NFC pairing intent if present.
        cyberViewModel.handleNfcIntent(intent)

        enableEdgeToEdge()

        setContent {
            CyberOsTheme {
                CyberOsApp(viewModel = cyberViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        cyberViewModel.handleNfcIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val adapter = nfcAdapter
        if (adapter != null && adapter.isEnabled) {
            runCatching {
                val flags = NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_NFC_V
                adapter.enableReaderMode(this, { tag ->
                    runOnUiThread {
                        cyberViewModel.handleNfcTag(tag)
                    }
                }, flags, null)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { nfcAdapter?.disableReaderMode(this) }
    }
}
