package com.example.efleamarket.utils;

import android.os.Handler;
import android.os.Looper;

import com.example.efleamarket.models.Product;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AssistantClient {

    public interface Callback {
        void onSuccess(String reply, List<Product> products);
        void onError(String message);
    }

    private static final String BASE_URL = "https://eflea-server.vercel.app";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());

    public static void ask(JSONArray messages, Callback cb) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            cb.onError("Bạn cần đăng nhập để dùng trợ lý");
            return;
        }
        user.getIdToken(false)
                .addOnSuccessListener(result -> executor.execute(() -> post(messages, result.getToken(), cb)))
                .addOnFailureListener(e -> cb.onError("Không xác thực được tài khoản, thử lại sau"));
    }

    private static void post(JSONArray messages, String token, Callback cb) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(BASE_URL + "/api/ai-chat").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(100000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + token);

            JSONObject body = new JSONObject();
            body.put("messages", messages);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            String raw = read(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            JSONObject json = raw.isEmpty() ? new JSONObject() : new JSONObject(raw);

            if (code != 200) {
                String msg = json.optString("error", "Trợ lý đang bận, thử lại sau");
                main.post(() -> cb.onError(msg));
                return;
            }

            String reply = json.optString("reply", "");
            List<Product> products = new ArrayList<>();
            JSONArray arr = json.optJSONArray("products");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Product p = new Product();
                    p.setId(o.optString("id"));
                    p.setTitle(o.optString("title"));
                    p.setPrice(o.optDouble("price", 0));
                    p.setLocation(o.optString("location"));
                    p.setCondition(o.optString("condition"));
                    String image = o.optString("image", "");
                    if (!image.isEmpty()) p.getImages().add(image);
                    products.add(p);
                }
            }
            main.post(() -> cb.onSuccess(reply, products));
        } catch (Exception e) {
            main.post(() -> cb.onError("Không kết nối được trợ lý, kiểm tra mạng rồi thử lại"));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String read(InputStream is) throws Exception {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
}