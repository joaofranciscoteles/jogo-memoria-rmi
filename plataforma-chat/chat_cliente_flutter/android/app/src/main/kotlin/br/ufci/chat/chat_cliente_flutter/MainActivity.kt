package br.ufci.chat.chat_cliente_flutter

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity

class MainActivity : FlutterActivity() {
    private var travaMulticast: WifiManager.MulticastLock? = null

    // O Android descarta pacotes multicast no Wi-Fi para economizar bateria;
    // a MulticastLock libera o recebimento dos avisos de publicidade.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        travaMulticast = wifi.createMulticastLock("publicidade-chat").apply {
            setReferenceCounted(true)
            acquire()
        }
    }

    override fun onDestroy() {
        travaMulticast?.release()
        super.onDestroy()
    }
}
