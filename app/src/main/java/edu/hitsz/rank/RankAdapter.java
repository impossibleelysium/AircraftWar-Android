package edu.hitsz.rank;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import edu.hitsz.R;
import edu.hitsz.dao.PlayerScore;

public class RankAdapter extends BaseAdapter {

    public interface OnDeleteClickListener {
        void onDelete(PlayerScore score);
    }

    private final LayoutInflater inflater;
    private final OnDeleteClickListener deleteListener;
    private final boolean soundEffectsEnabled;
    private final List<PlayerScore> data = new ArrayList<>();
    private final DateTimeFormatter formatter =
            DateTimeFormatter.ofPattern("MM-dd HH:mm");

    public RankAdapter(Context context, boolean soundEffectsEnabled,
                       OnDeleteClickListener listener) {
        this.inflater = LayoutInflater.from(context);
        this.soundEffectsEnabled = soundEffectsEnabled;
        this.deleteListener = listener;
    }

    public void setData(List<PlayerScore> scores) {
        data.clear();

        if (scores != null) {
            data.addAll(scores);
        }

        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return data.size();
    }

    @Override
    public PlayerScore getItem(int position) {
        return data.get(position);
    }

    @Override
    public long getItemId(int position) {
        return data.get(position).getId();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;

        if (convertView == null) {
            convertView = inflater.inflate(
                    R.layout.item_rank, parent, false);

            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        PlayerScore item = getItem(position);

        convertView.setSoundEffectsEnabled(soundEffectsEnabled);
        holder.delete.setSoundEffectsEnabled(soundEffectsEnabled);

        holder.rank.setText(String.valueOf(item.getRank()));
        String account = item.getAccountName();
        holder.name.setText(account.isEmpty() ? item.getPlayerName()
                : holder.name.getContext().getString(R.string.rank_player_with_account,
                        item.getPlayerName(), account));
        holder.score.setText(String.valueOf(item.getScore()));
        holder.time.setText(
                item.getRecordTime() == null
                        ? ""
                        : item.getRecordTime().format(formatter)
        );

        int rank = item.getRank();
        convertView.setBackgroundResource(rank == 1
                ? R.drawable.bg_rank_first : R.drawable.game_settings_secondary);
        int rankColor = 0xFFFFD875;
        if (rank == 2) {
            rankColor = 0xFFC4E4FF;
        } else if (rank == 3) {
            rankColor = 0xFFF4AC75;
        }
        holder.rank.setTextColor(rankColor);

        holder.delete.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDelete(item);
            }
        });

        return convertView;
    }

    private static class ViewHolder {
        final TextView rank;
        final TextView name;
        final TextView score;
        final TextView time;
        final ImageButton delete;

        ViewHolder(View view) {
            rank = view.findViewById(R.id.tv_rank);
            name = view.findViewById(R.id.tv_name);
            score = view.findViewById(R.id.tv_score);
            time = view.findViewById(R.id.tv_time);
            delete = view.findViewById(R.id.btn_delete);
        }
    }
}
