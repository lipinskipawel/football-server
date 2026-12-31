# api module of Football Server

This module provides the messages used by Football Server and a WebSocket client for the [app] module.

## Joining the lobby

Pass the token returned by the auth service. The client sends it in the WebSocket handshake's `Cookie` header.
The connection future completes on handshake. Wait for `onWaitingPlayers` before choosing an opponent.

```java
var lobby = URI.create("ws://localhost:8080/ws/lobby");
var listener = new FootballClient.Listener() {
    @Override
    public void onWaitingPlayers(WaitingPlayers players) {
        System.out.println(players.players());
    }

    @Override
    public void onPairing(PlayPairing pairing) {
        System.out.println(pairing.getRedirectEndpoint());
    }

    @Override
    public void onError(Throwable error) {
        error.printStackTrace();
    }
};
var client = FootballClient.connect(lobby, token, listener).join();
```

After selecting another player, call `client.send(RequestToPlay.with(opponent))`. Both players receive
a `PlayPairing`, then the server closes their lobby connections. Wait for `onClose` before reusing the token.

## Playing a game

Connect to the same server at the returned `/ws/game/{id}` path with the same token and a game listener.
Send a `GameMove` with `client.send(move)`. The send future tracks transmission. The server answers with
`onAcceptMove` or `onRejectMove`. Your opponent's moves arrive through `onMove` and the result through `onGameEnd`.
Close the client when leaving. Keep listener callbacks short and avoid blocking on futures inside them.

See [FootballClientIT] for a complete two-player example using the local server.

[app]: ../app
[FootballClientIT]: ../app/src/testIntegration/java/com/github/lipinskipawel/server/FootballClientIT.java
