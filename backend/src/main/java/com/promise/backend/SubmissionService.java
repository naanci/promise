package com.promise.backend;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class SubmissionService {
    private final JdbcClient jdbc;

    public SubmissionService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void save(long discordUserId, String caption) {
        jdbc.sql("INSERT INTO shares (discord_user_id, caption) VALUES (:userId, :caption)")
                .param("userId", discordUserId)
                .param("caption", caption)
                .update();
    }
}