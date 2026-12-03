#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""极简 DEX 解析器：列出指定类的方法/字段，用于确认反射目标是否存在。"""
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
        self.string_ids_size, self.string_ids_off = struct.unpack_from('<II', self.b, 0x38)
        self.type_ids_size, self.type_ids_off = struct.unpack_from('<II', self.b, 0x40)
        self.proto_ids_size, self.proto_ids_off = struct.unpack_from('<II', self.b, 0x48)
        self.field_ids_size, self.field_ids_off = struct.unpack_from('<II', self.b, 0x50)
        self.method_ids_size, self.method_ids_off = struct.unpack_from('<II', self.b, 0x58)
        self.class_defs_size, self.class_defs_off = struct.unpack_from('<II', self.b, 0x60)

    def string(self, idx):
        if idx >= self.string_ids_size:
            return ''
        off = struct.unpack_from('<I', self.b, self.string_ids_off + idx * 4)[0]
        _, p = uleb128(self.b, off)  # utf16 length, ignore
        end = self.b.index(b'\x00', p)
        return self.b[p:end].decode('utf-8', 'replace')

    def type_name(self, idx):
        if idx >= self.type_ids_size:
            return ''
        sidx = struct.unpack_from('<I', self.b, self.type_ids_off + idx * 4)[0]
        return self.string(sidx)

    def method_name(self, idx):
        class_idx, proto_idx, name_idx = struct.unpack_from(
            '<HHI', self.b, self.method_ids_off + idx * 8)
        return self.type_name(class_idx), self.string(name_idx), proto_idx

    def proto_desc(self, idx):
        shorty_idx, ret_idx, params_off = struct.unpack_from(
            '<III', self.b, self.proto_ids_off + idx * 12)
        ret = self.type_name(ret_idx)
        params = []
        if params_off:
            size = struct.unpack_from('<I', self.b, params_off)[0]
            for i in range(size):
                t = struct.unpack_from('<H', self.b, params_off + 4 + i * 2)[0]
                params.append(self.type_name(t))
        return ret, params

    def field_name(self, idx):
        class_idx, type_idx, name_idx = struct.unpack_from(
            '<HHI', self.b, self.field_ids_off + idx * 8)
        return self.type_name(class_idx), self.string(name_idx), self.type_name(type_idx)

    def classes(self):
        out = []
        for i in range(self.class_defs_size):
            class_idx = struct.unpack_from('<I', self.b, self.class_defs_off + i * 32)[0]
            class_data_off = struct.unpack_from(
                '<I', self.b, self.class_defs_off + i * 32 + 24)[0]
            out.append((self.type_name(class_idx), class_data_off))
        return out

    def class_detail(self, name):
        for cname, cdo in self.classes():
            if cname != name:
                continue
            if not cdo:
                return [], []
            off = cdo
            sf, off = uleb128(self.b, off)
            inf, off = uleb128(self.b, off)
            dm, off = uleb128(self.b, off)
            vm, off = uleb128(self.b, off)
            # 跳过 static + instance 字段
            for _ in range(sf + inf):
                _, off = uleb128(self.b, off)
                _, off = uleb128(self.b, off)
            methods = []
            for count in (dm, vm):
                cur = 0
                for _ in range(count):
                    diff, off = uleb128(self.b, off)
                    acc, off = uleb128(self.b, off)
                    _, off = uleb128(self.b, off)
                    cur += diff
                    _, mname, proto = self.method_name(cur)
                    ret, params = self.proto_desc(proto)
                    methods.append((mname, ret, params, acc))
            return [], methods
        return None, None


def main():
    dex = Dex(sys.argv[1])
    targets = sys.argv[2:]
    if not targets:
        for cname, _ in dex.classes():
            if 'barrage' in cname.lower():
                print(cname)
        return
    for t in targets:
        _, methods = dex.class_detail(t)
        if methods is None:
            # 前缀匹配
            matched = [c for c, _ in dex.classes() if t in c]
            print(f'!! {t} 不存在，相似: {matched[:10]}')
            continue
        print(f'=== {t} ({len(methods)} methods) ===')
        for mname, ret, params, acc in methods:
            flags = []
            if acc & 0x8:
                flags.append('static')
            if acc & 0x2:
                flags.append('private')
            if acc & 0x1:
                flags.append('public')
            tag = f"[{','.join(flags)}] " if flags else ''
            print(f'  {tag}{mname}({", ".join(params)}) -> {ret}')


if __name__ == '__main__':
    main()
