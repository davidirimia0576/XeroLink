package dev.xerosmp.xerolink;

import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public final class DiscordLinkListener extends ListenerAdapter {
    private final XeroLinkPlugin plugin;
    private final String guildId;
    private final String channelId;

    public DiscordLinkListener(XeroLinkPlugin plugin, String guildId, String channelId) {
        this.plugin = plugin;
        this.guildId = guildId;
        this.channelId = channelId;
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (event.getGuild() == null || !guildId.equals(event.getGuild().getId())) {
            event.reply("Use this command in the XeroSMP Discord server.").setEphemeral(true).queue();
            return;
        }
        if (event.getChannelType() != ChannelType.TEXT || !channelId.equals(event.getChannel().getId())) {
            event.reply("Please use this command in the configured #commands channel.").setEphemeral(true).queue();
            return;
        }
        switch (event.getName()) {
            case "link" -> {
                var option = event.getOption("code");
                if (option == null) {
                    event.reply("Enter your code.").setEphemeral(true).queue();
                    return;
                }
                plugin.completeLink(option.getAsString().trim(), event.getUser().getId(), event);
            }
            case "unlink" -> plugin.unlinkDiscord(event.getUser().getId(), event);
            default -> event.reply("Unknown command.").setEphemeral(true).queue();
        }
    }
}
