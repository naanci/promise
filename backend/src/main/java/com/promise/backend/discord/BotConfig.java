package com.promise.backend.discord;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BotConfig {
    @Bean
    public JDA jda(@Value("${DISCORD_TOKEN}") String token, SubmissionListener submissionListener) {
        return JDABuilder.createLight(token)
                .addEventListeners(submissionListener)
                .build();
    }
}
