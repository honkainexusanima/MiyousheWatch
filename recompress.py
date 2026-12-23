#!/usr/bin/env python3
"""以 deflate 9 重新压缩 APK 内的条目（resources.arsc 保持 STORED），只减体积不改内容。"""
import sys
import zipfile


def recompress(src, dst):
    zin = zipfile.ZipFile(src)
    zout = zipfile.ZipFile(dst, "w")
    for item in zin.infolist():
        data = zin.read(item.filename)
        info = zipfile.ZipInfo(item.filename, item.date_time)
        info.external_attr = item.external_attr
        if item.filename == "resources.arsc" or item.filename.startswith("META-INF/"):
            info.compress_type = zipfile.ZIP_STORED
            zout.writestr(info, data)
        else:
            zout.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
    zout.close()
    zin.close()


if __name__ == "__main__":
    recompress(sys.argv[1], sys.argv[2])
