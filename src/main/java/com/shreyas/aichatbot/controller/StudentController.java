package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.model.Student;
import com.shreyas.aichatbot.model.Book;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StudentController {

    @GetMapping("/student")
    public Student student() {

        return new Student(
                "Shreyas",
                "B.Tech CSE",
                "AI Software Engineer",
                22,
                "java"
        );
    }
    @GetMapping("/book")
    public Book book() {
        return new Book(
                "ram",
                "abc",
                80.00
        );
    }
    @GetMapping("/hello/{name}")
    public String hello(@PathVariable String name) {

        return "Hello " + name;
    }
}