package com.example.efleamarket.utils;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ModerationClient {

    private static final String BASE_URL = "https://eflea-server.vercel.app";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    public static void moderate(String productId) {
        send(productId, false);
    }

    public static void recheck(String productId) {
        send(productId, true);
    }

    private static void send(String productId, boolean recheck) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || productId == null) return;
        user.getIdToken(false).addOnSuccessListener(result -> {
            String token = result.getToken();
            if (token == null) return;
            EXECUTOR.execute(() -> post(productId, recheck, token));
        });
    }

    private static void post(String productId, boolean recheck, String token) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(BASE_URL + "/api/ai-moderate").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(130000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            JSONObject body = new JSONObject();
            body.put("productId", productId);
            if (recheck) body.put("recheck", true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            conn.getResponseCode();
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}