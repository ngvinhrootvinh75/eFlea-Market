package com.example.efleamarket.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.R;
import com.example.efleamarket.models.Report;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class AdminReportAdapter extends RecyclerView.Adapter<AdminReportAdapter.VH> {

    public interface Listener {
        void onHandleReport(Report report);
    }

    private final List<Report> items;
    private final Listener listener;
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    public AdminReportAdapter(List<Report> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_report, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Report r = items.get(position);
        String typeLabel = Report.TARGET_USER.equals(r.getTargetType()) ? "[Người dùng] " : "[Sản phẩm] ";
        String title = (r.getTargetTitle() != null && !r.getTargetTitle().isEmpty()) ? r.getTargetTitle() : r.getTargetId();
        h.tvTarget.setText(typeLabel + title);

        String st = r.getStatus() != null ? r.getStatus() : Report.STATUS_PENDING;
        h.tvStatus.setText(statusLabel(st));
        h.tvStatus.setTextColor(statusColor(st));

        h.tvReason.setText("Lý do: " + (r.getReason() != null ? r.getReason() : ""));
        if (r.getNote() != null && !r.getNote().trim().isEmpty()) {
            h.tvNote.setVisibility(View.VISIBLE);
            h.tvNote.setText("Ghi chú: " + r.getNote());
        } else {
            h.tvNote.setVisibility(View.GONE);
        }

        String reporter = r.getReporterName() != null ? r.getReporterName() : "Người dùng";
        String time = r.getCreatedAt() != null ? " • " + dateFmt.format(r.getCreatedAt()) : "";
        h.tvMeta.setText("Báo cáo bởi: " + reporter + time);

        h.btnHandle.setVisibility(Report.STATUS_PENDING.equals(st) ? View.VISIBLE : View.GONE);
        h.btnHandle.setOnClickListener(v -> listener.onHandleReport(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String statusLabel(String st) {
        switch (st) {
            case Report.STATUS_RESOLVED: return "Đã xử lý";
            case Report.STATUS_DISMISSED: return "Đã bỏ qua";
            default: return "Chờ xử lý";
        }
    }

    private static int statusColor(String st) {
        switch (st) {
            case Report.STATUS_RESOLVED: return Color.parseColor("#0F766E");
            case Report.STATUS_DISMISSED: return Color.parseColor("#6B7280");
            default: return Color.parseColor("#D97706");
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvTarget, tvStatus, tvReason, tvNote, tvMeta;
        final MaterialButton btnHandle;

        VH(@NonNull View v) {
            super(v);
            tvTarget = v.findViewById(R.id.tvReportTarget);
            tvStatus = v.findViewById(R.id.tvReportStatus);
            tvReason = v.findViewById(R.id.tvReportReason);
            tvNote = v.findViewById(R.id.tvReportNote);
            tvMeta = v.findViewById(R.id.tvReportMeta);
            btnHandle = v.findViewById(R.id.btnHandleReport);
        }
    }
}