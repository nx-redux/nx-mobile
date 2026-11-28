"""Splits the PIA packets in a Cemu local-online trace into their messages (Pia up to 5.4 layout).

    python3 -I nexlocal/pia_split.py <cemu log> [protocol hex ...]

Each packet: a 12-byte header (magic 32ab9864, encrypted flag, connection id, packet id, source and destination
timers), then messages: flags, source station index, payload size, destination, source constant id, protocol type,
protocol port, 4 reserved bytes, the payload, padded to a multiple of 4.
"""
import re
import struct
import sys

LINE = re.compile(r'^\S+ (\S+) .*NX local online: (sendto|recvfrom_ex|recvfrom) socket \d+ ([\d.]+):(\d+) (\d+) bytes ([0-9a-f]+)')


def messages(data):
    off = 12
    while off + 20 <= len(data):
        flags, src, size = data[off], data[off + 1], struct.unpack_from('>H', data, off + 2)[0]
        dest, const = struct.unpack_from('>II', data, off + 4)
        proto, port = struct.unpack_from('>HH', data, off + 12)
        if off + 20 + size > len(data):
            return
        payload = data[off + 20:off + 20 + size]
        yield flags, src, dest, const, proto, port, payload
        off += 20 + ((size + 3) & ~3)


def main():
    wanted = {int(p, 16) for p in sys.argv[2:]}
    for line in open(sys.argv[1], errors='replace'):
        m = LINE.match(line)
        if not m:
            continue
        time, what, addr, port, length, hexdata = m.groups()
        data = bytes.fromhex(hexdata[:len(hexdata) & ~1])  # logcat cuts long lines: parse the messages that fit
        if not data.startswith(b'\x32\xab\x98\x64'):
            continue
        for flags, src, dest, const, proto, pport, payload in messages(data):
            if wanted and proto not in wanted:
                continue
            print(f'{time} {"out" if what == "sendto" else "in "} proto={proto:04x}:{pport} src={src:02x} const={const} dest={dest:08x} '
                  f'flags={flags:02x} {payload[:24].hex()}')


main()
