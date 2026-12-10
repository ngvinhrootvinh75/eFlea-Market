package com.example.efleamarket.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.efleamarket.R;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.utils.CloudinaryHelper;
import com.google.android.material.button.MaterialButton;

import java.text.DecimalFormat;
import java.util.List;

public class AdminProductAdapter extends RecyclerView.Adapter<AdminProductAdapter.VH> {

    public interface Listener {
        void onApprove(Product product);
        void onHide(Product product);
        void onOpenDetail(Product product);
    }

    private final List<Product> items;
    private final Listener listener;
    private final DecimalFormat priceFmt = new DecimalFormat("#,### đ");

    public AdminProductAdapter(List<Product> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_product, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Product p = items.get(position);
        h.tvTitle.setText(p.getTitle() != null ? p.getTitle() : "Sản phẩm");
        h.tvPrice.setText(priceFmt.format(p.getPrice()));
        h.tvSeller.setText("Người bán: " + (p.getSellerName() != null ? p.getSellerName() : "Ẩn danh"));

        String st = p.getStatus() != null ? p.getStatus() : Product.STATUS_SELLING;
        h.tvStatus.setText(statusLabel(st));
        h.tvStatus.setTextColor(statusColor(st));

        String reason = p.getAiReason();
        if (reason != null && !reason.trim().isEmpty()) {
            h.tvAiReason.setText("🤖 " + reason);
            h.tvAiReason.setVisibility(View.VISIBLE);
        } else {
            h.tvAiReason.setVisibility(View.GONE);
        }

        String cover = p.getCoverImage();
        if (cover != null && !cover.isEmpty()) {
            Glide.with(h.itemView).load(CloudinaryHelper.thumbnail(cover, 200))
                    .placeholder(R.drawable.ic_shopping_cart).error(R.drawable.ic_shopping_cart).into(h.ivThumb);
        } else {
            h.ivThumb.setImageResource(R.drawable.ic_shopping_cart);
        }

        h.btnApprove.setVisibility(Product.STATUS_SELLING.equals(st) || Product.STATUS_SOLD.equals(st)
                ? View.GONE : View.VISIBLE);
        h.btnHide.setVisibility(Product.STATUS_HIDDEN.equals(st) || Product.STATUS_SOLD.equals(st)
                ? View.GONE : View.VISIBLE);

        h.btnApprove.setOnClickListener(v -> listener.onApprove(p));
        h.btnHide.setOnClickListener(v -> listener.onHide(p));
        h.itemView.setOnClickListener(v -> listener.onOpenDetail(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String statusLabel(String st) {
        switch (st) {
            case Product.STATUS_PENDING: return "Chờ duyệt";
            case Product.STATUS_SELLING: return "Đang bán";
            case Product.STATUS_HIDDEN: return "Đã ẩn";
            case Product.STATUS_SOLD: return "Đã bán";
            default: return st;
        }
    }

    private static int statusColor(String st) {
        switch (st) {
            case Product.STATUS_PENDING: return Color.parseColor("#D97706");
            case Product.STATUS_SELLING: return Color.parseColor("#0F766E");
            case Product.STATUS_HIDDEN: return Color.parseColor("#DC2626");
            default: return Color.parseColor("#6B7280");
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivThumb;
        final TextView tvTitle, tvPrice, tvSeller, tvStatus, tvAiReason;
        final MaterialButton btnApprove, btnHide;

        VH(@NonNull View v) {
            super(v);
            ivThumb = v.findViewById(R.id.ivProductThumb);
            tvTitle = v.findViewById(R.id.tvProductTitle);
            tvPrice = v.findViewById(R.id.tvProductPrice);
            tvSeller = v.findViewById(R.id.tvProductSeller);
            tvStatus = v.findViewById(R.id.tvProductStatus);
            tvAiReason = v.findViewById(R.id.tvAiReason);
            btnApprove = v.findViewById(R.id.btnApproveProduct);
            btnHide = v.findViewById(R.id.btnHideProduct);
        }
    }
}