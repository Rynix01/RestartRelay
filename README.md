![RestartRelay](cover.png)

# RestartRelay 1.0.1

Keep players on Velocity while you restart a game server. Players wait on the proxy and return to the same backend when it comes back online. Their open Ender chest can reopen automatically. No client mod or dedicated lobby is required.

[Download 1.0.1](https://github.com/Rynix01/RestartRelay/releases/tag/v1.0.1) · [English guide](docs/START-HERE.md) · [Türkçe kurulum](docs/KURULUM.md) · [Build and test](BUILDING.md)

## Compatibility

| Component | Tested version |
| --- | --- |
| Proxy | Velocity 4.3.1 for 1.21.11, 4.4.2-SNAPSHOT build 3 for 26.x (4.4.1 also passed with 26.4.1), modern forwarding |
| Backend | Paper 1.21.11 build 133, Paper 26.1.1 through 26.4.1 (see tested builds), Folia 1.21.11 build 14, or Canvas 1.21.11 build 794 |
| Runtime | Java 25 |
| Client | Java Edition 1.21.11 and 26.1.x through 26.4.1, matching the backend |

The waiting dialog uses Velocity internals. Check compatibility on a test network before upgrading. Standalone Spigot, BungeeCord and Bedrock are unsupported.

## Player view

![Waiting on Velocity during a Survival restart](media/04-restart.png)

[Preparing for maintenance](media/03-prep.png) · [Checking readiness](media/07-check2.png) · [Before maintenance](media/02-before.png) · [After return](media/08-after.png)

## First maintenance window

1. Put RestartRelay-Velocity.jar on the proxy and RestartRelay-Paper.jar on each participating backend. Restart both to load them. Keep the proxy running during maintenance.
2. In the proxy console run `rr start survival` with your own backend name. In game use `/restartrelay` or `/rr` with the proxy permission `restartrelay.admin`.
3. Run `rr status`. Confirm the expected waiting count, zero pending, zero failed and an empty backend. Check the actual player list. If something is wrong, leave the backend online and run `rr cancel survival`.
4. Restart the backend using your panel. Once the shutdown is observed, five successful pings trigger automatic return. For manual control, set `ready-pings=0` before maintenance and run `rr finish survival` once the server is ready.

RestartRelay handles planned maintenance. It does not start server processes or recover from proxy shutdowns. A timeout or refused connection can disconnect players. Menu replay and physical container recovery are opt-in. Review the protection and permission warnings in the guides before enabling them.

## Testing and contributions

Automated protocol clients exercised real server restarts, automatic and manual returns and Ender chest recovery. The final waiting screen was tested with a Java Edition 1.21.11 client on Paper. Third-party menus still need in-game checks. [1.0.1 test report](QA-1.0.1.md) · [1.0.0 report](TEST-RAPORU.md).

To report an issue include exact builds, reproduction steps and redacted logs. Remove keys, addresses and player identifiers. Keep test worlds and configuration secrets out of pull requests.

## License

Copyright 2026 Rynix (Rynix01). Distributed under [GNU GPL version 3 only](LICENSE), SPDX identifier `GPL-3.0-only`. This repository contains the plugin code and documentation. Server software and external dependencies are obtained separately.
