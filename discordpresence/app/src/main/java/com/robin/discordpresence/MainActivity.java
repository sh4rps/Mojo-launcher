package com.robin.discordpresence;

import android.Manifest;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    static class AppEntry {
        final String label;
        final String pkg;
        AppEntry(String label, String pkg) { this.label = label; this.pkg = pkg; }
        @Override public String toString() { return label; }
    }

    private final List<AppEntry> allApps = new ArrayList<>();
    private ArrayAdapter<AppEntry> adapter;
    private AppEntry selected;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        EditText tokenInput = findViewById(R.id.tokenInput);
        statusText = findViewById(R.id.statusText);
        Button saveTokenBtn = findViewById(R.id.saveTokenBtn);
        EditText search = findViewById(R.id.searchInput);
        ListView listView = findViewById(R.id.appList);
        Button startBtn = findViewById(R.id.startBtn);
        Button stopBtn = findViewById(R.id.stopBtn);

        String existingToken = TokenStore.getToken(this);
        if (existingToken != null) tokenInput.setText(existingToken);

        saveTokenBtn.setOnClickListener(v -> {
            String t = tokenInput.getText().toString().trim();
            if (t.isEmpty()) {
                Toast.makeText(this, "Token khali hai", Toast.LENGTH_SHORT).show();
                return;
            }
            TokenStore.saveToken(this, t);
            Toast.makeText(this, "Token saved", Toast.LENGTH_SHORT).show();
        });

        loadApps();
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_single_choice, allApps);
        listView.setAdapter(adapter);
        listView.setChoiceMode(ListView.CHOICE_MODE_SINGLE);

        String savedPkg = TokenStore.getSelectedAppPkg(this);
        if (savedPkg != null) {
            for (int i = 0; i < allApps.size(); i++) {
                if (allApps.get(i).pkg.equals(savedPkg)) {
                    selected = allApps.get(i);
                    listView.setItemChecked(i, true);
                    break;
                }
            }
        }

        listView.setOnItemClickListener((parent, view, position, id) -> selected = adapter.getItem(position));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { adapter.getFilter().filter(s); }
            @Override public void afterTextChanged(Editable s) { }
        });

        startBtn.setOnClickListener(v -> {
            String token = TokenStore.getToken(this);
            if (token == null || token.isEmpty()) {
                Toast.makeText(this, "Pehle token save karo", Toast.LENGTH_SHORT).show();
                return;
            }
            if (selected == null) {
                Toast.makeText(this, "Pehle ek app select karo", Toast.LENGTH_SHORT).show();
                return;
            }
            TokenStore.saveSelectedApp(this, selected.label, selected.pkg);
            Intent i = new Intent(this, DiscordGatewayService.class);
            i.putExtra(DiscordGatewayService.EXTRA_APP_NAME, selected.label);
            ContextCompat.startForegroundService(this, i);
            statusText.setText("Status: Starting - Playing " + selected.label);
        });

        stopBtn.setOnClickListener(v -> {
            stopService(new Intent(this, DiscordGatewayService.class));
            statusText.setText("Status: Stopped");
        });

        statusText.setText(DiscordGatewayService.isRunning()
                ? "Status: Running - Playing " + TokenStore.getSelectedAppLabel(this)
                : "Status: Stopped");
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        for (ResolveInfo ri : resolved) {
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue; // don't let the app show itself
            String label = ri.loadLabel(pm).toString();
            allApps.add(new AppEntry(label, pkg));
        }
        Collections.sort(allApps, Comparator.comparing(a -> a.label.toLowerCase()));
    }
}
