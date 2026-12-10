package com.example.efleamarket.models;

import java.util.ArrayList;
import java.util.List;

public class AssistantMessage {

    public static final int USER = 0;
    public static final int BOT = 1;
    public static final int TYPING = 2;

    private final int type;
    private final String text;
    private final List<Product> products;

    public AssistantMessage(int type, String text, List<Product> products) {
        this.type = type;
        this.text = text;
        this.products = products != null ? products : new ArrayList<>();
    }

    public int getType() { return type; }
    public String getText() { return text; }
    public List<Product> getProducts() { return products; }
}