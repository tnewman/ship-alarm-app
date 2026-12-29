#!/usr/bin/env python3
"""Build all three sounds."""
import alarm
import ring
import thunk


def main():
    for module in (thunk, ring, alarm):
        module.main()


if __name__ == "__main__":
    main()
