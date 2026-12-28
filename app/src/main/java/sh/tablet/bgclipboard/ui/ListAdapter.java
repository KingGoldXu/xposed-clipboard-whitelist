package sh.tablet.bgclipboard.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;

import sh.tablet.bgclipboard.R;
import sh.tablet.bgclipboard.util.DataUtils;

public class ListAdapter extends RecyclerView.Adapter<ListAdapter.ViewHolder> {

    public interface OnEmptyStateChangedListener {
        void onEmptyStateChanged(boolean empty);
    }

    private final ArrayList<String> data;
    private final OnEmptyStateChangedListener emptyListener;

    public ListAdapter(ArrayList<String> data, OnEmptyStateChangedListener emptyListener) {
        this.data = data;
        this.emptyListener = emptyListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        View view = inflater.inflate(R.layout.item_layout, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        holder.textViewItem.setText(data.get(position));
        holder.buttonDelete.setOnClickListener(view -> {
            data.remove(position);
            DataUtils.saveData(data);
            notifyItemRemoved(position);
            notifyItemRangeChanged(position, data.size());
            if (emptyListener != null) {
                emptyListener.onEmptyStateChanged(data.isEmpty());
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public TextView textViewItem;
        public MaterialButton buttonDelete;

        public ViewHolder(View itemView) {
            super(itemView);
            textViewItem = itemView.findViewById(R.id.textViewItem);
            buttonDelete = itemView.findViewById(R.id.buttonDelete);
        }
    }
}
