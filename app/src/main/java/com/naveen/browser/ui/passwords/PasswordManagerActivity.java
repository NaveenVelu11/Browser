package com.naveen.browser.ui.passwords;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.R;
import com.naveen.browser.data.repository.PasswordRepository;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.SavedCredential;
import com.naveen.browser.security.PasswordGenerator;
import com.naveen.browser.utils.PreferenceManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Encrypted Password Manager using unified subpage toolbar, BrowserSettingRow items,
 * BiometricPrompt unlock, and k-anonymity leak detection.
 */
public class PasswordManagerActivity extends AppCompatActivity {

    private PasswordRepository repository;
    private RecyclerView recyclerView;
    private View emptyView;
    private TextView txtSubtitle;
    private final List<SavedCredential> items = new ArrayList<>();
    private CredentialAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list_screen);

        repository = new PasswordRepository(this);
        PreferenceManager pref = new PreferenceManager(this);

        ImageButton btnBack = findViewById(R.id.btn_toolbar_back);
        TextView txtTitle = findViewById(R.id.txt_toolbar_title);
        ImageButton btnAction = findViewById(R.id.btn_toolbar_action);
        txtSubtitle = findViewById(R.id.txt_list_subtitle);
        recyclerView = findViewById(R.id.recycler_list);
        emptyView = findViewById(R.id.view_empty);

        if (txtTitle != null) txtTitle.setText("Passwords");
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        if (btnAction != null) {
            btnAction.setVisibility(View.VISIBLE);
            btnAction.setImageResource(R.drawable.ic_add);
            btnAction.setContentDescription("Password Options");
            btnAction.setOnClickListener(v -> showOptionsMenu());
        }

        if (emptyView != null) {
            TextView t = emptyView.findViewById(R.id.txt_empty_title);
            TextView s = emptyView.findViewById(R.id.txt_empty_subtitle);
            if (t != null) t.setText("No saved passwords");
            if (s != null) s.setText("Tap + to save a login or generate a strong password.");
        }

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CredentialAdapter();
        recyclerView.setAdapter(adapter);
        recyclerView.setVisibility(View.GONE);

        if (pref.isBiometricPasswordsEnabled() && canAuthenticateBiometric()) {
            authenticate();
        } else {
            unlockAndLoad();
        }
    }

    private void showOptionsMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Password Manager")
                .setItems(new String[]{"Add Saved Login", "Check Passwords for Breaches"}, (d, w) -> {
                    if (w == 0) showAddCredentialDialog();
                    else runLeakCheck();
                }).show();
    }

    private boolean canAuthenticateBiometric() {
        BiometricManager bm = BiometricManager.from(this);
        return bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK
                | BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private void authenticate() {
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        unlockAndLoad();
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        Toast.makeText(PasswordManagerActivity.this, errString, Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Saved Passwords")
                .setSubtitle("Verify your identity to view passwords")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();
        prompt.authenticate(info);
    }

    private void unlockAndLoad() {
        recyclerView.setVisibility(View.VISIBLE);
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<SavedCredential> loaded = repository.getAll();
            AppExecutors.getInstance().mainThread().execute(() -> {
                items.clear();
                items.addAll(loaded);
                adapter.notifyDataSetChanged();
                if (txtSubtitle != null) {
                    txtSubtitle.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
                    txtSubtitle.setText(items.size() + " saved credentials (AES-256 encrypted)");
                }
                if (emptyView != null) {
                    emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                }
            });
        });
    }

    private void showAddCredentialDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        EditText editHost = new EditText(this); editHost.setHint("Website (e.g. github.com)"); layout.addView(editHost);
        EditText editUser = new EditText(this); editUser.setHint("Username or Email"); layout.addView(editUser);
        EditText editPass = new EditText(this); editPass.setHint("Password"); layout.addView(editPass);

        Button btnGen = new Button(this);
        btnGen.setText("Generate Strong Password");
        btnGen.setOnClickListener(v -> editPass.setText(PasswordGenerator.generate(16, true, true, true)));
        layout.addView(btnGen);

        new AlertDialog.Builder(this)
                .setTitle("Save Credential")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    String host = editHost.getText().toString().trim();
                    String user = editUser.getText().toString().trim();
                    String pass = editPass.getText().toString();
                    if (!host.isEmpty() && !user.isEmpty() && !pass.isEmpty()) {
                        AppExecutors.getInstance().diskIO().execute(() -> {
                            repository.save(host, user, pass);
                            AppExecutors.getInstance().mainThread().execute(this::unlockAndLoad);
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runLeakCheck() {
        if (items.isEmpty()) return;
        Toast.makeText(this, "Checking passwords via k-anonymity...", Toast.LENGTH_SHORT).show();
        AppExecutors.getInstance().networkIO().execute(() -> {
            int leaked = 0;
            for (SavedCredential c : items) {
                boolean isLeaked = PasswordGenerator.isPasswordLeaked(c.getPassword());
                repository.markCompromised(c.getId(), isLeaked);
                if (isLeaked) leaked++;
            }
            int finalLeaked = leaked;
            AppExecutors.getInstance().mainThread().execute(() -> {
                unlockAndLoad();
                Toast.makeText(this, finalLeaked == 0
                        ? "No compromised passwords found!"
                        : finalLeaked + " password(s) found in breaches!", Toast.LENGTH_LONG).show();
            });
        });
    }

    private class CredentialAdapter extends RecyclerView.Adapter<CredentialAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_setting_row, parent, false);
            return new VH(row);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SavedCredential c = items.get(position);
            holder.icon.setImageResource(R.drawable.ic_lock);
            holder.title.setText(c.getOriginHost() + (c.isCompromised() ? " (Breached)" : ""));
            holder.sub.setVisibility(View.VISIBLE);
            holder.sub.setText(c.getUsername() + " • ••••••••");
            holder.itemView.setOnClickListener(v ->
                    new AlertDialog.Builder(PasswordManagerActivity.this)
                            .setTitle(c.getOriginHost())
                            .setMessage("Username: " + c.getUsername() + "\nPassword: " + c.getPassword())
                            .setPositiveButton("Copy Password", (d, w) -> {
                                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Password", c.getPassword()));
                                Toast.makeText(PasswordManagerActivity.this, "Password copied", Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton("Delete", (d, w) -> AppExecutors.getInstance().diskIO().execute(() -> {
                                repository.delete(c.getId());
                                AppExecutors.getInstance().mainThread().execute(PasswordManagerActivity.this::unlockAndLoad);
                            }))
                            .setNeutralButton("Close", null)
                            .show());
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView title, sub;
            VH(View v) {
                super(v);
                icon = v.findViewById(R.id.img_setting_icon);
                title = v.findViewById(R.id.txt_setting_title);
                sub = v.findViewById(R.id.txt_setting_subtitle);
            }
        }
    }
}
