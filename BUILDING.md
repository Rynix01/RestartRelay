# RestartRelay • developer copy

Release archives include both plugins, the GPL license, setup guides and the matching source tree.

## Build

Use Python 3.12 and JDK 25 on PATH. Supply Velocity 4.3.1 and the libraries directory of a clean 1.21.11 Paper-compatible server. From this folder run

    python build.py path/to/velocity.jar path/to/libraries

Output goes to dist. Java sources target release 21. Run Velocity with Java 25. Check doSwitch, sendKeepAlive, DialogShowPacket.nbt and forwarding settings whenever updating Velocity.

## Optional test

Use a disposable copy. Requires Node.js and free loopback ports 35671 and 35672. Never use production paths. The harness runs an offline loopback test network, restarts the backend and places a block. Never expose these ports.

    npm install --prefix qa minecraft-protocol@1.68.0
    python qa/setup.py path/to/velocity.jar path/to/backend.jar

Supply the test installation's own eula.txt in qa/b after reviewing the Minecraft EULA. Then run from this folder

    python qa/test.py

The harness expects English startup logs. Check qa/bot.log, qa/b.log and qa/v.log. A protocol client cannot check visual rendering. Do not distribute test directories, logs or secrets.

## Architecture

Velocity authenticates a short-lived player-specific hold request using the forwarding key. The backend remembers the open view, echoes the signed payload as acknowledgement and persists one JSON record per UUID on quit. The proxy only accepts outstanding acknowledgements from a backend connection. It moves the player into the configuration phase, sends a dialog and keepalives, and batches return requests after release. The backend consumes the snapshot on join. Read docs for the limits of container and menu recovery.
