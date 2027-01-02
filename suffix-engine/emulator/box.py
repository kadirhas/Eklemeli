#!/usr/bin/env python3
"""The program on the emulator that reads the text box (`helper/Box.java`): built, started, asked.

    box.py build         compiles the program if it is missing or older than its source

`uiautomator dump` takes two to four seconds for a read: it starts a program and waits a second
for a quiet screen. The program here is started once, stays, and answers in a fraction of that.
It reads the same thing, the text of the first text box on screen as the accessibility service
sees it, and an empty box reads as its hint, as before.

It holds the accessibility service from a read until `release()`; the scripts release it when
the box has been emptied for the next line, so that the keyboard is typed on with no such service
on, as on a phone.

Building needs a JDK (`JAVA_HOME_21`, else `JAVA_HOME`, else the one `suffix-engine/env.sh` finds)
and the Android kit (`ANDROID_HOME`, else the folder `adb` lies in) with a `build-tools` and a
`platforms` folder. The compiled file goes to `build/` beside this script, which git does not keep.
Where the program cannot be built or started, `start` says why and the scripts read with the dump.
"""
import glob
import os
import re
import select
import shutil
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
SOURCE = os.path.join(HERE, "helper", "Box.java")
BUILD = os.path.join(HERE, "build")
JAR = os.path.join(BUILD, "box.jar")
ON_DEVICE = "/data/local/tmp/eklemeli-box.jar"
ANSWERS = ("text", "hint", "nobox", "yes", "no", "ok")


class Missing(Exception):
    """The program cannot be built: the message names what is not there."""


class Gone(Exception):
    """The program does not answer, also not after it was started once more."""


def escape(text):
    return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")


def unescape(text):
    return re.sub(r"\\(.)", lambda found: {"n": "\n", "r": "\r", "t": "\t"}.get(found.group(1), found.group(1)), text)


def parse(reply):
    """(kind, text) of one answer of the program; the text is empty for a kind that carries none."""
    kind, _, rest = reply.partition(" ")
    return (kind, unescape(rest)) if kind in ("text", "hint") else (kind, "")


def newest(paths):
    """The path whose version, the numbers in the name of its folder, is the highest; None of none."""
    version = lambda path: [int(number) for number in re.findall(r"\d+", os.path.basename(os.path.dirname(path)))]
    return max(paths, key=version) if paths else None


def tools(adb, env=os.environ):
    """(javac, d8, android.jar) for building the program; Missing says which of them is not found."""
    jdk = env.get("JAVA_HOME_21") or env.get("JAVA_HOME") or newest(
        [path + os.sep for path in glob.glob(os.path.expanduser("~/.local/share/ekle-toolchain/jdk-21*"))])
    javac = os.path.join(jdk or "", "bin", "javac")
    if not jdk or not os.path.exists(javac):
        raise Missing("no javac (set JAVA_HOME_21 to a JDK)")
    kit = env.get("ANDROID_HOME") or os.path.dirname(os.path.dirname(os.path.abspath(shutil.which(adb) or adb)))
    d8 = newest(glob.glob(os.path.join(kit, "build-tools", "*", "d8")))
    if not d8:
        raise Missing("no d8 under %s/build-tools (set ANDROID_HOME to the Android kit)" % kit)
    jar = newest(glob.glob(os.path.join(kit, "platforms", "*", "android.jar")))
    if not jar:
        raise Missing("no android.jar under %s/platforms (set ANDROID_HOME to the Android kit)" % kit)
    return javac, d8, jar


def stale(source, jar):
    """True if [jar] has to be built: it is not there, or [source] was changed after it."""
    return not os.path.exists(jar) or os.path.getmtime(source) > os.path.getmtime(jar)


def build(adb):
    """The compiled program's path, compiled now if it is missing or older than its source."""
    if not stale(SOURCE, JAR):
        return JAR
    javac, d8, android_jar = tools(adb)
    classes = os.path.join(BUILD, "classes")
    shutil.rmtree(classes, ignore_errors=True)
    os.makedirs(classes)
    env = dict(os.environ, JAVA_HOME=os.path.dirname(os.path.dirname(javac)),
               PATH=os.path.dirname(javac) + os.pathsep + os.environ.get("PATH", ""))
    steps = [
        [javac, "-nowarn", "-Xlint:-options", "-source", "11", "-target", "11", "-cp", android_jar, "-d", classes, SOURCE],
        [d8, "--min-api", "30", "--output", JAR] + [os.path.join(classes, "Box.class")],
    ]
    for step in steps:
        done = subprocess.run(step, capture_output=True, text=True, env=env)
        if done.returncode != 0:
            if os.path.exists(JAR):
                os.unlink(JAR)
            raise Missing("%s failed: %s" % (os.path.basename(step[0]), (done.stderr or done.stdout).strip()[-400:]))
    return JAR


class Box:
    """The started program. `command` is what starts it; an answer is waited for `limit` seconds."""

    def __init__(self, command, limit=8.0):
        self.command, self.limit = command, limit
        self.process, self.pending = None, b""

    def start(self):
        self.stop(ask=False)
        self.pending = b""
        self.process = subprocess.Popen(self.command, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                        stderr=subprocess.DEVNULL, bufsize=0)
        if self._line() != "ready":
            self.stop(ask=False)
            raise Gone("the program that reads the box did not start")

    def stop(self, ask=True):
        """Ends the program: asked to, so that it lets go of the accessibility service; one that
        did not answer ([ask] false) is ended without a word."""
        process, self.process = self.process, None
        if process is None:
            return
        try:
            if not ask:
                raise OSError("not asked")
            process.stdin.write(b"quit\n")
            process.stdin.close()
            process.wait(timeout=2)
        except (OSError, subprocess.TimeoutExpired):
            process.kill()
            process.wait()
        for pipe in (process.stdin, process.stdout):
            try:
                pipe.close()
            except OSError:
                pass

    def text(self):
        """The text of the box (its hint where it is empty and shows one); None if the screen has no text box."""
        kind, text = self._ask("text")
        return None if kind == "nobox" else text

    def empty(self):
        """True once the box holds no text; False if it still does after the program's wait."""
        return self._ask("empty")[0] == "yes"

    def release(self):
        """Lets go of the accessibility service; the next `text` or `empty` takes it again."""
        self._ask("release")

    def _ask(self, word):
        for again in (False, True):
            if again:
                try:
                    self.start()
                except Gone:
                    break
            reply = self._once(word)
            if reply is not None:
                return reply
        self.stop(ask=False)
        raise Gone("the program that reads the box does not answer")

    def _once(self, word):
        if self.process is None or self.process.poll() is not None:
            return None
        try:
            self.process.stdin.write((word + "\n").encode("utf-8"))
        except OSError:
            return None
        line = self._line()
        kind, text = parse(line) if line is not None else (None, "")
        return (kind, text) if kind in ANSWERS else None

    def _line(self):
        """The next line of the program, without its end; None if it ended or the limit passed."""
        deadline = time.time() + self.limit
        out = self.process.stdout
        while b"\n" not in self.pending:
            left = deadline - time.time()
            if left <= 0 or not select.select([out], [], [], left)[0]:
                return None
            piece = os.read(out.fileno(), 65536)
            if not piece:
                return None
            self.pending += piece
        line, _, self.pending = self.pending.partition(b"\n")
        return line.decode("utf-8", "replace").rstrip("\r")


# Ends the program on the emulator. The bracket keeps the shell that runs this line out of the match.
END_ON_DEVICE = "pkill -f 'app_proces[s] / Box'"


def end_on_device(adb):
    """Ends every program of ours that still runs on the emulator. Ending `adb shell` here does not
    promise that the program there is gone, and one left alive holds the accessibility service:
    the keyboard would be typed on with it on, and a dump of the screen taken meanwhile fails."""
    try:
        subprocess.run([adb, "shell", END_ON_DEVICE], capture_output=True, timeout=20)
    except (OSError, subprocess.TimeoutExpired):
        pass


def start(adb):
    """The program built, put on the emulator and started; None, with a line that says why, where it
    cannot be. What an earlier run left on the emulator is ended first, also where this one reads with the dump."""
    end_on_device(adb)
    try:
        jar = build(adb)
        pushed = subprocess.run([adb, "push", jar, ON_DEVICE], capture_output=True, text=True)
        if pushed.returncode != 0:
            raise Missing("adb push failed: %s" % (pushed.stderr or pushed.stdout).strip()[-200:])
        reader = Box([adb, "shell", "CLASSPATH=%s app_process / Box" % ON_DEVICE])
        reader.start()
        return reader
    except (Missing, Gone) as why:
        print("reading the box with the screen dump: %s" % why, flush=True)
        return None


if __name__ == "__main__":
    if sys.argv[1:] != ["build"]:
        sys.exit(__doc__)
    try:
        print(build(os.environ.get("ADB", "adb")))
    except Missing as why:
        sys.exit(str(why))
