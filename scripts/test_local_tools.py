"""Regression checks for the local workflow. No compiler, network or Paper process is started."""
from contextlib import redirect_stdout
import hashlib
from importlib.util import module_from_spec, spec_from_file_location
import io
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile


def script(name):
    spec = spec_from_file_location(name, Path(__file__).with_name(name + ".py"))
    module = module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


build = script("verify-local")
smoke = script("paper-smoke")
books = script("book-fixtures")


class DocumentationTest(unittest.TestCase):
    def test_settings_and_permission_nodes_have_reference_entries(self):
        resources = build.ROOT / "src/main/resources"
        for filename, reference, pattern in (
                ("config.yml", "configuration.md", r"^([a-z][a-z-]+):"),
                ("plugin.yml", "permissions.md", r"^  ((?:bookexport|exportbook)[.a-z-]+):$")):
            keys = re.findall(pattern, (resources / filename).read_text(), re.MULTILINE)
            self.assertTrue(keys)
            if filename == "config.yml":
                keys.extend(["messages", "cmi-directives", "cmi-page-label"])
            content = (build.ROOT / "docs" / reference).read_text()
            for key in keys:
                self.assertIn(f"`{key}`", content, reference)

    def test_local_links_and_heading_anchors_resolve(self):
        for path in [*build.ROOT.glob("*.md"), *(build.ROOT / "docs").rglob("*.md")]:
            content = path.read_text()
            self.assertEqual(0, content.count("```") % 2, path.name)
            for url in re.findall(r"\]\(([^)\s]+?)\)", content):
                if "://" in url or url.startswith("mailto:"):
                    continue
                filename, _, anchor = url.partition("#")
                target = path.parent / filename if filename else path
                self.assertTrue(target.exists(), f"{path.name} links to missing {url}")
                if anchor and target.suffix == ".md":
                    text = target.read_text()
                    headings = [re.sub(r"[^\w -]", "", line.lstrip("#").strip().lower()).replace(" ", "-")
                                for line in text.splitlines() if line.startswith("#")]
                    self.assertTrue(anchor in headings or f'id="{anchor}"' in text, f"{path.name} links to {url}")


class LocalToolsTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        self.other = self.root / "other"
        for tree in (self.root, self.other):
            (tree / build.COUNTER).parent.mkdir(parents=True)
            (tree / build.COUNTER).write_text("010\n")

    def test_receipts_and_archives_in_other_worktree_block_reuse(self):
        (self.other / build.ATTEMPTS).mkdir(parents=True)
        (self.other / build.ATTEMPTS / "012").touch()
        archived = self.other / "build/libs/1MB-BookExport-v2.0.0-014-j25-26.4.1-sources.jar"
        archived.parent.mkdir(parents=True)
        archived.touch()
        with patch.object(build, "ROOT", self.root), patch.object(subprocess, "run") as command:
            with self.assertRaisesRegex(RuntimeError, "015"):
                build.build([self.root, self.other], "011")
            command.assert_not_called()
        self.assertEqual(10, build.number(self.root / build.COUNTER))

    def test_failure_before_gradle_reservation_retires_number_and_keeps_old_artifact(self):
        archive = self.root / "build/libs/previous.jar"
        archive.parent.mkdir(parents=True)
        archive.write_bytes(b"synthetic")
        with patch.object(build, "ROOT", self.root), patch.object(subprocess, "run", side_effect=OSError), \
                redirect_stdout(io.StringIO()), self.assertRaises(OSError):
            build.build([self.root, self.other], "011")
        self.assertEqual(11, build.highest(self.root))
        self.assertEqual(11, build.highest(self.other))
        self.assertEqual(b"synthetic", next(self.root.glob(".scratch/before-011-*/libs/previous.jar")).read_bytes())

    def test_candidate_rejects_stale_receipts_and_changed_bytes(self):
        path = self.root / "build/libs/1MB-BookExport-v2.3.0-010-j25-26.4.1.jar"
        path.parent.mkdir(parents=True)
        receipt = self.root / "build/bookexport/compiled-number.txt"
        receipt.parent.mkdir(parents=True)
        release = {"paperApiVersion": "26.4.1.build.91-beta"}
        with patch.object(smoke, "ROOT", self.root):
            receipt.write_text("009")
            with self.assertRaisesRegex(RuntimeError, "stale"):
                smoke.select_plugin(release, True)
            receipt.write_text("010")
            with zipfile.ZipFile(path, "w") as jar:
                jar.writestr("build-info.properties",
                             f"version=2.3.0\nbuildNumber=010\njavaTarget=25\nartifactFileName={path.name}\n"
                             f"paperApiVersion={release['paperApiVersion']}\n")
            checksum = hashlib.sha256(path.read_bytes()).hexdigest()
            (path.parent / "SHA256SUMS").write_text(f"{checksum}  {path.name}\n")
            self.assertEqual(path, smoke.select_plugin(release, True))
            with path.open("ab") as output:
                output.write(b"changed")
            with self.assertRaisesRegex(RuntimeError, "changed"):
                smoke.select_plugin(release, True)

    def test_suite_gate_rejects_missing_or_skipped_tests(self):
        with patch.object(build, "ROOT", self.root):
            with self.assertRaisesRegex(RuntimeError, "No test"):
                build.check_suites()
            folder = self.root / "build/test-results/test"
            folder.mkdir(parents=True)
            (folder / "TEST-local.xml").write_text('<testsuite name="example" tests="1" failures="0" errors="0" skipped="1"/>')
            with self.assertRaisesRegex(RuntimeError, "incomplete"):
                build.check_suites()

    def test_fixture_commands_stay_on_one_line_and_reject_selectors(self):
        output = io.StringIO()
        with patch.object(sys, "argv", ["book-fixtures.py", ".BookQa"]), redirect_stdout(output):
            books.main()
        lines = output.getvalue().splitlines()
        self.assertEqual(len(books.BOOKS), len(lines))
        self.assertTrue(all(line.startswith("minecraft:give .BookQa minecraft:") for line in lines))
        self.assertEqual(100, len(books.BOOKS["near-limit"][1]))
        self.assertEqual(1024, len(books.BOOKS["near-limit"][1][0]))
        with patch.object(sys, "argv", ["book-fixtures.py", "@a"]), \
                patch.object(sys, "stderr", io.StringIO()), self.assertRaises(SystemExit):
            books.main()


if __name__ == "__main__":
    unittest.main()
