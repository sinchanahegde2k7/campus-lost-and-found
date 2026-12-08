package com.campus.lostfound;

import java.io.Serializable;

/**
 * Represents a Lost or Found item report on campus.
 * Tracks lifecycle status: LOST -> FOUND -> CLAIMED -> RETURNED.
 */
public class Item implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private int userId;
    private String reporterName;
    private String type;       // LOST or FOUND
    private String name;
    private String category;
    private String description;
    private String location;
    private String date;       // YYYY-MM-DD
    private String imagePath;
    private String status;     // LOST, FOUND, CLAIMED, RETURNED
    private String verificationQuestion;
    private String verificationAnswer;

    public Item(int id, int userId, String reporterName, String type, String name,
                String category, String description, String location, String date,
                String imagePath, String status, String verificationQuestion,
                String verificationAnswer) {
        this.id = id;
        this.userId = userId;
        this.reporterName = reporterName;
        this.type = type;
        this.name = name;
        this.category = category;
        this.description = description;
        this.location = location;
        this.date = date;
        this.imagePath = imagePath;
        this.status = status;
        this.verificationQuestion = verificationQuestion;
        this.verificationAnswer = verificationAnswer;
    }

    public int getId() { return id; }
    public int getUserId() { return userId; }
    public String getReporterName() { return reporterName; }
    public String getType() { return type; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getDate() { return date; }
    public String getImagePath() { return imagePath; }
    public String getStatus() { return status; }
    public String getVerificationQuestion() { return verificationQuestion; }
    public String getVerificationAnswer() { return verificationAnswer; }

    public void setName(String name) { this.name = name; }
    public void setCategory(String category) { this.category = category; }
    public void setDescription(String description) { this.description = description; }
    public void setLocation(String location) { this.location = location; }
    public void setDate(String date) { this.date = date; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public void setStatus(String status) { this.status = status; }
    public void setVerificationQuestion(String q) { this.verificationQuestion = q; }
    public void setVerificationAnswer(String a) { this.verificationAnswer = a; }
}
