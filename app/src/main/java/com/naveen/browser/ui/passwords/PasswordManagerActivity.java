package com.naveen.browser.ui.passwords;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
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

import com.naveen.browser.data.repository.PasswordRepository;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.SavedCredential;
import com.naveen.browser.security.PasswordGenerator;
import com.naveen.browser.utils.PreferenceManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Encrypted Password Manager with Biometric unlock, secure password generator,
 * and k-anonymity breach leak detection.
 */
public class PasswordManagerActivity extends AppCompatActivity {

    private PasswordRepository repository;
    private RecyclerView recyclerView;
    private TextView txtStatus;
    private final List<SavedCredential> items = new ArrayList<>();
    private CredentialAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repository = new PasswordRepository(this);
        PreferenceManager pref = new PreferenceManager(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(this);
        title.setText("Password Manager");
        title.setTextSize(20);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);

        Button btnAdd = new Button(this);
        btnAdd.setText("+ Add");
        btnAdd.setOnClickListener(v -> showAddCredentialDialog());
        header.addView(btnAdd);

        Button btnCheckLeaks = new Button(this);
        btnCheckLeaks.setText("Check Leaks");
        btnCheckLeaks.setOnClickListener(v -> runLeakCheck());
        header.addView(btnCheckLeaks);

        root.addView(header);

        txtStatus = new TextView(this);
        txtStatus.setPadding(pad, 0, pad, pad);
        txtStatus.setText("Locked");
        root.addView(txtStatus);

        recyclerView = new RecyclerView(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CredentialAdapter();
        recyclerView.setAdapter(adapter);
        recyclerView.setVisibility(View.GONE);
        root.addView(recyclerView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        if (pref.isBiometricPasswordsEnabled() && canAuthenticateBiometric()) {
            authenticate();
        } else {
            unlockAndLoad();
        }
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
                txtStatus.setText(items.isEmpty() ? "No saved passwords yet." : items.size() + " saved credentials (AES-256 encrypted)");
            });
        });
    }

    private void showAddCredentialDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        EditText editHost = new EditText(this);
        editHost.setHint("Website (e.g. github.com)");
        layout.addView(editHost);

        EditText editUser = new EditText(this);
        editUser.setHint("Username or Email");
        layout.addView(editUser);

        EditText editPass = new EditText(this);
        editPass.setHint("Password");
        layout.addView(editPass);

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
                        : finalLeaked + " password(s) found in data breaches!", Toast.LENGTH_LONG).show();
            });
        });
    }

    private class CredentialAdapter extends RecyclerView.Adapter<CredentialAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            int p = (int) (14 * parent.getResources().getDisplayMetrics().density);
            row.setPadding(p, p, p, p);
            TextView tv1 = new TextView(parent.getContext());
            tv1.setTextSize(15);
            TextView tv2 = new TextView(parent.getContext());
            tv2.setTextSize(13);
            row.addView(tv1);
            row.addView(tv2);
            return new VH(row, tv1, tv2);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SavedCredential c = items.get(position);
            String warn = c.isCompromised() ? " [BREACHED]" : "";
            holder.title.setText(c.getOriginHost() + warn);
            holder.sub.setText(c.getUsername() + " • ••••••••");
            holder.itemView.setOnClickListener(v -> {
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
                        .show();
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView title, sub;
            VH(View itemView, TextView title, TextView sub) {
                super(itemView);
                this.title = title;
                this.sub = sub;
            }
        }
    }
}
