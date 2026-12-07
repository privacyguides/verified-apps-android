#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 Jonah Aragon
# SPDX-License-Identifier: MIT

"""Unit tests for generate_internal_db.py (the database code generator)."""

import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import generate_internal_db as gen  # noqa: E402

FP = ":".join(["AB"] * 32)


class SourceNameToEnumTests(unittest.TestCase):
    def test_normalizes_punctuation_and_case(self):
        self.assertEqual(gen.source_name_to_enum("F-Droid (IzzyOnDroid)"), "F_DROID_IZZYONDROID")

    def test_prefixes_leading_digit(self):
        self.assertTrue(gen.source_name_to_enum("4chan").startswith("SOURCE_"))


class ValidationTests(unittest.TestCase):
    def test_accepts_valid_fingerprint(self):
        gen.validate_fingerprint(FP)  # does not raise

    def test_rejects_short_or_lower_case_fingerprint(self):
        for fingerprint in ["06:7A:40:C4:19", FP.lower()]:
            with self.subTest(fingerprint=fingerprint), self.assertRaises(ValueError):
                gen.validate_fingerprint(fingerprint)

    def test_rejects_fingerprint_with_quote(self):
        with self.assertRaises(ValueError):
            gen.validate_fingerprint('AA:BB","; evil()')

    def test_rejects_fingerprint_with_newline(self):
        with self.assertRaises(ValueError):
            gen.validate_fingerprint("AA\nBB")

    def test_accepts_valid_package(self):
        gen.validate_package("org.privacyguides.verifiedapps")  # does not raise

    def test_rejects_package_with_injection(self):
        with self.assertRaises(ValueError):
            gen.validate_package('com.evil") { drop() } //')

    def test_rejects_source_names_that_are_not_plain_text(self):
        for name in ["${evil()}", 'Evil"); drop() //', "Evil\nSource"]:
            with self.subTest(name=name), self.assertRaises(ValueError):
                gen.build_display_to_enum(
                    [{"package": "a.b", "signature": [{"sources": [{"name": name}]}]}]
                )


class SchemaTests(unittest.TestCase):
    def test_accepts_schema_4_with_packages(self):
        gen.check_schema({"schema": 4, "packages": []})  # does not raise

    def test_rejects_other_shapes(self):
        for raw in [
            [],
            {"packages": []},
            {"schema": 5, "packages": []},
            {"schema": 4},
            {"schema": 4, "packages": None},
        ]:
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                gen.check_schema(raw)


class ShrinkTests(unittest.TestCase):
    def _kotlin(self, count):
        data = [
            {
                "package": f"com.example.app{i}",
                "signature": [{"fingerprint": FP, "sources": [{"name": "GitHub"}]}],
            }
            for i in range(count)
        ]
        return gen.generate_kotlin(data)

    def test_allows_losing_up_to_10_percent(self):
        gen.check_shrink(self._kotlin(10), self._kotlin(9))  # does not raise

    def test_refuses_losing_more_than_10_percent(self):
        with self.assertRaises(ValueError):
            gen.check_shrink(self._kotlin(10), self._kotlin(8))


class SourceEnumTests(unittest.TestCase):
    def test_source_named_none_does_not_reuse_none(self):
        display_to_enum = gen.build_display_to_enum(
            [{"package": "a.b", "signature": [{"sources": [{"name": "None"}]}]}]
        )
        self.assertEqual(display_to_enum["None"], "NONE_1")

    def test_always_emits_the_verified_domain_constants(self):
        source_enum = gen.format_source_enum(gen.build_display_to_enum([]))
        self.assertIn('HTTPS_VERIFIED_DOMAIN("HTTPS Verified Domain")', source_enum)
        self.assertIn('DNS_VERIFIED_DOMAIN("DNS Verified Domain")', source_enum)
        # AppInstallSource.databaseSources finds this one by its display name.
        self.assertIn('TRIPLEBIT_APPS("Triplebit Apps")', source_enum)


class FormatEntryTests(unittest.TestCase):
    DISPLAY_TO_ENUM = {"GitHub": "GITHUB"}

    def _sig(self, fingerprint, source="GitHub"):
        return {"fingerprint": fingerprint, "sources": [{"name": source}]}

    def test_emits_package_and_fingerprint(self):
        entry = gen.format_entry(
            "com.example.app",
            [self._sig(FP.lower())],
            self.DISPLAY_TO_ENUM,
        )
        self.assertIn('"com.example.app"', entry)
        self.assertIn(f'"{FP}"', entry)
        self.assertIn("Source.GITHUB", entry)

    def test_rejects_malicious_fingerprint(self):
        with self.assertRaises(ValueError):
            gen.format_entry(
                "com.example.app",
                [self._sig('AA"); System.exit(1) //')],
                self.DISPLAY_TO_ENUM,
            )

    def test_returns_none_when_no_usable_signatures(self):
        self.assertIsNone(
            gen.format_entry("com.example.app", [self._sig("")], self.DISPLAY_TO_ENUM)
        )


class IssueTests(unittest.TestCase):
    DISPLAY_TO_ENUM = {"GitHub": "GITHUB", "F-Droid": "FDROID"}

    def _entry(self, sources):
        sig = {"fingerprint": FP, "sources": sources}
        return gen.format_entry("com.example.app", [sig], self.DISPLAY_TO_ENUM)

    def test_emits_issues_aligned_with_sorted_sources(self):
        entry = self._entry([
            {"name": "GitHub", "issue": "GH-7"},
            {"name": "F-Droid", "issue": "CB-3"},
            {"name": "GitHub", "issue": "GH-7"},
        ])
        self.assertLess(entry.index("Source.FDROID"), entry.index("Source.GITHUB"))
        self.assertEqual(entry.count("Source.GITHUB"), 1)
        self.assertIn('false,\n                listOf("CB-3", "GH-7")\n', entry)

    def test_drops_malformed_issue(self):
        entry = self._entry([
            {"name": "GitHub", "issue": 'GH-1"); evil() //'},
            {"name": "F-Droid", "issue": "GH-2"},
        ])
        self.assertIn('listOf("GH-2", "")', entry)
        self.assertNotIn("evil", entry)

    def test_omits_issues_when_none(self):
        entry = self._entry([{"name": "GitHub"}])
        self.assertTrue(entry.rstrip().endswith("false\n            )\n        )\n    )"))


class ChunkingTests(unittest.TestCase):
    def test_splits_entries_into_bounded_chunks(self):
        count = gen.CHUNK_SIZE * 2 + 1
        data = [
            {
                "package": f"com.example.app{i}",
                "signature": [{"fingerprint": FP, "sources": [{"name": "GitHub"}]}],
            }
            for i in range(count)
        ]
        kotlin = gen.generate_kotlin(data)
        chunks = kotlin.split("private object DatabaseChunk")[1:]
        self.assertEqual(
            [chunk.count("InternalDatabaseVerificationInfo(") for chunk in chunks],
            [gen.CHUNK_SIZE, gen.CHUNK_SIZE, 1],
        )
        for n in range(len(chunks)):
            self.assertIn(f"DatabaseChunk{n}.entries", kotlin)


if __name__ == "__main__":
    unittest.main()
