package dev.robin.ytlive;

import android.app.Activity;
import android.app.AlertDialog;

public class AlertDialogHelper {
    private final Activity a;
    public AlertDialogHelper(Activity a) { this.a = a; }
    public void show(String title, String msg, Runnable onOpenBrowser) {
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("Open browser", (d, w) -> { if (onOpenBrowser != null) onOpenBrowser.run(); })
                .setNegativeButton("Close", null)
                .show();
    }
}
