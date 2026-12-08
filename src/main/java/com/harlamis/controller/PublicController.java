package com.harlamis.controller;

import com.harlamis.aop.ReportDemo;
import com.harlamis.aop.ReportDemoFacade;
import com.harlamis.service.SlowReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Публічна частина API: доступна без токена завдяки правилу permitAll у SecurityConfig.
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicController {
    private final ReportDemo reportDemo;
    private final ReportDemoFacade reportDemoFacade;
    private final SlowReportService slowReportService;

    @GetMapping("/ping")
    public String ping() {
        return "pong (no auth required)";
    }

    @GetMapping("/report")
    public String report() {
        return reportDemo.build();
    }

    @GetMapping("/report2")
    public ResponseEntity<String> report2() {
        reportDemoFacade.print();
        return ResponseEntity.ok("Report generated");
    }

    @GetMapping("/report-async")
    public ResponseEntity<String> reportAsync() throws InterruptedException {
        slowReportService.generate(1);
        return ResponseEntity.ok("Report generated");
    }
}
