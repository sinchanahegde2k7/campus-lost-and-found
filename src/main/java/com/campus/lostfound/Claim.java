package com.campus.lostfound;

import java.io.Serializable;

/**
 * Represents a verification claim submitted by a user on a Found item.
 */
public class Claim implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private int itemId;
    private String itemName;
    private int claimantId;
    private String claimantName;
    private String claimantEmail;
    private String question;
    private String expectedAnswer;
    private String answerGiven;
    private String status;    // PENDING, APPROVED, REJECTED
    private String createdAt;

    public Claim(int id, int itemId, String itemName, int claimantId,
                 String claimantName, String claimantEmail, String question,
                 String expectedAnswer, String answerGiven, String status, String createdAt) {
        this.id = id;
        this.itemId = itemId;
        this.itemName = itemName;
        this.claimantId = claimantId;
        this.claimantName = claimantName;
        this.claimantEmail = claimantEmail;
        this.question = question;
        this.expectedAnswer = expectedAnswer;
        this.answerGiven = answerGiven;
        this.status = status;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getItemId() { return itemId; }
    public String getItemName() { return itemName; }
    public int getClaimantId() { return claimantId; }
    public String getClaimantName() { return claimantName; }
    public String getClaimantEmail() { return claimantEmail; }
    public String getQuestion() { return question; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public String getAnswerGiven() { return answerGiven; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }

    public void setStatus(String status) { this.status = status; }
}
