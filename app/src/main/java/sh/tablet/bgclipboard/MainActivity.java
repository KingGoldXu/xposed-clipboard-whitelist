package sh.tablet.bgclipboard;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Arrays;

import io.github.libxposed.service.XposedService;
import sh.tablet.bgclipboard.ui.ListAdapter;
import sh.tablet.bgclipboard.util.DataUtils;

public class MainActivity extends AppCompatActivity implements App.ServiceStateListener {
    private ListAdapter adapter;
    private ArrayList<String> data;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setTitle(R.string.app_name); // 设置标题

        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        data = loadInitialData();
        adapter = new ListAdapter(data);
        recyclerView.setAdapter(adapter);

        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);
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
        });
    }

    private void showAddItemDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.add_package);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton(R.string.ok, (dialog, which) -> {
            String newItem = input.getText().toString();
            if (!newItem.isEmpty()) {
                data.add(newItem);
                DataUtils.saveData(data);
                adapter.notifyItemInserted(data.size() - 1);
            }
        });
        builder.setNegativeButton(R.string.cancel, (dialog, which) -> dialog.cancel());

        builder.show();
    }
}
