package com.harlamis.config;

import com.harlamis.quartz.SlowJob;
import org.quartz.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QuartzConfig {
    @Bean
    public JobDetail slowJobDetail() {
        return JobBuilder.newJob(SlowJob.class)
                .withIdentity("slowJob")
                .storeDurably()
                .build();
    }

    //    @Bean
    //    public Trigger slowJobTrigger() {
    //        return TriggerBuilder.newTrigger()
    //                .forJob(slowJobDetail())
    //                .withIdentity("slowJobTrigger")
    //                //                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
    //                //                        .withIntervalInSeconds(2)
    //                //                        .repeatForever())
    //                .withSchedule(
    //                        CronScheduleBuilder.cronSchedule("0/2 * * * *
    // ?").withMisfireHandlingInstructionDoNothing())
    //                .build();
    //    }
}
