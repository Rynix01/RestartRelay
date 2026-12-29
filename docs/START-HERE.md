# RestartRelay 1.0.1 • Rynix

Keep existing players connected to Velocity during a planned game server restart. Run the restart from your usual panel or console. RestartRelay does not run shell commands, restart processes, back up worlds or handle unexpected outages.

## Tested setup

- Java **25** and modern player information forwarding. Use Velocity **4.3.1** for 1.21.11 or **4.4.2-SNAPSHOT build 3** for 26.x. Paper 26.4.1 also passed with the stable **4.4.1**. Check the exact proxy build in staging because the plugin uses internal APIs.
- Paper **1.21.11 build 133**, Folia **1.21.11 build 14**, Canvas **1.21.11 build 794**. Test on staging before use. Standalone Spigot and BungeeCord are unsupported. See the [test report](../QA-1.0.1.md) for scope. Bedrock sessions are unsupported.
- Paper builds for 26.x included 26.1.1 #29, 26.1.2 #74, 26.2 #135, 26.3 #278, 26.4 #71 and 26.4.1 #94. Some are alpha or beta builds. Match the Java Edition client to the backend. The minimum client protocol is 1.21.11. Older clients are skipped. No client mod or separate waiting server required.
- Leave Velocity online throughout maintenance. Use a private backend reachable only through the proxy. Follow https://docs.papermc.io/velocity/security/ and https://docs.papermc.io/velocity/player-information-forwarding/ before installation.

Fresh connections to a backend on hold receive a maintenance notice. Players whose login was already in progress when you ran the command are added to the queue. Only players already on the proxy and successfully moved into the queue can return automatically. If AuthMe is installed, recovery waits up to 120 checks at 20-tick intervals for authentication.

LimboAuth was tested with Velocity 4.3.1 + Paper 1.21.11 (LimboAPI 1.2.0) and Velocity 4.4.1 + Paper 26.4.1 (LimboAPI development build of 23 December 2026). Returning players are not asked for their password again. The LimboAPI builds tested on Velocity 4.4.2-SNAPSHOT did not work.

## Install

1. Shut down your test network. Put RestartRelay-Velocity.jar in the proxy plugins directory and RestartRelay-Paper.jar in the plugins directory of every backend you plan to maintain.
2. Start both. Check the proxy log for “RestartRelay ready” and the backend for a successful enable. Check that both sides already use the same modern forwarding secret. Do not share the key or include it in support messages.
3. Use the proxy console or grant **restartrelay.admin** on the proxy to trusted administrators only. Use /restartrelay if another plugin owns /rr. Omit the slash at the console.
4. Test with a non-staff account. Open an ender chest before starting. Run the following from the proxy console, replacing lobby with the registered backend name.

    rr start lobby
    rr status

The pending count includes queued players, outstanding acknowledgements, protocol transitions and active return requests. Each backend acknowledgement has a 10-second deadline from dispatch. Check pending=0, failed=0, backend=0 and the expected waiting count. Verify the player list on the backend too. If anyone remains or there is a warning, leave the backend running and use **rr cancel lobby** to send waiting players back. Check the plugin version, secret, channel filtering and client protocol. Never stop a server based on a timer alone.

5. Stop the empty backend cleanly. Start it again from your panel. Do not kill the process: player data is written as players move to the proxy, containers are written with the world. A crash in between can leave an item just taken from a chest in both places. If you must kill it, run save-all flush on the backend after everyone is on hold. By default an observed shutdown followed by five successful pings triggers return. A refused connection counts as a shutdown at once, an unanswered ping only after three in a row. A ping does not guarantee that worlds or other plugins are ready. For manual release set ready-pings=0 before starting maintenance. If no outage was observed or you use manual mode, run **rr finish lobby** when ready.
6. Confirm the player is back, the ender chest reopened and **rr status** reports no active maintenance. Cancel and finish both initiate return to the same backend. Only use them when the backend accepts connections.

## Settings

Edit UTF-8 files and restart the affected process before testing. Do not restart Velocity while holding players.

- Proxy • plugins/restartrelay/relay.properties — language=en or tr, editable title and messages, {server} placeholder, timeout-seconds 30–1800 (default 900), preparations-per-second 1–100 (40), returns-per-second 1–100 (10), ready-pings 0–60 (5).
- Backend • plugins/RestartRelay/config.yml — expiry-minutes defaults to 30. Keep this longer than the maximum hold and batch duration. hide-messages suppresses standard join/quit messages. restore-views enables view recovery. Leave secret blank to read the modern forwarding key from config/paper-global.yml.
- allowed-menus defaults to []. Example: [shop, market]. Only allow single-word, read-only menu commands. The plugin associates a command with an inventory opened within 400 ms and executes it again as the player. Subpages and parameters are not restored. Never allow purchases, rewards, toggles or other actions. Test with your own GUI plugin first.
- restore-containers defaults to false. Direct access can bypass protection plugins. Leave it off on claim, lock or permission-based networks. When enabled, recovery checks distance, region, loaded chunk, material and vanilla lock. It cannot tell if the same type of block has been replaced. The player's own ender chest is handled separately.
- The open screen is closed as a player moves to the proxy. Items on the cursor or in a crafting grid go back to the inventory. If it is full they drop as usual.
- On return a player has 180 seconds to finish login windows, resource packs or a code of conduct shown by the backend.
- force-location defaults to false. Enable only if allowed by your spawn and access policies. Normal player data remains managed by the server. No inventory contents are copied.

## Limits and support

Unresponsive backends, refused logins and expired waits may disconnect players. New connections to the maintained server are blocked during the hold. A player who leaves voluntarily may receive their saved view on their next join before expiry. Sessions are stored locally under plugins/RestartRelay/sessions as UUID-named JSON files with time, position and optional view metadata. They are consumed on join and stale files are cleaned on startup. To clear them, stop the backend and remove only the session files. Remove both JARs while stopped to uninstall.

Open an issue at https://github.com/Rynix01/RestartRelay/issues with exact server builds, client version, steps, /rr status and relevant logs. Redact secrets, IPs and player identifiers.
