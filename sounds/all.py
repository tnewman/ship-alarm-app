#!/usr/bin/env python3
"""Build all three sounds."""
import buzz
import ring
import thunk


def main():
    for module in (thunk, ring, buzz):
        module.main()


if __name__ == "__main__":
    main()
