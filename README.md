# XeroLink — XeroSMP

Minecraft-to-Discord account linking plugin for Paper 26.2. The Discord bot runs inside the plugin; no separate bot hosting is required.

## Discord setup
1. Create an application at https://discord.com/developers/applications.
2. Open **Bot**, create the bot user, and copy its token. Keep it private.
3. Under **OAuth2 → URL Generator**, select `bot` and `applications.commands`.
4. Grant **View Channels** and **Send Messages**, then invite the bot using the generated URL.
5. Enable Developer Mode in Discord and copy the server ID and commands channel ID.

## Install
1. Download the `XeroLink-plugin` artifact from a successful GitHub Actions build.
2. Put `XeroLink-1.0.0.jar` in the server's `plugins` folder and start once.
3. Stop the server and edit `plugins/XeroLink/config.yml`.
4. Set `discord.bot-token`, `discord.guild-id`, and `discord.commands-channel-id`.
5. Restart the server. The bot registers `/link` and `/unlink`.

Never post your bot token in chat, screenshots, or GitHub. Keep it only in the server's local config file.

## Commands
Minecraft: `/link`, `/linked`, `/unlink`.
Discord (in the configured channel): `/link code:<code>`, `/unlink`.

Codes expire after five minutes by default, are one-use, and each Minecraft UUID and Discord user ID can only be linked once. Links are stored in `plugins/XeroLink/links.db`.


Build workflow is configured to run automatically whenever changes are pushed to the `main` branch.
