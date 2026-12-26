#!/usr/bin/env python3
"""Provides libimgui-java64.so (whaltermc90) for FBA on Android.

FBA (Flashback for Android) uses imgui.whaltermc90, which calls System.loadLibrary("imgui-java64")
and therefore needs libimgui-java64.so exporting Java_imgui_whaltermc90_* JNI symbols. No such
native library ships for Android (Bionic). Flashback itself ships libimgui-moulberry90-java64.so
(moulberry90 namespace), whose ABI and method set are identical apart from the package name, so
we derive the missing library by renaming the package in the symbol/string table. Both names are
the same length, so the ELF layout is untouched.

usage: imgui_whaltermc_fix.py <aerix-source-dir>
"""
import os, sys

src = os.path.abspath(sys.argv[1])
jni = os.path.join(src, 'app_pojavlauncher', 'src', 'main', 'jniLibs', 'arm64-v8a')
src_so = os.path.join(jni, 'libimgui-moulberry90-java64.so')
dst_so = os.path.join(jni, 'libimgui-java64.so')

assert os.path.isfile(src_so), 'missing source library: ' + src_so
data = open(src_so, 'rb').read()
old = b'moulberry90'
new = b'whaltermc90'
assert len(old) == len(new)
n = data.count(old)
assert n > 0, 'no moulberry90 symbols found in ' + src_so
data = data.replace(old, new)
open(dst_so, 'wb').write(data)
assert data.count(new) == n
print('Generated', dst_so, 'from', src_so, '(' + str(n) + ' replacements); FBA (whaltermc90) native library now available')
