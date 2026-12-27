#!/usr/bin/env python3
"""server.py <dir> <lwjgl3ify mod jar> <lwjgl3ify forgePatches jar> [other mods every scenario needs ...]

Makes a Forge 1.7.10 server for Java 21 in <dir>: the game, Forge, their libraries and mods/. tools/netherbench.sh copies
it for every run. What is already there is not downloaded again.
"""
import os
import re
import shutil
import sys
import urllib.error
import urllib.request
import zipfile

FORGE = "1.7.10-10.13.4.1614-1.7.10"
CENTRAL = "https://maven-central.storage-download.googleapis.com/maven2/"
MOJANG = "https://libraries.minecraft.net/"
ARGS = "https://raw.githubusercontent.com/GTNewHorizons/lwjgl3ify/master/java9args.txt"


def get(path, *urls):
    if os.path.exists(path):
        return
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    for url in urls:
        try:
            urllib.request.urlretrieve(url, path + ".part")
            os.rename(path + ".part", path)
            return
        except urllib.error.HTTPError as e:
            error = e
    sys.exit(f"{path}: {error}")


def main(target, *mods):
    patches = os.path.abspath(mods[1])
    mods = [os.path.abspath(m) for m in (mods[0], *mods[2:])]
    os.makedirs(target + "/mods", exist_ok=True)
    os.chdir(target)
    for mod in mods:
        shutil.copy(mod, "mods/")
    shutil.copy(patches, "server.jar")
    get("java9args.txt", ARGS)
    get("minecraft_server.1.7.10.jar",
        "https://launcher.mojang.com/v1/objects/952438ac4e01b4d115c5fc38f891710c4941df29/server.jar")
    get(f"forge-{FORGE}-universal.jar",
        f"https://maven.minecraftforge.net/net/minecraftforge/forge/{FORGE}/forge-{FORGE}-universal.jar")
    manifest = zipfile.ZipFile("server.jar").read("META-INF/MANIFEST.MF").decode()
    manifest = re.sub(r"\r?\n ", "", manifest)
    for path in re.search(r"^Class-Path: (.*)$", manifest, re.M).group(1).split():
        if path.startswith("libraries/"):
            name = path[len("libraries/"):]
            # these three moved to another group on Maven Central
            moved = re.sub(r"^org/scala-lang/(scala-(parser-combinators|swing|xml)_)", r"org/scala-lang/modules/\1", name)
            get(path, CENTRAL + moved, MOJANG + name)
    with open("eula.txt", "w") as f:
        f.write("eula=true\n")
    print("server ready in", os.getcwd())


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
