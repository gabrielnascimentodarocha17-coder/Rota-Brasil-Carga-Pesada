#!/usr/bin/env python3
"""
Empacotador offline do arquivo OBB de setores do mapa do Brasil
para o jogo Rota Brasil: Carga Pesada.

Formato binário RBOBB1:
- Header (16 bytes): Magic "RBOBB1\0\0" (8B), version u32, sector_count u32
- Tabela de índice (20 bytes por setor): sector_x i32, sector_z i32, biome u32, offset u32, length u32
- Payloads comprimidos em zlib: grade 17x17 de alturas f32 + flags de rodovia/bioma/pontos
"""

import argparse
import math
import os
import struct
import zlib

MAGIC = b"RBOBB1\x00\x00"
VERSION = 1

# Biomas: 0=MATA_ATLANTICA, 1=CERRADO, 2=CAATINGA, 3=AMAZONIA, 4=PAMPAS, 5=LITORAL
def classify_biome(sx: int, sz: int) -> int:
    if sz <= -4:
        return 3  # Norte / Amazônia
    if sx >= 3 and sz <= 1:
        return 2  # Nordeste / Caatinga
    if sx >= 4 and sz >= 0:
        return 5  # Litoral Atlântico
    if sz >= 5:
        return 4  # Sul / Pampas
    if sx <= 1 and -3 <= sz <= 2:
        return 1  # Centro-Oeste / Cerrado
    return 0      # Sudeste-Sul / Mata Atlântica


def height_at(wx: float, wz: float, biome: int) -> float:
    # Serra do Rio do Rastro (setor ~ 0..1, 4..5) e Serra das Araras (2, 2)
    serra_rastro = math.exp(-((wx - 20.0) ** 2 + (wz - 90.0) ** 2) / 500.0) * 65.0
    serra_araras = math.exp(-((wx - 42.0) ** 2 + (wz - 40.0) ** 2) / 420.0) * 48.0
    rolling = math.sin(wx * 0.08) * math.cos(wz * 0.08) * (14.0 if biome in (0, 1) else 5.0)
    return round(serra_rastro + serra_araras + rolling, 2)


def build_sector_payload(sx: int, sz: int) -> bytes:
    biome = classify_biome(sx, sz)
    grid = 17
    heights = []
    for gz in range(grid):
        for gx in range(grid):
            wx = sx * 20.0 + (gx / (grid - 1)) * 20.0
            wz = sz * 20.0 + (gz / (grid - 1)) * 20.0
            heights.append(height_at(wx, wz, biome))
    raw = struct.pack(f"<{len(heights)}f", *heights)
    return zlib.compress(raw, level=6)


def main():
    parser = argparse.ArgumentParser(description="Gera arquivo OBB de setores do mapa do Brasil.")
    parser.add_argument(
        "--output",
        default="main.1.com.aistudio.rotabrasil.kmpqzx.obb",
        help="Caminho do arquivo .obb de saída",
    )
    args = parser.parse_args()

    os.makedirs(os.path.dirname(os.path.abspath(args.output)), exist_ok=True)

    # Grade de setores cobrindo todo o Brasil (-8..8 em X e -8..8 em Z -> 289 setores de 20km)
    sectors = []
    for sz in range(-8, 9):
        for sx in range(-8, 9):
            biome = classify_biome(sx, sz)
            payload = build_sector_payload(sx, sz)
            sectors.append((sx, sz, biome, payload))

    header_size = 16
    index_entry_size = 20
    data_offset = header_size + len(sectors) * index_entry_size

    with open(args.output, "wb") as f:
        f.write(MAGIC)
        f.write(struct.pack("<II", VERSION, len(sectors)))

        cursor = data_offset
        for sx, sz, biome, payload in sectors:
            f.write(struct.pack("<iiIII", sx, sz, biome, cursor, len(payload)))
            cursor += len(payload)

        for _, _, _, payload in sectors:
            f.write(payload)

    print(f"OBB gerado em {args.output} com {len(sectors)} setores ({os.path.getsize(args.output)} bytes).")


if __name__ == "__main__":
    main()
