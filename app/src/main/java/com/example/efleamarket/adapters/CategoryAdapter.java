package com.example.efleamarket.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.R;
import com.example.efleamarket.models.Category;

import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CatViewHolder> {

    public interface OnCategorySelectListener {
        void onSelect(Category category);
    }

    private final Context mContext;
    private final List<Category> mList;
    private final OnCategorySelectListener mListener;

    public CategoryAdapter(Context context, List<Category> list, OnCategorySelectListener listener) {
        this.mContext = context;
        this.mList = list;
        this.mListener = listener;
    }

    @NonNull
    @Override
    public CatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(mContext).inflate(R.layout.item_category, parent, false);
        return new CatViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull CatViewHolder holder, int position) {
        Category item = mList.get(position);
        holder.tvName.setText(item.getName());

        // Icon theo từng danh mục
        holder.ivIcon.setImageResource(iconFor(item.getId()));

        holder.itemView.setOnClickListener(v -> {
            if (mListener != null) {
                mListener.onSelect(item);
            }
        });
    }

    /** Chọn icon theo id danh mục trên Firestore. Danh mục mới chưa có icon thì dùng giỏ hàng. */
    private static int iconFor(String categoryId) {
        if (categoryId == null) return R.drawable.ic_shopping_cart;
        switch (categoryId) {
            case "dien-thoai":  return R.drawable.ic_cat_phone;
            case "laptop":      return R.drawable.ic_cat_laptop;
            case "do-dien-tu":  return R.drawable.ic_cat_electronics;
            case "do-gia-dung": return R.drawable.ic_cat_appliance;
            case "noi-that":    return R.drawable.ic_cat_furniture;
            case "thoi-trang":  return R.drawable.ic_cat_fashion;
            case "sach":        return R.drawable.ic_cat_book;
            case "xe-dap":      return R.drawable.ic_cat_bike;
            case "khac":        return R.drawable.ic_cat_other;
            default:            return R.drawable.ic_shopping_cart;
        }
    }

    @Override
    public int getItemCount() {
        return mList != null ? mList.size() : 0;
    }

    // Đổi thành public static class để tránh cảnh báo visibility
    public static class CatViewHolder extends RecyclerView.ViewHolder {
        public final ImageView ivIcon;
        public final TextView tvName;

        public CatViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivCategoryIcon);
            tvName = itemView.findViewById(R.id.tvCategoryName);
        }
    }
}