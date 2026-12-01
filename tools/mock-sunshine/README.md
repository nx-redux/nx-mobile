# mock-sunshine

A fake Sunshine/GameStream host for testing the app on an Android emulator without a
gaming PC. It speaks the HTTP(S) control protocol (discovery, pairing, app list, box art,
launch/quit). It does not stream video or audio.

## Run

```sh
cd tools/mock-sunshine
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt   # first time only
.venv/bin/python mock_sunshine.py --name "Mock PC"
```

Options: `--pin-file PATH` (default `pin.txt` here), `--http-port` (47989), `--https-port`
(47984), `--rtsp-port` (48010, `0` disables the stub), `--local-ip` (default: the Mac's LAN
IP), `--state-dir` (default: this folder), `--pair-timeout` (seconds, default 300, minimum 120).

On first start it creates `server.pem`/`server.key`. Paired client certificates go to
`paired.json`, so a paired emulator stays paired across restarts. Delete `paired.json` to
forget all clients. Every request is logged to stdout with its query string.

## Add it in the app

1. Start the mock.
2. In the app: Add PC, enter `10.0.2.2` (the emulator's alias for the Mac).
3. Tap the PC to pair. The app shows a 4-digit PIN.
4. Type that PIN into the PIN file: `echo 1234 > tools/mock-sunshine/pin.txt`

The mock holds the `getservercert` request until the file contains a 4-digit PIN (polled every
200 ms), the same way Sunshine waits for you to type the PIN in its web UI. Each PIN is used
for one attempt; the file is emptied once read. A wrong PIN makes the app report a wrong PIN.

## Endpoints

| Path | Port | Notes |
|---|---|---|
| `/serverinfo` | HTTP + HTTPS | `PairStatus` is 1 only over HTTPS with a paired client cert; HTTP always says 0, as Sunshine does |
| `/pair` | HTTP (`pairchallenge` over HTTPS) | Full handshake: getservercert, clientchallenge, serverchallengeresp, clientpairingsecret, pairchallenge |
| `/unpair` | HTTP + HTTPS | Cancels a pending pairing for the `uniqueid`; over HTTPS it also removes the caller's cert from `paired.json` |
| `/applist` | HTTPS | Desktop (1), Steam Big Picture (2), Cyberpunk 2077 (3, HDR), Hades (4, HDR), Moonlight Test Pattern (5) |
| `/appasset` | HTTPS | 300x400 PNG, a different gradient per app |
| `/launch`, `/resume`, `/cancel` | HTTPS | Track the running app; `serverinfo` reports it as `currentgame` with state `SUNSHINE_SERVER_BUSY` |

Any HTTPS request from a certificate that is not paired gets `status_code="401"`, as from
Sunshine. TCP 48010 answers RTSP `OPTIONS` with `200 OK` and closes.

## Limits

- No streaming. Launching an app works up to the RTSP handshake, then the app reports a
  connection error.
- All Moonlight clients send the same `uniqueid`, so two clients pairing at once replace each
  other's pending session (the older request gets status 408).
- The HTTPS side accepts any client certificate at the TLS layer and checks it against
  `paired.json` per request. Python's `ssl` module cannot do this by itself, so the mock sets an
  OpenSSL verify callback through `ctypes`. This needs CPython.

## Self test

```sh
.venv/bin/python selftest.py
```

Starts the mock on free ports with a temporary state dir, then runs a Python port of the
client's pairing code (`PairingManager.java`): wrong PIN (expects `PIN_WRONG`), a replaced
pending request, a correct pairing, then app list, box art, launch/resume/cancel, a restart
(pairing persists) and unpair.
