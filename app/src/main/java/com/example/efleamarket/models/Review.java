package com.example.efleamarket.models;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.Date;

public class Review {
    @DocumentId private String id;
    private String transactionId, productId, productTitle;
    private String reviewerId, revieweeId, comment, reply;
    private int rating;
    private Date repliedAt;
    @ServerTimestamp private Date createdAt;

    public Review() {}

    @Exclude public String getStars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) sb.append(i <= rating ? "★" : "☆");
        return sb.toString();
    }

    @Exclude public boolean hasComment() {
        return comment != null && !comment.trim().isEmpty();
    }

    @Exclude public boolean hasReply() {
        return reply != null && !reply.trim().isEmpty();
    }

    public String getId() { return id; }
    public void setId(String v) { id = v; }
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String v) { transactionId = v; }
    public String getProductId() { return productId; }
    public void setProductId(String v) { productId = v; }
    public String getProductTitle() { return productTitle; }
    public void setProductTitle(String v) { productTitle = v; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String v) { reviewerId = v; }
    public String getRevieweeId() { return revieweeId; }
    public void setRevieweeId(String v) { revieweeId = v; }
    public String getComment() { return comment; }
    public void setComment(String v) { comment = v; }
    public String getReply() { return reply; }
    public void setReply(String v) { reply = v; }
    public int getRating() { return rating; }
    public void setRating(int v) { rating = v; }
    public Date getRepliedAt() { return repliedAt; }
    public void setRepliedAt(Date v) { repliedAt = v; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date v) { createdAt = v; }
}