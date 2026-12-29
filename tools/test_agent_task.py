import unittest
import agent_task as a

class AgentTaskTest(unittest.TestCase):
    def test_separate_paths_can_run_together(self):
        self.assertEqual(a.conflicts(["tools/voice"], {"PR #1": ["src/main/A.kt"]}), [])
        self.assertEqual(a.conflicts(["docs/M2"], {"PR #1": ["docs/M2.md"]}), [])

    def test_same_file_or_folder_is_blocked_both_ways(self):
        self.assertEqual(a.conflicts(["src/main"], {"PR #1": ["src/main/A.kt"]}), ["src/main/A.kt (PR #1)"])
        self.assertEqual(a.conflicts(["src/main/A.kt"], {"running task #2": ["src"]}), ["src (running task #2)"])

    def test_rejects_unsafe_or_protected_paths(self):
        for bad in ("", "../x", "/etc", "src/*", ".", "src/../.github", ".github/workflows", "AGENTS.md", "tools", "reference"):
            with self.subTest(bad), self.assertRaises(ValueError):
                a.parse_paths(bad)
        self.assertEqual(a.parse_paths("src/main/, docs/M2.md"), ["src/main", "docs/M2.md"])

    def test_claim_in_a_draft_pr(self):
        self.assertEqual(a.claimed("Goal\n<!-- paths: src/client/, docs/M2.md -->"), ["src/client", "docs/M2.md"])
        self.assertEqual(a.claimed(None), [])

    def test_scope(self):
        self.assertEqual(a.outside(["src/main/A.kt"], ["src/main"]), [])
        self.assertEqual(a.outside(["src/main2/A.kt", ".github/x"], ["src/main"]), ["src/main2/A.kt", ".github/x"])

if __name__ == "__main__":
    unittest.main()
