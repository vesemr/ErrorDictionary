package com.example.errordictionary;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ErrorAdapter extends RecyclerView.Adapter<ErrorAdapter.ErrorViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(ErrorItem item);
    }

    private final List<ErrorItem> fullList;
    private final List<ErrorItem> filteredList;
    private Set<String> favoriteCodes;
    private final OnItemClickListener listener;
    private final Locale trLocale = new Locale("tr", "TR");

    public ErrorAdapter(List<ErrorItem> items, Set<String> favoriteCodes, OnItemClickListener listener) {
        this.fullList = new ArrayList<>(items);
        this.filteredList = new ArrayList<>(items);
        this.favoriteCodes = new HashSet<>(favoriteCodes);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ErrorViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_error, parent, false);
        return new ErrorViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ErrorViewHolder holder, int position) {
        ErrorItem item = filteredList.get(position);
        holder.tvCode.setText(item.getCode());
        holder.tvCategory.setText(item.getCategory());
        holder.tvEnSummary.setText(item.getEnDefinition());

        if (favoriteCodes.contains(item.getCode())) {
            holder.tvFavBadge.setVisibility(View.VISIBLE);
        } else {
            holder.tvFavBadge.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return filteredList.size();
    }

    public int filter(String query, String selectedCategory, Set<String> updatedFavorites) {
        this.favoriteCodes = new HashSet<>(updatedFavorites);
        filteredList.clear();

        String qEn = (query == null) ? "" : query.trim().toLowerCase(Locale.ENGLISH);
        String qTr = (query == null) ? "" : query.trim().toLowerCase(trLocale);

        for (ErrorItem item : fullList) {
            boolean matchesCategory;
            if (selectedCategory.equals("ALL")) {
                matchesCategory = true;
            } else if (selectedCategory.equals("FAVORITES")) {
                matchesCategory = favoriteCodes.contains(item.getCode());
            } else {
                matchesCategory = item.getCategory().equalsIgnoreCase(selectedCategory);
            }

            boolean matchesQuery = qEn.isEmpty()
                    || item.getCode().toLowerCase(Locale.ENGLISH).contains(qEn)
                    || item.getEnDefinition().toLowerCase(Locale.ENGLISH).contains(qEn)
                    || item.getCategory().toLowerCase(Locale.ENGLISH).contains(qEn)
                    || item.getTrRootCause().toLowerCase(trLocale).contains(qTr)
                    || item.getTrSolution().toLowerCase(trLocale).contains(qTr);

            if (matchesCategory && matchesQuery) {
                filteredList.add(item);
            }
        }
        notifyDataSetChanged();
        return filteredList.size();
    }

    static class ErrorViewHolder extends RecyclerView.ViewHolder {
        TextView tvCode, tvCategory, tvFavBadge, tvEnSummary;

        ErrorViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCode = itemView.findViewById(R.id.tvErrorCode);
            tvCategory = itemView.findViewById(R.id.tvErrorCategory);
            tvFavBadge = itemView.findViewById(R.id.tvFavBadge);
            tvEnSummary = itemView.findViewById(R.id.tvErrorEnSummary);
        }
    }
}