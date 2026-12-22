package com.promise.backend;

import net.dv8tion.jda.api.events.guild.GuildReadyEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

//handles discord: will declare every slash command and handlers
@Component
public class SubmissionListener extends ListenerAdapter {
    private static final Logger log = LoggerFactory.getLogger(SubmissionListener.class);

    // command and option names, used both when declaring and when handling
    private static final String SHARE = "share";
    private static final String CAPTION = "caption";

    private static final int MAX_CAPTION_LENGTH = 500;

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
                                    .setMaxLength(MAX_CAPTION_LENGTH)))
                .queue();
        log.info("Bot is ready in {}", event.getGuild().getName());
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case SHARE -> handleShare(event);
            default -> { }
        }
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
}
