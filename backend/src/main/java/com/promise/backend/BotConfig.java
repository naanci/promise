package com.promise.backend;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BotConfig {
    @Bean
    public JDA jda(@Value("${DISCORD_TOKEN}") String token, PingListener pingListener, ShareListener shareListener) {
        return JDABuilder.createLight(token)
                .addEventListeners(pingListener, shareListener)
                .build();
    }
}