package com.aforo.metering;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.util.TimeZone;
import java.time.ZoneId;

@SpringBootApplication
public class MeteringApplication {

    public static void main(String[] args) {
        // Ensure a valid IANA time zone ID is used (Postgres rejects Asia/Calcutta)
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Kolkata")));
        SpringApplication.run(MeteringApplication.class, args);
    }

}
