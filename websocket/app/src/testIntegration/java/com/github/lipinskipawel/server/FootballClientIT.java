package com.github.lipinskipawel.server;

import com.github.lipinskipawel.IntegrationSpec;
import com.github.lipinskipawel.api.FootballClient;
import com.github.lipinskipawel.api.PlayPairing;
import com.github.lipinskipawel.api.Player;
import com.github.lipinskipawel.api.RequestToPlay;
import com.github.lipinskipawel.api.WaitingPlayers;
import com.github.lipinskipawel.api.move.AcceptMove;
import com.github.lipinskipawel.api.move.GameMove;
import com.github.lipinskipawel.api.move.RejectMove;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

final class FootballClientIT extends IntegrationSpec {

    @Test
    void shouldPairPlayersAndExchangeMovesUsingTheApi() throws Exception {
        final var lobby = URI.create("ws://localhost:%d/ws/lobby".formatted(PORT));
        final var firstToken = registerUsername("home").orElseThrow();
        final var secondToken = registerUsername("away").orElseThrow();
        final var home = new Inbox();
        final var away = new Inbox();
        final PlayPairing pairing;

        try (var first = FootballClient.connect(lobby, firstToken, home).get(5, SECONDS)) {
            assertThat(home.next()).isEqualTo(WaitingPlayers.fromPlayers(List.of(Player.fromUsername("home"))));
            try (var second = FootballClient.connect(lobby, secondToken, away).get(5, SECONDS)) {
                final var players = WaitingPlayers.fromPlayers(
                    List.of(Player.fromUsername("home"), Player.fromUsername("away"))
                );
                assertThat(home.next()).isEqualTo(players);
                assertThat(away.next()).isEqualTo(players);

                first.send(RequestToPlay.with(Player.fromUsername("away"))).get(5, SECONDS);
                pairing = (PlayPairing) home.next();
                assertThat(away.next()).isEqualTo(pairing);
                // A token cannot be used by two active connections at the same time.
                assertThat(home.closed.await(5, SECONDS)).isTrue();
                assertThat(away.closed.await(5, SECONDS)).isTrue();
            }
        }

        final var game = lobby.resolve(pairing.getRedirectEndpoint());
        final var host = new Inbox();
        final var guest = new Inbox();
        try (var second = FootballClient.connect(game, secondToken, guest).get(5, SECONDS);
             var first = FootballClient.connect(game, firstToken, host).get(5, SECONDS)) {
            final var move = GameMove.from(List.of("N")).orElseThrow();
            first.send(move).get(5, SECONDS);
            assertThat(host.next()).isEqualTo(new AcceptMove());
            assertThat(guest.next()).isEqualTo(move);

            first.send(move).get(5, SECONDS);
            assertThat(host.next()).isEqualTo(new RejectMove(move));
        }
    }

    private static final class Inbox implements FootballClient.Listener {
        private final LinkedBlockingQueue<Object> messages = new LinkedBlockingQueue<>();
        private final CountDownLatch closed = new CountDownLatch(1);

        Object next() throws InterruptedException {
            return messages.poll(5, SECONDS);
        }

        @Override
        public void onWaitingPlayers(WaitingPlayers players) {
            messages.add(players);
        }

        @Override
        public void onPairing(PlayPairing pairing) {
            messages.add(pairing);
        }

        @Override
        public void onMove(GameMove move) {
            messages.add(move);
        }

        @Override
        public void onAcceptMove(AcceptMove accepted) {
            messages.add(accepted);
        }

        @Override
        public void onRejectMove(RejectMove rejected) {
            messages.add(rejected);
        }

        @Override
        public void onClose(int status, String reason) {
            closed.countDown();
        }

        @Override
        public void onError(Throwable error) {
            messages.add(error);
        }
    }
}
