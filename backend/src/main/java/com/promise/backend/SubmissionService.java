package com.promise.backend;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class SubmissionService {
    public record Share(long id, String caption) { }

    private final JdbcClient jdbc;
    private final DropSchedule dropSchedule;

    public SubmissionService(JdbcClient jdbc, DropSchedule dropSchedule) {
        this.jdbc = jdbc;
        this.dropSchedule = dropSchedule;
    }

    public void save(long discordUserId, String caption) {
        jdbc.sql("INSERT INTO shares (discord_user_id, caption) VALUES (:userId, :caption)")
                .param("userId", discordUserId)
                .param("caption", caption)
                .update();
    }

    public List<Share> findInCurrentDrop(long discordUserId) {
        return findInCurrentDrop(discordUserId, "", Integer.MAX_VALUE);
    }

    public List<Share> findInCurrentDrop(long discordUserId, String search, int limit) {
        DropSchedule.DropWindow drop = dropSchedule.windowAt(Instant.now());
        return jdbc.sql("""
                SELECT id, caption FROM shares
                WHERE discord_user_id = :userId
                  AND created_at >= :dropStart
                  AND created_at < :dropEnd
                  AND strpos(lower(caption), lower(:search)) > 0
                ORDER BY created_at DESC, id DESC
                LIMIT :limit
                """)
                .param("userId", discordUserId)
                .param("dropStart", drop.start())
                .param("dropEnd", drop.end())
                .param("search", search)
                .param("limit", limit)
                .query(Share.class)
                .list();
    }

    public Optional<String> deleteFromCurrentDrop(long discordUserId, long shareId) {
        DropSchedule.DropWindow drop = dropSchedule.windowAt(Instant.now());
        return jdbc.sql("""
                DELETE FROM shares
                WHERE id = :id
                  AND discord_user_id = :userId
                  AND created_at >= :dropStart
                  AND created_at < :dropEnd
                RETURNING caption
                """)
                .param("id", shareId)
                .param("userId", discordUserId)
                .param("dropStart", drop.start())
                .param("dropEnd", drop.end())
                .query(String.class)
                .optional();
    }
}