package com.github.lipinskipawel.api;

import com.github.lipinskipawel.api.game.GameEnd;
import com.github.lipinskipawel.api.move.AcceptMove;
import com.github.lipinskipawel.api.move.GameMove;
import com.github.lipinskipawel.api.move.RejectMove;

import java.net.URI;
import java.util.concurrent.CompletableFuture;

/** One connection to the lobby or to a game. */
public interface FootballClient extends AutoCloseable {

    /**
     * Opens a WebSocket at the given endpoint using the token returned by the auth service.
     * The future completes on handshake. Wait for the initial list of players to confirm lobby admission.
     * The server sends a pairing before closing the lobby. Wait for onClose before reusing the token.
     */
    static CompletableFuture<FootballClient> connect(URI endpoint, String token, Listener listener) {
        return WebSocketFootballClient.connect(endpoint, token, listener);
    }

    /** Sends a challenge in the lobby. The server replies to both players with a pairing. */
    CompletableFuture<Void> send(RequestToPlay request);

    /** Completes when the move has been sent. Acceptance or rejection arrives via the listener. */
    CompletableFuture<Void> send(GameMove move);

    /** Starts closing this connection. */
    @Override
    void close();

    /** Callbacks run on the WebSocket listener thread and should return promptly. */
    interface Listener {
        default void onWaitingPlayers(WaitingPlayers players) {}

        default void onPairing(PlayPairing pairing) {}

        default void onMove(GameMove move) {}

        default void onAcceptMove(AcceptMove accepted) {}

        default void onRejectMove(RejectMove rejected) {}

        default void onGameEnd(GameEnd end) {}

        default void onClose(int status, String reason) {}

        void onError(Throwable error);
    }
}
