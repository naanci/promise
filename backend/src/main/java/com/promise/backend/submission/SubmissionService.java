package com.promise.backend.submission;

import com.promise.backend.photo.PhotoProcessor;
import com.promise.backend.photo.PhotoStorage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class SubmissionService {
    private static final Logger log = LoggerFactory.getLogger(SubmissionService.class);

    public record Share(long id, String caption, String photoKey) {}

    private final JdbcClient jdbc;
    private final DropSchedule dropSchedule;
    private final PhotoStorage photoStorage;

    public SubmissionService(JdbcClient jdbc, DropSchedule dropSchedule, PhotoStorage photoStorage) {
        this.jdbc = jdbc;
        this.dropSchedule = dropSchedule;
        this.photoStorage = photoStorage;
    }

    public void save(long discordUserId, String caption, byte[] upload) {
        String photoKey = photoStorage.store(PhotoProcessor.toDisplayJpeg(upload));
        try {
            jdbc.sql("INSERT INTO shares (discord_user_id, caption, photo_key) VALUES (:userId, :caption, :photoKey)")
                    .param("userId", discordUserId)
                    .param("caption", caption)
                    .param("photoKey", photoKey)
                    .update();
        } catch (RuntimeException e) {
            deletePhoto(photoKey);
            throw e;
        }
    }

    public List<Share> findInCurrentDrop(long discordUserId) {
        return findInCurrentDrop(discordUserId, "", Integer.MAX_VALUE);
    }

    public List<Share> findInCurrentDrop(long discordUserId, String search, int limit) {
        DropSchedule.DropWindow drop = dropSchedule.windowAt(Instant.now());
        return jdbc.sql("""
                SELECT id, caption, photo_key FROM shares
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
        Optional<Share> removed = jdbc.sql("""
                DELETE FROM shares
                WHERE id = :id
                  AND discord_user_id = :userId
                  AND created_at >= :dropStart
                  AND created_at < :dropEnd
                RETURNING id, caption, photo_key
                """)
                .param("id", shareId)
                .param("userId", discordUserId)
                .param("dropStart", drop.start())
                .param("dropEnd", drop.end())
                .query(Share.class)
                .optional();
        removed.map(Share::photoKey).ifPresent(this::deletePhoto);
        return removed.map(Share::caption);
    }

    private void deletePhoto(String photoKey) {
        try {
            photoStorage.delete(photoKey);
        } catch (RuntimeException e) {
            log.warn("Could not delete photo {} from storage", photoKey, e);
        }
    }
}
