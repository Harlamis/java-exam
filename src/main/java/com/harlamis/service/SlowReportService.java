package com.harlamis.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Service;

@Service
@EnableAsync
@Slf4j
public class SlowReportService {
    @Async("reportExecutor")
    public void generate(int n) throws InterruptedException {
        log.info("generate report: {} started", n);
        Thread.sleep(5000);
        log.info("generate report: {} finished", n);
    }
}
