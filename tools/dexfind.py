#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""在 dex 中搜索包含指定字段名/方法名的类。"""
import struct
import sys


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
        self.fld_n, self.fld_off = struct.unpack_from('<II', self.b, 0x50)
        self.mth_n, self.mth_off = struct.unpack_from('<II', self.b, 0x58)
        self.cls_n, self.cls_off = struct.unpack_from('<II', self.b, 0x60)

    def s(self, i):
        if i >= self.str_n:
            return ''
        off = struct.unpack_from('<I', self.b, self.str_off + i * 4)[0]
        _, p = uleb128(self.b, off)
        return self.b[p:self.b.index(b'\x00', p)].decode('utf-8', 'replace')

    def tn(self, i):
        if i >= self.typ_n:
            return ''
        return self.s(struct.unpack_from('<I', self.b, self.typ_off + i * 4)[0])

    def scan(self, targets):
        hits = {}
        for i in range(self.cls_n):
            base = self.cls_off + i * 32
            cidx = struct.unpack_from('<I', self.b, base)[0]
            cdo = struct.unpack_from('<I', self.b, base + 24)[0]
            cname = self.tn(cidx)
            if not cdo:
                continue
            off = cdo
            sf, off = uleb128(self.b, off)
            inf, off = uleb128(self.b, off)
            dm, off = uleb128(self.b, off)
            vm, off = uleb128(self.b, off)
            found = []
            cur = 0
            for _ in range(sf + inf):
                d, off = uleb128(self.b, off)
                _, off = uleb128(self.b, off)
                cur += d
                fname = self.s(struct.unpack_from('<I', self.b, self.fld_off + cur * 8 + 4)[0])
                if fname in targets:
                    found.append(('field', fname))
            for count in (dm, vm):
                cur = 0
                for _ in range(count):
                    d, off = uleb128(self.b, off)
                    _, off = uleb128(self.b, off)
                    _, off = uleb128(self.b, off)
                    cur += d
                    mname = self.s(struct.unpack_from('<I', self.b, self.mth_off + cur * 8 + 4)[0])
                    if mname in targets:
                        found.append(('method', mname))
            if found:
                hits[cname] = found
        return hits


if __name__ == '__main__':
    targets = set(sys.argv[2:])
    for path in sys.argv[1].split(','):
        dex = Dex(path)
        for cname, found in dex.scan(targets).items():
            kinds = ','.join(sorted({f'{k}:{n}' for k, n in found}))
            print(f'{cname}  ->  {kinds}')
