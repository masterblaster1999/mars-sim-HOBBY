package com.mars_sim.core.terminal;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mars_sim.core.person.Commander;

/**
 * Backward-compatible profile persistence used by legacy JavaFX commander UI.
 */
public final class CommanderProfile {

    private static final Path PROFILE_PATH = Path.of(
            System.getProperty("user.home"),
            ".mars-sim",
            "commander-profile.ser");

    private CommanderProfile() {
    }

    public static void saveProfile(Commander commander) throws IOException {
        if (commander == null) {
            throw new IOException("Commander is null.");
        }
        Path parent = PROFILE_PATH.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(PROFILE_PATH))) {
            out.writeObject(commander);
        }
    }

    public static Commander loadCommander() throws IOException, ClassNotFoundException {
        if (!Files.exists(PROFILE_PATH)) {
            throw new IOException("Commander profile not found: " + PROFILE_PATH);
        }
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(PROFILE_PATH))) {
            Object obj = in.readObject();
            if (obj instanceof Commander commander) {
                return commander;
            }
            throw new IOException("Commander profile has invalid format.");
        }
    }
}
