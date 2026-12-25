package com.naveen.browser.ui.autofill;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.R;
import com.naveen.browser.data.repository.AutofillRepository;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.AutofillProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Encrypted Autofill Manager using unified subpage toolbar and BrowserSettingRow items.
 */
public class AutofillActivity extends AppCompatActivity {

    private AutofillRepository repository;
    private final List<AutofillProfile> items = new ArrayList<>();
    private ProfileAdapter adapter;
    private View emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list_screen);

        repository = new AutofillRepository(this);

        ImageButton btnBack = findViewById(R.id.btn_toolbar_back);
        TextView txtTitle = findViewById(R.id.txt_toolbar_title);
        ImageButton btnAction = findViewById(R.id.btn_toolbar_action);
        RecyclerView rv = findViewById(R.id.recycler_list);
        emptyView = findViewById(R.id.view_empty);

        if (txtTitle != null) txtTitle.setText("Autofill Profiles");
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        if (btnAction != null) {
            btnAction.setVisibility(View.VISIBLE);
            btnAction.setImageResource(R.drawable.ic_add);
            btnAction.setContentDescription("Add Profile");
            btnAction.setOnClickListener(v -> showAddDialog());
        }
        if (emptyView != null) {
            TextView t = emptyView.findViewById(R.id.txt_empty_title);
            TextView s = emptyView.findViewById(R.id.txt_empty_subtitle);
            if (t != null) t.setText("No autofill profiles");
            if (s != null) s.setText("Tap + to add contact, address, or card details.");
        }

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProfileAdapter();
        rv.setAdapter(adapter);
        loadProfiles();
    }

    private void loadProfiles() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<AutofillProfile> list = repository.getAll();
            AppExecutors.getInstance().mainThread().execute(() -> {
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
                if (emptyView != null) emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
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
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_setting_row, parent, false);
            return new VH(row);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            AutofillProfile p = items.get(position);
            holder.icon.setImageResource(R.drawable.ic_settings);
            holder.title.setText(p.getFullName().isEmpty() ? p.getType() : p.getFullName());
            String detail = !p.getEmail().isEmpty() ? p.getEmail() + " " + p.getPhone() : p.getAddressLine();
            if (!p.getCardNumber().isEmpty()) {
                String num = p.getCardNumber();
                detail = "Card ending •••• " + (num.length() >= 4 ? num.substring(num.length() - 4) : num);
            }
            holder.sub.setVisibility(View.VISIBLE);
            holder.sub.setText(detail.trim());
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
