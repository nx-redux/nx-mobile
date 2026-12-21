import struct, sys
# wiiu_pixel.py <file.bmp> <fx> <fy>: RGB at fractional position (0..1) of a 24/32-bit BMP
d = open(sys.argv[1], 'rb').read()
off = struct.unpack_from('<I', d, 10)[0]
w, h = struct.unpack_from('<ii', d, 18)
bpp = struct.unpack_from('<H', d, 28)[0] // 8
x = int(float(sys.argv[2]) * (w - 1)); y = int(float(sys.argv[3]) * (abs(h) - 1))
row = (w * bpp + 3) & ~3
yy = (abs(h) - 1 - y) if h > 0 else y
b, g, r = d[off + yy * row + x * bpp: off + yy * row + x * bpp + 3]
print(r, g, b)
