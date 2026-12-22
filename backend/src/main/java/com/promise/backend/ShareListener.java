package com.promise.backend;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.springframework.stereotype.Component;

@Component
public class ShareListener extends ListenerAdapter {
    // handles discord
    private final ShareService shareService;

    public ShareListener(ShareService shareService) {
        this.shareService = shareService;
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("share")) {
            return;
        }

        String caption = event.getOption("caption").getAsString();
        shareService.save(event.getUser().getIdLong(), caption);

        // only the person who typed the command sees this
        event.reply("Saved for the next drop: " + caption).setEphemeral(true).queue();
    }
}