# SPDX-FileCopyrightText: 2026 klikli-dev
#
# SPDX-License-Identifier: MIT

"""Minimal NBT reader/writer for structure templates (gzip-compressed, big-endian).

Writes are deterministic: the gzip header carries no timestamp and no file name, so the same data always produces the same bytes.
Run the file directly to inspect a template: python nbt_tool.py <file.nbt>
"""
import gzip
import io
import struct
import sys

TAG_END, TAG_BYTE, TAG_SHORT, TAG_INT, TAG_LONG, TAG_FLOAT, TAG_DOUBLE = 0, 1, 2, 3, 4, 5, 6
TAG_BYTE_ARRAY, TAG_STRING, TAG_LIST, TAG_COMPOUND, TAG_INT_ARRAY, TAG_LONG_ARRAY = 7, 8, 9, 10, 11, 12


def _write_string(buf, s):
    data = s.encode("utf-8")
    buf.write(struct.pack(">H", len(data)))
    buf.write(data)


def _write_payload(buf, tag_type, value):
    if tag_type == TAG_BYTE:
        buf.write(struct.pack(">b", value))
    elif tag_type == TAG_SHORT:
        buf.write(struct.pack(">h", value))
    elif tag_type == TAG_INT:
        buf.write(struct.pack(">i", value))
    elif tag_type == TAG_LONG:
        buf.write(struct.pack(">q", value))
    elif tag_type == TAG_FLOAT:
        buf.write(struct.pack(">f", value))
    elif tag_type == TAG_DOUBLE:
        buf.write(struct.pack(">d", value))
    elif tag_type == TAG_STRING:
        _write_string(buf, value)
    elif tag_type == TAG_LIST:
        elem_type, items = value
        buf.write(struct.pack(">bi", elem_type, len(items)))
        for item in items:
            _write_payload(buf, elem_type, item)
    elif tag_type == TAG_COMPOUND:
        for name, (child_type, child) in value.items():
            buf.write(struct.pack(">b", child_type))
            _write_string(buf, name)
            _write_payload(buf, child_type, child)
        buf.write(struct.pack(">b", TAG_END))
    else:
        raise ValueError(f"unsupported tag {tag_type}")


def write_gzip_root(path, compound):
    """Writes a root compound (name ""), typed as (TAG_Compound, dict-of-typed-children), gzip-compressed.

    The gzip header is written with mtime 0 and no file name, so the output is byte-identical for identical data.
    """
    buf = io.BytesIO()
    buf.write(struct.pack(">b", TAG_COMPOUND))
    _write_string(buf, "")
    _write_payload(buf, TAG_COMPOUND, compound)
    with open(path, "wb") as raw:
        with gzip.GzipFile(filename="", mode="wb", fileobj=raw, mtime=0) as f:
            f.write(buf.getvalue())


def _read(stream, tag_type):
    if tag_type == TAG_BYTE:
        return struct.unpack(">b", stream.read(1))[0]
    if tag_type == TAG_SHORT:
        return struct.unpack(">h", stream.read(2))[0]
    if tag_type == TAG_INT:
        return struct.unpack(">i", stream.read(4))[0]
    if tag_type == TAG_LONG:
        return struct.unpack(">q", stream.read(8))[0]
    if tag_type == TAG_FLOAT:
        return struct.unpack(">f", stream.read(4))[0]
    if tag_type == TAG_DOUBLE:
        return struct.unpack(">d", stream.read(8))[0]
    if tag_type == TAG_BYTE_ARRAY:
        n = struct.unpack(">i", stream.read(4))[0]
        return list(stream.read(n))
    if tag_type == TAG_STRING:
        n = struct.unpack(">H", stream.read(2))[0]
        return stream.read(n).decode("utf-8")
    if tag_type == TAG_LIST:
        elem_type, n = struct.unpack(">bi", stream.read(5))
        return [_read(stream, elem_type) for _ in range(n)]
    if tag_type == TAG_COMPOUND:
        out = {}
        while True:
            t = struct.unpack(">b", stream.read(1))[0]
            if t == TAG_END:
                return out
            n = struct.unpack(">H", stream.read(2))[0]
            name = stream.read(n).decode("utf-8")
            out[name] = (t, _read(stream, t))
    if tag_type == TAG_INT_ARRAY:
        n = struct.unpack(">i", stream.read(4))[0]
        return list(struct.unpack(f">{n}i", stream.read(4 * n)))
    if tag_type == TAG_LONG_ARRAY:
        n = struct.unpack(">i", stream.read(4))[0]
        return list(struct.unpack(f">{n}q", stream.read(8 * n)))
    raise ValueError(f"unsupported tag {tag_type}")


def read_gzip_root(path):
    """Reads a root compound: a dict of {name: (type, value)}. Lists come back as plain Python lists."""
    with gzip.open(path, "rb") as f:
        data = io.BytesIO(f.read())
    root_type = struct.unpack(">b", data.read(1))[0]
    n = struct.unpack(">H", data.read(2))[0]
    data.read(n)
    return _read(data, root_type)


if __name__ == "__main__":
    root = read_gzip_root(sys.argv[1])
    for key, (t, value) in root.items():
        if isinstance(value, list):
            print(key, "type", t, "len", len(value), "sample", str(value[:2])[:300])
        else:
            print(key, "type", t, "value", str(value)[:300])
