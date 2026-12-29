"""Regenerate the board's prefiltered environment offline with Python 3."""
from math import exp, pi, sqrt
from pathlib import Path
import struct

# Three studio lights: position, luminous power, linear RGB.
lights = [
    ((.78, .23, -.09), 87000, (1, .82, .65)),
    ((-.79, .26, .14), 85000, (1, .87, .69)),
    ((-.16, .55, 1), 131000, (1, .82, .68)),
]
# Match the environment intensity in ChessBoardScreen. Sample at piece height.
ambient = 4200
sources = []
for (x, y, z), flux, color in lights:
    y -= .12
    d2 = x*x + y*y + z*z
    energy = flux / (4*pi*pi*d2*ambient) * (1-(d2/6.25)**2)**2
    sources.append(((x/sqrt(d2), y/sqrt(d2), z/sqrt(d2)), [v*energy for v in color]))

# Diffuse irradiance in Filament's polynomial basis, through band 2.
sh = [[0.] * 3 for _ in range(9)]
sh[0] = [.98]*3
sh[1] = [.55]*3
for (x,y,z), energy in sources:
    basis = (.25, .5*y, .5*z, .5*x, .9375*x*y, .9375*y*z,
             .078125*(3*z*z-1), .9375*x*z, .234375*(x*x-y*y))
    for row, factor in zip(sh,basis):
        for i in range(3):
            row[i] += factor*energy[i]


def uint(n):
    return struct.pack('<I', n)


def pack(v, bits):
    return struct.unpack('<H', struct.pack('<e', max(0, v)))[0] >> (10-bits)


def cube(side, u, v):
    return ((1,-v,-u),(-1,-v,u),(u,1,v),(u,-1,-v),(u,-v,1),(-u,-v,-1))[side]


def bake():
    size = 128
    levels = 5
    meta = b'sh\0' + ''.join(' '.join(f'{v:.8g}' for v in row)+'\n' for row in sh).encode() + b'\0'
    kv = uint(len(meta)) + meta + bytes(-len(meta)%4)
    data = bytearray(b'\xabKTX 11\xbb\r\n\x1a\n')
    # KTX1, six RGB faces, packed R11F_G11F_B10F matching Filament's environment loader.
    data.extend(struct.pack('<13I',0x04030201,0x8C3A, 1, 0x1907, 0x8C3A, 0x8C3A,
                            size, size, 0, 0, 6, levels, len(kv)))
    data.extend(kv)
    for level in range(levels):
        width = size >> level
        # Broaden the specular lobes at rougher mip levels; preserve integrated energy.
        k = 1 / (.09**2 + (level/(levels-1))**4)
        scale = k / (2*(1-exp(-2*k)))
        data.extend(uint(width*width*4))
        for side in range(6):
            for j in range(width):
                for i in range(width):
                    x,y,z = cube(side,(2*i+1)/width-1,(2*j+1)/width-1)
                    inv = 1/sqrt(x*x+y*y+z*z)
                    rgb = [.98+.8*y*inv]*3
                    for (a,b,c), energy in sources:
                        lobe = scale * exp(k*((a*x+b*y+c*z)*inv-1))
                        for channel in range(3):
                            rgb[channel] += energy[channel]*lobe
                    data.extend(uint(pack(rgb[0],6) | pack(rgb[1],6)<<11 | pack(rgb[2],5)<<22))
    return data

if __name__ == "__main__":
    root = Path(__file__).resolve().parents[1]
    out = root / "app/src/main/assets/environments/board_ibl.ktx"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(bake())
