package com.example.efleamarket.adapters;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.efleamarket.R;
import com.example.efleamarket.models.AssistantMessage;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.utils.CloudinaryHelper;

import java.text.DecimalFormat;
import java.util.List;

public class AssistantAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnProductClick {
        void onClick(Product product);
    }

    private final List<AssistantMessage> items;
    private final OnProductClick listener;
    private final DecimalFormat priceFmt = new DecimalFormat("#,### đ");

    public AssistantAdapter(List<AssistantMessage> items, OnProductClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == AssistantMessage.USER) {
            return new UserVH(inf.inflate(R.layout.item_message_sent, parent, false));
        }
        return new BotVH(inf.inflate(R.layout.item_assistant_bot, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        AssistantMessage m = items.get(position);

        if (holder instanceof UserVH) {
            UserVH h = (UserVH) holder;
            h.tvText.setText(m.getText());
            h.tvTime.setVisibility(View.GONE);
            h.cardMedia.setVisibility(View.GONE);
            return;
        }

        BotVH h = (BotVH) holder;
        boolean typing = m.getType() == AssistantMessage.TYPING;
        h.tvText.setText(typing ? "Đang suy nghĩ…" : m.getText());
        h.tvText.setTypeface(null, typing ? Typeface.ITALIC : Typeface.NORMAL);
        h.tvText.setAlpha(typing ? 0.6f : 1f);

        h.productContainer.removeAllViews();
        List<Product> products = m.getProducts();
        h.productScroll.setVisibility(products.isEmpty() ? View.GONE : View.VISIBLE);
        LayoutInflater inf = LayoutInflater.from(h.itemView.getContext());
        for (Product p : products) {
            View card = inf.inflate(R.layout.item_assistant_product, h.productContainer, false);
            ImageView iv = card.findViewById(R.id.ivImage);
            ((TextView) card.findViewById(R.id.tvTitle)).setText(p.getTitle());
            ((TextView) card.findViewById(R.id.tvPrice)).setText(priceFmt.format(p.getPrice()));
            TextView tvLocation = card.findViewById(R.id.tvLocation);
            String loc = p.getLocation();
            tvLocation.setText(loc != null ? loc : "");
            tvLocation.setVisibility(loc == null || loc.isEmpty() ? View.GONE : View.VISIBLE);

            String cover = p.getCoverImage();
            if (cover != null && !cover.isEmpty()) {
                Glide.with(card).load(CloudinaryHelper.thumbnail(cover, 300))
                        .placeholder(R.drawable.ic_shopping_cart).error(R.drawable.ic_shopping_cart).into(iv);
            } else {
                iv.setImageResource(R.drawable.ic_shopping_cart);
            }
            card.setOnClickListener(v -> listener.onClick(p));
            h.productContainer.addView(card);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class UserVH extends RecyclerView.ViewHolder {
        final TextView tvText, tvTime;
        final View cardMedia;

        UserVH(@NonNull View v) {
            super(v);
            tvText = v.findViewById(R.id.tvText);
            tvTime = v.findViewById(R.id.tvTime);
            cardMedia = v.findViewById(R.id.cardMedia);
        }
    }

    static class BotVH extends RecyclerView.ViewHolder {
        final TextView tvText;
        final View productScroll;
        final LinearLayout productContainer;

        BotVH(@NonNull View v) {
            super(v);
            tvText = v.findViewById(R.id.tvText);
            productScroll = v.findViewById(R.id.productScroll);
            productContainer = v.findViewById(R.id.productContainer);
        }
    }
}