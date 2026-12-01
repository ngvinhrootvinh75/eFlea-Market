package com.example.efleamarket.utils;

public final class BankList {
    private BankList() {}

    public static final String[][] BANKS = {
            {"970436", "Vietcombank"},
            {"970415", "VietinBank"},
            {"970418", "BIDV"},
            {"970405", "Agribank"},
            {"970407", "Techcombank"},
            {"970422", "MB Bank"},
            {"970416", "ACB"},
            {"970432", "VPBank"},
            {"970423", "TPBank"},
            {"970403", "Sacombank"},
            {"970441", "VIB"},
            {"970443", "SHB"},
            {"970437", "HDBank"},
            {"970448", "OCB"},
            {"970426", "MSB"},
            {"970440", "SeABank"},
            {"970431", "Eximbank"},
            {"970449", "LPBank"}
    };

    public static String[] names() {
        String[] n = new String[BANKS.length];
        for (int i = 0; i < BANKS.length; i++) n[i] = BANKS[i][1];
        return n;
    }

    public static String binOf(String name) {
        for (String[] b : BANKS) if (b[1].equalsIgnoreCase(name == null ? "" : name.trim())) return b[0];
        return null;
    }
}