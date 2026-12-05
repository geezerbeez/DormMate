package com.itismob.s02.group9.mco.dormmate;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Dropdown rows for Photon search suggestions. The suggestions are filtered by the service, not by
 * Android, so the Filter here does nothing - it just lets AutoCompleteTextView show whatever we set.
 */
public class PlaceSuggestAdapter extends BaseAdapter implements Filterable {

    private final List<PhotonApi.Place> items = new ArrayList<>();

    public void setItems(List<PhotonApi.Place> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public void clear() {
        items.clear();
        notifyDataSetChanged();
    }

    @Override public int getCount() { return items.size(); }

    @Override public PhotonApi.Place getItem(int position) { return items.get(position); }

    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView != null ? convertView
                : LayoutInflater.from(parent.getContext()).inflate(R.layout.item_place_suggestion, parent, false);
        PhotonApi.Place s = items.get(position);
        ((TextView) row.findViewById(R.id.suggestMainTv)).setText(s.mainText);
        TextView secondary = row.findViewById(R.id.suggestSecondaryTv);
        secondary.setText(s.secondaryText);
        secondary.setVisibility(s.secondaryText == null || s.secondaryText.isEmpty() ? View.GONE : View.VISIBLE);
        return row;
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults r = new FilterResults();
                r.values = items;
                r.count = items.size();
                return r;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                notifyDataSetChanged();
            }

            @Override
            public CharSequence convertResultToString(Object resultValue) {
                return resultValue instanceof PhotonApi.Place
                        ? ((PhotonApi.Place) resultValue).fullText() : "";
            }
        };
    }
}
