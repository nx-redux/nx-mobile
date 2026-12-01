#!/usr/bin/env python3
"""Mock Sunshine/GameStream host for testing the Moonlight client without a gaming PC.

Implements the GameStream HTTP(S) control protocol the Android client speaks
(serverinfo, pair, unpair, applist, appasset, launch, resume, cancel). Video,
audio and input streaming are not implemented.

Run: python mock_sunshine.py [--name "Mock PC"] [--pin-file path]
"""

import argparse
import ctypes
import datetime
import hashlib
import http.server
import json
import os
import re
import secrets
import socket
import socketserver
import ssl
import struct
import sys
import threading
import time
import urllib.parse
import uuid
import zlib
from xml.sax.saxutils import escape

from cryptography import x509
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives.ciphers import Cipher, algorithms, modes
from cryptography.x509.oid import NameOID

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))

APP_VERSION = "7.1.431.-1"  # major >= 7 makes the client hash with SHA-256
GFE_VERSION = "3.23.0.74"
MAC_ADDRESS = "00:11:22:33:44:55"
CODEC_MODE_SUPPORT = 259  # H.264 + HEVC Main
MAX_LUMA_PIXELS_HEVC = 1869449984
PIN_POLL_SECONDS = 0.2

# (id, title, IsHdrSupported, box-art gradient top colour, bottom colour)
APPS = [
    (1, "Desktop", 0, (40, 90, 200), (10, 20, 60)),
    (2, "Steam Big Picture", 0, (30, 60, 110), (120, 170, 220)),
    (3, "Cyberpunk 2077", 1, (250, 230, 40), (200, 20, 60)),
    (4, "Hades", 1, (180, 20, 20), (30, 0, 10)),
    (5, "Moonlight Test Pattern", 0, (20, 160, 90), (200, 240, 210)),
]
APPS_BY_ID = {app[0]: app for app in APPS}


def log(msg):
    ts = datetime.datetime.now().strftime("%H:%M:%S.%f")[:-3]
    sys.stdout.write(f"{ts} {msg}\n")  # one write per line so threads don't interleave
    sys.stdout.flush()


def xml_response(status_code=200, status_message=None, **fields):
    attrs = f'status_code="{status_code}"'
    if status_message is not None:
        attrs += f' status_message="{escape(status_message, {chr(34): "&quot;"})}"'
    body = "".join(f"<{k}>{escape(str(v))}</{k}>" for k, v in fields.items())
    return f'<?xml version="1.0" encoding="utf-8"?>\n<root {attrs}>{body}</root>'


def lan_ip():
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
        try:
            s.connect(("8.8.8.8", 80))  # no packet is sent; picks the default-route interface
            return s.getsockname()[0]
        except OSError:
            return "127.0.0.1"


def box_art_png(top, bottom, width=300, height=400):
    """Vertical-gradient RGB PNG, built with zlib/struct only."""
    rows = bytearray()
    for y in range(height):
        t = y / (height - 1)
        pixel = bytes(round(a + (b - a) * t) for a, b in zip(top, bottom))
        rows += b"\x00" + pixel * width

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + chunk(b"IEND", b""))


def load_or_create_server_identity(state_dir):
    cert_path = os.path.join(state_dir, "server.pem")
    key_path = os.path.join(state_dir, "server.key")
    if not (os.path.exists(cert_path) and os.path.exists(key_path)):
        key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "Sunshine Gamestream Host")])
        now = datetime.datetime.now(datetime.timezone.utc)
        cert = (x509.CertificateBuilder()
                .subject_name(name).issuer_name(name)
                .public_key(key.public_key())
                .serial_number(x509.random_serial_number())
                .not_valid_before(now - datetime.timedelta(days=1))
                .not_valid_after(now + datetime.timedelta(days=365 * 20))
                .sign(key, hashes.SHA256()))
        with open(key_path, "wb") as f:
            f.write(key.private_bytes(serialization.Encoding.PEM,
                                      serialization.PrivateFormat.TraditionalOpenSSL,
                                      serialization.NoEncryption()))
        with open(cert_path, "wb") as f:
            f.write(cert.public_bytes(serialization.Encoding.PEM))
        log(f"generated server certificate {cert_path}")
    with open(cert_path, "rb") as f:
        cert_pem = f.read()
    with open(key_path, "rb") as f:
        key = serialization.load_pem_private_key(f.read(), password=None)
    return cert_path, key_path, cert_pem, x509.load_pem_x509_certificate(cert_pem), key


def accept_any_client_cert(ctx):
    """Request a client certificate but accept any one, like Sunshine's verify-later model.

    Python's ssl module cannot express "request but don't verify" (CERT_OPTIONAL still
    verifies against a CA), so install an always-accept OpenSSL verify callback via ctypes.
    Authorization is decided per request by matching the peer cert against paired.json.
    """
    import _ssl
    lib = ctypes.CDLL(_ssl.__file__)  # resolves libssl symbols through _ssl's dependencies
    lib.SSL_CTX_get_verify_mode.restype = ctypes.c_int
    lib.SSL_CTX_get_verify_mode.argtypes = [ctypes.c_void_p]
    callback_type = ctypes.CFUNCTYPE(ctypes.c_int, ctypes.c_int, ctypes.c_void_p)
    lib.SSL_CTX_set_verify.restype = None
    lib.SSL_CTX_set_verify.argtypes = [ctypes.c_void_p, ctypes.c_int, callback_type]
    # CPython's PySSLContext stores the SSL_CTX* right after the object header.
    ssl_ctx = ctypes.c_void_p.from_address(id(ctx) + object.__basicsize__).value
    ctx.verify_mode = ssl.CERT_NONE
    mode_none = lib.SSL_CTX_get_verify_mode(ssl_ctx)
    ctx.verify_mode = ssl.CERT_OPTIONAL
    if mode_none != 0 or lib.SSL_CTX_get_verify_mode(ssl_ctx) != 1:
        sys.exit("cannot install TLS client-certificate callback on this Python build")
    callback = callback_type(lambda _preverify_ok, _store_ctx: 1)
    lib.SSL_CTX_set_verify(ssl_ctx, 1, callback)  # SSL_VERIFY_PEER
    ctx._mock_verify_callback = callback  # keep the C callback alive


class PairedClients:
    """Client certificates registered by successful pairing, persisted in paired.json."""

    def __init__(self, path):
        self.path = path
        self.lock = threading.Lock()
        self.clients = []
        if os.path.exists(path):
            with open(path) as f:
                self.clients = json.load(f)["clients"]

    @staticmethod
    def fingerprint(der):
        return hashlib.sha256(der).hexdigest()

    def is_paired(self, der):
        fp = self.fingerprint(der)
        with self.lock:
            return any(c["fingerprint"] == fp for c in self.clients)

    def add(self, name, unique_id, cert):
        der = cert.public_bytes(serialization.Encoding.DER)
        fp = self.fingerprint(der)
        with self.lock:
            self.clients = [c for c in self.clients if c["fingerprint"] != fp]
            self.clients.append({
                "name": name,
                "uniqueid": unique_id,
                "fingerprint": fp,
                "cert": cert.public_bytes(serialization.Encoding.PEM).decode(),
                "paired_at": datetime.datetime.now().isoformat(timespec="seconds"),
            })
            self._save()

    def remove(self, der):
        fp = self.fingerprint(der)
        with self.lock:
            before = len(self.clients)
            self.clients = [c for c in self.clients if c["fingerprint"] != fp]
            if len(self.clients) != before:
                self._save()
                return True
            return False

    def _save(self):
        tmp = self.path + ".tmp"
        with open(tmp, "w") as f:
            json.dump({"clients": self.clients}, f, indent=2)
        os.replace(tmp, self.path)


class PairSession:
    def __init__(self, unique_id, device_name, salt, client_cert):
        self.unique_id = unique_id
        self.device_name = device_name
        self.salt = salt
        self.client_cert = client_cert
        self.phase = "none"
        self.aes_key = None
        self.server_secret = None
        self.server_challenge = None
        self.client_hash = None
        self.superseded = threading.Event()


def aes_ecb(key, data, encrypt):
    data = data + b"\x00" * (-len(data) % 16)  # client zero-pads to the block size
    cipher = Cipher(algorithms.AES(key), modes.ECB())
    op = cipher.encryptor() if encrypt else cipher.decryptor()
    return op.update(data) + op.finalize()


class MockSunshine:
    def __init__(self, args):
        self.args = args
        os.makedirs(args.state_dir, exist_ok=True)
        (self.cert_path, self.key_path, self.server_cert_pem,
         self.server_cert, self.server_key) = load_or_create_server_identity(args.state_dir)
        self.paired = PairedClients(os.path.join(args.state_dir, "paired.json"))
        self.unique_id = str(uuid.uuid5(uuid.NAMESPACE_DNS, "mock-sunshine:" + args.name)).upper()
        self.local_ip = args.local_ip or lan_ip()
        self.sessions = {}
        self.sessions_lock = threading.Lock()
        self.current_game = 0
        self.box_art = {app_id: box_art_png(top, bottom) for app_id, _, _, top, bottom in APPS}

    # ---- pairing -------------------------------------------------------------

    def read_pin(self):
        try:
            with open(self.args.pin_file) as f:
                match = re.fullmatch(r"\s*(\d{4})\s*", f.read())
        except FileNotFoundError:
            return None
        return match.group(1) if match else None

    def consume_pin(self):
        with open(self.args.pin_file, "w"):
            pass  # each PIN is good for one pairing attempt

    def fail_pair(self, sess, message):
        with self.sessions_lock:
            if self.sessions.get(sess.unique_id) is sess:
                del self.sessions[sess.unique_id]
        log(f"pairing failed for {sess.unique_id}: {message}")
        return xml_response(400, message, paired=0)

    def getservercert(self, q):
        unique_id = q["uniqueid"]
        salt_hex = q.get("salt", "")
        try:
            cert = x509.load_pem_x509_certificate(bytes.fromhex(q.get("clientcert", "")))
        except ValueError:
            return xml_response(400, "Invalid client certificate", paired=0)
        if len(salt_hex) < 32:
            return xml_response(400, "Salt too short", paired=0)
        sess = PairSession(unique_id, q.get("devicename", ""), bytes.fromhex(salt_hex[:32]), cert)
        with self.sessions_lock:
            old = self.sessions.get(unique_id)
            if old is not None:
                old.superseded.set()
                log(f"new getservercert from {unique_id} replaces the pending one")
            self.sessions[unique_id] = sess

        log(f"PIN required: write the 4-digit PIN shown by the client to {self.args.pin_file}")
        deadline = time.monotonic() + self.args.pair_timeout
        while True:
            if sess.superseded.is_set():
                return xml_response(408, "Pairing session replaced by a newer request", paired=0)
            if time.monotonic() > deadline:
                with self.sessions_lock:
                    if self.sessions.get(unique_id) is sess:
                        del self.sessions[unique_id]
                return xml_response(408, "Pairing session expired", paired=0)
            pin = self.read_pin()
            if pin is not None:
                with self.sessions_lock:
                    if self.sessions.get(unique_id) is not sess:
                        continue  # superseded while reading; loop answers 408
                    self.consume_pin()
                break
            time.sleep(PIN_POLL_SECONDS)

        log(f"PIN {pin} entered for {unique_id}")
        sess.aes_key = hashlib.sha256(sess.salt + pin.encode()).digest()[:16]
        sess.phase = "getservercert"
        return xml_response(200, paired=1, plaincert=self.server_cert_pem.hex().upper())

    def clientchallenge(self, sess, challenge):
        if sess.phase != "getservercert":
            return self.fail_pair(sess, "Out of order call to clientchallenge")
        sess.phase = "clientchallenge"
        decrypted = aes_ecb(sess.aes_key, challenge, encrypt=False)
        sess.server_secret = secrets.token_bytes(16)
        sess.server_challenge = secrets.token_bytes(16)
        response_hash = hashlib.sha256(decrypted + self.server_cert.signature + sess.server_secret).digest()
        encrypted = aes_ecb(sess.aes_key, response_hash + sess.server_challenge, encrypt=True)
        return xml_response(200, paired=1, challengeresponse=encrypted.hex().upper())

    def serverchallengeresp(self, sess, encrypted_response):
        if sess.phase != "clientchallenge":
            return self.fail_pair(sess, "Out of order call to serverchallengeresp")
        sess.phase = "serverchallengeresp"
        sess.client_hash = aes_ecb(sess.aes_key, encrypted_response, encrypt=False)
        signature = self.server_key.sign(sess.server_secret, padding.PKCS1v15(), hashes.SHA256())
        return xml_response(200, pairingsecret=(sess.server_secret + signature).hex().upper(), paired=1)

    def clientpairingsecret(self, sess, pairing_secret):
        if sess.phase != "serverchallengeresp":
            return self.fail_pair(sess, "Out of order call to clientpairingsecret")
        if len(pairing_secret) <= 16:
            return self.fail_pair(sess, "Client pairing secret too short")
        with self.sessions_lock:
            if self.sessions.get(sess.unique_id) is sess:
                del self.sessions[sess.unique_id]
        secret, signature = pairing_secret[:16], pairing_secret[16:]
        expected = hashlib.sha256(sess.server_challenge + sess.client_cert.signature + secret).digest()
        same_hash = sess.client_hash[:len(expected)] == expected
        try:
            sess.client_cert.public_key().verify(signature, secret, padding.PKCS1v15(), hashes.SHA256())
            verified = True
        except (InvalidSignature, TypeError, ValueError):
            verified = False
        paired = same_hash and verified
        if paired:
            self.paired.add(sess.device_name, sess.unique_id, sess.client_cert)
            log(f"client {sess.unique_id} ({sess.device_name}) paired")
        else:
            log(f"pairing rejected for {sess.unique_id}: hash_ok={same_hash} signature_ok={verified}")
        return xml_response(200, paired=1 if paired else 0)

    def pair(self, q, https_paired):
        if "uniqueid" not in q:
            return xml_response(400, "Missing uniqueid parameter")
        phrase = q.get("phrase")
        if phrase == "getservercert":
            return self.getservercert(q)
        if phrase == "pairchallenge":
            return xml_response(200, paired=1 if https_paired else 0)
        with self.sessions_lock:
            sess = self.sessions.get(q["uniqueid"])
        if sess is None:
            return xml_response(400, "Invalid uniqueid")
        try:
            for key, step in (("clientchallenge", self.clientchallenge),
                              ("serverchallengeresp", self.serverchallengeresp),
                              ("clientpairingsecret", self.clientpairingsecret)):
                if key in q:
                    return step(sess, bytes.fromhex(q[key]))
        except ValueError:
            return self.fail_pair(sess, "Malformed hex in pairing request")
        return self.fail_pair(sess, "Invalid pairing request")

    def unpair(self, q, peer_der, https_paired):
        with self.sessions_lock:
            sess = self.sessions.pop(q.get("uniqueid", ""), None)
        if sess is not None:
            sess.superseded.set()
            log(f"pending pairing session for {sess.unique_id} cancelled")
        if https_paired and self.paired.remove(peer_der):
            log("client certificate unpaired")
        return xml_response(200)

    # ---- everything else -----------------------------------------------------

    def serverinfo(self, https_paired):
        game = self.current_game
        return xml_response(
            200,
            hostname=self.args.name,
            appversion=APP_VERSION,
            GfeVersion=GFE_VERSION,
            uniqueid=self.unique_id,
            HttpsPort=self.args.https_port,
            ExternalPort=self.args.http_port,
            MaxLumaPixelsHEVC=MAX_LUMA_PIXELS_HEVC,
            mac=MAC_ADDRESS,
            LocalIP=self.local_ip,
            ServerCodecModeSupport=CODEC_MODE_SUPPORT,
            PairStatus=1 if https_paired else 0,
            currentgame=game,
            state="SUNSHINE_SERVER_BUSY" if game else "SUNSHINE_SERVER_FREE",
        )

    def applist(self):
        apps = "".join(f"<App><IsHdrSupported>{hdr}</IsHdrSupported><AppTitle>{escape(title)}</AppTitle>"
                       f"<ID>{app_id}</ID></App>" for app_id, title, hdr, _, _ in APPS)
        return f'<?xml version="1.0" encoding="utf-8"?>\n<root status_code="200">{apps}</root>'

    def session_url(self):
        return f"rtsp://{self.local_ip}:{self.args.rtsp_port or 48010}"

    def launch(self, q):
        try:
            app_id = int(q.get("appid", "0"))
        except ValueError:
            app_id = 0
        if app_id not in APPS_BY_ID:
            return xml_response(404, "Cannot find requested application", gamesession=0)
        if self.current_game and self.current_game != app_id:
            return xml_response(400, "An app is already running on this host", gamesession=0)
        self.current_game = app_id
        log(f"launched app {app_id} ({APPS_BY_ID[app_id][1]})")
        return xml_response(200, sessionUrl0=self.session_url(), gamesession=1)

    def resume(self):
        if not self.current_game:
            return xml_response(503, "No running app to resume", resume=0)
        return xml_response(200, sessionUrl0=self.session_url(), gamesession=1, resume=1)

    def cancel(self):
        if self.current_game:
            log(f"quit app {self.current_game}")
        self.current_game = 0
        return xml_response(200, cancel=1)


def make_handler(mock, https):
    scheme = "HTTPS" if https else "HTTP"

    class Handler(http.server.BaseHTTPRequestHandler):
        server_version = "MockSunshine"
        sys_version = ""

        def setup(self):
            if https:
                self.request.settimeout(10)
                self.request.do_handshake()
                self.request.settimeout(None)
            super().setup()

        def log_message(self, fmt, *a):
            pass

        def send_body(self, body, content_type="application/xml", status=200):
            if isinstance(body, str):
                body = body.encode()
            self.send_response(status)
            self.send_header("Content-Type", content_type)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Connection", "close")
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self):
            url = urllib.parse.urlsplit(self.path)
            q = dict(urllib.parse.parse_qsl(url.query, keep_blank_values=True))
            peer_der = self.request.getpeercert(binary_form=True) if https else None
            https_paired = bool(peer_der) and mock.paired.is_paired(peer_der)
            cert_state = "" if not https else (" cert=paired" if https_paired
                                               else " cert=unpaired" if peer_der else " cert=none")
            log(f"{scheme} {self.client_address[0]} {self.command} {self.path}{cert_state}")

            path = url.path
            if https and not https_paired:
                # Sunshine's on_verify_failed: every HTTPS request from an unknown cert
                return self.send_body(xml_response(
                    401, "The client is not authorized. Certificate verification failed."))
            if path == "/serverinfo":
                return self.send_body(mock.serverinfo(https_paired))
            if path == "/pair":
                return self.send_body(mock.pair(q, https_paired))
            if path == "/unpair":
                return self.send_body(mock.unpair(q, peer_der, https_paired))
            if https:
                if path == "/applist":
                    return self.send_body(mock.applist())
                if path == "/appasset":
                    try:
                        art = mock.box_art.get(int(q.get("appid", "0")))
                    except ValueError:
                        art = None
                    if art is not None:
                        return self.send_body(art, "image/png")
                if path == "/launch":
                    return self.send_body(mock.launch(q))
                if path == "/resume":
                    return self.send_body(mock.resume())
                if path == "/cancel":
                    return self.send_body(mock.cancel())
            self.send_body(xml_response(404), status=404)

    return Handler


class Server(http.server.ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True

    def server_bind(self):
        # HTTPServer.server_bind calls socket.getfqdn(), which can stall for seconds on macOS mDNS.
        socketserver.TCPServer.server_bind(self)
        self.server_name, self.server_port = "mock-sunshine", self.server_address[1]

    def handle_error(self, request, client_address):
        log(f"connection error from {client_address[0]}: {sys.exc_info()[1]!r}")


class TlsServer(Server):
    def __init__(self, address, handler, ssl_context):
        self.ssl_context = ssl_context
        super().__init__(address, handler)

    def get_request(self):
        sock, addr = self.socket.accept()
        # Handshake runs in the handler thread so a slow client cannot stall accept().
        return self.ssl_context.wrap_socket(sock, server_side=True, do_handshake_on_connect=False), addr


def serve_rtsp_options(port):
    """Answer RTSP OPTIONS with 200 then close. The real stream is not mocked."""
    try:
        listener = socket.create_server(("", port), reuse_port=False)
    except OSError as e:
        log(f"RTSP stub not started on {port}: {e}")
        return
    log(f"RTSP stub listening on {port} (OPTIONS only, no stream)")
    while True:
        conn, addr = listener.accept()
        with conn:
            conn.settimeout(5)
            data = b""
            try:
                while b"\r\n\r\n" not in data:
                    chunk = conn.recv(4096)
                    if not chunk:
                        break
                    data += chunk
                first = data.split(b"\r\n", 1)[0].decode(errors="replace")
                cseq = re.search(rb"(?im)^CSeq:\s*(\d+)", data)
                log(f"RTSP {addr[0]} {first}")
                conn.sendall(b"RTSP/1.0 200 OK\r\nCSeq: " + (cseq.group(1) if cseq else b"1") + b"\r\n\r\n")
            except OSError:
                pass


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--name", default="Mock PC", help="hostname reported to the client")
    parser.add_argument("--pin-file", default=os.path.join(SCRIPT_DIR, "pin.txt"),
                        help="file polled for the 4-digit pairing PIN (default: %(default)s)")
    parser.add_argument("--state-dir", default=SCRIPT_DIR,
                        help="where server.pem/server.key/paired.json live (default: %(default)s)")
    parser.add_argument("--http-port", type=int, default=47989)
    parser.add_argument("--https-port", type=int, default=47984)
    parser.add_argument("--rtsp-port", type=int, default=48010, help="RTSP OPTIONS stub port; 0 disables")
    parser.add_argument("--local-ip", help="LocalIP to advertise (default: this host's LAN IP)")
    parser.add_argument("--pair-timeout", type=float, default=300,
                        help="seconds getservercert waits for the PIN (min 120, default %(default)s)")
    args = parser.parse_args()
    if args.pair_timeout < 120:
        parser.error("--pair-timeout must be at least 120 seconds")
    args.pin_file = os.path.abspath(args.pin_file)

    mock = MockSunshine(args)
    ssl_ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ssl_ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    ssl_ctx.load_cert_chain(mock.cert_path, mock.key_path)
    accept_any_client_cert(ssl_ctx)

    http_server = Server(("", args.http_port), make_handler(mock, https=False))
    https_server = TlsServer(("", args.https_port), make_handler(mock, https=True), ssl_ctx)
    threading.Thread(target=https_server.serve_forever, daemon=True).start()
    if args.rtsp_port:
        threading.Thread(target=serve_rtsp_options, args=(args.rtsp_port,), daemon=True).start()
    log(f"mock Sunshine '{args.name}' uniqueid={mock.unique_id} LocalIP={mock.local_ip} "
        f"http={args.http_port} https={args.https_port} paired_clients={len(mock.paired.clients)}")
    log(f"pairing PIN file: {args.pin_file}")
    try:
        http_server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
