package com.harlamis.lifecycle;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

@Component
public class LifecycleDemo {
    @InjectRandomInt(min = 0, max = 100)
    public int demo;

    public LifecycleDemo() {
        System.out.println("LifecycleDemo constructor");
        System.out.println("demo = " + demo);
    }

    @PostConstruct
    public void postConstruct() {
        System.out.println("LifecycleDemo postConstruct");
        System.out.println("demo = " + demo);
    }

    @PreDestroy
    public void preDestroy() {
        System.out.println("LifecycleDemo preDestroy");
        System.out.println("demo = " + demo);
    }
}
