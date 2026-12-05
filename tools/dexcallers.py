#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""DEX 调用关系分析：找出指定方法的所有调用者。"""
import struct
import sys
import os


def uleb128(b, off):
    result = 0
    shift = 0
    while True:
        byte = b[off]
        off += 1
        result |= (byte & 0x7F) << shift
        if not byte & 0x80:
            break
        shift += 7
    return result, off


class Dex:
    def __init__(self, path):
        with open(path, 'rb') as f:
            self.b = f.read()
        self.str_n, self.str_off = struct.unpack_from('<II', self.b, 0x38)
        self.typ_n, self.typ_off = struct.unpack_from('<II', self.b, 0x40)
        self.proto_n, self.proto_off = struct.unpack_from('<II', self.b, 0x48)
        self.mth_n, self.mth_off = struct.unpack_from('<II', self.b, 0x58)
        self.cls_n, self.cls_off = struct.unpack_from('<II', self.b, 0x60)
        self._str_cache = {}

    def s(self, i):
        if i >= self.str_n:
            return ''
        if i in self._str_cache:
            return self._str_cache[i]
        off = struct.unpack_from('<I', self.b, self.str_off + i * 4)[0]
        _, p = uleb128(self.b, off)
        val = self.b[p:self.b.index(b'\x00', p)].decode('utf-8', 'replace')
        self._str_cache[i] = val
        return val

    def tn(self, i):
        if i >= self.typ_n:
            return ''
        idx = struct.unpack_from('<I', self.b, self.typ_off + i * 4)[0]
        return self.s(idx)

    def params_of_proto(self, pidx):
        if pidx >= self.proto_n:
            return []
        base = self.proto_off + pidx * 12
        shorty, ret, params_off = struct.unpack_from('<III', self.b, base)
        if params_off == 0:
            return []
        n = struct.unpack_from('<I', self.b, params_off)[0]
        out = []
        for k in range(n):
            t = struct.unpack_from('<H', self.b, params_off + 4 + k * 2)[0]
            out.append(self.tn(t))
        return out

    def method(self, i):
        base = self.mth_off + i * 8
        cls_idx, proto_idx, name_idx = struct.unpack_from('<HHI', self.b, base)
        return self.tn(cls_idx), self.s(name_idx), self.params_of_proto(proto_idx)


def scan_dex(path, target_names):
    d = Dex(path)
    m_sigs = {}
    target_idxs = {}
    for i in range(d.mth_n):
        cls, name, params = d.method(i)
        sig = f"{cls}->{name}({''.join(params)})"
        m_sigs[i] = sig
        if name in target_names:
            target_idxs[i] = sig

    if not target_idxs:
        return []

    results = []
    for ci in range(d.cls_n):
        off = d.cls_off + ci * 32
        data_off = struct.unpack_from('<I', d.b, off + 24)[0]
        if data_off == 0:
            continue
        pp = data_off
        sf, pp = uleb128(d.b, pp)
        inf, pp = uleb128(d.b, pp)
        dmn, pp = uleb128(d.b, pp)
        vmn, pp = uleb128(d.b, pp)
        for _ in range(sf):
            _, pp = uleb128(d.b, pp)
            _, pp = uleb128(d.b, pp)
        for _ in range(inf):
            _, pp = uleb128(d.b, pp)
            _, pp = uleb128(d.b, pp)
        all_methods = []
        prev = 0
        for _ in range(dmn):
            diff, pp = uleb128(d.b, pp)
            prev += diff
            _, pp = uleb128(d.b, pp)
            co, pp = uleb128(d.b, pp)
            all_methods.append((prev, co))
        prev = 0
        for _ in range(vmn):
            diff, pp = uleb128(d.b, pp)
            prev += diff
            _, pp = uleb128(d.b, pp)
            co, pp = uleb128(d.b, pp)
            all_methods.append((prev, co))

        for midx, code_off in all_methods:
            if code_off == 0:
                continue
            caller = m_sigs.get(midx, f"#{midx}")
            insns_size = struct.unpack_from('<I', d.b, code_off + 12)[0]
            start = code_off + 16
            k = 0
            while k < insns_size * 2:
                addr = start + k
                if addr + 4 > len(d.b):
                    break
                u = struct.unpack_from('<H', d.b, addr)[0]
                op = u & 0xFF
                if (0x6e <= op <= 0x72) or (0x74 <= op <= 0x78):
                    mid = struct.unpack_from('<H', d.b, addr + 2)[0]
                    if mid in target_idxs:
                        results.append((caller, target_idxs[mid]))
                k += 2
    return results


def main():
    target = sys.argv[1] if len(sys.argv) > 1 else "isShowBarrageInGameScene"
    dexdir = sys.argv[2] if len(sys.argv) > 2 else "."
    names = {target}
    all_res = []
    for f in sorted(os.listdir(dexdir)):
        if f.startswith("classes") and f.endswith(".dex"):
            try:
                all_res.extend((f, r) for r in scan_dex(os.path.join(dexdir, f), names))
            except Exception as e:
                print(f"[{f}] 解析失败: {e}", file=sys.stderr)
    print(f"=== {target} 的调用者 ===")
    seen = set()
    for f, (caller, callee) in all_res:
        key = (f, caller)
        if key in seen:
            continue
        seen.add(key)
        print(f"[{f}] {caller}")


if __name__ == '__main__':
    main()
