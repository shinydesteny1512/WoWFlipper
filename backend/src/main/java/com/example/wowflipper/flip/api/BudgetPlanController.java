package com.example.wowflipper.flip.api;

import com.example.wowflipper.flip.application.BudgetPlanService;
import com.example.wowflipper.flip.application.BudgetPlanService.BudgetPlan;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/flips")
@RequiredArgsConstructor
public class BudgetPlanController {
    private final BudgetPlanService budgetPlans;

    @GetMapping("/budget-plan")
    public BudgetPlan budgetPlan(@RequestParam long budgetCopper) {
        return budgetPlans.createPlan(budgetCopper);
    }
}
