package sh.tablet.bgclipboard;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Arrays;

import io.github.libxposed.service.XposedService;
import sh.tablet.bgclipboard.ui.ListAdapter;
import sh.tablet.bgclipboard.util.DataUtils;

public class MainActivity extends AppCompatActivity implements App.ServiceStateListener {
    private ListAdapter adapter;
    private ArrayList<String> data;
    private TextView emptyView;
    private TextView emptyViewHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        emptyView = findViewById(R.id.emptyView);
        emptyViewHint = findViewById(R.id.emptyViewHint);

        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        data = loadInitialData();
        adapter = new ListAdapter(data, this::updateEmptyState);
        recyclerView.setAdapter(adapter);
        updateEmptyState(data.isEmpty());

        ExtendedFloatingActionButton fabAdd = findViewById(R.id.fabAdd);
        fabAdd.setOnClickListener(view -> showAddItemDialog());
    }

    private ArrayList<String> loadInitialData() {
        ArrayList<String> loaded = DataUtils.loadData();
        if (loaded == null || loaded.isEmpty()) {
            loaded = new ArrayList<>(Arrays.asList("com.fooview.android.fooview", "com.baidu.input_oppo"));
            DataUtils.saveData(loaded);
        }
        return loaded;
    }

    private void updateEmptyState(boolean empty) {
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        emptyViewHint.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onStart() {
        super.onStart();
        App.addServiceStateListener(this);
        onServiceStateChanged(App.getService());
    }

    @Override
    protected void onStop() {
        App.removeServiceStateListener(this);
        super.onStop();
    }

    @Override
    public void onServiceStateChanged(XposedService service) {
        if (service == null) {
            return;
        }
        ArrayList<String> loaded = DataUtils.loadData();
        if (loaded == null || loaded.isEmpty()) {
            return;
        }
        runOnUiThread(() -> {
            data.clear();
            data.addAll(loaded);
            adapter.notifyDataSetChanged();
            updateEmptyState(data.isEmpty());
        });
    }

    private void showAddItemDialog() {
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);

        TextInputLayout textInputLayout = new TextInputLayout(this);
        textInputLayout.setHint(getString(R.string.package_hint));
        TextInputEditText input = new TextInputEditText(textInputLayout.getContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        textInputLayout.addView(input);

        FrameLayout container = new FrameLayout(this);
        container.setPadding(padding, padding / 2, padding, 0);
        container.addView(textInputLayout);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.add_package)
                .setView(container)
                .setPositiveButton(R.string.ok, (dialog, which) -> {
                    String newItem = input.getText() == null ? "" : input.getText().toString().trim();
                    if (!newItem.isEmpty()) {
                        data.add(newItem);
                        DataUtils.saveData(data);
                        adapter.notifyItemInserted(data.size() - 1);
                        updateEmptyState(data.isEmpty());
                    }
                })
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.cancel())
                .show();
    }
}
