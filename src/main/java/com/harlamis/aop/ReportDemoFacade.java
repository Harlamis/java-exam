package com.harlamis.aop;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
public class ReportDemoFacade {
    private final ReportDemo reportDemo;

    public void print() {
        reportDemo.build();
    }
}
