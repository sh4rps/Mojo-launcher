package dev.robin.client.util;

/** Implemented by modules that react to vanilla system/game chat messages (death feed, etc). */
public interface GameMessageListener {
    void onGameMessage(String plainText);
}
