package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.dto.CalculatorRequest;
import com.shreyas.aichatbot.dto.CalculatorResponse;
import com.shreyas.aichatbot.service.CalculatorService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/calculator")
public class CalculatorController {

    private final CalculatorService calculatorService;

    public CalculatorController(CalculatorService calculatorService) {
        this.calculatorService = calculatorService;
    }

    @PostMapping("/add")
    public CalculatorResponse add(@RequestBody CalculatorRequest request) {

        int result = calculatorService.add(
                request.getNum1(),
                request.getNum2()
        );

        return new CalculatorResponse(result);
    }

    @PostMapping("/multiply")
    public CalculatorResponse multiply(@RequestBody CalculatorRequest request) {

        int result = calculatorService.multiply(
                request.getNum1(),
                request.getNum2()
        );

        return new CalculatorResponse(result);
    }
}