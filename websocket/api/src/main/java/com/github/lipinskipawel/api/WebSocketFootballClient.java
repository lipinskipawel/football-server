package com.github.lipinskipawel.api;

import com.github.lipinskipawel.api.game.GameEnd;
import com.github.lipinskipawel.api.move.AcceptMove;
import com.github.lipinskipawel.api.move.GameMove;
import com.github.lipinskipawel.api.move.RejectMove;
import com.google.gson.Gson;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static java.util.Objects.requireNonNull;

final class WebSocketFootballClient implements FootballClient {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final Gson JSON = new Gson();
    private final WebSocket socket;

    private WebSocketFootballClient(WebSocket socket) {
        this.socket = socket;
    }

    static CompletableFuture<FootballClient> connect(URI endpoint, String token, Listener listener) {
        return HTTP.newWebSocketBuilder()
            .header("Cookie", token)
            .buildAsync(endpoint, new Receiver(listener))
            .thenApply(WebSocketFootballClient::new);
    }

    @Override
    public CompletableFuture<Void> send(RequestToPlay request) {
        return sendJson(request);
    }

    @Override
    public CompletableFuture<Void> send(GameMove move) {
        return sendJson(move);
    }

    private CompletableFuture<Void> sendJson(Object message) {
        return socket.sendText(JSON.toJson(requireNonNull(message)), true).thenApply(sent -> null);
    }

    @Override
    public void close() {
        socket.sendClose(WebSocket.NORMAL_CLOSURE, "");
    }

    static final class Receiver implements WebSocket.Listener {
        private final Listener listener;
        private final StringBuilder text = new StringBuilder();

        Receiver(Listener listener) {
            this.listener = requireNonNull(listener);
        }

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                dispatch(text.toString());
                text.setLength(0);
            }
            socket.request(1);
            return null;
        }

        // The protocol identifies the message by its field names, without a separate type tag.
        private void dispatch(String message) {
            final var json = JsonParser.parseString(message).getAsJsonObject();
            if (json.has("players")) {
                listener.onWaitingPlayers(JSON.fromJson(json, WaitingPlayers.class));
            } else if (json.has("redirectEndpoint")) {
                listener.onPairing(JSON.fromJson(json, PlayPairing.class));
            } else if (json.has("move")) {
                listener.onMove(JSON.fromJson(json, GameMove.class));
            } else if (json.has("gameMove")) {
                listener.onRejectMove(JSON.fromJson(json, RejectMove.class));
            } else if (json.has("winner")) {
                listener.onGameEnd(JSON.fromJson(json, GameEnd.class));
            } else if (json.has("response") && "ack".equals(json.get("response").getAsString())) {
                listener.onAcceptMove(JSON.fromJson(json, AcceptMove.class));
            } else {
                throw new IllegalArgumentException("Unknown Football Server message");
            }
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int status, String reason) {
            listener.onClose(status, reason);
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            listener.onError(error);
        }
    }
}
