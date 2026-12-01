package com.shreyas.aichatbot.model;

public class Student {

    private String name;
    private String course;
    private String goal;
    private int age;
    private String favoriteLanguage;

    public Student(String name, String course, String goal, int age,String favoriteLanguage) {
        this.name = name;
        this.course = course;
        this.goal = goal;
        this.age = age;
        this.favoriteLanguage=favoriteLanguage;
    }

    public String getName() {
        return name;
    }

    public String getCourse() {
        return course;
    }

    public String getGoal() {
        return goal;
    }

    public int getAge() {
        return age;
    }
    public String getFavoriteLanguage(){
        return favoriteLanguage;
    }
}