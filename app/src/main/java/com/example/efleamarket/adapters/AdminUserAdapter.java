package com.example.efleamarket.adapters;

import android.content.res.ColorStateList;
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
import com.example.efleamarket.models.AdminUser;
import com.example.efleamarket.utils.CloudinaryHelper;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.Locale;

public class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.VH> {

    public interface Listener {
        void onToggleLock(AdminUser user);
        void onOpenProfile(AdminUser user);
    }

    private final List<AdminUser> items;
    private final Listener listener;

    public AdminUserAdapter(List<AdminUser> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_user, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        AdminUser u = items.get(position);
        String name = (u.getFullName() != null && !u.getFullName().isEmpty()) ? u.getFullName() : "Người dùng";
        h.tvName.setText(u.isAdmin() ? name + " (Admin)" : name);

        String contact = (u.getEmail() != null && !u.getEmail().isEmpty())
                ? u.getEmail()
                : (u.getPhone() != null ? u.getPhone() : "Chưa có liên hệ");
        h.tvContact.setText(contact);

        boolean locked = u.isLocked();
        String rating = u.getRatingCount() > 0
                ? String.format(Locale.getDefault(), "★ %.1f (%d)", u.getRatingAvg(), u.getRatingCount())
                : "Chưa có đánh giá";
        String statusText = locked ? "ĐÃ KHÓA" : "Đang hoạt động";
        h.tvMeta.setText(statusText + " • " + rating);
        h.tvMeta.setTextColor(locked ? Color.parseColor("#DC2626") : Color.parseColor("#0F766E"));

        String avatar = u.getAvatarUrl();
        if (avatar != null && !avatar.isEmpty()) {
            Glide.with(h.itemView).load(CloudinaryHelper.thumbnail(avatar, 150))
                    .placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(h.ivAvatar);
        } else {
            h.ivAvatar.setImageResource(R.drawable.ic_person);
        }

        if (u.isAdmin()) {
            h.btnToggleLock.setVisibility(View.GONE);
        } else {
            h.btnToggleLock.setVisibility(View.VISIBLE);
            h.btnToggleLock.setText(locked ? "Mở khóa" : "Khóa");
            int color = locked ? Color.parseColor("#0F766E") : Color.parseColor("#DC2626");
            h.btnToggleLock.setTextColor(color);
            h.btnToggleLock.setStrokeColor(ColorStateList.valueOf(color));
            h.btnToggleLock.setOnClickListener(v -> listener.onToggleLock(u));
        }
        h.itemView.setOnClickListener(v -> listener.onOpenProfile(u));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivAvatar;
        final TextView tvName, tvContact, tvMeta;
        final MaterialButton btnToggleLock;

        VH(@NonNull View v) {
            super(v);
            ivAvatar = v.findViewById(R.id.ivUserAvatar);
            tvName = v.findViewById(R.id.tvUserName);
            tvContact = v.findViewById(R.id.tvUserContact);
            tvMeta = v.findViewById(R.id.tvUserMeta);
            btnToggleLock = v.findViewById(R.id.btnToggleLock);
        }
    }
}