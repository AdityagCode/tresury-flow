package com.treasuryflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class TreasuryFlowApplication {

    private static final String APPLICATION_TIME_ZONE = "UTC";

    public static void main(String[] args) {
        // All timestamps are created and stored in UTC, whatever the server's local zone is.
        TimeZone.setDefault(TimeZone.getTimeZone(APPLICATION_TIME_ZONE));
        SpringApplication.run(TreasuryFlowApplication.class, args);
    }
}
