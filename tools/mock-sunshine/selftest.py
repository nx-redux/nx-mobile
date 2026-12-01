#!/usr/bin/env python3
"""End-to-end self test for mock_sunshine.py.

Starts the mock on free high ports with a throwaway state dir, then drives it with a
Python port of the client side of Moonlight's protocol (NvHTTP.java / PairingManager.java).

Run: .venv/bin/python selftest.py
"""

import datetime
import hashlib
import http.client
import os
import secrets
import socket
import ssl
import struct
import subprocess
import shutil
import sys
import tempfile
import threading
import time
import uuid
import xml.etree.ElementTree as ET
import zlib

from cryptography import x509
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives.ciphers import Cipher, algorithms, modes
from cryptography.x509.oid import NameOID

HERE = os.path.dirname(os.path.abspath(__file__))
UNIQUE_ID = "0123456789ABCDEF"  # NvHTTP uses this fixed id for every Moonlight client
READ_TIMEOUT = 7
EXPECTED_APPS = [("1", "Desktop", False), ("2", "Steam Big Picture", False),
                 ("3", "Cyberpunk 2077", True), ("4", "Hades", True),
                 ("5", "Moonlight Test Pattern", False)]


class HostHttpResponseException(Exception):
    def __init__(self, code, message):
        super().__init__(f"{code} {message}")
        self.code = code


# ---- NvHTTP helpers ----------------------------------------------------------

def get_xml_string(text, tag, throw_if_missing):
    """NvHTTP.getXmlString: verify <root status_code>, return first text under <tag>."""
    root = ET.fromstring(text)
    if root.tag == "root":
        code = int(root.get("status_code"))
        if code != 200:
            raise HostHttpResponseException(code, root.get("status_message"))
    for el in root.iter(tag):
        if el.text is not None:
            return el.text
    if throw_if_missing:
        raise ValueError(f"Missing mandatory field in host response: {tag}")
    return None


def bytes_to_hex(b):
    return b.hex().upper()


def aes_ecb(key, data, encrypt):
    data = data + b"\x00" * (-len(data) % 16)  # PairingManager.performBlockCipher zero-pads
    cipher = Cipher(algorithms.AES(key), modes.ECB())
    op = cipher.encryptor() if encrypt else cipher.decryptor()
    return op.update(data) + op.finalize()


class Client:
    def __init__(self, host, http_port, workdir):
        self.host = host
        self.http_port = http_port
        self.https_port = 0
        self.server_cert = None  # pinned cert, as NvHTTP.serverCert
        self.key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "NVIDIA GameStream Client")])
        now = datetime.datetime.now(datetime.timezone.utc)
        self.cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
                     .public_key(self.key.public_key()).serial_number(x509.random_serial_number())
                     .not_valid_before(now - datetime.timedelta(days=1))
                     .not_valid_after(now + datetime.timedelta(days=7300))
                     .sign(self.key, hashes.SHA256()))
        self.pem_cert_bytes = self.cert.public_bytes(serialization.Encoding.PEM)
        cert_path = os.path.join(workdir, f"client-{id(self)}.pem")
        key_path = os.path.join(workdir, f"client-{id(self)}.key")
        with open(cert_path, "wb") as f:
            f.write(self.pem_cert_bytes)
        with open(key_path, "wb") as f:
            f.write(self.key.private_bytes(serialization.Encoding.PEM,
                                           serialization.PrivateFormat.PKCS8,
                                           serialization.NoEncryption()))
        self.tls = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
        self.tls.check_hostname = False
        self.tls.verify_mode = ssl.CERT_NONE  # pinning is checked by hand below, like NvHTTP's trust manager
        self.tls.load_cert_chain(cert_path, key_path)

    @staticmethod
    def complete_path(path, query):
        extra = f"uniqueid={UNIQUE_ID}&uuid={uuid.uuid4()}"
        return f"/{path}?{query + '&' if query else ''}{extra}"

    def http(self, path, query=None, timeout=READ_TIMEOUT):
        conn = http.client.HTTPConnection(self.host, self.http_port, timeout=timeout)
        return self._get(conn, path, query).decode()

    def https_raw(self, path, query=None, timeout=READ_TIMEOUT):
        if not self.https_port:
            self.https_port = int(get_xml_string(self.http("serverinfo"), "HttpsPort", True))
        conn = http.client.HTTPSConnection(self.host, self.https_port, timeout=timeout, context=self.tls)
        conn.connect()
        peer = x509.load_der_x509_certificate(conn.sock.getpeercert(binary_form=True))
        if self.server_cert is not None and peer != self.server_cert:
            raise ssl.SSLError("Certificate mismatch")
        return self._get(conn, path, query)

    def https(self, path, query=None):
        return self.https_raw(path, query).decode()

    def _get(self, conn, path, query):
        try:
            conn.request("GET", self.complete_path(path, query))
            resp = conn.getresponse()
            body = resp.read()
        finally:
            conn.close()
        if resp.status == 404:
            raise FileNotFoundError(path)
        if not 200 <= resp.status < 300:
            raise HostHttpResponseException(resp.status, resp.reason)
        return body

    # NvHTTP.executePairingCommand / executePairingChallenge / unpair
    def execute_pairing_command(self, args, enable_read_timeout):
        return self.http("pair", "devicename=roth&updateState=1&" + args,
                         timeout=READ_TIMEOUT if enable_read_timeout else None)

    def execute_pairing_challenge(self):
        return self.https("pair", "devicename=roth&updateState=1&phrase=pairchallenge")

    def unpair(self):
        self.http("unpair")

    # PairingManager.pair, line for line
    def pair(self, server_info, pin):
        major = int(get_xml_string(server_info, "appversion", True).split(".")[0])
        hash_fn, hash_len = (hashlib.sha256, 32) if major >= 7 else (hashlib.sha1, 20)

        def hash_data(b):
            return hash_fn(b).digest()

        salt = secrets.token_bytes(16)
        aes_key = hash_data(salt + pin.encode())[:16]

        get_cert = self.execute_pairing_command(
            "phrase=getservercert&salt=" + bytes_to_hex(salt) + "&clientcert=" + bytes_to_hex(self.pem_cert_bytes),
            False)
        if get_xml_string(get_cert, "paired", True) != "1":
            return "FAILED"

        cert_text = get_xml_string(get_cert, "plaincert", False)
        if cert_text is None:
            self.unpair()
            return "ALREADY_IN_PROGRESS"
        server_cert = x509.load_pem_x509_certificate(bytes.fromhex(cert_text))
        self.server_cert = server_cert

        random_challenge = secrets.token_bytes(16)
        encrypted_challenge = aes_ecb(aes_key, random_challenge, True)
        challenge_resp = self.execute_pairing_command("clientchallenge=" + bytes_to_hex(encrypted_challenge), True)
        if get_xml_string(challenge_resp, "paired", True) != "1":
            self.unpair()
            return "FAILED"

        enc_server_challenge_response = bytes.fromhex(get_xml_string(challenge_resp, "challengeresponse", True))
        dec_server_challenge_response = aes_ecb(aes_key, enc_server_challenge_response, False)
        server_response = dec_server_challenge_response[:hash_len]
        server_challenge = dec_server_challenge_response[hash_len:hash_len + 16]

        client_secret = secrets.token_bytes(16)
        challenge_resp_hash = hash_data(server_challenge + self.cert.signature + client_secret)
        challenge_resp_encrypted = aes_ecb(aes_key, challenge_resp_hash, True)
        secret_resp = self.execute_pairing_command("serverchallengeresp=" + bytes_to_hex(challenge_resp_encrypted), True)
        if get_xml_string(secret_resp, "paired", True) != "1":
            self.unpair()
            return "FAILED"

        server_secret_resp = bytes.fromhex(get_xml_string(secret_resp, "pairingsecret", True))
        server_secret, server_signature = server_secret_resp[:16], server_secret_resp[16:]
        try:
            server_cert.public_key().verify(server_signature, server_secret, padding.PKCS1v15(), hashes.SHA256())
        except InvalidSignature:
            self.unpair()
            return "FAILED"

        server_challenge_resp_hash = hash_data(random_challenge + server_cert.signature + server_secret)
        if server_challenge_resp_hash != server_response:
            self.unpair()
            return "PIN_WRONG"

        client_pairing_secret = client_secret + self.key.sign(client_secret, padding.PKCS1v15(), hashes.SHA256())
        client_secret_resp = self.execute_pairing_command("clientpairingsecret=" + bytes_to_hex(client_pairing_secret), True)
        if get_xml_string(client_secret_resp, "paired", True) != "1":
            self.unpair()
            return "FAILED"

        pair_challenge = self.execute_pairing_challenge()
        if get_xml_string(pair_challenge, "paired", True) != "1":
            self.unpair()
            return "FAILED"
        return "PAIRED"


# ---- test harness ------------------------------------------------------------

def free_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


class Mock:
    def __init__(self, workdir, ports):
        self.workdir = workdir
        self.ports = ports
        self.pin_file = os.path.join(workdir, "pin.txt")
        self.log_path = os.path.join(workdir, "mock.log")
        self.proc = None

    def start(self):
        http_port, https_port, rtsp_port = self.ports
        self.log = open(self.log_path, "a")
        self.proc = subprocess.Popen(
            [sys.executable, "-u", os.path.join(HERE, "mock_sunshine.py"), "--name", "Selftest PC",
             "--http-port", str(http_port), "--https-port", str(https_port), "--rtsp-port", str(rtsp_port),
             "--state-dir", self.workdir, "--pin-file", self.pin_file, "--local-ip", "127.0.0.1"],
            stdout=self.log, stderr=subprocess.STDOUT)
        start_offset = self.log.tell()  # restarts append to the same log
        deadline = time.monotonic() + 20
        while time.monotonic() < deadline and self.proc.poll() is None:
            with open(self.log_path) as f:
                f.seek(start_offset)
                if " mock Sunshine '" in f.read():  # logged once both listeners are bound
                    return
            time.sleep(0.1)
        raise RuntimeError("mock did not start:\n" + open(self.log_path).read())

    def stop(self):
        self.proc.terminate()
        self.proc.wait(5)
        self.log.close()

    def type_pin_later(self, pin, delay=1.0):
        """The user typing the PIN into Sunshine, some time after the client asked."""
        def write():
            time.sleep(delay)
            with open(self.pin_file, "w") as f:
                f.write(pin + "\n")
        t = threading.Thread(target=write)
        t.start()
        return t


passed = 0


def check(cond, what):
    global passed
    if not cond:
        raise AssertionError(what)
    passed += 1
    print(f"  ok  {what}", flush=True)


def expect_status(code, fn, what):
    try:
        fn()
    except HostHttpResponseException as e:
        check(e.code == code, f"{what} -> status {e.code}")
        return
    raise AssertionError(f"{what}: expected status {code}, got success")


def check_serverinfo(info, pair_status, current_game, label):
    # Everything NvHTTP.getComputerDetails / NvConnection parse, with the same strictness
    get_xml_string(info, "uniqueid", True)
    int(get_xml_string(info, "HttpsPort", True))
    int(get_xml_string(info, "ExternalPort", True))
    quad = [int(p) for p in get_xml_string(info, "appversion", True).split(".")]
    check(len(quad) == 4 and quad[0] >= 7, f"{label}: appversion is a 4-part version with major >= 7")
    int(get_xml_string(info, "ServerCodecModeSupport", True))
    int(get_xml_string(info, "MaxLumaPixelsHEVC", True))
    check(get_xml_string(info, "GfeVersion", False) == "3.23.0.74", f"{label}: GfeVersion")
    check(get_xml_string(info, "mac", False) == "00:11:22:33:44:55", f"{label}: mac")
    check(get_xml_string(info, "hostname", False) == "Selftest PC", f"{label}: hostname")
    check(get_xml_string(info, "LocalIP", False) == "127.0.0.1", f"{label}: LocalIP")
    check(get_xml_string(info, "PairStatus", True) == str(pair_status), f"{label}: PairStatus {pair_status}")
    state = get_xml_string(info, "state", True)
    game = int(get_xml_string(info, "currentgame", True)) if state.endswith("_SERVER_BUSY") else 0
    check(game == current_game, f"{label}: running game {current_game} (state {state})")


def png_info(data):
    check(data[:8] == b"\x89PNG\r\n\x1a\n", "appasset: PNG signature")
    pos, chunks = 8, {}
    while pos < len(data):
        length, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        crc = struct.unpack(">I", data[pos + 8 + length:pos + 12 + length])[0]
        check(zlib.crc32(kind + body) == crc, f"appasset: {kind.decode()} CRC")
        chunks.setdefault(kind, b"")
        chunks[kind] += body
        pos += 12 + length
    width, height = struct.unpack(">II", chunks[b"IHDR"][:8])
    raw = zlib.decompress(chunks[b"IDAT"])
    check(len(raw) == height * (1 + width * 3), "appasset: pixel data size matches IHDR")
    return width, height, raw[1:4]


def main():
    workdir = tempfile.mkdtemp(prefix="mock-sunshine-selftest-")
    mock = Mock(workdir, (free_port(), free_port(), free_port()))
    mock.start()
    try:
        run(mock, workdir)
    except BaseException:
        print(f"\nFAILED; mock log follows ({mock.log_path}):\n", flush=True)
        mock.log.flush()
        print(open(mock.log_path).read())
        raise
    finally:
        if mock.proc.poll() is None:
            mock.stop()
    shutil.rmtree(workdir)
    print(f"\nPASS: {passed} checks")


def run(mock, workdir):
    http_port, https_port, rtsp_port = mock.ports

    print("serverinfo before pairing")
    client = Client("127.0.0.1", http_port, workdir)
    info = client.http("serverinfo")
    check_serverinfo(info, 0, 0, "HTTP serverinfo")
    check(get_xml_string(info, "HttpsPort", True) == str(https_port), "HttpsPort is the HTTPS port")
    expect_status(401, lambda: get_xml_string(client.https("serverinfo"), "appversion", True),
                  "HTTPS serverinfo with an unpaired cert")
    expect_status(401, lambda: get_xml_string(client.https("applist"), "App", False),
                  "HTTPS applist with an unpaired cert")

    print("pairing with the wrong PIN")
    writer = mock.type_pin_later("4321")
    check(client.pair(info, "1234") == "PIN_WRONG", "client detects PIN_WRONG at the serverchallengeresp hash check")
    writer.join()
    client.server_cert = None  # PairingManager failed; the app does not keep the cert
    check_serverinfo(client.http("serverinfo"), 0, 0, "HTTP serverinfo after wrong PIN")
    expect_status(401, lambda: get_xml_string(client.https("serverinfo"), "appversion", True),
                  "HTTPS serverinfo after wrong PIN")

    print("second getservercert replaces a pending one, then correct PIN")
    other = Client("127.0.0.1", http_port, workdir)
    abandoned = {}

    def abandoned_pair():
        try:
            other.pair(info, "0000")
        except HostHttpResponseException as e:
            abandoned["code"] = e.code
    t = threading.Thread(target=abandoned_pair)
    t.start()
    time.sleep(0.6)  # first request is now blocked waiting for a PIN
    writer = mock.type_pin_later("2468")
    check(client.pair(info, "2468") == "PAIRED", "pairing with the right PIN -> PAIRED")
    writer.join()
    t.join(5)
    check(abandoned.get("code") == 408, "replaced getservercert answered with status 408")

    print("after pairing")
    check_serverinfo(client.https("serverinfo"), 1, 0, "HTTPS serverinfo")
    check_serverinfo(client.http("serverinfo"), 0, 0, "HTTP serverinfo (Sunshine reports 0 over HTTP)")
    expect_status(401, lambda: get_xml_string(other.https("serverinfo"), "appversion", True),
                  "HTTPS serverinfo with the other, unpaired cert")

    applist = client.https("applist")
    root = ET.fromstring(applist)
    apps = [(a.findtext("ID"), a.findtext("AppTitle"), a.findtext("IsHdrSupported") == "1")
            for a in root.iter("App")]
    check(apps == EXPECTED_APPS, f"applist: {[a[1] for a in apps]}")

    colours = set()
    for app_id, _, _ in EXPECTED_APPS:
        w, h, first_pixel = png_info(client.https_raw("appasset", f"appid={app_id}&AssetType=2&AssetIdx=0"))
        check((w, h) == (300, 400), f"appasset {app_id}: 300x400")
        colours.add(first_pixel)
    check(len(colours) == len(EXPECTED_APPS), "appasset: distinct colour per app")

    print("launch / resume / cancel")
    launch = client.https("launch", "appid=3&mode=1920x1080x60&additionalStates=1&sops=0")
    check(get_xml_string(launch, "gamesession", True) != "0", "launch: gamesession 1")
    url = get_xml_string(launch, "sessionUrl0", False)
    check(url == f"rtsp://127.0.0.1:{rtsp_port}", f"launch: sessionUrl0 {url}")
    check_serverinfo(client.https("serverinfo"), 1, 3, "serverinfo while app 3 runs")
    resume = client.https("resume", "appid=3&mode=1920x1080x60&additionalStates=1&sops=0")
    check(get_xml_string(resume, "resume", True) != "0", "resume: resume 1")
    expect_status(400, lambda: get_xml_string(client.https("launch", "appid=4"), "gamesession", True),
                  "launching a different app while one runs")
    check(get_xml_string(client.https("cancel"), "cancel", True) == "1", "cancel: cancel 1")
    check_serverinfo(client.https("serverinfo"), 1, 0, "serverinfo after cancel")
    expect_status(503, lambda: get_xml_string(client.https("resume", "appid=3"), "resume", True),
                  "resume with nothing running")

    with socket.create_connection(("127.0.0.1", rtsp_port), timeout=3) as s:
        s.sendall(f"OPTIONS rtsp://127.0.0.1:{rtsp_port} RTSP/1.0\r\nCSeq: 1\r\n\r\n".encode())
        check(s.recv(100).startswith(b"RTSP/1.0 200 OK"), "RTSP stub answers OPTIONS")

    print("restart keeps the pairing")
    mock.stop()
    mock.start()
    check_serverinfo(client.https("serverinfo"), 1, 0, "HTTPS serverinfo after restart")

    print("unpair")
    client.https("unpair")
    expect_status(401, lambda: get_xml_string(client.https("serverinfo"), "appversion", True),
                  "HTTPS serverinfo after unpair")


if __name__ == "__main__":
    main()
