#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 Jonah Aragon
# SPDX-License-Identifier: MIT

"""Replace InternalVerificationInfoDatabase.kt from privacyguides/verified-apps data.yml."""

import argparse
import codecs
import re
import sys
import textwrap
from pathlib import Path

import yaml

REPO_ROOT = Path(__file__).resolve().parents[2]
KOTLIN_SOURCE_FILE = (
    REPO_ROOT
    / "app/src/main/kotlin/org/privacyguides/verifiedapps/InternalVerificationInfoDatabase.kt"
)

SOURCE_MAP = {
    "Accrescent": "ACCRESCENT",
    "Google Play": "GOOGLE_PLAY_STORE",
    "Google Play Store": "GOOGLE_PLAY_STORE",
    "F-Droid": "FDROID",
    "F-Droid (Custom)": "FDROID",
    "F-Droid (IzzyOnDroid)": "FDROID_IZZYONDROID",
    "GitHub": "GITHUB",
    "Codeberg": "CODEBERG",
    "GitLab": "GITLAB",
    "App's F-Droid Repo": "APP_FDROID_REPO",
    "App's Website": "WEBSITE",
    "Developer's Website": "WEBSITE",
    "Google Pixel OS": "GOOGLE_PIXEL_OS",
    "Direct APK Link": "DIRECT_APK_LINK",
    "AppVerifier": "APPVERIFIER",
    "Verified Apps": "VERIFIED_APPS",
    "HTTPS Verified Domain": "HTTPS_VERIFIED_DOMAIN",
    "DNS Verified Domain": "DNS_VERIFIED_DOMAIN",
}

SCHEMA_VERSION = 4

# Validate package names and fingerprints against strict character sets.
PACKAGE_RE = re.compile(r"[A-Za-z0-9_.]+")
FINGERPRINT_RE = re.compile(r"(?:[0-9A-F]{2}:){31}[0-9A-F]{2}")
ISSUE_RE = re.compile(r"(GH|CB)-[0-9]+")
SOURCE_NAME_RE = re.compile(r"[A-Za-z0-9 .()'-]+")
ENTRY_RE = re.compile(r"^ +InternalDatabaseVerificationInfo\($", re.MULTILINE)

S4 = "    "
S8 = "        "
S12 = "            "
S16 = "                "
S20 = "                    "

# kotlinc compiles each initializer into a single method, and the JVM caps a
# method at 64 KB of bytecode, which one setOf(...) hit between 1,239 and 1,680 apps.
# One object per chunk gives every chunk its own method and constant pool.
# shortcut: fixed entry count (~50 B of bytecode per entry today), not measured
# size; chunk by size if entries ever average more than ~600 B.
CHUNK_SIZE = 100


def validate_package(package: str) -> None:
    if not PACKAGE_RE.fullmatch(package):
        raise ValueError(f"Refusing to emit invalid package name from data.yml: {package!r}")


def validate_fingerprint(fingerprint: str) -> None:
    if not FINGERPRINT_RE.fullmatch(fingerprint):
        raise ValueError(
            f"Refusing to emit invalid signing fingerprint from data.yml: {fingerprint!r}"
        )


def validate_source_name(name: str) -> None:
    if not SOURCE_NAME_RE.fullmatch(name):
        raise ValueError(f"Refusing to emit invalid source name from data.yml: {name!r}")


def source_name_to_enum(name: str) -> str:
    result = name.strip().upper()
    result = re.sub(r"[^A-Z0-9]", "_", result)
    result = re.sub(r"_+", "_", result)
    result = result.strip("_")
    if not result or result[0].isdigit():
        result = "SOURCE_" + result
    return result


def privacyguides_to_source(name: str, display_to_enum: dict[str, str]) -> str | None:
    name = name.strip()
    if name in display_to_enum:
        return "Source." + display_to_enum[name]
    return None


def load_yaml_file(path: Path):
    with open(path, encoding="utf-8") as f:
        return yaml.safe_load(f)


def find_unknown_sources(privacyguides_data: list) -> list[str]:
    unknown: set[str] = set()
    for app in privacyguides_data:
        for sig in app.get("signature", []):
            for s in sig.get("sources", []):
                name = s.get("name", "").strip()
                if name and name not in SOURCE_MAP:
                    unknown.add(name)
    return sorted(unknown)


def build_display_to_enum(privacyguides_data: list) -> dict[str, str]:
    """Map every source display name in data.yml to a Source enum constant name."""
    display_to_enum: dict[str, str] = dict(SOURCE_MAP)
    used_enum_names: set[str] = {"NONE", *display_to_enum.values()}

    for name in find_unknown_sources(privacyguides_data):
        validate_source_name(name)
        enum_val = source_name_to_enum(name)
        unique_val = enum_val
        suffix = 1
        while unique_val in used_enum_names:
            unique_val = f"{enum_val}_{suffix}"
            suffix += 1
        display_to_enum[name] = unique_val
        used_enum_names.add(unique_val)

    return display_to_enum


def enum_entries_for_kotlin(display_to_enum: dict[str, str]) -> list[tuple[str, str]]:
    """One enum entry per constant: enum name -> canonical display label."""
    enum_to_display: dict[str, str] = {}
    for display, enum_val in display_to_enum.items():
        if enum_val not in enum_to_display or len(display) < len(enum_to_display[enum_val]):
            enum_to_display[enum_val] = display
    return sorted(enum_to_display.items(), key=lambda item: item[0])


def format_source_enum(display_to_enum: dict[str, str]) -> str:
    lines = ['enum class Source(val displayName: String) {', '    NONE("NONE"), // DO NOT USE IN DATABASE ENTRIES.']
    for enum_val, display in enum_entries_for_kotlin(display_to_enum):
        lines.append(f'    {enum_val}("{display}"),')
    lines.append("}")
    return "\n".join(lines)


def issue_for_source(source: dict) -> str:
    issue = str(source.get("issue", "")).strip()
    if issue and not ISSUE_RE.fullmatch(issue):
        print(f"warning: dropping malformed issue reference {issue!r}", file=sys.stderr)
        return ""
    return issue


def sources_for_signature(sig: dict, display_to_enum: dict[str, str]) -> list[tuple[str, str]]:
    """Sorted, deduplicated (Kotlin source, issue reference) pairs of one signature entry."""
    named = [(s.get("name", "").strip(), issue_for_source(s)) for s in sig.get("sources", [])]

    pairs: set[tuple[str, str]] = set()
    for raw_name, issue in named:
        source = privacyguides_to_source(raw_name, display_to_enum)
        if source is not None:
            pairs.add((source, issue))
    return sorted(pairs)


def format_hashes_block(sources: list[tuple[str, str]], fingerprints: list[str]) -> str:
    source_lines = ",\n".join(f"{S20}{s}" for s, _ in sources)
    fp_lines = ",\n".join(f'{S20}"{fp}"' for fp in fingerprints)
    issues = ""
    if any(issue for _, issue in sources):
        issues = f",\n{S16}listOf(" + ", ".join(f'"{issue}"' for _, issue in sources) + ")"
    return (
        f"""{S12}Hashes(
{S16}listOf(
{source_lines}
{S16}),
{S16}listOf(
{fp_lines}
{S16}),
{S16}false{issues}
{S12})"""
    )


def format_entry(package: str, signatures: list, display_to_enum: dict[str, str]) -> str | None:
    """One data.yml signature entry becomes one Hashes block (order preserved per entry)."""
    validate_package(package)
    hashes_blocks: list[str] = []

    for sig in signatures:
        raw_fingerprint = sig.get("fingerprint", "").strip()
        if not raw_fingerprint:
            continue

        fingerprints = [
            line.strip().upper()
            for line in raw_fingerprint.splitlines()
            if line.strip()
        ]
        for fingerprint in fingerprints:
            validate_fingerprint(fingerprint)
        kotlin_sources = sources_for_signature(sig, display_to_enum)
        if not fingerprints or not kotlin_sources:
            continue

        hashes_blocks.append(format_hashes_block(kotlin_sources, fingerprints))

    if not hashes_blocks:
        return None

    joined = ",\n".join(hashes_blocks)
    return (
        f"{S4}InternalDatabaseVerificationInfo(\n"
        f'{S8}"{package}",\n'
        f"{S8}listOf(\n"
        f"{joined}\n"
        f"{S8})\n"
        f"{S4})"
    )


def format_chunk(index: int, entries: list[str]) -> str:
    body = textwrap.indent(",\n".join(entries), S4)
    return (
        f"private object DatabaseChunk{index} {{\n"
        f"{S4}val entries = listOf(\n"
        f"{body}\n"
        f"{S4})\n"
        "}"
    )


def read_doc_comment() -> str:
    text = KOTLIN_SOURCE_FILE.read_text(encoding="utf-8")
    match = re.search(
        r"/\*\*.*?\*/\s*data class InternalDatabaseVerificationInfo",
        text,
        re.DOTALL,
    )
    if not match:
        raise RuntimeError("Could not find database documentation comment in Kotlin source.")
    return match.group(0).removesuffix("data class InternalDatabaseVerificationInfo").rstrip()


def generate_kotlin(privacyguides_data: list) -> str:
    display_to_enum = build_display_to_enum(privacyguides_data)
    doc_comment = read_doc_comment()

    entries: list[str] = []
    for app in sorted(privacyguides_data, key=lambda item: item.get("package", "").lower()):
        package = app.get("package", "")
        signatures = app.get("signature", [])
        if not package or not signatures:
            continue
        entry = format_entry(package, signatures, display_to_enum)
        if entry:
            entries.append(entry)

    chunks = [entries[i : i + CHUNK_SIZE] for i in range(0, len(entries), CHUNK_SIZE)]
    chunk_refs = ",\n".join(f"{S4}DatabaseChunk{n}.entries" for n in range(len(chunks)))
    chunk_objects = "\n\n".join(format_chunk(n, chunk) for n, chunk in enumerate(chunks))
    source_enum = format_source_enum(display_to_enum)

    return "\n".join(
        [
            # detekt's LargeClass counts lines, and a chunk object is all data.
            '@file:Suppress("LargeClass")',
            "",
            "package org.privacyguides.verifiedapps",
            "",
            "import org.privacyguides.verifiedapps.data.Hashes",
            "",
            "",
            source_enum,
            "",
            doc_comment,
            "data class InternalDatabaseVerificationInfo(",
            "    val packageName: String,",
            "    val hashesList: List<Hashes>",
            ")",
            "",
            "/**",
            " * The internal verification info database.",
            " *",
            " * Generated from https://github.com/privacyguides/verified-apps/blob/main/data.yml",
            " * in chunks, because the JVM caps each initializer at 64 KB of bytecode.",
            " */",
            "val internalVerificationInfoDatabase = listOf(",
            chunk_refs,
            ").flatten().toSet()",
            "",
            chunk_objects,
            "",
        ]
    )


def check_schema(raw) -> None:
    schema = raw.get("schema") if isinstance(raw, dict) else None
    if schema != SCHEMA_VERSION:
        raise ValueError(f"Expected data.yml schema {SCHEMA_VERSION}, got {schema!r}")
    if not isinstance(raw.get("packages"), list):
        raise ValueError("Expected data.yml to have a packages list")


def check_shrink(old_text: str, new_text: str) -> None:
    old_count = len(ENTRY_RE.findall(old_text))
    new_count = len(ENTRY_RE.findall(new_text))
    if new_count < old_count * 0.9:
        raise ValueError(
            f"Refusing to shrink the database from {old_count} to {new_count} entries. "
            "If upstream really removed them, run this script locally and commit the result."
        )


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Replace InternalVerificationInfoDatabase.kt from privacyguides/verified-apps data.yml."
    )
    parser.add_argument(
        "--data-yml",
        metavar="PATH",
        required=True,
        help="Path to privacyguides/verified-apps data.yml",
    )
    args = parser.parse_args()

    raw = load_yaml_file(Path(args.data_yml))
    check_schema(raw)
    privacyguides_data = raw["packages"]

    kotlin_text = generate_kotlin(privacyguides_data)
    check_shrink(KOTLIN_SOURCE_FILE.read_text(encoding="utf-8"), kotlin_text)
    KOTLIN_SOURCE_FILE.write_text(kotlin_text, encoding="utf-8", newline="\n")
    print(f"Wrote {len(privacyguides_data)} packages to {KOTLIN_SOURCE_FILE}")


if __name__ == "__main__":
    main()
