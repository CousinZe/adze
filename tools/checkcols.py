#!/usr/bin/env python

"""检查源码行显示宽度，全角字符（East Asian Width W/F）计 2 列"""
import sys
import unicodedata


def width(line):
    return sum(2 if unicodedata.east_asian_width(c) in "WF" else 1
               for c in line)


def main(argv):
    try:
        limit = int(argv[1])
        if len(argv) < 3 or limit < 0:
            raise ValueError
    except (IndexError, ValueError):
        print(f"usage: {argv[0]} MAX_COLS FILE...", file=sys.stderr)
        return 2
    bad = False
    for path in argv[2:]:
        with open(path, encoding="utf-8") as f:
            for no, line in enumerate(f, 1):
                w = width(line.rstrip("\r\n"))
                if w > limit:
                    print(f"{path}:{no}: {w} cols")
                    bad = True
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
