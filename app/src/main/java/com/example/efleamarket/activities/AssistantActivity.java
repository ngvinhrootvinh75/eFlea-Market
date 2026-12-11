package com.example.efleamarket.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.R;
import com.example.efleamarket.adapters.AssistantAdapter;
import com.example.efleamarket.models.AssistantMessage;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.utils.AssistantClient;
import com.google.android.material.chip.Chip;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class AssistantActivity extends AppCompatActivity {

    private static final int HISTORY_LIMIT = 10;
    private static final String WELCOME = "Xin chào! Mình là Trợ lý eFlea. Mình có thể giúp bạn tìm đồ đang bán, tư vấn giá hợp lý, xem tình trạng tin đăng của bạn và hướng dẫn giao dịch an toàn. Bạn cần gì nào?";
    private static final String[] SUGGESTIONS = {
            "Tìm laptop dưới 10 triệu",
            "iPhone 12 cũ bán bao nhiêu là hợp lý?",
            "Tin đăng của tôi đang thế nào?",
            "Làm sao giao dịch an toàn?"
    };

    private final List<AssistantMessage> messages = new ArrayList<>();
    private final DecimalFormat priceFmt = new DecimalFormat("#,### đ");

    private AssistantAdapter adapter;
    private RecyclerView rvMessages;
    private EditText etMessage;
    private ImageButton btnSend;
    private View suggestionBar;
    private boolean waiting;
    private int session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.assistant);

        rvMessages = findViewById(R.id.rvMessages);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        suggestionBar = findViewById(R.id.suggestionBar);

        adapter = new AssistantAdapter(messages, this::openProduct);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        rvMessages.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnClear).setOnClickListener(v -> resetChat());
        btnSend.setOnClickListener(v -> send(etMessage.getText().toString()));

        buildSuggestions();
        resetChat();
    }

    private void buildSuggestions() {
        LinearLayout container = findViewById(R.id.suggestionContainer);
        container.removeAllViews();
        for (String s : SUGGESTIONS) {
            Chip chip = new Chip(this);
            chip.setText(s);
            chip.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#F2F2F2")));
            chip.setChipStrokeColor(ColorStateList.valueOf(Color.parseColor("#DDDDDD")));
            chip.setChipStrokeWidth(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 1, getResources().getDisplayMetrics()));
            chip.setTextColor(Color.parseColor("#333333"));
            chip.setOnClickListener(v -> send(s));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd((int) (8 * getResources().getDisplayMetrics().density));
            container.addView(chip, lp);
        }
    }

    private void resetChat() {
        session++;
        messages.clear();
        messages.add(new AssistantMessage(AssistantMessage.BOT, WELCOME, null));
        adapter.notifyDataSetChanged();
        suggestionBar.setVisibility(View.VISIBLE);
        setWaiting(false);
    }

    private void send(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty() || waiting) return;

        etMessage.setText("");
        suggestionBar.setVisibility(View.GONE);
        messages.add(new AssistantMessage(AssistantMessage.USER, text, null));
        JSONArray history = buildHistory();
        messages.add(new AssistantMessage(AssistantMessage.TYPING, "", null));
        refresh();
        setWaiting(true);

        final int current = session;
        AssistantClient.ask(history, new AssistantClient.Callback() {
            @Override
            public void onSuccess(String reply, List<Product> products) {
                if (current != session || isFinishing() || isDestroyed()) return;
                removeTyping();
                messages.add(new AssistantMessage(AssistantMessage.BOT, reply, products));
                refresh();
                setWaiting(false);
            }

            @Override
            public void onError(String message) {
                if (current != session || isFinishing() || isDestroyed()) return;
                removeTyping();
                messages.add(new AssistantMessage(AssistantMessage.BOT, "⚠️ " + message, null));
                refresh();
                setWaiting(false);
            }
        });
    }

    private JSONArray buildHistory() {
        List<AssistantMessage> list = new ArrayList<>();
        for (AssistantMessage m : messages) {
            if (m.getType() != AssistantMessage.TYPING) list.add(m);
        }
        int from = Math.max(0, list.size() - HISTORY_LIMIT);
        JSONArray arr = new JSONArray();
        for (int i = from; i < list.size(); i++) {
            AssistantMessage m = list.get(i);
            try {
                JSONObject o = new JSONObject();
                o.put("role", m.getType() == AssistantMessage.USER ? "user" : "model");
                o.put("text", withProducts(m));
                arr.put(o);
            } catch (Exception ignored) {
            }
        }
        return arr;
    }

    private String withProducts(AssistantMessage m) {
        if (m.getProducts().isEmpty()) return m.getText();
        StringBuilder sb = new StringBuilder(m.getText()).append("\n(Sản phẩm đã gợi ý: ");
        int i = 1;
        for (Product p : m.getProducts()) {
            if (i > 1) sb.append("; ");
            sb.append(i++).append(". ").append(p.getTitle()).append(" - ").append(priceFmt.format(p.getPrice()));
        }
        return sb.append(")").toString();
    }

    private void removeTyping() {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i).getType() == AssistantMessage.TYPING) messages.remove(i);
        }
    }

    private void refresh() {
        adapter.notifyDataSetChanged();
        rvMessages.scrollToPosition(adapter.getItemCount() - 1);
    }

    private void setWaiting(boolean value) {
        waiting = value;
        btnSend.setEnabled(!value);
        btnSend.setAlpha(value ? 0.4f : 1f);
    }

    private void openProduct(Product p) {
        if (p.getId() == null || p.getId().isEmpty()) return;
        Intent intent = new Intent(this, ProductDetailActivity.class);
        intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, p.getId());
        startActivity(intent);
    }
}