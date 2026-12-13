package com.time.assettracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// UserDetailsServiceAutoConfiguration is excluded: we authenticate with our own JWT filter + User table
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AssetTrackerApplication {
    public static void main(String[] args) {
        SpringApplication.run(AssetTrackerApplication.class, args);
    }
}
