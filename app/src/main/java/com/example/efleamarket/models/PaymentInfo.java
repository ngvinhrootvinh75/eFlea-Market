package com.example.efleamarket.models;

import android.net.Uri;

import com.google.firebase.firestore.Exclude;

import java.util.HashMap;
import java.util.Map;

public class PaymentInfo {
    private String bankBin, bankName, accountNo, accountName, content;
    private double amount;

    public PaymentInfo() {}

    public PaymentInfo(String bankBin, String bankName, String accountNo, String accountName,
                       double amount, String content) {
        this.bankBin = bankBin;
        this.bankName = bankName;
        this.accountNo = accountNo;
        this.accountName = accountName;
        this.amount = amount;
        this.content = content;
    }

    @Exclude public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("bankBin", bankBin);
        m.put("bankName", bankName);
        m.put("accountNo", accountNo);
        m.put("accountName", accountName);
        m.put("amount", amount);
        m.put("content", content);
        return m;
    }

    @Exclude public String qrUrl() {
        return "https://img.vietqr.io/image/" + bankBin + "-" + accountNo + "-compact2.png"
                + "?amount=" + (long) amount
                + "&addInfo=" + Uri.encode(content == null ? "" : content)
                + "&accountName=" + Uri.encode(accountName == null ? "" : accountName);
    }

    public String getBankBin() { return bankBin; }
    public void setBankBin(String v) { bankBin = v; }
    public String getBankName() { return bankName; }
    public void setBankName(String v) { bankName = v; }
    public String getAccountNo() { return accountNo; }
    public void setAccountNo(String v) { accountNo = v; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String v) { accountName = v; }
    public String getContent() { return content; }
    public void setContent(String v) { content = v; }
    public double getAmount() { return amount; }
    public void setAmount(double v) { amount = v; }
}