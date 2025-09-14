package com.example.personalexpensetracker.Model;

public class Data {
    private String title;
    private int amount;
    private String type;
    private String date;
    private String location;
    private String id;
    private String mDate;

    // Required empty constructor for Firebase
    public Data() {}

    // Full constructor
    public Data(int amount, String type, String date, String id, String location, String title, String mDate) {
        this.amount = amount;
        this.type = type;
        this.date = date;
        this.id = id;
        this.location = location;
        this.title = title;
        this.mDate = mDate;
    }

    // Getters and setters for all fields
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMDate() { return mDate; }
    public void setMDate(String mDate) { this.mDate = mDate; }
}