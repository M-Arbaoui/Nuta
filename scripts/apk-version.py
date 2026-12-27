#!/usr/bin/env python3
"""Print the versionName and versionCode an APK's own manifest declares.

Reads the binary AndroidManifest.xml inside the APK and decodes just enough of
the Android binary-XML format to find <manifest> and its two version
attributes. That is the only place the truth lives for a built APK: the gradle
file says what a build was *asked* for, and the two can drift - a version bump
that changes no byte length can be missed by git's stat cache and never reach
the commit, which is exactly how v1.13.1 shipped carrying 1.13.0.

    python3 scripts/apk-version.py app.apk      ->  "1.13.2 54"
"""
import struct
import sys
import zipfile

RES_XML_TYPE = 0x0003
RES_STRING_POOL_TYPE = 0x0001
RES_XML_START_ELEMENT_TYPE = 0x0102
UTF8_FLAG = 0x100
TYPE_STRING = 0x03
TYPE_INT_DEC = 0x10
TYPE_INT_HEX = 0x11


def string_pool(data, start):
    header_size, size = struct.unpack_from('<HI', data, start + 2)[0], struct.unpack_from('<I', data, start + 4)[0]
    count, _styles, flags, strings_start = struct.unpack_from('<IIII', data, start + 8)
    utf8 = bool(flags & UTF8_FLAG)
    offsets = struct.unpack_from('<%dI' % count, data, start + header_size)
    base = start + strings_start
    out = []
    for off in offsets:
        p = base + off
        if utf8:
            # utf16 length then utf8 length, each 1 or 2 bytes
            n = data[p]
            p += 2 if n & 0x80 else 1
            n = data[p]
            if n & 0x80:
                n = ((n & 0x7F) << 8) | data[p + 1]
                p += 2
            else:
                p += 1
            out.append(data[p:p + n].decode('utf-8', 'replace'))
        else:
            n = struct.unpack_from('<H', data, p)[0]
            p += 2
            if n & 0x8000:
                n = ((n & 0x7FFF) << 16) | struct.unpack_from('<H', data, p)[0]
                p += 2
            out.append(data[p:p + n * 2].decode('utf-16-le', 'replace'))
    return out, size


def read_manifest(apk_path):
    with zipfile.ZipFile(apk_path) as apk:
        return apk.read('AndroidManifest.xml')


def manifest_version(apk_path):
    data = read_manifest(apk_path)
    if struct.unpack_from('<H', data, 0)[0] != RES_XML_TYPE:
        raise SystemExit('not an Android binary XML manifest: %s' % apk_path)
    pos = struct.unpack_from('<H', data, 2)[0]  # header size
    total = struct.unpack_from('<I', data, 4)[0]
    strings = []
    while pos < total:
        ctype, header_size, size = struct.unpack_from('<HHI', data, pos)
        if ctype == RES_STRING_POOL_TYPE:
            strings, _ = string_pool(data, pos)
        elif ctype == RES_XML_START_ELEMENT_TYPE:
            name_idx = struct.unpack_from('<I', data, pos + 20)[0]
            if strings and strings[name_idx] == 'manifest':
                attr_start = struct.unpack_from('<H', data, pos + 24)[0]
                attr_size = struct.unpack_from('<H', data, pos + 26)[0]
                attr_count = struct.unpack_from('<H', data, pos + 28)[0]
                base = pos + 16 + attr_start
                version_name = version_code = None
                for i in range(attr_count):
                    a = base + i * attr_size
                    name = strings[struct.unpack_from('<I', data, a + 4)[0]]
                    dtype = data[a + 15]
                    value = struct.unpack_from('<I', data, a + 16)[0]
                    if name == 'versionName' and dtype == TYPE_STRING:
                        version_name = strings[value]
                    elif name == 'versionCode' and dtype in (TYPE_INT_DEC, TYPE_INT_HEX):
                        version_code = value
                return version_name, version_code
        pos += size
    raise SystemExit('no <manifest> element in %s' % apk_path)


def main():
    if len(sys.argv) < 2:
        raise SystemExit('usage: apk-version.py <apk> [<apk>...]')
    for apk in sys.argv[1:]:
        name, code = manifest_version(apk)
        print('%s %s' % (name, code))


if __name__ == '__main__':
    main()
