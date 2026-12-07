package dev.xerosmp.xerolink;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.security.SecureRandom;
import java.sql.*;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class XeroLinkPlugin extends JavaPlugin {
 private static final String ALPHABET="ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
 private final SecureRandom random=new SecureRandom();
 private final Map<String,Pending> pending=new ConcurrentHashMap<>();
 private Connection db; private JDA jda; private String guildId,channelId; private int codeLength; private long expiryMs;
 @Override public void onEnable(){
  saveDefaultConfig(); guildId=getConfig().getString("discord.guild-id",""); channelId=getConfig().getString("discord.commands-channel-id","");
  codeLength=Math.max(12,Math.min(32,getConfig().getInt("linking.code-length",18))); expiryMs=Math.max(60,getConfig().getLong("linking.code-expiry-seconds",300))*1000L;
  try { getDataFolder().mkdirs(); db=DriverManager.getConnection("jdbc:sqlite:"+getDataFolder().toPath().resolve("links.db"));
   try(Statement s=db.createStatement()){s.executeUpdate("CREATE TABLE IF NOT EXISTS links (minecraft_uuid TEXT PRIMARY KEY, minecraft_name TEXT NOT NULL, discord_id TEXT NOT NULL UNIQUE, linked_at INTEGER NOT NULL)");}
  } catch(SQLException ex){getLogger().severe("Database startup failed: "+ex.getMessage());getServer().getPluginManager().disablePlugin(this);return;}
  getServer().getScheduler().runTaskTimerAsynchronously(this,()->pending.entrySet().removeIf(e->e.getValue().expiresAt<System.currentTimeMillis()),20L,600L);
  startBot();getLogger().info("XeroLink enabled.");
 }
 private void startBot(){
  String token=getConfig().getString("discord.bot-token","").trim();
  if(token.isEmpty()||token.startsWith("PASTE_")||guildId.isBlank()||guildId.startsWith("PASTE_")||channelId.isBlank()||channelId.startsWith("PASTE_")){getLogger().warning("Discord is not configured. Edit plugins/XeroLink/config.yml and restart.");return;}
  Bukkit.getScheduler().runTaskAsynchronously(this,()->{try{
   jda=JDABuilder.createDefault(token).addEventListeners(new DiscordLinkListener(this,guildId,channelId)).build();jda.awaitReady();var guild=jda.getGuildById(guildId);
   if(guild==null){getLogger().severe("Bot cannot see the configured Discord server. Check its invite and server ID.");return;}
   guild.updateCommands().addCommands(Commands.slash("link","Link your Discord to your XeroSMP Minecraft account.").addOption(OptionType.STRING,"code","One-time code from /link in Minecraft.",true),Commands.slash("unlink","Unlink your XeroSMP account.")).queue(ok->getLogger().info("Discord slash commands registered."),err->getLogger().severe("Discord command registration failed: "+err.getMessage()));
  }catch(Exception ex){getLogger().severe("Discord bot startup failed: "+ex.getMessage());}});
 }
 @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
  if(!(sender instanceof Player p)){sender.sendMessage("This command can only be used in-game.");return true;}
  switch(command.getName().toLowerCase()){case "link"->issueCode(p);case "unlink"->unlinkMinecraft(p);case "linked"->showLinked(p);default->{return false;}}return true;
 }
 private void issueCode(Player p){String code;do{StringBuilder b=new StringBuilder(codeLength);for(int i=0;i<codeLength;i++)b.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));code=b.toString();}while(pending.containsKey(code));
  pending.put(code,new Pending(p.getUniqueId().toString(),p.getName(),System.currentTimeMillis()+expiryMs));
  p.sendMessage(color("&8&m--------------------------------"));p.sendMessage(color("&d&lXeroSMP &7Account Linking"));p.sendMessage(color("&7Your one-time code: &f&l"+code));p.sendMessage(color("&7In Discord #commands, run:"));p.sendMessage(color("&d/link code:"+code));p.sendMessage(color("&7Expires in &f"+(expiryMs/60000)+" minutes&7. Do not share it."));p.sendMessage(color("&8&m--------------------------------"));
 }
 private synchronized void unlinkMinecraft(Player p){try(PreparedStatement ps=db.prepareStatement("DELETE FROM links WHERE minecraft_uuid=?")){ps.setString(1,p.getUniqueId().toString());p.sendMessage(color(ps.executeUpdate()>0?"&aAccounts unlinked.":"&eYour account was not linked."));}catch(SQLException ex){getLogger().warning("Minecraft unlink failed: "+ex.getMessage());p.sendMessage(color("&cCould not unlink. Contact staff."));}}
 private synchronized void showLinked(Player p){try(PreparedStatement ps=db.prepareStatement("SELECT discord_id FROM links WHERE minecraft_uuid=?")){ps.setString(1,p.getUniqueId().toString());try(ResultSet rs=ps.executeQuery()){p.sendMessage(color(rs.next()?"&aLinked to Discord ID: &f"+rs.getString(1):"&eNot linked. Use &f/link&e."));}}catch(SQLException ex){p.sendMessage(color("&cCould not check link status."));}}
 void completeLink(String code,String discordId,net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent event){
  Pending link=pending.remove(code);if(link==null||link.expiresAt<System.currentTimeMillis()){event.reply("Invalid, expired, or already-used code. Run `/link` in Minecraft for a new one.").setEphemeral(true).queue();return;}
  synchronized(this){try{db.setAutoCommit(false);try(PreparedStatement check=db.prepareStatement("SELECT 1 FROM links WHERE minecraft_uuid=? OR discord_id=?")){check.setString(1,link.uuid);check.setString(2,discordId);try(ResultSet rs=check.executeQuery()){if(rs.next()){db.rollback();event.reply("This Minecraft or Discord account is already linked. Use `/unlink` first.").setEphemeral(true).queue();return;}}}
   try(PreparedStatement ps=db.prepareStatement("INSERT INTO links VALUES (?, ?, ?, ?)")){ps.setString(1,link.uuid);ps.setString(2,link.playerName);ps.setString(3,discordId);ps.setLong(4,System.currentTimeMillis());ps.executeUpdate();}
   db.commit();event.reply("Successfully linked Minecraft account **"+link.playerName+"** to your Discord account.").setEphemeral(true).queue();Player online=Bukkit.getPlayer(UUID.fromString(link.uuid));if(online!=null)Bukkit.getScheduler().runTask(this,()->online.sendMessage(color("&aYour Minecraft account is now linked to Discord!")));
  }catch(SQLException ex){try{db.rollback();}catch(SQLException ignored){}getLogger().severe("Link transaction failed: "+ex.getMessage());event.reply("Server error saving the link. Please contact staff.").setEphemeral(true).queue();}finally{try{db.setAutoCommit(true);}catch(SQLException ignored){}}}
 }
 synchronized void unlinkDiscord(String discordId,net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent event){try(PreparedStatement ps=db.prepareStatement("DELETE FROM links WHERE discord_id=?")){ps.setString(1,discordId);event.reply(ps.executeUpdate()>0?"Your accounts have been unlinked.":"Your Discord account was not linked.").setEphemeral(true).queue();}catch(SQLException ex){event.reply("Could not unlink due to a server error.").setEphemeral(true).queue();}}
 private String color(String s){return ChatColor.translateAlternateColorCodes('&',s);}
 @Override public void onDisable(){if(jda!=null)jda.shutdown();if(db!=null)try{db.close();}catch(SQLException ex){getLogger().warning(ex.getMessage());}}
 private record Pending(String uuid,String playerName,long expiresAt){}
}
