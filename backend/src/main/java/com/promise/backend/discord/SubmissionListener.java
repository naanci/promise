package com.promise.backend.discord;

import com.promise.backend.photo.PhotoProcessor;
import com.promise.backend.photo.PhotoStorage;
import com.promise.backend.submission.SubmissionService;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.guild.GuildReadyEvent;
import net.dv8tion.jda.api.events.interaction.command.CommandAutoCompleteInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.Command;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.utils.FileProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// handles discord: declare every slash command and its handlers
@Component
public class SubmissionListener extends ListenerAdapter {
    private static final Logger log = LoggerFactory.getLogger(SubmissionListener.class);

    private static final String SHARE = "share";
    private static final String PHOTO = "photo";
    private static final String CAPTION = "caption";
    private static final String UNSHARE = "unshare";
    private static final String ITEM = "item";
    private static final String PREVIEW = "preview";

    private static final int MAX_CAPTION_LENGTH = 100;
    private static final int MAX_UPLOAD_BYTES = 20 * 1024 * 1024; // discord limit without nitro

    private final SubmissionService submissionService;
    private final PhotoStorage photoStorage;
    private final ExecutorService photoExecutor = Executors.newSingleThreadExecutor();

    public SubmissionListener(SubmissionService submissionService, PhotoStorage photoStorage) {
        this.submissionService = submissionService;
        this.photoStorage = photoStorage;
    }

    @PreDestroy
    void finishPendingPhotos() {
        photoExecutor.shutdown();
    }

    @Override
    public void onGuildReady(GuildReadyEvent event) {
        event.getGuild()
                .updateCommands()
                .addCommands(
                        Commands.slash(SHARE, "Save a photo for the next drop")
                                .addOptions(
                                        new OptionData(OptionType.ATTACHMENT, PHOTO, "Which photo?", true),
                                        new OptionData(OptionType.STRING, CAPTION, "What are you sharing?", true)
                                                .setMaxLength(MAX_CAPTION_LENGTH)),
                        Commands.slash(UNSHARE, "Remove something you shared for the next drop")
                                .addOptions(new OptionData(OptionType.STRING, ITEM, "Which share?", true)
                                        .setAutoComplete(true)),
                        Commands.slash(PREVIEW, "See everything you've shared for the next drop"))
                .queue();
        log.info("Bot is ready in {}", event.getGuild().getName());
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case SHARE -> handleShare(event);
            case UNSHARE -> handleUnshare(event);
            case PREVIEW -> handlePreview(event);
            default -> {}
        }
    }

    @Override
    public void onCommandAutoCompleteInteraction(CommandAutoCompleteInteractionEvent event) {
        if (!event.getName().equals(UNSHARE)) {
            return;
        }

        List<Command.Choice> choices;
        try {
            choices = submissionService
                    .findInCurrentDrop(
                            event.getUser().getIdLong(),
                            event.getFocusedOption().getValue(),
                            OptionData.MAX_CHOICES)
                    .stream()
                    .map(share -> new Command.Choice(toLabel(share.caption()), String.valueOf(share.id())))
                    .toList();
        } catch (Exception e) {
            log.error("Failed to list submissions for user {}", event.getUser().getId(), e);
            choices = List.of();
        }
        event.replyChoices(choices).queue();
    }

    private void handleShare(SlashCommandInteractionEvent event) {
        String caption = event.getOption(CAPTION).getAsString();
        Message.Attachment photo = event.getOption(PHOTO).getAsAttachment();

        if (photo.getSize() > MAX_UPLOAD_BYTES) {
            event.reply("That photo is too big, please keep it under 20 MB.")
                    .setEphemeral(true)
                    .queue();
            return;
        }

        event.deferReply(true).queue();
        new FileProxy(photo.getUrl())
                .download()
                .thenAcceptAsync(
                        download -> submissionService.save(event.getUser().getIdLong(), caption, readAll(download)),
                        photoExecutor)
                .whenComplete((saved, error) -> event.getHook()
                        .editOriginal(shareReply(event, caption, error))
                        .queue());
    }

    private static String shareReply(SlashCommandInteractionEvent event, String caption, Throwable error) {
        if (error == null) {
            return "Saved for the next drop: " + caption;
        }
        if (error.getCause() instanceof PhotoProcessor.UnsupportedPhotoException unsupported) {
            return unsupported.getMessage();
        }
        log.error("Failed to save submission for user {}", event.getUser().getId(), error);
        return "Submission did not save, please try again.";
    }

    private static byte[] readAll(InputStream download) {
        try (download) {
            return download.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void handleUnshare(SlashCommandInteractionEvent event) {
        event.deferReply(true).queue();
        Optional<String> removed;
        try {
            long shareId = Long.parseLong(event.getOption(ITEM).getAsString());
            removed = submissionService.deleteFromCurrentDrop(event.getUser().getIdLong(), shareId);
        } catch (NumberFormatException e) {
            event.getHook()
                    .editOriginal("Please pick one of the suggested shares.")
                    .queue();
            return;
        } catch (Exception e) {
            log.error("Failed to remove submission for user {}", event.getUser().getId(), e);
            event.getHook()
                    .editOriginal("Submission was not removed, please try again.")
                    .queue();
            return;
        }

        String message = removed.map(caption -> "Removed from the next drop: " + caption)
                .orElse("Couldn't find that share in the current drop.");
        event.getHook().editOriginal(message).queue();
    }

    private void handlePreview(SlashCommandInteractionEvent event) {
        List<MessageEmbed> cards;
        try {
            cards = submissionService.findInCurrentDrop(event.getUser().getIdLong()).stream()
                    .map(this::toCard)
                    .toList();
        } catch (Exception e) {
            log.error(
                    "Failed to preview submissions for user {}", event.getUser().getId(), e);
            event.reply("Could not load your shares, please try again.")
                    .setEphemeral(true)
                    .queue();
            return;
        }

        if (cards.isEmpty()) {
            event.reply("You haven't shared anything for the next drop yet.")
                    .setEphemeral(true)
                    .queue();
            return;
        }

        int perMessage = Message.MAX_EMBED_COUNT;
        event.reply("Your shares for the next drop (" + cards.size() + "):")
                .addEmbeds(cards.subList(0, Math.min(perMessage, cards.size())))
                .setEphemeral(true)
                .queue();
        for (int from = perMessage; from < cards.size(); from += perMessage) {
            event.getHook()
                    .sendMessageEmbeds(cards.subList(from, Math.min(from + perMessage, cards.size())))
                    .setEphemeral(true)
                    .queue();
        }
    }

    private MessageEmbed toCard(SubmissionService.Share share) {
        EmbedBuilder card = new EmbedBuilder().setDescription(share.caption());
        if (share.photoKey() != null) {
            card.setImage(photoStorage.temporaryUrl(share.photoKey()));
        }
        return card.build();
    }

    private static String toLabel(String caption) {
        int max = Command.Choice.MAX_NAME_LENGTH;
        return caption.length() <= max ? caption : caption.substring(0, max - 3) + "...";
    }
}
