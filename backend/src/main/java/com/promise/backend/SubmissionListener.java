package com.promise.backend;

import net.dv8tion.jda.api.events.guild.GuildReadyEvent;
import net.dv8tion.jda.api.events.interaction.command.CommandAutoCompleteInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.Command;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

//handles discord: will declare every slash command and handlers
@Component
public class SubmissionListener extends ListenerAdapter {
    private static final Logger log = LoggerFactory.getLogger(SubmissionListener.class);

    private static final String SHARE = "share";
    private static final String CAPTION = "caption";
    private static final String UNSHARE = "unshare";
    private static final String ITEM = "item";

    private static final int MAX_CAPTION_LENGTH = 100;

    private final SubmissionService submissionService;

    public SubmissionListener(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @Override
    public void onGuildReady(GuildReadyEvent event) {
        event.getGuild().updateCommands()
                .addCommands(
                    Commands.slash(SHARE, "Save something for the next drop")
                            .addOptions(new OptionData(OptionType.STRING, CAPTION, "What are you sharing?", true)
                                    .setMaxLength(MAX_CAPTION_LENGTH)),
                    Commands.slash(UNSHARE, "Remove something you shared for the next drop")
                            .addOptions(new OptionData(OptionType.STRING, ITEM, "Which share?", true)
                                    .setAutoComplete(true)))
                .queue();
        log.info("Bot is ready in {}", event.getGuild().getName());
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case SHARE -> handleShare(event);
            case UNSHARE -> handleUnshare(event);
            default -> { }
        }
    }

    @Override
    public void onCommandAutoCompleteInteraction(CommandAutoCompleteInteractionEvent event) {
        if (!event.getName().equals(UNSHARE)) {
            return;
        }

        List<Command.Choice> choices;
        try {
            choices = submissionService.findInCurrentDrop(
                            event.getUser().getIdLong(), event.getFocusedOption().getValue(), OptionData.MAX_CHOICES)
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

        try {
            submissionService.save(event.getUser().getIdLong(), caption);
        } catch (Exception e) {
            log.error("Failed to save submission for user {}", event.getUser().getId(), e);
            event.reply("Submission did not save, please try again.").setEphemeral(true).queue();
            return;
        }

        // ephemeral: only the person who typed the command sees this
        event.reply("Saved for the next drop: " + caption).setEphemeral(true).queue();
    }

    private void handleUnshare(SlashCommandInteractionEvent event) {
        Optional<String> removed;
        try {
            long shareId = Long.parseLong(event.getOption(ITEM).getAsString());
            removed = submissionService.deleteFromCurrentDrop(event.getUser().getIdLong(), shareId);
        } catch (NumberFormatException e) {
            // they typed their own text instead of picking a suggestion
            event.reply("Please pick one of the suggested shares.").setEphemeral(true).queue();
            return;
        } catch (Exception e) {
            log.error("Failed to remove submission for user {}", event.getUser().getId(), e);
            event.reply("Submission was not removed, please try again.").setEphemeral(true).queue();
            return;
        }

        String message = removed.map(caption -> "Removed from the next drop: " + caption)
                .orElse("Couldn't find that share in the current drop.");
        event.reply(message).setEphemeral(true).queue();
    }

    private static String toLabel(String caption) {
        int max = Command.Choice.MAX_NAME_LENGTH;
        return caption.length() <= max ? caption : caption.substring(0, max - 3) + "...";
    }
}
