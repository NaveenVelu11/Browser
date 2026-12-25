package com.naveen.browser.ui.devtools;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Developer HTML View-Source viewer.
 */
public class ViewSourceActivity extends AppCompatActivity {

    public static final String EXTRA_SOURCE = "extra_source";
    public static final String EXTRA_URL = "extra_url";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String source = getIntent().getStringExtra(EXTRA_SOURCE);
        String url = getIntent().getStringExtra(EXTRA_URL);
        if (source == null) source = "(Empty source)";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(pad, pad, pad, pad);

        TextView header = new TextView(this);
        header.setText("Source: " + (url != null ? url : ""));
        header.setSingleLine(true);
        header.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(header);

        String finalSource = source;
        Button btnCopy = new Button(this);
        btnCopy.setText("Copy");
        btnCopy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("HTML Source", finalSource));
                Toast.makeText(this, "Source copied", Toast.LENGTH_SHORT).show();
            }
        });
        bar.addView(btnCopy);
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        TextView txtSource = new TextView(this);
        txtSource.setTypeface(Typeface.MONOSPACE);
        txtSource.setTextSize(11);
        txtSource.setPadding(pad, pad, pad, pad);
        txtSource.setTextIsSelectable(true);
        txtSource.setText(source);
        scroll.addView(txtSource);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }
}
