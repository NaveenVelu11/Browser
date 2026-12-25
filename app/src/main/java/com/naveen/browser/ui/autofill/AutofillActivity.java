package com.naveen.browser.ui.autofill;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.data.repository.AutofillRepository;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.AutofillProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Encrypted Autofill Manager for Emails, Phone numbers, Addresses, and Payment Cards.
 */
public class AutofillActivity extends AppCompatActivity {

    private AutofillRepository repository;
    private final List<AutofillProfile> items = new ArrayList<>();
    private ProfileAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repository = new AutofillRepository(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(this);
        title.setText("Autofill Profiles");
        title.setTextSize(20);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);

        Button btnAdd = new Button(this);
        btnAdd.setText("+ Add Profile");
        btnAdd.setOnClickListener(v -> showAddDialog());
        header.addView(btnAdd);
        root.addView(header);

        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProfileAdapter();
        rv.setAdapter(adapter);
        root.addView(rv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        loadProfiles();
    }

    private void loadProfiles() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<AutofillProfile> list = repository.getAll();
            AppExecutors.getInstance().mainThread().execute(() -> {
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
            });
        });
    }

    private void showAddDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        Spinner spType = new Spinner(this);
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Contact / Email / Phone", "Address", "Payment Card"}));
        layout.addView(spType);

        EditText eName = new EditText(this); eName.setHint("Full Name / Cardholder"); layout.addView(eName);
        EditText eEmail = new EditText(this); eEmail.setHint("Email"); layout.addView(eEmail);
        EditText ePhone = new EditText(this); ePhone.setHint("Phone"); layout.addView(ePhone);
        EditText eAddr = new EditText(this); eAddr.setHint("Street Address / City / Postal"); layout.addView(eAddr);
        EditText eCard = new EditText(this); eCard.setHint("Card Number (optional)"); layout.addView(eCard);
        EditText eExp = new EditText(this); eExp.setHint("Expiry MM/YY (optional)"); layout.addView(eExp);

        new AlertDialog.Builder(this)
                .setTitle("Add Autofill Profile")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    int idx = spType.getSelectedItemPosition();
                    String type = idx == 2 ? AutofillProfile.TYPE_CARD
                            : idx == 1 ? AutofillProfile.TYPE_ADDRESS : AutofillProfile.TYPE_CONTACT;
                    AutofillProfile profile = new AutofillProfile(
                            UUID.randomUUID().toString(), type,
                            eName.getText().toString().trim(),
                            eName.getText().toString().trim(),
                            eEmail.getText().toString().trim(),
                            ePhone.getText().toString().trim(),
                            eAddr.getText().toString().trim(),
                            "", "", "",
                            eCard.getText().toString().trim(),
                            eExp.getText().toString().trim()
                    );
                    AppExecutors.getInstance().diskIO().execute(() -> {
                        repository.save(profile);
                        AppExecutors.getInstance().mainThread().execute(this::loadProfiles);
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            int p = (int) (14 * parent.getResources().getDisplayMetrics().density);
            row.setPadding(p, p, p, p);
            TextView tv1 = new TextView(parent.getContext()); tv1.setTextSize(15);
            TextView tv2 = new TextView(parent.getContext()); tv2.setTextSize(13);
            row.addView(tv1); row.addView(tv2);
            return new VH(row, tv1, tv2);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            AutofillProfile p = items.get(position);
            holder.t1.setText("[" + p.getType().toUpperCase() + "] " + p.getFullName());
            String detail = !p.getEmail().isEmpty() ? p.getEmail() + " " + p.getPhone() : p.getAddressLine();
            if (!p.getCardNumber().isEmpty()) {
                String num = p.getCardNumber();
                detail = "Card ending •••• " + (num.length() >= 4 ? num.substring(num.length() - 4) : num);
            }
            holder.t2.setText(detail.trim());
            holder.itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(AutofillActivity.this)
                        .setTitle("Delete Profile?")
                        .setPositiveButton("Delete", (d, w) -> AppExecutors.getInstance().diskIO().execute(() -> {
                            repository.delete(p.getId());
                            AppExecutors.getInstance().mainThread().execute(AutofillActivity.this::loadProfiles);
                        }))
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView t1, t2;
            VH(View v, TextView t1, TextView t2) { super(v); this.t1 = t1; this.t2 = t2; }
        }
    }
}
