package com.harlamis.aop;

import lombok.extern.java.Log;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ReportDemo {
    @LogExecutionTime
    public String build() {
        return "Report";
    }

    public void print() {
        log.info(build());
    }
}
