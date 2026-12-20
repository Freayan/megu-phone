#!/usr/bin/env python3
"""Put the real build errors where a phone (and an API client) can read them.

Usage: summarize_build_errors.py build.log

Prints GitHub Actions "::error" annotations, which show on the run page and are
also readable through the API:
  GET /repos/<owner>/<repo>/check-runs/<job id>/annotations
and appends the same text to the run's step summary.
"""
import os
import re
import sys

log_path = sys.argv[1] if len(sys.argv) > 1 else "build.log"
lines = open(log_path, errors="replace").read().splitlines()


def esc(text):
    return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def short(line):
    # file:///home/runner/work/<repo>/<repo>/app/... -> app/...
    return re.sub(r"file://\S*?/work/[^/]+/[^/]+/", "", line)


errs = [
    short(l)
    for l in lines
    if l.startswith("e: ")
    or " error: " in l
    or l.startswith("error:")
    or "CMake Error" in l
    or "AAPT: error" in l
]

went_wrong, grab = [], False
for l in lines:
    if l.startswith("* What went wrong"):
        grab = True
        continue
    if grab:
        if l.startswith("* Try") or l.startswith("* Exception is"):
            break
        went_wrong.append(short(l))

out = []
if errs:
    out.append(("Compiler errors (first 30 of %d)" % len(errs), errs[:30]))
if went_wrong:
    out.append(("What went wrong", went_wrong[:25]))
if not out:
    out.append(("Last lines of the log", [short(l) for l in lines[-40:]]))

summary = []
for title, body in out:
    print("::error title=%s::%s" % (title, esc("\n".join(body))))
    summary.append("### " + title + "\n```\n" + "\n".join(body) + "\n```\n")

path = os.environ.get("GITHUB_STEP_SUMMARY")
if path:
    with open(path, "a") as f:
        f.write("\n".join(summary))
