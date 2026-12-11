package dev.robin.wificonnect;

import android.net.VpnService;
import android.os.ParcelFileDescriptor;

/** Opens a local VPN interface and never reads from it, which blocks outbound traffic on the
 *  device until this service is stopped. Purely local - no server, no data leaves the phone. */
public class DataCapVpnService extends VpnService {
    private ParcelFileDescriptor iface;

    @Override public int onStartCommand(android.content.Intent intent, int flags, int startId) {
        if (iface == null) {
            try {
                iface = new Builder()
                        .addAddress("10.0.0.2", 32)
                        .addRoute("0.0.0.0", 0)
                        .setSession("Data limit reached")
                        .establish();
            } catch (Exception ignored) {}
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        try { if (iface != null) iface.close(); } catch (Exception ignored) {}
        iface = null;
        super.onDestroy();
    }
}
