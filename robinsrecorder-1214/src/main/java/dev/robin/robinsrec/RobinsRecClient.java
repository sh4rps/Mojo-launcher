package dev.robin.robinsrec;

import net.fabricmc.api.ClientModInitializer;

public class RobinsRecClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Load the saved settings early so the file exists.
        RecorderConfig.get();
        // Stop and finish the MP4 cleanly when the game exits.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> RecorderManager.shutdown(5000L), "robinsrec-shutdown"));
    }
}
